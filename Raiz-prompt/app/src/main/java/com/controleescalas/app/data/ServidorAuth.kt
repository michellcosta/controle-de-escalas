package com.controleescalas.app.data

import android.util.Log
import com.controleescalas.app.BuildConfig
import com.controleescalas.app.data.models.RascunhoPnr
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Login e cadastro de usuários pelo backend: o PIN é conferido no servidor,
 * que grava no token do Firebase as bases e o papel deste login (custom
 * claims). As security rules do Firestore conferem essas claims.
 */
object ServidorAuth {
    private const val TAG = "ServidorAuth"
    private val tipoJson = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(NotificationApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(NotificationApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(NotificationApiConfig.TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    class Resposta(val ok: Boolean, val dados: JSONObject, val erro: String?)

    private suspend fun chamar(caminho: String, corpo: JSONObject): Resposta = withContext(Dispatchers.IO) {
        try {
            val auth = FirebaseAuth.getInstance()
            if (auth.currentUser == null) auth.signInAnonymously().await()
            // Os endpoints exigem a claim de versão
            VersaoGate.registrar()
            val token = auth.currentUser?.getIdToken(false)?.await()?.token
                ?: return@withContext Resposta(false, JSONObject(), "Sessão expirada — feche e reabra o app.")
            val request = Request.Builder()
                .url(NotificationApiConfig.BASE_URL + caminho)
                .post(corpo.toString().toRequestBody(tipoJson))
                .addHeader("Authorization", "Bearer $token")
                .build()
            client.newCall(request).execute().use { resposta ->
                val dados = resposta.body?.string()
                    ?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
                if (resposta.isSuccessful) {
                    Resposta(true, dados, null)
                } else {
                    Resposta(false, dados, dados.optString("error").ifBlank { "Erro no servidor (${resposta.code})" })
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "$caminho: ${e.message}")
            Resposta(false, JSONObject(), "Sem conexão com o servidor. Verifique a internet e tente novamente.")
        }
    }

    /** As claims novas só valem no Firestore depois de renovar o token. */
    suspend fun renovarToken() {
        try {
            FirebaseAuth.getInstance().currentUser?.getIdToken(true)?.await()
        } catch (e: Exception) {
            Log.w(TAG, "renovar token: ${e.message}")
        }
    }

    /**
     * true se este aparelho já fez login no servidor com esta conta.
     * Erro ao ler o token (sem internet e token vencido) não força novo
     * login: o usuário entra e o Firestore decide.
     */
    suspend fun temAcesso(baseId: String, motoristaId: String): Boolean {
        return try {
            val claims = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.claims
                ?: return false
            (claims["m"] as? Map<*, *>)?.get(baseId) == motoristaId
        } catch (e: Exception) {
            Log.w(TAG, "ler claims: ${e.message}")
            true
        }
    }

    /** Reset da meia-noite (escalas antigas e status); o servidor roda 1x por dia. */
    suspend fun resetDiario() = chamar("/manutencao/reset-diario", JSONObject())

    /** Base em que esta conta entrou pelo servidor (claim m: baseId → motoristaId). */
    suspend fun baseDaConta(motoristaId: String): String? {
        return try {
            val claims = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.claims
            (claims?.get("m") as? Map<*, *>)?.entries
                ?.firstOrNull { it.value == motoristaId }?.key as? String
        } catch (e: Exception) {
            null
        }
    }

    suspend fun login(telefone: String, pin: String) = chamar(
        "/auth/login",
        JSONObject()
            .put("telefone", telefone)
            .put("pin", pin)
            .put("appVersion", BuildConfig.VERSION_NAME)
    )

    /** Tira do aparelho o acesso a uma conta (null = todas). */
    suspend fun sair(baseId: String?) = chamar(
        "/auth/sair",
        JSONObject().apply { if (baseId != null) put("baseId", baseId) }
    )

    suspend fun trocarMeuPin(baseId: String, pinAtual: String, pinNovo: String) = chamar(
        "/auth/meu-pin",
        JSONObject().put("baseId", baseId).put("pinAtual", pinAtual).put("pinNovo", pinNovo)
    )

    suspend fun criarBase(
        nomeTransportadora: String,
        nomeBase: String,
        telefoneAdmin: String,
        pinAdmin: String,
        corTema: String
    ) = chamar(
        "/auth/criar-base",
        JSONObject()
            .put("nomeTransportadora", nomeTransportadora)
            .put("nomeBase", nomeBase)
            .put("telefoneAdmin", telefoneAdmin)
            .put("pinAdmin", pinAdmin)
            .put("corTema", corTema)
    )

    /** Só superadmin: apaga a transportadora e todos os dados dela. Pode ser repetido. */
    suspend fun excluirBase(baseId: String) = chamar("/bases/excluir", JSONObject().put("baseId", baseId))

    suspend fun criarUsuario(
        baseId: String,
        nome: String,
        telefone: String,
        pin: String,
        papel: String,
        modalidade: String
    ) = chamar(
        "/usuarios/criar",
        JSONObject()
            .put("baseId", baseId)
            .put("nome", nome)
            .put("telefone", telefone)
            .put("pin", pin)
            .put("papel", papel)
            .put("modalidade", modalidade)
    )

    /** Repetir com o mesmo envioId não duplica. */
    suspend fun criarPnrs(baseId: String, envioId: String, casos: List<RascunhoPnr>) = chamar(
        "/pnr/criar",
        JSONObject()
            .put("baseId", baseId)
            .put("envioId", envioId)
            .put("casos", JSONArray(casos.map {
                JSONObject()
                    .put("motoristaId", it.motoristaId)
                    .put("valorCentavos", it.valorCentavos)
                    .put("clienteNome", it.clienteNome)
                    .put("clienteContato", it.clienteContato)
                    .put("clienteEndereco", it.clienteEndereco)
                    .put("codigoPacote", it.codigoPacote)
            }))
    )

    /** Campos null não mudam. ativo=false desativa o usuário. */
    suspend fun atualizarUsuario(
        baseId: String,
        motoristaId: String,
        nome: String? = null,
        telefone: String? = null,
        modalidade: String? = null,
        pin: String? = null,
        papel: String? = null,
        ativo: Boolean? = null
    ) = chamar(
        "/usuarios/atualizar",
        JSONObject().apply {
            put("baseId", baseId)
            put("motoristaId", motoristaId)
            nome?.let { put("nome", it) }
            telefone?.let { put("telefone", it) }
            modalidade?.let { put("modalidade", it) }
            pin?.takeIf { it.isNotBlank() }?.let { put("pin", it) }
            papel?.takeIf { it.isNotBlank() }?.let { put("papel", it) }
            ativo?.let { put("ativo", it) }
        }
    )
}
