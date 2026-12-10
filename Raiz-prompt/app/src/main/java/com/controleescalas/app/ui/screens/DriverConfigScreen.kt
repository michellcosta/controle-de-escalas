package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.theme.*

/**
 * Configurações do motorista, no estilo do menu "Mais" do Mercado Pago:
 * cartão de perfil no topo e grupos de opções num mesmo cartão, com divisórias.
 */
@Composable
fun DriverConfigScreen(
    baseId: String,
    motoristaId: String,
    onIdentificacaoClick: () -> Unit,
    onQuinzenaClick: () -> Unit,
    onDevolucaoClick: () -> Unit,
    onNotificacoesClick: () -> Unit = {},
    onSobreAppClick: () -> Unit,
    onAjudaClick: () -> Unit,
    onTermosClick: () -> Unit,
    onLogout: () -> Unit,
    motoristaNome: String? = null
) {
    var confirmarSaida by remember { mutableStateOf(false) }

    val espacoBarraSistema = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    PremiumBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp + espacoBarraSistema), // o menu flutuante some ao rolar até o fim, não precisa reservar espaço
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CartaoPerfil(nome = motoristaNome?.takeIf { it.isNotBlank() } ?: "Motorista", selo = "Motorista")

            GrupoOpcoes(titulo = "Meu trabalho") {
                LinhaOpcao(Icons.Default.CalendarMonth, "Quinzena", "Turnos trabalhados no mês", onQuinzenaClick)
                DivisoriaOpcao()
                LinhaOpcao(Icons.Default.Inventory2, "Devolução", "Registrar e ver pacotes devolvidos", onDevolucaoClick)
                // Identificação (CNH / QR code) oculta por enquanto: não está em uso
            }

            GrupoOpcoes(titulo = "Ajuda") {
                LinhaOpcao(Icons.Default.NotificationsActive, "Notificações não aparecem?", "Veja como liberar no celular", onNotificacoesClick)
                DivisoriaOpcao()
                LinhaOpcao(Icons.AutoMirrored.Filled.HelpOutline, "Central de ajuda", "Dúvidas sobre o app", onAjudaClick)
                DivisoriaOpcao()
                LinhaOpcao(Icons.Default.Info, "Sobre o app", null, onSobreAppClick)
                DivisoriaOpcao()
                LinhaOpcao(Icons.Default.Description, "Termos de uso", null, onTermosClick)
            }

            AppCard(modifier = Modifier.fillMaxWidth(), onClick = { confirmarSaida = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = StatusError,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        "Sair da conta",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusError
                    )
                }
            }

            Text(
                "Versão ${com.controleescalas.app.BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = TextGrayLightMode,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair da conta?") },
            text = { Text("Você vai precisar entrar de novo para ver suas escalas.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarSaida = false
                    onLogout()
                }) { Text("Sair", color = StatusError, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSaida = false }) { Text("Cancelar", color = MeliBlue) }
            },
            containerColor = Color.White
        )
    }
}
