package com.controleescalas.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.clickable
import com.controleescalas.app.data.models.QuinzenaMotorista
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.ui.components.DisponibilidadeCard
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.AppButton
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.components.QuinzenaCard
import com.controleescalas.app.ui.components.SectionHeader
import com.controleescalas.app.ui.components.ShimmerEffect
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.DisponibilidadeViewModel
import com.controleescalas.app.ui.viewmodels.DriverViewModel
import com.controleescalas.app.ui.viewmodels.QuinzenaViewModel
import com.controleescalas.app.ui.theme.HorizontalPadding
import com.controleescalas.app.ui.theme.SpacingSmall
import com.controleescalas.app.ui.theme.SpacingMedium
import com.controleescalas.app.ui.theme.SpacingLarge

data class DriverEscalaInfo(
    val turno: String,
    val nomeOnda: String,
    val horarioPlanejado: String,
    val vagaPlanejada: String,
    val rotaCodigo: String,
    val hasPdf: Boolean,
    val sacas: Int? = null
)

data class DriverStatusInfo(
    val estado: String,
    val mensagem: String,
    val vagaAtual: String? = null,
    val rotaAtual: String? = null,
    val confirmadoEm: Long? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverHomeScreen(
    motoristaId: String,
    baseId: String,
    onLogout: () -> Unit = {},
    viewModel: DriverViewModel = viewModel(),
    disponibilidadeViewModel: DisponibilidadeViewModel = viewModel(),
    quinzenaViewModel: QuinzenaViewModel = viewModel()
) {
    val escalaInfo by viewModel.escalaInfo.collectAsState()
    val statusInfo by viewModel.statusInfo.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    
    // Disponibilidade
    val minhaDisponibilidade by disponibilidadeViewModel.minhaDisponibilidade.collectAsState()
    val turnosDaBase by disponibilidadeViewModel.turnosDaBase.collectAsState()
    val disponibilidadeMessage by disponibilidadeViewModel.message.collectAsState()
    
    // Quinzena
    val minhaQuinzena by quinzenaViewModel.minhaQuinzena.collectAsState()

    LaunchedEffect(motoristaId, baseId) {
        viewModel.loadDriverData(motoristaId, baseId)
        disponibilidadeViewModel.carregarTurnosDaBase(baseId)
        disponibilidadeViewModel.carregarMinhaDisponibilidade(baseId, motoristaId)
        quinzenaViewModel.carregarMinhaQuinzena(baseId, motoristaId)
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Minha Jornada", color = MaterialTheme.colorScheme.onBackground) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent
                ),
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(
                            Icons.Default.ExitToApp,
                            contentDescription = "Sair",
                            tint = Color(0xFFEF4444)
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        PremiumBackground(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(HorizontalPadding)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(SpacingMedium)
                ) {
                    if (isLoading) {
                        // Skeleton no idioma do app (shimmer) em vez de spinner de página inteira
                        Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.fillMaxSize()) {
                            ShimmerEffect(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            ShimmerEffect(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            ShimmerEffect(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                    } else {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Entrada em stagger real (0/90/180ms) — tela de primeira visita,
                            // por isso o orçamento de deleite; com movimento reduzido, só fade
                            var visivel by remember { mutableStateOf(false) }
                            val movimentoLigado = rememberMovimentoLigado()
                            LaunchedEffect(Unit) { visivel = true }

                            fun entrada(escada: Int): EnterTransition {
                                val atraso = if (movimentoLigado) escada * 90 else 0
                                return if (movimentoLigado)
                                    slideInVertically(
                                        tween(Duracao.Conteudo, delayMillis = atraso, easing = MovEaseOut)
                                    ) { it / 3 } + fadeIn(tween(Duracao.Conteudo, delayMillis = atraso, easing = MovEaseOut))
                                else fadeIn(tween(Duracao.Conteudo, easing = MovEaseOut))
                            }

                            // DISPONIBILIDADE
                            AnimatedVisibility(visible = visivel, enter = entrada(0)) {
                                DisponibilidadeCard(
                                    data = disponibilidadeViewModel.disponibilidade.value?.data ?: "",
                                    turnos = turnosDaBase,
                                    minhaResposta = minhaDisponibilidade,
                                    onMarcarTurno = { turno, disponivel ->
                                        disponibilidadeViewModel.marcarDisponibilidadeTurno(
                                            baseId, motoristaId, turno, disponivel
                                        )
                                    }
                                )
                            }

                            // QUINZENA
                            AnimatedVisibility(visible = visivel, enter = entrada(1)) {
                                QuinzenaCard(quinzena = minhaQuinzena)
                            }

                            // STATUS/ESCALA
                            AnimatedVisibility(visible = visivel, enter = entrada(2)) {
                                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                    if (escalaInfo != null) {
                                        StatusCard(
                                            statusInfo = statusInfo,
                                            onConfirmarChamada = {
                                                viewModel.confirmarChamada(motoristaId, baseId)
                                            },
                                            onConcluirCarregamento = {
                                                viewModel.concluirCarregamento(motoristaId, baseId)
                                            }
                                        )
                                    }

                                    EscalaCompactCard(
                                        escalaInfo = escalaInfo,
                                        statusInfo = statusInfo
                                    )
                                }
                            }
                        }
                    }
                }

                // Dedicated Feedback Box for Snackbars
                Box(modifier = Modifier.fillMaxSize()) {
                    if (error != null) {
                        Snackbar(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp),
                            containerColor = StatusError,
                            contentColor = TextWhite
                        ) {
                            Text(error!!)
                        }
                        LaunchedEffect(error) {
                            delay(3000)
                            viewModel.clearError()
                        }
                    }

                    if (disponibilidadeMessage != null) {
                        Snackbar(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(16.dp),
                            containerColor = MeliBlue,
                            contentColor = Color.Black
                        ) {
                            Text(disponibilidadeMessage!!)
                        }
                        LaunchedEffect(disponibilidadeMessage) {
                            delay(2000)
                            disponibilidadeViewModel.clearMessage()
                        }
                    }
                }
            }
        }
    }
}

