"""
Testes de acesso (PIN, papéis, assistente, PNR e firestore.rules) no emulador:

    cd Raiz-prompt
    firebase emulators:exec --only firestore --project demo-escalas "python ../backend-python/test_acessos.py"
"""
import base64
import hashlib
import json
import os
import unittest
from unittest import mock

import requests

HOST = os.environ['FIRESTORE_EMULATOR_HOST']  # nunca roda contra a produção
os.environ['GOOGLE_CLOUD_PROJECT'] = PROJETO = os.environ.get('GCLOUD_PROJECT', 'demo-escalas')

import firebase_admin
from google.auth.credentials import AnonymousCredentials
from google.cloud import firestore as gcf

import api
import migrar_pins
from firestore_reader import FirestoreReader

RAIZ = f"projects/{PROJETO}/databases/(default)/documents"
URL = f"http://{HOST}/v1/{RAIZ}"


def token(papel=None, mid=None, base='b1'):
    claims = {'v': 22, 'uid': f'uid_{mid}'}
    if papel:
        claims.update(b={base: papel}, m={base: mid})
    return claims


def cabecalho(claims):
    def p(d):
        return base64.urlsafe_b64encode(json.dumps(d).encode()).rstrip(b'=').decode()
    corpo = {**claims, 'sub': claims['uid'], 'user_id': claims['uid'], 'aud': PROJETO, 'iat': 0,
             'exp': 9999999999, 'iss': f'https://securetoken.google.com/{PROJETO}'}
    return {'Authorization': f"Bearer {p({'alg': 'none'})}.{p(corpo)}."}


ADMIN, AUX = token('admin', 'adm'), token('auxiliar', 'aux')
MOT1, MOT2 = token('motorista', 'm1'), token('motorista', 'm2')
OUTRA_BASE, ANONIMO = token('admin', 'x', 'b2'), token()


class Base(unittest.TestCase):
    def setUp(self):
        requests.delete(f"http://{HOST}/emulator/v1/{RAIZ}")
        self.db = gcf.Client(project=PROJETO, credentials=AnonymousCredentials())
        api.reader = FirestoreReader.__new__(FirestoreReader)
        api.reader.db = self.db
        api.sender = mock.Mock()
        api.sender.send_to_token.return_value = (True, None)
        api._papel_cache.clear()
        b = self.db.document('bases/b1')
        b.set({'nome': 'B1'})
        for mid, papel in [('adm', 'admin'), ('aux', 'auxiliar'), ('m1', 'motorista'), ('m2', 'motorista')]:
            b.collection('motoristas').document(mid).set({
                'nome': mid.upper(), 'papel': papel, 'ativo': True, 'pinHash': '',
                'authUid': f'uid_{mid}', 'fcmToken': f'tok_{mid}'})

    def post(self, rota, claims, corpo):
        with mock.patch.object(api.auth, 'verify_id_token', return_value=claims):
            return api.app.test_client().post(rota, json=corpo, headers={'Authorization': 'Bearer x'})


class Pins(Base):
    def test_migracao_mantem_o_pin(self):
        ms = self.db.collection('bases/b1/motoristas')
        sha = hashlib.sha256(b'4321').hexdigest()
        ms.document('m1').update({'pinHash': sha})
        ms.document('m2').update({'pinHash': '5678'})
        ms.document('adm').update({'pinHash': sha})
        self.assertTrue(api._pin_confere('b1', ms.document('adm').get(), '4321'))  # já no cofre
        self.assertEqual(migrar_pins.migrar(False)['sha256'], 1)
        self.assertEqual(ms.document('m1').get().get('pinHash'), sha)  # simulação não grava
        self.assertEqual(migrar_pins.migrar(True),
                         {'ja_no_cofre': 1, 'sha256': 1, 'texto_puro': 1, 'ignorado': 0})
        for mid, pin in [('m1', '4321'), ('m2', '5678'), ('adm', '4321')]:
            doc = ms.document(mid).get()
            self.assertEqual(doc.get('pinHash'), '')
            self.assertFalse(api._pin_confere('b1', doc, '0000'))
            self.assertFalse(api._pin_confere('b1', doc, sha))
            self.assertTrue(api._pin_confere('b1', doc, pin))
            self.assertTrue(api._pin_confere('b1', doc, pin))  # depois de virar bcrypt puro
        self.assertNotIn('formato', api._ref_credencial('b1', 'm1').get().to_dict())


