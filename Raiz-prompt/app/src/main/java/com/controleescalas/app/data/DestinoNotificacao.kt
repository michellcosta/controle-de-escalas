package com.controleescalas.app.data

import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow

/** Tela pedida pelo toque numa notificação, até o app do usuário abrir e atender. */
object DestinoNotificacao {
    val pendente = MutableStateFlow<String?>(null)

    fun ler(intent: Intent?) {
        val doHistorico = (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        val tipo = intent?.getStringExtra("notification_type")
        if (!doHistorico && tipo == NotificationService.TYPE_PNR) pendente.value = tipo
    }
}
