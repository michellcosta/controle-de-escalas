package com.controleescalas.app.data.repositories

import com.controleescalas.app.data.LoginResult
import com.controleescalas.app.data.ServidorAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Login pelo servidor: o PIN nunca é conferido no aparelho. O servidor grava
 * as claims de acesso no token; o authUid do doc também é gravado por ele.
 */
class AuthRepository {

    suspend fun login(telefone: String, pin: String): LoginResult {
        val resposta = ServidorAuth.login(telefone, pin)
        if (!resposta.ok) {
            return LoginResult.Error(resposta.erro ?: "Não foi possível entrar")
        }
        // Sem renovar, o Firestore ainda vê o token antigo (sem acesso à base)
        ServidorAuth.renovarToken()

        val dados = resposta.dados
        val motoristaId = dados.optString("motoristaId")
        val baseId = dados.optString("baseId")
        if (motoristaId.isBlank() || baseId.isBlank()) {
            return LoginResult.Error("Resposta inválida do servidor. Tente novamente.")
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val notificationService = com.controleescalas.app.data.NotificationService(
                    com.controleescalas.app.MainApp.instance.applicationContext
                )
                notificationService.saveFcmTokenToFirestore(motoristaId, baseId)
                notificationService.subscribeToBaseTopic(baseId)
            } catch (e: Exception) {
                println("⚠️ Erro ao salvar FCM token (não crítico): ${e.message}")
            }
        }

        return LoginResult.Success(
            motoristaId = motoristaId,
            baseId = baseId,
            baseName = dados.optString("baseName"),
            papel = dados.optString("papel").ifBlank { "motorista" },
            nome = dados.optString("nome")
        )
    }
}