class Papeis(Base):
    def test_usuarios_legado_nao_da_papel(self):
        self.db.document('bases/b1/usuarios/m1').set({'papel': 'superadmin', 'authUid': 'uid_m1', 'ativo': True})
        corpo = {'baseId': 'b1', 'title': 't', 'body': 'b', 'callerId': 'm1'}
        self.assertEqual(self.post('/notify/base', MOT1, corpo).status_code, 403)
        with mock.patch.object(api.sender, 'send_to_multiple_tokens', return_value={'sucessos': 1}):
            self.assertEqual(self.post('/notify/base', ADMIN, {**corpo, 'callerId': 'adm'}).status_code, 200)

    def test_assistente_so_para_equipe_da_base(self):
        corpo = {'baseId': 'b1', 'text': 'quem está escalado?'}
        with mock.patch.object(api, '_assistente_via_openai', return_value=('ok', [])) as ia:
            for quem in (MOT1, OUTRA_BASE, ANONIMO):
                self.assertEqual(self.post('/assistente/chat', quem, corpo).status_code, 403)
            ia.assert_not_called()
            for quem in (ADMIN, AUX):
                self.assertEqual(self.post('/assistente/chat', quem, corpo).status_code, 200)


class Localizacao(Base):
    CORPO = {'baseId': 'b1', 'motoristaId': 'm1'}

    def setUp(self):
        super().setUp()
        api.sender.send_silent_data_only.return_value = (True, None)
        self.hoje = api.datetime.now(api.FUSO_BR).strftime('%Y-%m-%d')

    def escalar(self, dia, turno='PM'):
        self.db.document(f'bases/b1/escalas/{dia}_{turno}').set(
            {'data': dia, 'turno': turno, 'ondas': [{'itens': []}, {'itens': [{'motoristaId': 'm1'}]}]})

    def pedir(self, quem=ADMIN):
        return self.post('/location/request', quem, self.CORPO)

    def test_so_em_operacao(self):
        self.escalar('2020-01-01')
        r = self.pedir()
        self.assertEqual(r.status_code, 403)
        self.assertIn('não está na escala de hoje', r.get_json()['error'])
        self.escalar(self.hoje)
        self.db.document('bases/b1/status_motoristas/m1').set({'estado': 'CONCLUIDO'})
        self.assertIn('já concluiu', self.pedir().get_json()['error'])
        api.sender.send_to_token.assert_not_called()
        api.sender.send_silent_data_only.assert_not_called()
        self.db.document('bases/b1/status_motoristas/m1').set({'estado': 'A_CAMINHO'})
        self.assertEqual(self.pedir().status_code, 200)

    def test_avisa_antes_de_pedir(self):
        self.escalar(self.hoje, 'AM')
        self.assertEqual(self.pedir(MOT2).status_code, 403)
        self.assertEqual(self.pedir().status_code, 200)
        self.assertEqual([c[0] for c in api.sender.method_calls], ['send_to_token', 'send_silent_data_only'])
        api.sender.reset_mock()
        api.sender.send_to_token.return_value = (False, 'x')
        self.assertEqual(self.pedir().status_code, 500)
        api.sender.send_silent_data_only.assert_not_called()


