"""
Tira o PIN antigo (pinHash) dos cadastros, onde qualquer membro da base lê, e
passa para a coleção 'credenciais', que nenhum aparelho acessa. Ninguém troca
de PIN: o hash antigo é protegido com bcrypt sem precisar conhecer o PIN.

RODE SÓ DEPOIS de publicar o api.py que entende formato 'sha256', senão quem
nunca entrou pelo servidor não consegue logar.

    python migrar_pins.py            só mostra o que faria
    python migrar_pins.py aplicar    grava
"""
import re
import sys

import api
from firebase_admin import firestore


def migrar(aplicar: bool) -> dict:
    db = api.reader.db
    total = {"ja_no_cofre": 0, "sha256": 0, "texto_puro": 0, "ignorado": 0}

    @firestore.transactional
    def um(tx, ref, base_id):
        legado = (ref.get(transaction=tx).to_dict() or {}).get('pinHash') or ''
        if not legado:
            return None
        cred_ref = api._ref_credencial(base_id, ref.id)
        cred = cred_ref.get(transaction=tx).to_dict() or {}
        if cred.get('hash') and (cred.get('legadoHash') or '') == legado:
            tipo, novo = "ja_no_cofre", {**cred, "legadoHash": ""}
        elif re.fullmatch(r'[0-9a-f]{64}', legado):
            tipo, novo = "sha256", {**api._dados_credencial(legado), "formato": "sha256"}
        elif len(legado) < 10:
            tipo, novo = "texto_puro", api._dados_credencial(legado)
        else:
            return "ignorado"
        if aplicar:
            tx.set(cred_ref, novo)
            tx.update(ref, {"pinHash": ""})
        return tipo

    for base in db.collection('bases').stream():
        for doc in base.reference.collection('motoristas').stream():
            tipo = um(db.transaction(), doc.reference, base.id)
            if tipo:
                total[tipo] += 1
    return total


if __name__ == '__main__':
    api.initialize_services()
    gravar = sys.argv[1:] == ['aplicar']
    print("GRAVADO:" if gravar else "SIMULAÇÃO:", migrar(gravar))
