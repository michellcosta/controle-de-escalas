package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.models.Feedback
import com.controleescalas.app.data.models.FeedbackStatus
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.FeedbackViewModel
import java.text.SimpleDateFormat
import java.util.*

/**
 * Feedbacks que os administradores mandam. Nada é marcado como lido sozinho:
 * o "Novo" só sai quando o super admin marca como lido ou curte.
 */
@Composable
fun SuperAdminFeedbackScreen(
    superAdminId: String,
    viewModel: FeedbackViewModel,
    espacoInferior: Dp = 0.dp
) {
    val feedbacks by viewModel.feedbacks.collectAsState()
    val carregando by viewModel.isLoading.collectAsState()

    var soNovos by remember { mutableStateOf(false) }
    var paraExcluir by remember { mutableStateOf<Feedback?>(null) }

    val ordenados = remember(feedbacks) { feedbacks.sortedByDescending { it.data } }
    val novos = remember(ordenados) { ordenados.filter { it.status == FeedbackStatus.NOVO } }
    val lista = if (soNovos) novos else ordenados

    // Se o filtro "Novos" esvaziar (tudo lido), volta para "Todos"
    LaunchedEffect(novos.isEmpty()) {
        if (novos.isEmpty()) soNovos = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + espacoInferior),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "cabecalho") {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Feedbacks",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextBlack
                            )
                            Text(
                                when (novos.size) {
                                    0 -> "Nenhuma mensagem nova."
                                    1 -> "1 mensagem nova dos administradores."
                                    else -> "${novos.size} mensagens novas dos administradores."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextGrayLightMode
                            )
                        }
                        if (carregando) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = MeliBlue)
                        } else {
                            IconButton(onClick = { viewModel.carregarTodosFeedbacks() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Atualizar", tint = MeliBlue)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Filtro("Todos (${ordenados.size})", selecionado = !soNovos) { soNovos = false }
                        Filtro("Novos (${novos.size})", selecionado = soNovos, enabled = novos.isNotEmpty()) { soNovos = true }
                        Spacer(Modifier.weight(1f))
                        if (novos.size > 1) {
                            TextButton(onClick = { novos.forEach { viewModel.marcarComoLido(it.id) } }) {
                                Text("Ler todos", color = MeliBlue, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        if (lista.isEmpty() && !carregando) {
            item(key = "vazio") {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Quando um administrador mandar uma sugestão ou reclamação pelo app, ela aparece aqui.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGrayLightMode
                    )
                }
            }
        }

        items(lista, key = { it.id }) { feedback ->
            CartaoFeedback(
                feedback = feedback,
                onMarcarLido = { viewModel.marcarComoLido(feedback.id) },
                onCurtir = { viewModel.curtirFeedback(feedback.id, superAdminId) },
                onExcluir = { paraExcluir = feedback }
            )
        }
    }

    paraExcluir?.let { feedback ->
        AlertDialog(
            onDismissRequest = { paraExcluir = null },
            title = { Text("Excluir feedback?") },
            text = { Text("A mensagem de ${feedback.adminNome} será apagada.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.excluirFeedback(feedback.id, superAdminId, true)
                    paraExcluir = null
                }) { Text("Excluir", color = StatusError, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { paraExcluir = null }) { Text("Cancelar", color = MeliBlue) }
            },
            containerColor = Color.White
        )
    }
}

@Composable
private fun Filtro(texto: String, selecionado: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selecionado) MeliYellow else LightSurfaceVariant)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium,
            color = if (enabled) TextBlack else TextGrayLightMode
        )
    }
}

@Composable
private fun CartaoFeedback(
    feedback: Feedback,
    onMarcarLido: () -> Unit,
    onCurtir: () -> Unit,
    onExcluir: () -> Unit
) {
    val novo = feedback.status == FeedbackStatus.NOVO
    val curtido = feedback.status == FeedbackStatus.CURTIDO
    val quando = remember(feedback.data) {
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date(feedback.data))
    }

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarBase(feedback.adminNome, MeliYellow)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        feedback.adminNome.ifBlank { "Administrador" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${feedback.baseNome} · $quando",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (novo) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MeliBlue)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Novo", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Text(feedback.mensagem, style = MaterialTheme.typography.bodyMedium, color = TextBlack)

            HorizontalDivider(color = CardBorderLight)

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (novo) {
                    TextButton(onClick = onMarcarLido, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, tint = MeliBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Marcar como lido", color = MeliBlue)
                    }
                }
                if (curtido) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Icon(Icons.Default.ThumbUp, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Curtido", style = MaterialTheme.typography.bodySmall, color = NeonGreen, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(onClick = onCurtir, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Icon(Icons.Default.ThumbUpOffAlt, contentDescription = null, tint = TextGrayLightMode, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Curtir", color = TextGrayLightMode)
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onExcluir) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir", tint = TextGrayLightMode)
                }
            }
        }
    }
}