class ExcluirBase(Base):
    SA = {'v': 22, 'uid': 'uid_sa', 'sa': True, 'b': {'raiz': 'superadmin'}, 'm': {'raiz': 'sa'}}

    def setUp(self):
        super().setUp()
        self.db.document('bases/raiz/motoristas/sa').set({'papel': 'superadmin', 'ativo': True})
        for b in ('b1', 'b10'):  # b10: id que começa igual não pode ser afetado
            self.db.document(f'bases/{b}').set({'nome': b})
            self.db.document(f'bases/{b}/motoristas/m1').set(
                {'papel': 'motorista', 'ativo': True, 'telefone': '21900000001', 'authUid': 'uid_m1'})
            for sub in ('usuarios', 'pnrs', 'devolucoes', 'location_responses', 'escalas', 'status_motoristas', 'avisos_enviados', 'configuracao'):
                self.db.document(f'bases/{b}/{sub}/x').set({'a': 1})
            self.db.document(f'credenciais/{b}__m1').set({'hash': 'x'})
            for col in ('disponibilidades', 'quinzenas', 'feedbacks'):
                self.db.document(f'{col}/{b}_x').set({'baseId': b})
        self.db.document('bases/b1/motoristas/m2').set(
            {'papel': 'motorista', 'ativo': True, 'telefone': '21900000002', 'authUids': ['uid_m2', 'uid_m2b']})
        for tel in ('21900000001', '21900000002'):
            self.db.document(f'login_tentativas/{tel}').set({'falhas': 1})

    def excluir(self, quem, base='b1'):
        with mock.patch.object(api, '_revogar_acesso') as self.revogar:
            return self.post('/bases/excluir', quem, {'baseId': base}).status_code

    def caminhos(self, base):
        achados = [d.path for s in self.db.document(f'bases/{base}').collections() for d in s.list_documents()]
        for col in ('credenciais', 'disponibilidades', 'quinzenas', 'feedbacks'):
            achados += [d.id for d in self.db.collection(col).stream() if d.id.startswith(base + '_')]
        return achados

    def test_so_superadmin(self):
        for quem in (ADMIN, AUX, MOT1, OUTRA_BASE, ANONIMO):
            self.assertEqual(self.excluir(quem), 403)
        self.assertEqual(self.excluir(self.SA, 'raiz'), 400)
        self.assertEqual(self.excluir(self.SA, 'b1/pnrs/x'), 400)
        self.assertTrue(self.db.document('bases/raiz').collection('motoristas').document('sa').get().exists)
        self.assertTrue(self.caminhos('b1'))

    def test_apaga_tudo_so_da_base(self):
        antes = self.caminhos('b10')
        self.assertEqual(len(antes), 13)
        self.assertEqual(self.excluir(self.SA), 200)
        self.assertEqual(self.caminhos('b1'), [])
        self.assertFalse(self.db.document('bases/b1').get().exists)
        self.assertEqual(self.caminhos('b10'), antes)
        self.assertTrue(self.db.document('bases/b10').get().exists)
        self.assertTrue({'uid_m1', 'uid_m2', 'uid_m2b'} <= {c.args[0] for c in self.revogar.call_args_list})
        self.assertEqual([d.id for d in self.db.collection('login_tentativas').stream()], ['21900000001'])
        self.assertEqual(self.excluir(self.SA), 200)  # repetir é inofensivo


