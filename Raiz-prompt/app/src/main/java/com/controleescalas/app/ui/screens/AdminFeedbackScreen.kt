package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.data.models.Feedback
import com.controleescalas.app.data.models.FeedbackStatus
import com.controleescalas.app.data.repositories.BaseRepository
import com.controleescalas.app.data.repositories.MotoristaRepository
import com.controleescalas.app.ui.components.AppButton
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.FeedbackViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val LIMITE_MENSAGEM = 1000

private fun dataFeedback(ms: Long): String =
    SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date(ms))

/** Admin manda sugestões e problemas para quem faz o app e acompanha se foram lidos */
@Composable
fun AdminFeedbackScreen(
    baseId: String,
    adminId: String,
    onBack: () -> Unit,
    viewModel: FeedbackViewModel = viewModel()
) {
    val feedbacks by viewModel.feedbacks.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val message by viewModel.message.collectAsState()
    val error by viewModel.error.collectAsState()

    var texto by remember { mutableStateOf("") }
    var enviando by remember { mutableStateOf(false) }
    var adminNome by remember { mutableStateOf<String?>(null) }
    var baseNome by remember { mutableStateOf<String?>(null) }
    var editando by remember { mutableStateOf<Feedback?>(null) }
    var excluindo by remember { mutableStateOf<Feedback?>(null) }

    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(baseId, adminId) {
        try {
            baseNome = BaseRepository().getBase(baseId)?.nome ?: "Transportadora"
            adminNome = MotoristaRepository().getMotoristaNome(adminId, baseId) ?: "Admin"
        } catch (e: Exception) {
            baseNome = baseNome ?: "Transportadora"
            adminNome = adminNome ?: "Admin"
        }
        viewModel.carregarMeusFeedbacks(adminId, baseId)
    }

    // Só limpa o campo quando o envio deu certo; em erro o texto continua lá
    LaunchedEffect(message, error) {
        if (enviando && message != null) texto = ""
        if (message != null || error != null) enviando = false
        val aviso = error ?: message
        if (aviso != null) {
            viewModel.clearMessages()
            snackbar.showSnackbar(aviso.replace("Feedback", "Mensagem"))
        }
    }

    val podeEnviar = texto.isNotBlank() && adminNome != null && baseNome != null && !enviando

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = "Enviar sugestão",
                subtitle = "Fale com quem faz o app",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onBack
            )
        },
        snackbarHost = {
            SnackbarHost(snackbar) { dados ->
                Snackbar(snackbarData = dados, containerColor = TextBlack, contentColor = Color.White)
            }
        }
    ) { padding ->
        PremiumBackground(
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            faixaAmarela = true
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(
                    start = 16.dp, top = 16.dp, end = 16.dp,
                    bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "Teve uma ideia, achou um erro ou algo ficou confuso? Conta aqui. Toda mensagem é lida.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextGrayLightMode
                            )
                            OutlinedTextField(
                                value = texto,
                                onValueChange = { texto = it.take(LIMITE_MENSAGEM) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                                placeholder = { Text("Escreva sua mensagem…", color = TextGrayLightMode) },
                                supportingText = {
                                    Text(
                                        "${texto.length}/$LIMITE_MENSAGEM",
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MeliBlue,
                                    unfocusedBorderColor = CardBorderLight,
                                    cursorColor = MeliBlue,
                                    focusedTextColor = TextBlack,
                                    unfocusedTextColor = TextBlack
                                )
                            )
                            AppButton(
                                text = "Enviar",
                                icon = Icons.AutoMirrored.Filled.Send,
                                isLoading = enviando,
                                enabled = podeEnviar,
                                onClick = {
                                    enviando = true
                                    viewModel.criarFeedback(
                                        baseId = baseId,
                                        adminId = adminId,
                                        adminNome = adminNome!!,
                                        baseNome = baseNome!!,
                                        mensagem = texto
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    Text(
                        "Suas mensagens",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextGrayLightMode,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                    )
                }

                when {
                    feedbacks.isEmpty() && isLoading -> item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MeliBlue)
                        }
                    }
                    feedbacks.isEmpty() -> item {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Você ainda não mandou nenhuma mensagem.",
                                color = TextGrayLightMode,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    else -> items(feedbacks.sortedByDescending { it.data }, key = { it.id }) { fb ->
                        CartaoMinhaMensagem(
                            feedback = fb,
                            podeMexer = fb.adminId == adminId,
                            onEditar = { editando = fb },
                            onExcluir = { excluindo = fb }
                        )
                    }
                }
            }
        }
    }

    editando?.let { fb ->
        var novoTexto by remember(fb.id) { mutableStateOf(fb.mensagem) }
        AlertDialog(
            onDismissRequest = { editando = null },
            containerColor = Color.White,
            title = { Text("Editar mensagem", color = TextBlack, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = novoTexto,
                    onValueChange = { novoTexto = it.take(LIMITE_MENSAGEM) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MeliBlue,
                        unfocusedBorderColor = CardBorderLight,
                        cursorColor = MeliBlue,
                        focusedTextColor = TextBlack,
                        unfocusedTextColor = TextBlack
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.editarFeedback(fb.id, novoTexto.trim(), adminId, false)
                        editando = null
                    },
                    enabled = novoTexto.isNotBlank() && novoTexto.trim() != fb.mensagem
                ) { Text("Salvar", fontWeight = FontWeight.SemiBold, color = MeliBlue) }
            },
            dismissButton = {
                TextButton(onClick = { editando = null }) { Text("Cancelar", color = TextGrayLightMode) }
            }
        )
    }

    excluindo?.let { fb ->
        AlertDialog(
            onDismissRequest = { excluindo = null },
            containerColor = Color.White,
            title = { Text("Excluir mensagem?", color = TextBlack, fontWeight = FontWeight.Bold) },
            text = { Text("Ela deixa de aparecer para você e para quem faz o app.", color = TextGrayLightMode) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.excluirFeedback(fb.id, adminId, false)
                    excluindo = null
                }) { Text("Excluir", color = StatusError, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { excluindo = null }) { Text("Cancelar", color = MeliBlue) }
            }
        )
    }
}

@Composable
private fun CartaoMinhaMensagem(
    feedback: Feedback,
    podeMexer: Boolean,
    onEditar: () -> Unit,
    onExcluir: () -> Unit
) {
    val (rotulo, cor) = when (feedback.status) {
        FeedbackStatus.NOVO -> "Enviada" to TextGrayLightMode
        FeedbackStatus.LIDO -> "Lida" to MeliBlue
        FeedbackStatus.CURTIDO -> "Curtida" to StatusSuccess
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(cor.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(rotulo, style = MaterialTheme.typography.labelMedium, color = cor, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    dataFeedback(feedback.data),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode,
                    modifier = Modifier.weight(1f)
                )
                // Depois de lida, a mensagem não muda mais: só dá para excluir
                if (podeMexer && feedback.status == FeedbackStatus.NOVO) {
                    IconButton(onClick = onEditar, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar mensagem", tint = TextGrayLightMode, modifier = Modifier.size(20.dp))
                    }
                }
                if (podeMexer) {
                    IconButton(onClick = onExcluir, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir mensagem", tint = TextGrayLightMode, modifier = Modifier.size(20.dp))
                    }
                }
            }
            Text(feedback.mensagem, style = MaterialTheme.typography.bodyMedium, color = TextBlack)
        }
    }
}