/** Etapas do dia do motorista, na ordem em que acontecem no galpão. */
private val etapasDoDia = listOf("A caminho", "Cheguei", "Estacionamento", "Carregando", "Concluído")

private fun etapaAtual(estado: String?): Int = when (estado?.trim()?.uppercase()) {
    "CHEGUEI" -> 1
    "IR_ESTACIONAMENTO", "ESTACIONAMENTO", "PROXIMO" -> 2
    "CARREGANDO" -> 3
    "CONCLUIDO" -> 4
    else -> 0
}

/** Mensagens padrão antigas são trocadas por um texto que diz o próximo passo. */
private fun mensagemDoStatus(estado: String?, mensagem: String?): String {
    val m = mensagem?.trim().orEmpty()
    val padrao = m.isBlank() ||
        m.startsWith("Aguardando instru", ignoreCase = true) ||
        m.startsWith("Você está escalado", ignoreCase = true) ||
        m.startsWith("Você foi escalado", ignoreCase = true)
    if (!padrao) return m
    return when (estado?.trim()?.uppercase()) {
        "CHEGUEI" -> "Você chegou. Aguarde a chamada para a vaga."
        "ESTACIONAMENTO" -> "Aguarde no estacionamento. Você vai ser chamado."
        "CONCLUIDO" -> "Pronto! Carregamento concluído. Boa rota!"
        else -> "Siga para o galpão e aguarde a chamada."
    }
}