class Pnr(Base):
    CASO = {'motoristaId': 'm1', 'valorCentavos': 12990, 'clienteNome': 'Cliente Teste',
            'clienteContato': '(21) 90000-0000', 'clienteEndereco': 'Rua A, 1'}

    def corpo(self, *casos, envio='envio-0001'):
        return {'baseId': 'b1', 'envioId': envio, 'casos': list(casos)}

    def docs(self):
        return list(self.db.collection('bases/b1/pnrs').stream())

    def test_so_admin_cria(self):
        for quem in (AUX, MOT1, OUTRA_BASE, ANONIMO):
            self.assertEqual(self.post('/pnr/criar', quem, self.corpo(self.CASO)).status_code, 403)
        self.assertEqual(self.docs(), [])

    def test_varios_casos_um_aviso_por_motorista_sem_duplicar(self):
        corpo = self.corpo(self.CASO, self.CASO, {**self.CASO, 'motoristaId': 'm2'})
        self.assertEqual(self.post('/pnr/criar', ADMIN, corpo).get_json()['criados'], 3)
        self.assertEqual(api.sender.send_to_token.call_count, 2)
        self.assertNotIn('Cliente', str(api.sender.send_to_token.call_args_list))
        self.assertTrue(self.post('/pnr/criar', ADMIN, corpo).get_json()['repetido'])
        self.assertEqual(len(self.docs()), 3)
        self.assertEqual(api.sender.send_to_token.call_count, 2)

    def test_caso_invalido_nao_grava_nenhum(self):
        for ruim in ({'motoristaId': 'nao-existe'}, {'motoristaId': 'aux'}, {'valorCentavos': 0},
                     {'valorCentavos': '10'}, {'clienteContato': '123'}, {'clienteNome': ' '}, {'clienteEndereco': ''}):
            r = self.post('/pnr/criar', ADMIN, self.corpo(self.CASO, {**self.CASO, **ruim}))
            self.assertEqual(r.status_code, 400, ruim)
            self.assertIn('Caso 2', r.get_json()['error'])
        self.assertEqual(self.docs(), [])

    def test_liga_o_pacote_a_ultima_devolucao(self):
        dev = self.db.collection('bases/b1/devolucoes')
        dev.add({'idsPacotes': ['11111111111', '22222222222'], 'motoristaId': 'm1', 'motoristaNome': 'M1', 'data': '01/12/2026', 'hora': '10:00', 'timestamp': 1})
        dev.add({'idsPacotes': ['11111111111'], 'motoristaId': 'm2', 'motoristaNome': 'M2', 'data': '02/12/2026', 'hora': '11:00', 'timestamp': 2})
        dev.add({'idPacote': '33333333333', 'motoristaId': 'm1', 'motoristaNome': 'M1', 'timestamp': 3})
        codigos = ['11111111111', '22222222222', '33333333333', '44444444444', '']
        extras = [str(50000000000 + i) for i in range(35)]  # passa de uma consulta
        casos = [{**self.CASO, 'codigoPacote': c} for c in codigos + extras]
        self.assertEqual(self.post('/pnr/criar', ADMIN, self.corpo(*casos)).status_code, 200)
        achou = {d.get('codigoPacote'): (d.get('devolucao') or {}).get('motoristaNome') for d in self.docs()}
        self.assertEqual([achou[c] for c in codigos], ['M2', 'M1', 'M1', None, None])
        self.assertEqual(len(achou), 40)
        r = self.post('/pnr/criar', ADMIN, self.corpo({**self.CASO, 'codigoPacote': '123'}, envio='envio-0002'))
        self.assertEqual(r.status_code, 400)

    def test_push_falhou_mas_caso_fica(self):
        api.sender.send_to_token.return_value = (False, 'x')
        r = self.post('/pnr/criar', ADMIN, self.corpo(self.CASO)).get_json()
        self.assertEqual((r['ok'], r['semAviso'], len(self.docs())), (True, ['M1'], 1))


