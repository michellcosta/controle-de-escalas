package com.controleescalas.app.data

import android.content.Context
import android.util.Log
import androidx.work.*
import com.controleescalas.app.utils.BrasilDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Pede ao servidor o reset diário à meia-noite
 * - Limpa as ondas do dia anterior
 * - Reseta para A_CAMINHO os status que não mudaram hoje
 */
class DailyResetWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    
    companion object {
        private const val TAG = "DailyResetWorker"
        const val WORK_NAME = "daily_reset_work"
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        // O servidor faz o reset de todas as bases uma vez por dia (este
        // aparelho só tem acesso à própria base). Vários aparelhos pedindo
        // ao mesmo tempo não repetem o trabalho.
        val resposta = ServidorAuth.resetDiario()
        if (resposta.ok) {
            Log.d(TAG, "✅ Reset diário pedido ao servidor (executado agora: ${resposta.dados.optBoolean("executado")})")
        } else {
            Log.w(TAG, "⚠️ Reset diário não pôde ser pedido: ${resposta.erro}")
        }
        // Falha não repete: outro aparelho pede, ou este pede na próxima meia-noite
        reagendarProximaMeiaNoite()
        Result.success()
    }

    /**
     * Re-agenda o Worker para a próxima meia-noite
     */
    private fun reagendarProximaMeiaNoite() {
        try {
            val delayMillis = BrasilDate.millisAteProximaMeiaNoite()
            val delayHours = java.util.concurrent.TimeUnit.MILLISECONDS.toHours(delayMillis)
            
            Log.d(TAG, "🕛 Re-agendando reset para próxima meia-noite (em $delayHours horas)")
            println("🕛 DailyResetWorker: Re-agendando para próxima meia-noite (em $delayHours horas)")
            
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            
            val nextWork = OneTimeWorkRequestBuilder<DailyResetWorker>()
                .setInitialDelay(delayMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            // Nome único + REPLACE: mantém UMA cadeia só (o enfileiramento anônimo
            // anterior acumulava +1 worker órfão por dia em cada aparelho).
            WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                nextWork
            )
            
            Log.d(TAG, "✅ Reset re-agendado com sucesso")
            println("✅ DailyResetWorker: Reset re-agendado com sucesso")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Erro ao re-agendar reset: ${e.message}", e)
            println("❌ DailyResetWorker: Erro ao re-agendar - ${e.message}")
        }
    }
}

