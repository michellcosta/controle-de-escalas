package com.controleescalas.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.controleescalas.app.data.NotificationSettingsManager
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.components.DivisoriaOpcao
import com.controleescalas.app.ui.components.GrupoOpcoes
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.theme.*
import kotlinx.coroutines.launch

/** O que este celular avisa ao admin. Fica salvo só no aparelho. */
@Composable
fun AdminNotificationSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ajustes = remember { NotificationSettingsManager(context) }

    BackHandler(onBack = onBack)

    // Todas começam ligadas, igual ao padrão salvo, para a chave não "piscar" ao abrir
    val concluido by ajustes.notificacaoMotoristaConcluido.collectAsState(initial = true)
    val chamada by ajustes.notificacaoChamadaMotorista.collectAsState(initial = true)
    val status by ajustes.notificacaoStatusUpdate.collectAsState(initial = true)
    val escala by ajustes.notificacaoEscalaUpdate.collectAsState(initial = true)
    val outras by ajustes.notificacaoGeneric.collectAsState(initial = true)

    // Confere de novo ao voltar das configurações do Android
    var liberadas by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, evento ->
            if (evento == Lifecycle.Event.ON_RESUME) {
                liberadas = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = "Notificações",
                subtitle = "O que avisar neste celular",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onBack
            )
        }
    ) { padding ->
        PremiumBackground(
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            faixaAmarela = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (!liberadas) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = StatusError)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "As notificações do app estão bloqueadas",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextBlack
                                )
                            }
                            Text(
                                "Enquanto estiverem bloqueadas no Android, nenhum aviso abaixo chega. Libere nas configurações do celular.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextGrayLightMode
                            )
                            TextButton(
                                onClick = {
                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Abrir configurações", color = MeliBlue, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                GrupoOpcoes("Avisar quando") {
                    LinhaChave(
                        Icons.Default.CheckCircleOutline, "Motorista concluir",
                        "Um motorista termina o carregamento", concluido
                    ) { v -> scope.launch { ajustes.setNotificacaoMotoristaConcluido(v) } }
                    DivisoriaOpcao()
                    LinhaChave(
                        Icons.Default.Campaign, "Chamadas",
                        "Um motorista é chamado para a vaga", chamada
                    ) { v -> scope.launch { ajustes.setNotificacaoChamadaMotorista(v) } }
                    DivisoriaOpcao()
                    LinhaChave(
                        Icons.Default.SyncAlt, "Mudança de status",
                        "Um motorista muda de status na operação", status
                    ) { v -> scope.launch { ajustes.setNotificacaoStatusUpdate(v) } }
                    DivisoriaOpcao()
                    LinhaChave(
                        Icons.Default.CalendarMonth, "Escala",
                        "A escala do dia é criada ou alterada", escala
                    ) { v -> scope.launch { ajustes.setNotificacaoEscalaUpdate(v) } }
                    DivisoriaOpcao()
                    LinhaChave(
                        Icons.Default.NotificationsNone, "Outros avisos",
                        "Recados gerais do app", outras
                    ) { v -> scope.launch { ajustes.setNotificacaoGeneric(v) } }
                }

                Text(
                    "Vale só para este celular. Os motoristas continuam recebendo os avisos deles.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LinhaChave(
    icone: ImageVector,
    titulo: String,
    subtitulo: String,
    ligado: Boolean,
    onMudar: (Boolean) -> Unit
) {
    Surface(onClick = { onMudar(!ligado) }, color = Color.Transparent) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(LightSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(icone, contentDescription = null, tint = MeliBlue, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.bodyLarge, color = TextBlack)
                Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = ligado,
                onCheckedChange = onMudar,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = MeliBlue,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = CardBorderLight,
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    }
}