@Composable
fun StatusCard(
    statusInfo: DriverStatusInfo?,
    onConfirmarChamada: (() -> Unit)? = null,
    onConcluirCarregamento: (() -> Unit)? = null,
    mostrarBotoes: Boolean = true
) {
    val estado = statusInfo?.estado
    val isChamadoParaVaga = estado == "CARREGANDO"
    val isChamadoParaEstacionamento = estado == "IR_ESTACIONAMENTO"
    val isChamado = isChamadoParaVaga || isChamadoParaEstacionamento
    val corStatus = statusColor(estado)
    val vaga = statusInfo?.vagaAtual
    val rota = statusInfo?.rotaAtual

    val titulo = when {
        isChamadoParaVaga && vaga != null -> "Vá para a vaga $vaga"
        isChamadoParaVaga -> "Você foi chamado para carregar"
        isChamadoParaEstacionamento -> "Vá para o estacionamento"
        estado == "CONCLUIDO" -> "Concluído"
        estado == "ESTACIONAMENTO" -> "No estacionamento"
        estado == "CHEGUEI" -> "Você chegou"
        else -> "A caminho"
    }
    val subtitulo = when {
        isChamadoParaVaga && rota != null -> "Rota $rota"
        isChamadoParaEstacionamento -> "Aguarde lá até ser chamado para a vaga."
        else -> mensagemDoStatus(estado, statusInfo?.mensagem)
    }
    val icone = when (estado) {
        "CARREGANDO" -> Icons.Default.Inventory2
        "IR_ESTACIONAMENTO", "ESTACIONAMENTO" -> Icons.Default.LocalParking
        "CHEGUEI" -> Icons.Default.Place
        "CONCLUIDO" -> Icons.Default.CheckCircle
        else -> Icons.Default.LocalShipping
    }

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(corStatus.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icone, contentDescription = null, tint = corStatus, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = titulo,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = TextBlack
                    )
                    Text(
                        text = subtitulo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGrayLightMode
                    )
                }
            }

            if (isChamado && statusInfo?.confirmadoEm != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chamada confirmada", color = NeonGreen, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }

            HorizontalDivider(color = CardBorderLight)
            LinhaDoTempoStatus(etapa = etapaAtual(estado), cor = corStatus)

            if (mostrarBotoes) {
                if (isChamado && statusInfo?.confirmadoEm == null && onConfirmarChamada != null) {
                    AppButton(text = "Entendi", onClick = onConfirmarChamada, modifier = Modifier.fillMaxWidth())
                }
                if (isChamadoParaVaga && statusInfo?.confirmadoEm != null && onConcluirCarregamento != null) {
                    AppButton(text = "Concluir carregamento", onClick = onConcluirCarregamento, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Linha do tempo vertical, como o acompanhamento de envio do Mercado Livre. */
@Composable
private fun LinhaDoTempoStatus(etapa: Int, cor: Color) {
    Column {
        etapasDoDia.forEachIndexed { i, nome ->
            val feita = i < etapa
            val atual = i == etapa
            Row(verticalAlignment = Alignment.Top) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(20.dp)) {
                    Box(
                        modifier = Modifier
                            .size(if (atual) 14.dp else 10.dp)
                            .clip(CircleShape)
                            .background(if (feita || atual) cor else CardBorderLight)
                    )
                    if (i < etapasDoDia.lastIndex) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(16.dp)
                                .background(if (feita) cor else CardBorderLight)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = nome,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (atual) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        atual -> TextBlack
                        feita -> TextGrayLightMode
                        else -> TextDisabled
                    },
                    modifier = Modifier.offset(y = if (atual) (-2).dp else (-4).dp)
                )
            }
        }
    }
}

@Composable
fun EscalaCompactCard(
    escalaInfo: DriverEscalaInfo?,
    statusInfo: DriverStatusInfo? = null
) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Sua escala de hoje", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack)
                if (escalaInfo != null) {
                    Surface(color = MeliYellow, shape = RoundedCornerShape(50)) {
                        Text(
                            escalaInfo.turno,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            color = TextBlack,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (escalaInfo == null) {
                Text("Você não está escalado hoje.", color = TextGrayLightMode)
            } else {
                // Vaga e rota grandes: dá para ler de longe no galpão
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    CodigoGrande("Vaga", escalaInfo.vagaPlanejada.ifBlank { "-" }, Modifier.weight(1f))
                    CodigoGrande("Rota", escalaInfo.rotaCodigo.ifBlank { "-" }, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    InfoItem(label = "Onda", value = escalaInfo.nomeOnda)
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Horário", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text(escalaInfo.horarioPlanejado.ifBlank { "A definir" }, color = TextBlack, fontWeight = FontWeight.Medium)
                    }
                }
                escalaInfo.sacas?.let { sacas ->
                    InfoItem(label = "Sacas", value = "$sacas")
                }
            }
        }
    }
}

@Composable
private fun CodigoGrande(rotulo: String, valor: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LightBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(rotulo.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextGrayLightMode, fontWeight = FontWeight.SemiBold)
        Text(
            valor,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = TextBlack,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Atalhos redondos, no estilo da home do Mercado Pago. */
@Composable
fun AtalhosMotorista(
    onQuinzena: () -> Unit,
    onDevolucao: () -> Unit,
    onPnr: () -> Unit,
    onIdentificacao: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        AtalhoRedondo(Icons.Default.CalendarMonth, "Quinzena", onQuinzena)
        AtalhoRedondo(Icons.Default.Inventory2, "Devolução", onDevolucao)
        AtalhoRedondo(Icons.Default.ReportProblem, "PNR", onPnr)
        // Identificação oculta por enquanto: não está em uso
    }
}

@Composable
private fun AtalhoRedondo(icone: androidx.compose.ui.graphics.vector.ImageVector, rotulo: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icone, contentDescription = null, tint = MeliBlue, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(rotulo, style = MaterialTheme.typography.labelMedium, color = TextBlack, maxLines = 1)
    }
}

/** Resumo da quinzena atual, no estilo do card de saldo do Mercado Pago. */
@Composable
fun ResumoQuinzenaCard(
    quinzena: QuinzenaMotorista?,
    onVerDetalhes: () -> Unit
) {
    val hoje = remember { java.util.Calendar.getInstance() }
    val primeira = hoje.get(java.util.Calendar.DAY_OF_MONTH) <= 15
    val dias = if (primeira) quinzena?.primeiraQuinzena?.diasTrabalhados ?: 0
               else quinzena?.segundaQuinzena?.diasTrabalhados ?: 0
    val periodo = if (primeira) "1ª quinzena" else "2ª quinzena"

    AppCard(modifier = Modifier.fillMaxWidth(), onClick = onVerDetalhes) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sua $periodo", style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$dias", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = TextBlack)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (dias == 1) "turno trabalhado" else "turnos trabalhados",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextBlack,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Text("Ver detalhes", style = MaterialTheme.typography.bodyMedium, color = MeliBlue, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MeliBlue)
        }
    }
}

@Composable
fun InfoItem(
    label: String,
    value: String,
    corDestaque: Color? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
        Text(value, color = corDestaque ?: MaterialTheme.colorScheme.onSurface, fontWeight = if (corDestaque != null) FontWeight.Bold else FontWeight.Medium)
    }
}