class Regras(Base):
    def setUp(self):
        super().setUp()
        self.db.document('bases/b1/pnrs/p1').set({'motoristaId': 'm1', 'status': 'ENVIADO', 'cienteEm': None, 'valorCentavos': 1})

    def ler(self, quem, caminho='bases/b1/pnrs/p1'):
        return requests.get(f"{URL}/{caminho}", headers=cabecalho(quem)).status_code

    def gravar(self, quem, caminho, campos, hora=None):
        w = {'update': {'name': f"{RAIZ}/{caminho}", 'fields': {k: {'nullValue': None} if v is None else {'stringValue': v} for k, v in campos.items()}},
             'updateMask': {'fieldPaths': list(campos)}}
        if hora:
            w['updateTransforms'] = [{'fieldPath': hora, 'setToServerValue': 'REQUEST_TIME'}]
        return requests.post(f"{URL}:commit", json={'writes': [w]}, headers=cabecalho(quem)).status_code

    def listar(self, quem, motorista=None):
        q = {'from': [{'collectionId': 'pnrs'}]}
        if motorista:
            q['where'] = {'fieldFilter': {'field': {'fieldPath': 'motoristaId'}, 'op': 'EQUAL', 'value': {'stringValue': motorista}}}
        return requests.post(f"{URL}/bases/b1:runQuery", json={'structuredQuery': q}, headers=cabecalho(quem)).status_code

    def test_quem_le_pnr(self):
        self.assertEqual([self.ler(q) for q in (ADMIN, MOT1)], [200, 200])
        self.assertEqual([self.ler(q) for q in (AUX, MOT2, OUTRA_BASE, ANONIMO)], [403] * 4)
        self.assertEqual([self.listar(ADMIN), self.listar(MOT1, 'm1')], [200, 200])
        self.assertEqual([self.listar(MOT1), self.listar(MOT2, 'm1'), self.listar(AUX)], [403] * 3)

    def test_quem_le_a_distancia(self):
        self.db.document('bases/b1/location_responses/m1').set({'distanceKm': 1})
        c = 'bases/b1/location_responses/m1'
        self.assertEqual([self.ler(q, c) for q in (ADMIN, AUX, MOT1)], [200] * 3)
        self.assertEqual([self.ler(q, c) for q in (MOT2, OUTRA_BASE, ANONIMO)], [403] * 3)

    def test_ciente(self):
        p, visto = 'bases/b1/pnrs/p1', {'status': 'VISTO'}
        self.assertEqual(self.gravar(MOT2, p, visto, 'cienteEm'), 403)
        self.assertEqual(self.gravar(MOT1, p, visto), 403)  # sem hora do servidor
        self.assertEqual(self.gravar(MOT1, p, {**visto, 'valorCentavos': '0'}, 'cienteEm'), 403)
        self.assertEqual(self.gravar(MOT1, p, visto, 'cienteEm'), 200)
        self.assertEqual(self.gravar(MOT1, p, visto, 'cienteEm'), 403)  # uma vez só

    def test_so_admin_decide(self):
        p = 'bases/b1/pnrs/p1'
        for quem in (MOT1, MOT2, AUX, OUTRA_BASE, ANONIMO):
            self.assertEqual(self.gravar(quem, p, {'decisao': 'ANULADO'}, 'decididoEm'), 403)
        self.assertEqual(self.gravar(ADMIN, p, {'decisao': 'ANULADO'}), 403)  # sem hora do servidor
        self.assertEqual(self.gravar(ADMIN, p, {'decisao': 'OUTRA'}, 'decididoEm'), 403)
        self.assertEqual(self.gravar(ADMIN, p, {'decisao': 'ANULADO', 'valorCentavos': '0'}, 'decididoEm'), 403)
        for decisao in ('ANULADO', 'DESCONTO', None):
            self.assertEqual(self.gravar(ADMIN, p, {'decisao': decisao}, 'decididoEm'), 200)
        self.assertEqual(self.gravar(ADMIN, p, {'decisao': 'DESCONTO'}, 'decididoEm'), 200)
        self.assertEqual(self.gravar(MOT1, p, {'status': 'VISTO'}, 'cienteEm'), 200)  # ainda confirma

    def test_criar_e_excluir(self):
        self.assertEqual(self.gravar(ADMIN, 'bases/b1/pnrs/novo', {'motoristaId': 'm1'}), 403)
        apagar = lambda q: requests.delete(f"{URL}/bases/b1/pnrs/p1", headers=cabecalho(q)).status_code
        self.assertEqual([apagar(MOT1), apagar(AUX), apagar(ADMIN)], [403, 403, 200])

    def test_usuarios_legado(self):
        self.db.document('bases/b1/usuarios/m1').set({'fcmToken': 'a'})
        u = 'bases/b1/usuarios/m1'
        self.assertEqual(self.gravar(MOT1, u, {'fcmToken': 'b'}), 200)
        self.assertEqual(self.gravar(MOT1, u, {'papel': 'admin'}), 403)
        self.assertEqual(self.gravar(MOT2, 'bases/b1/usuarios/m2', {'papel': 'admin'}), 403)


if __name__ == '__main__':
    unittest.main(verbosity=2)
