package com.controleescalas.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.data.models.Onda
import com.controleescalas.app.data.models.OndaItem
import com.controleescalas.app.data.models.StatusMotorista
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.components.ConnectionStatusIndicator
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.components.SectionHeader
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.data.models.AdminMotoristaCardData
import com.controleescalas.app.data.models.isSlot
import com.controleescalas.app.ui.viewmodels.BulkScaleAction
import com.controleescalas.app.ui.viewmodels.OperationalViewModel
import com.controleescalas.app.utils.BrasilDate
import com.controleescalas.app.utils.Vibrar
import com.controleescalas.app.utils.WhatsAppShare
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Valida se a vaga já está sendo usada na mesma onda
 * @param ondas Lista de todas as ondas do turno
 * @param ondaIndex Índice da onda atual
 * @param vaga Vaga a ser validada
 * @param motoristaIdAtual ID do motorista atual (null se for adição, não null se for edição)
 * @return Pair<Boolean, String?> - (é válida, mensagem de erro)
 */
fun validarVagaNaOnda(
    ondas: List<Onda>,
    ondaIndex: Int,
    vaga: String,
    motoristaIdAtual: String? = null
): Pair<Boolean, String?> {
    if (vaga.isBlank()) return Pair(true, null)
    
    val onda = ondas.getOrNull(ondaIndex) ?: return Pair(true, null)
    
    val vagaJaExiste = onda.itens.any { item ->
        item.vaga == vaga && item.motoristaId != motoristaIdAtual
    }
    
    return if (vagaJaExiste) {
        Pair(false, "A vaga $vaga já está sendo usada por outro motorista nesta onda")
    } else {
        Pair(true, null)
    }
}

/**
 * Valida se a rota já está sendo usada em qualquer onda do turno
 * @param ondas Lista de todas as ondas do turno
 * @param rota Rota a ser validada
 * @param motoristaIdAtual ID do motorista atual (null se for adição, não null se for edição)
 * @return Pair<Boolean, String?> - (é válida, mensagem de erro)
 */
fun validarRotaNoTurno(
    ondas: List<Onda>,
    rota: String,
    motoristaIdAtual: String? = null
): Pair<Boolean, String?> {
    if (rota.isBlank()) return Pair(true, null)
    
    val rotaFormatada = rota.trim().uppercase()
    val rotaJaExiste = ondas.flatMap { it.itens }.any { item ->
        item.rota.trim().uppercase() == rotaFormatada && item.motoristaId != motoristaIdAtual
    }
    
    return if (rotaJaExiste) {
        Pair(false, "A rota $rota já está sendo usada por outro motorista neste turno")
    } else {
        Pair(true, null)
    }
}

/**
 * Converte o índice de uma onda REAL (sem a PRÉ-ESCALA — é o que os diálogos de
 * destino mostram) para o índice posicional na lista completa, que é o que o
 * ViewModel usa. Índice a partir do fim das reais é onda NOVA, que o ViewModel
 * cria no fim da lista.
 */
fun List<Onda>.indicePosicional(indiceReal: Int): Int {
    val ondasReais = filter { !it.nome.equals("PRÉ-ESCALA", true) }
    return if (indiceReal < ondasReais.size) {
        indexOfFirst { it.nome == ondasReais[indiceReal].nome }
    } else {
        size + (indiceReal - ondasReais.size)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OperationalDashboardScreen(
    baseId: String,
    onOpenAssistente: (() -> Unit)? = null,
    viewModel: OperationalViewModel = viewModel()
) {
    val turnoAtual by viewModel.turnoAtual.collectAsState()
    val turnosDaBase by viewModel.turnosDaBase.collectAsState()
    val ondas by viewModel.ondas.collectAsState()
    val motoristasStatus by viewModel.motoristasStatus.collectAsState()
    val motoristasDisponiveis by viewModel.motoristasDisponiveis.collectAsState()
    val disponibilidadeMap by viewModel.disponibilidadeMap.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val message by viewModel.message.collectAsState()
    val error by viewModel.error.collectAsState()
    
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    
    var showAddDriverDialog by remember { mutableStateOf(false) }
    var selectedOndaIndex by remember { mutableIntStateOf(-1) }
    var selectedMotoristaForOnda by remember { mutableStateOf<AdminMotoristaCardData?>(null) }
    var showFillDetailsDialog by remember { mutableStateOf(false) }
    
    // Verificar se há escala válida para compartilhar (motoristas reais em ondas;
    // PRÉ-ESCALA e slots da importação não entram no compartilhamento)
    val temEscalaValida = remember(ondas) {
        val ondasReais = ondas.filter { !it.nome.equals("PRÉ-ESCALA", true) }
        ondasReais.isNotEmpty() && ondasReais.any { it.itens.any { !it.isSlot } }
    }
    
    // Função para formatar o texto da escala para compartilhar
    fun formatarTextoEscalaParaWhatsApp(ondas: List<Onda>, turno: String): String {
        val dataFormatada = BrasilDate.format("dd/MM/yy")
        // Nome real do turno (AM0/AM/PM/SD/SN) — não converter para AM/PM
        val turnoFormatado = turno.uppercase()
        // PRÉ-ESCALA não vai no compartilhamento: é rascunho, não escala montada
        val ondasReais = ondas.filter { !it.nome.equals("PRÉ-ESCALA", true) }

        val nomesOndas = listOf("PRIMEIRA", "SEGUNDA", "TERCEIRA", "QUARTA", "QUINTA", "SEXTA", "SÉTIMA", "OITAVA")

        return buildString {
            // Cabeçalho
            appendLine("⚠️ PLANEJAMENTO _${turnoFormatado}_ ⚠️")
            appendLine()
            appendLine("🗓️ Data: $dataFormatada")
            appendLine()
            appendLine()

            // Iterar pelas ondas reais
            ondasReais.forEachIndexed { index, onda ->
                if (onda.itens.isNotEmpty()) {
                    // Nome da onda (PRIMEIRA, SEGUNDA, etc.)
                    val nomeOnda = nomesOndas.getOrElse(index) { "${index + 1}ª" }

                    // Título da onda com horário
                    appendLine("🚨 `$nomeOnda ONDA:`  ${onda.horario}")
                    appendLine()

                    // Ordenar itens por vaga (numérica) antes de formatar;
                    // slots da importação (sem motorista) não entram na mensagem
                    val itensOrdenados = onda.itens
                        .filter { !it.isSlot }
                        .sortedBy { item ->
                            item.vaga.toIntOrNull() ?: Int.MAX_VALUE
                        }

                    // Listar cada item
                    itensOrdenados.forEach { item ->
                        val vagaNum = item.vaga.toIntOrNull() ?: 0
                        val vagaFormatada = String.format("%02d", vagaNum)
                        val nomeMotorista = item.nome
                        val rota = item.rota

                        // Construir linha: VAGA XX - *Nome .. Rota*
                        append("VAGA $vagaFormatada - *$nomeMotorista .. $rota*")

                        // Adicionar informações de sacas se houver
                        if (item.sacas != null && item.sacas > 0) {
                            append(".(${item.sacas}.sacas)")
                        }

                        appendLine()
                    }

                    // Quebra de linha dupla entre ondas
                    appendLine()
                    appendLine()
                }
            }
        }
    }
    
    // Função para compartilhar escala via WhatsApp
    fun compartilharEscalaNoWhatsApp() {
        try {
            val textoEscala = formatarTextoEscalaParaWhatsApp(ondas, turnoAtual)
            println("📤 OperationalDashboardScreen: Compartilhando escala no WhatsApp")
            println("📄 Texto gerado:\n$textoEscala")

            WhatsAppShare.compartilharTextoNoWhatsApp(context, textoEscala)
        } catch (e: Exception) {
            println("❌ Erro ao compartilhar escala: ${e.message}")
            e.printStackTrace()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Erro ao compartilhar escala: ${e.message}",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
    
    LaunchedEffect(Unit) {
        viewModel.loadData(baseId)
    }

    // B9 da auditoria: auto-save ao trocar de turno REMOVIDO. Todas as funções
    // de edição já gravam no Firestore individualmente (updateDriverInOnda,
    // addOnda, removeOnda, add/removeMotorista etc.), e este LaunchedEffect
    // disparava também na primeira composição — set() do documento inteiro
    // sem nenhuma alteração = escrita de cota de graça em cada troca de aba.
    
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = "Operação",
                subtitle = BrasilDate.format("EEEE, d 'de' MMMM").replaceFirstChar { it.uppercase() },
                actions = {
                    onOpenAssistente?.let { onAssistente ->
                        IconButton(onClick = onAssistente) {
                            Icon(
                                Icons.Default.Chat,
                                contentDescription = "Assistente"
                            )
                        }
                    }
                    // Botão de compartilhar - apenas visível se houver escala válida
                    if (temEscalaValida) {
                        IconButton(onClick = { compartilharEscalaNoWhatsApp() }) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = "Compartilhar escala no WhatsApp",
                                tint = VerdeWhatsApp
                            )
                        }
                    }
                }
            )
        },
    ) { paddingValues ->
        PremiumBackground(
            modifier = Modifier.fillMaxSize().padding(top = paddingValues.calculateTopPadding()),
            faixaAmarela = true
        ) {
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MeliBlue)
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    var showConfirmarLimpar by remember { mutableStateOf(false) }
                    var showColarEscala by remember { mutableStateOf(false) }

                    Box(modifier = Modifier.fillMaxSize()) {
                        WavesContent(
                            ondas = ondas,
                            turnos = turnosDaBase,
                            turnoAtual = turnoAtual,
                            motoristasStatus = motoristasStatus,
                            motoristasDisponiveis = motoristasDisponiveis,
                            disponibilidadeMap = disponibilidadeMap,
                            onColarEscalaClick = { showColarEscala = true },
                            onLimparClick = { showConfirmarLimpar = true },
                            onAddOnda = { viewModel.addOnda() },
                            onMoverParaOnda = { origem, item, destino ->
                                viewModel.moverMotoristaEntreOndas(origem, destino, item)
                            },
                            onMoverSlot = { origem, slot, destino ->
                                viewModel.moverMotoristaEntreOndas(origem, destino, slot)
                            },
                            onPreencherSlot = { ondaIndex, slot, motorista ->
                                viewModel.preencherSlot(ondaIndex, slot, motorista)
                            },
                            onTurnoChange = { viewModel.changeTurno(it) },
                            onCallDriver = { motorista ->
                                viewModel.callDriverToVaga(motorista)
                            },
                            onCallDriverWithVagaRota = { motorista, vaga, rota ->
                                viewModel.callDriverToVaga(motorista, vaga, rota)
                            },
                            onCallToParking = { viewModel.callDriverToParking(it) },
                            onCompleteLoad = { viewModel.completeDriverLoad(it) },
                            onReset = { viewModel.resetDriverStatus(it) },
                            onMarcarComoConcluido = { viewModel.marcarMotoristaComoConcluido(it) },
                            onResetarStatus = { viewModel.resetarStatusMotorista(it) },
                            onUpdateDriver = { m: OndaItem, v: String, r: String, s: Int? ->
                                viewModel.updateDriverInOnda(ondas.indexOfFirst { it.itens.contains(m) }, m, v, r, s)
                            },
                            onUpdateWave = { index, nome, horario, tipo ->
                                viewModel.updateOnda(index, nome, horario, tipo)
                            },
                            onAddDriverToOnda = { index ->
                                selectedOndaIndex = index
                                showAddDriverDialog = true
                            },
                            onRemoveDriver = { ondaIndex, motoristaId ->
                                viewModel.removeMotoristaFromOnda(ondaIndex, motoristaId)
                            },
                            onSaveAndNotifyAll = {
                                viewModel.saveAndNotifyAll()
                            },
                            onRemoveWave = { index ->
                                viewModel.removeOnda(index)
                            }
                        )
                    }

                    // Escala colada como texto: analisa os formatos do WhatsApp,
                    // mostra a prévia e substitui as ondas do turno ao aplicar
                    if (showColarEscala) {
                        ColarEscalaDialog(
                            baseId = baseId,
                            turno = turnoAtual,
                            motoristas = motoristasDisponiveis,
                            onAplicar = { ondasNovas, turnoDetectado ->
                                viewModel.aplicarEscalaTexto(ondasNovas, turnoDetectado)
                            },
                            onDismiss = { showColarEscala = false }
                        )
                    }

                    // Confirmação da limpeza total do turno
                    if (showConfirmarLimpar) {
                        AlertDialog(
                            onDismissRequest = { showConfirmarLimpar = false },
                            containerColor = Color.White,
                            shape = RoundedCornerShape(16.dp),
                            title = {
                                Text("Limpar todas as ondas?", color = TextBlack, fontWeight = FontWeight.Bold)
                            },
                            text = {
                                Text(
                                    "Todas as ondas do turno $turnoAtual serão apagadas — motoristas, rotas e vagas. " +
                                        "Isso não pode ser desfeito.",
                                    color = TextGrayLightMode,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        viewModel.limparTodasOndas()
                                        showConfirmarLimpar = false
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StatusError,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Text("Limpar tudo", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showConfirmarLimpar = false }) {
                                    Text("Cancelar", color = MeliBlue)
                                }
                            }
                        )
                    }
                }
            }

            // ETAPA 1: escolher o motorista da onda (busca + filtro de modalidade)
            if (showAddDriverDialog && selectedOndaIndex >= 0) {
                AddDriverDialog(
                    motoristas = motoristasDisponiveis,
                    targetName = ondas.getOrNull(selectedOndaIndex)?.nome ?: "Onda",
                    onDismiss = {
                        showAddDriverDialog = false
                        selectedMotoristaForOnda = null
                    },
                    onSelect = { motorista ->
                        selectedMotoristaForOnda = motorista
                        showAddDriverDialog = false
                        showFillDetailsDialog = true
                    }
                )
            }

            // ETAPA 2: preencher Vaga, Rota e Sacas do motorista escolhido
            if (showFillDetailsDialog && selectedMotoristaForOnda != null) {
                FillDriverDetailsDialog(
                    motorista = selectedMotoristaForOnda!!,
                    targetName = ondas.getOrNull(selectedOndaIndex)?.nome ?: "Onda",
                    ondas = ondas,
                    ondaIndex = selectedOndaIndex,
                    onDismiss = {
                        showFillDetailsDialog = false
                        selectedMotoristaForOnda = null
                    },
                    onConfirm = { vaga, rota, sacas ->
                        viewModel.addMotoristaToOndaWithDetails(
                            ondaIndex = selectedOndaIndex,
                            motorista = selectedMotoristaForOnda!!,
                            vaga = vaga,
                            rota = rota,
                            sacas = sacas
                        )
                        showFillDetailsDialog = false
                        selectedMotoristaForOnda = null
                    }
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                val currentMessage = message
                val currentError = error
                
                if (currentMessage != null || currentError != null) {
                    FeedbackSnackbar(
                        message = currentMessage,
                        error = currentError,
                        onClear = { viewModel.clearMessages() },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
                
                // SnackbarHost para mensagens de compartilhamento
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) { snackbarData ->
                    val messageText = snackbarData.visuals.message
                    val isError = messageText.contains("erro", ignoreCase = true)
                    Snackbar(
                        snackbarData = snackbarData,
                        containerColor = if (isError) StatusError else TextBlack,
                        contentColor = TextWhite
                    )
                }
            }
        }
    }
}

@Composable
fun WavesContent(
    ondas: List<Onda>,
    turnos: List<String>,
    turnoAtual: String,
    motoristasStatus: Map<String, StatusMotorista>,
    motoristasDisponiveis: List<AdminMotoristaCardData>,
    disponibilidadeMap: Map<String, Boolean?>,
    onColarEscalaClick: () -> Unit,
    onLimparClick: () -> Unit,
    onAddOnda: () -> Unit,
    onMoverParaOnda: (Int, OndaItem, Int) -> Unit,
    onMoverSlot: (Int, OndaItem, Int) -> Unit,
    onPreencherSlot: (Int, OndaItem, AdminMotoristaCardData) -> Unit,
    onTurnoChange: (String) -> Unit, // Novo parâmetro
    onCallDriver: (OndaItem) -> Unit,
    onCallDriverWithVagaRota: (OndaItem, String, String) -> Unit,
    onCallToParking: (OndaItem) -> Unit,
    onCompleteLoad: (OndaItem) -> Unit,
    onReset: (OndaItem) -> Unit,
    onMarcarComoConcluido: (OndaItem) -> Unit,
    onResetarStatus: (OndaItem) -> Unit,
    onUpdateDriver: (OndaItem, String, String, Int?) -> Unit,
    onUpdateWave: (Int, String, String, String) -> Unit,
    onAddDriverToOnda: (Int) -> Unit,
    onRemoveDriver: (Int, String) -> Unit,
    onSaveAndNotifyAll: () -> Unit,
    onRemoveWave: (Int) -> Unit
) {
    val (ondasNormais, ondasDedicadas) = ondas.partition { it.tipo != "DEDICADO" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 120.dp)
    ) {
        item {
            // Resumo do turno: só motoristas reais das ondas reais (sem PRÉ-ESCALA e sem rotas livres)
            val escalados = ondas
                .filter { !it.nome.equals("PRÉ-ESCALA", true) }
                .flatMap { it.itens }
                .filter { !it.isSlot }
            val carregando = escalados.count { motoristasStatus[it.motoristaId]?.estado == "CARREGANDO" }
            val concluidos = escalados.count { motoristasStatus[it.motoristaId]?.estado == "CONCLUIDO" }
            val livres = ondas.sumOf { o -> o.itens.count { it.isSlot } }

            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    TurnoSelector(
                        turnos = turnos,
                        turnoAtual = turnoAtual,
                        onTurnoChange = onTurnoChange
                    )

                    if (escalados.isNotEmpty() || livres > 0) {
                        Spacer(Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            ResumoNumero("${escalados.size}", "Escalados", TextBlack, Modifier.weight(1f))
                            ResumoNumero("$carregando", "Carregando", StatusAmber, Modifier.weight(1f))
                            ResumoNumero("$concluidos", "Concluídos", StatusSuccess, Modifier.weight(1f))
                        }
                        if (livres > 0) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (livres == 1) "1 rota sem motorista" else "$livres rotas sem motorista",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusWarning
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = CardBorderLight)
                    // Colar a escala como texto (mensagem do WhatsApp) e limpar o turno
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onColarEscalaClick) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = MeliBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Colar escala", color = MeliBlue, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        Spacer(Modifier.weight(1f))
                        if (ondas.isNotEmpty()) {
                            TextButton(onClick = onLimparClick) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Limpar turno", color = StatusError, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        itemsIndexed(ondasNormais) { idx, onda ->
            val originalIndex = ondas.indexOf(onda)
            WaveOperationCard(
                ondaIndex = originalIndex,
                turnoAtual = turnoAtual,
                onda = onda,
                ondas = ondas,
                motoristasStatus = motoristasStatus,
                motoristasDisponiveis = motoristasDisponiveis,
                disponibilidadeMap = disponibilidadeMap,
                onMoverParaOnda = onMoverParaOnda,
                onMoverSlot = onMoverSlot,
                onPreencherSlot = onPreencherSlot,
                onCallDriver = onCallDriver,
                onCallDriverWithVagaRota = onCallDriverWithVagaRota,
                onCallToParking = onCallToParking,
                onCompleteLoad = onCompleteLoad,
                onReset = onReset,
                onMarcarComoConcluido = onMarcarComoConcluido,
                onResetarStatus = onResetarStatus,
                onUpdateDriver = { m, v, r, s -> 
                    onUpdateDriver(m, v, r, s) 
                },
                onUpdateWave = { nome, horario, tipo ->
                    onUpdateWave(originalIndex, nome, horario, tipo)
                },
                onAddDriver = { onAddDriverToOnda(originalIndex) },
                onRemoveDriver = { motoristaId -> onRemoveDriver(originalIndex, motoristaId) },
                onRemoveWave = { onRemoveWave(originalIndex) }
            )
        }
        
        itemsIndexed(ondasDedicadas) { idx, onda ->
            val originalIndex = ondas.indexOf(onda)
            WaveOperationCard(
                ondaIndex = originalIndex,
                turnoAtual = turnoAtual,
                onda = onda,
                ondas = ondas,
                motoristasStatus = motoristasStatus,
                motoristasDisponiveis = motoristasDisponiveis,
                disponibilidadeMap = disponibilidadeMap,
                onMoverParaOnda = onMoverParaOnda,
                onMoverSlot = onMoverSlot,
                onPreencherSlot = onPreencherSlot,
                onCallDriver = onCallDriver,
                onCallDriverWithVagaRota = onCallDriverWithVagaRota,
                onCallToParking = onCallToParking,
                onCompleteLoad = onCompleteLoad,
                onReset = onReset,
                onMarcarComoConcluido = onMarcarComoConcluido,
                onResetarStatus = onResetarStatus,
                onUpdateDriver = { m, v, r, s -> 
                    onUpdateDriver(m, v, r, s) 
                },
                onUpdateWave = { nome, horario, tipo ->
                    onUpdateWave(originalIndex, nome, horario, tipo)
                },
                onAddDriver = { onAddDriverToOnda(originalIndex) },
                onRemoveDriver = { motoristaId -> onRemoveDriver(originalIndex, motoristaId) },
                onRemoveWave = { onRemoveWave(originalIndex) }
            )
        }
        
        if (ondas.isEmpty()) {
            item {
                EmptyStateMessage("Nenhuma onda neste turno.\nCrie uma onda ou cole a escala do WhatsApp.")
            }
        }

        item {
            Surface(
                onClick = onAddOnda,
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 14.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = MeliBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Nova onda", color = MeliBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Botão NOTIFICAR TODOS (aparece se houver motoristas escalados). Só
        // motoristas reais das ondas reais: rotas livres (slots) e a PRÉ-ESCALA
        // ficam de fora, como no saveAndNotifyAll
        val totalMotoristas = ondas
            .filter { !it.nome.equals("PRÉ-ESCALA", true) }
            .sumOf { onda -> onda.itens.count { !it.isSlot } }
        if (totalMotoristas > 0) {
            item {
                Button(
                    onClick = onSaveAndNotifyAll,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MeliBlue,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            "Notificar todos",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            if (totalMotoristas == 1) "1 motorista escalado" else "$totalMotoristas motoristas escalados",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FeedbackSnackbar(
    message: String?, 
    error: String?, 
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        message?.let { msg ->
            Snackbar(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                containerColor = TextBlack,
                contentColor = Color.White
            ) { Text(msg) }
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(2000)
                onClear()
            }
        }
        error?.let { err ->
            Snackbar(
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                containerColor = StatusError,
                contentColor = TextWhite
            ) { Text(err) }
            LaunchedEffect(err) {
                kotlinx.coroutines.delay(3000)
                onClear()
            }
        }
    }
}

@Composable
fun EmptyStateMessage(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Inbox,
                contentDescription = null,
                tint = TextGrayLightMode.copy(alpha = 0.5f),
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text,
                color = TextGrayLightMode,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun TurnoSelector(
    turnos: List<String>,
    turnoAtual: String,
    onTurnoChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        turnos.forEach { turno ->
            val selecionado = turnoAtual == turno
            Surface(
                onClick = { onTurnoChange(turno) },
                shape = RoundedCornerShape(50),
                color = if (selecionado) MeliBlue else Color.White,
                contentColor = if (selecionado) Color.White else TextBlack,
                border = if (selecionado) null else BorderStroke(1.dp, CardBorderLight),
                shadowElevation = if (selecionado) 2.dp else 0.dp
            ) {
                Text(
                    turno,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
fun WaveOperationCard(
    ondaIndex: Int,
    turnoAtual: String,
    onda: Onda,
    ondas: List<Onda>,
    motoristasStatus: Map<String, StatusMotorista>,
    motoristasDisponiveis: List<AdminMotoristaCardData>,
    disponibilidadeMap: Map<String, Boolean?>,
    onMoverParaOnda: (Int, OndaItem, Int) -> Unit,
    onMoverSlot: (Int, OndaItem, Int) -> Unit,
    onPreencherSlot: (Int, OndaItem, AdminMotoristaCardData) -> Unit,
    onCallDriver: (OndaItem) -> Unit,
    onCallDriverWithVagaRota: (OndaItem, String, String) -> Unit,
    onCallToParking: (OndaItem) -> Unit,
    onCompleteLoad: (OndaItem) -> Unit,
    onReset: (OndaItem) -> Unit,
    onMarcarComoConcluido: (OndaItem) -> Unit,
    onResetarStatus: (OndaItem) -> Unit,
    onUpdateDriver: (OndaItem, String, String, Int?) -> Unit,
    onUpdateWave: (String, String, String) -> Unit,
    onAddDriver: () -> Unit,
    onRemoveDriver: (String) -> Unit,
    onRemoveWave: (Int) -> Unit
) {
    val context = LocalContext.current
    var showEditWaveDialog by remember { mutableStateOf(false) }
    var showConfirmDeleteWaveDialog by remember { mutableStateOf(false) }
    // Estado persistido: mantém expansão/colapso mesmo após navegação
    var isExpanded by rememberSaveable(
        key = "wave_expanded_${turnoAtual}_${ondaIndex}"
    ) { mutableStateOf(true) }

    // Expansão manual vence o recolher automático: se o admin abriu à mão,
    // o card permanece aberto até o próximo ciclo de conclusão
    var expansaoManual by rememberSaveable(
        key = "wave_expansao_manual_${turnoAtual}_${ondaIndex}"
    ) { mutableStateOf(false) }

    // Verificar se todos os motoristas estão concluídos
    val todosConcluidos = remember(onda.itens, motoristasStatus) {
        onda.itens.isNotEmpty() && onda.itens.all { motorista ->
            val status = motoristasStatus[motorista.motoristaId]
            status?.estado == "CONCLUIDO"
        }
    }

    // Recolher automaticamente quando todos concluírem — 2s para o motorista
    // terminar de ler, e apenas uma vez por ciclo de conclusão (a chave do
    // efeito muda de false para true num novo ciclo)
    LaunchedEffect(todosConcluidos) {
        if (todosConcluidos && !expansaoManual) {
            kotlinx.coroutines.delay(2000)
            if (!expansaoManual) isExpanded = false
        }
    }

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            // Header da Onda (clicável para expandir/colapsar)
            val interacaoCabeca = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .pressionar(interacaoCabeca)
                    .fillMaxWidth()
                    .clickable(interactionSource = interacaoCabeca, indication = LocalIndication.current) {
                        isExpanded = !isExpanded
                        // Se o usuário expandir manualmente, vence o recolher automático
                        if (isExpanded) expansaoManual = true
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pessoas = onda.itens.filter { !it.isSlot }
                val prontos = pessoas.count { motoristasStatus[it.motoristaId]?.estado == "CONCLUIDO" }
                val livresOnda = onda.itens.size - pessoas.size
                val resumoOnda = buildList {
                    if (onda.horario.isNotBlank()) add(onda.horario)
                    add(if (pessoas.size == 1) "1 motorista" else "${pessoas.size} motoristas")
                    if (prontos > 0) add("$prontos concluído" + if (prontos == 1) "" else "s")
                    if (livresOnda > 0) add("$livresOnda livre" + if (livresOnda == 1) "" else "s")
                }.joinToString(" · ")

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = onda.nome,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextBlack,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        // Tipo da onda (Dedicado, Passeio...)
                        if (onda.tipo != "NORMAL") {
                            Spacer(Modifier.width(8.dp))
                            PilulaStatus(onda.tipo.lowercase().replaceFirstChar { it.uppercase() }, modalidadeColor(onda.tipo))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (todosConcluidos) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = "Todos concluídos",
                                tint = StatusSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            resumoOnda,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (todosConcluidos) StatusSuccess else TextGrayLightMode,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(onClick = onAddDriver, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Default.PersonAdd,
                        contentDescription = "Adicionar motorista",
                        tint = MeliBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box {
                    var menuAberto by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuAberto = true }, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Opções da onda", tint = TextGrayLightMode)
                    }
                    DropdownMenu(
                        expanded = menuAberto,
                        onDismissRequest = { menuAberto = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar onda", color = TextBlack) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = TextGrayLightMode) },
                            onClick = { menuAberto = false; showEditWaveDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Excluir onda", color = StatusError) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = StatusError) },
                            onClick = { menuAberto = false; showConfirmDeleteWaveDialog = true }
                        )
                    }
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Recolher" else "Expandir",
                    tint = TextGrayLightMode,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Lista de Motoristas (animada) — expandir mais lento que recolher,
            // com fade junto (referência: emilkowalski/skills)
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut)) +
                    expandVertically(tween(Duracao.Conteudo, easing = MovEaseOut)),
                exit = fadeOut(tween(Duracao.Press)) +
                    shrinkVertically(tween(220, easing = MovEaseInOut))
            ) {
                Column {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp),
                        thickness = 1.dp,
                        color = CardBorderLight
                    )
                    
                    if (onda.itens.isEmpty()) {
                        Text(
                            text = "Nenhum motorista nesta onda",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextGrayLightMode,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    } else {
                        // Motoristas já vêm ordenados por modalidade do ViewModel
                        // Aqui apenas exibimos na ordem que chegaram
                        var showActionsDialog by remember { mutableStateOf(false) }
                        var selectedMotoristaForActions by remember { mutableStateOf<OndaItem?>(null) }
                        var showEditDialog by remember { mutableStateOf(false) }
                        var showEscolherSlotDialog by remember { mutableStateOf(false) }
                        var slotParaPreencher by remember { mutableStateOf<OndaItem?>(null) }

                        onda.itens.forEachIndexed { i, motorista ->
                            val status = motoristasStatus[motorista.motoristaId]
                            if (i > 0) HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(start = 54.dp))

                            DriverOperationRow(
                                motorista = motorista,
                                status = status,
                                onCardClick = {
                                    if (motorista.isSlot) {
                                        slotParaPreencher = motorista
                                        showEscolherSlotDialog = true
                                    } else {
                                        selectedMotoristaForActions = motorista
                                        showActionsDialog = true
                                    }
                                }
                            )
                        }

                        // Escolher motorista para preencher um slot da importação
                        if (showEscolherSlotDialog && slotParaPreencher != null) {
                            val ondaIndexSlot = ondas.indexOfFirst { it.itens.contains(slotParaPreencher!!) }
                            if (ondaIndexSlot >= 0) {
                                EscolherMotoristaSlotDialog(
                                    slot = slotParaPreencher!!,
                                    motoristas = motoristasDisponiveis,
                                    disponibilidadeMap = disponibilidadeMap,
                                    ondas = ondas,
                                    ondaAtualIndex = ondaIndexSlot,
                                    onMoverSlot = { destinoOndaIndex ->
                                        onMoverSlot(ondaIndexSlot, slotParaPreencher!!, destinoOndaIndex)
                                        showEscolherSlotDialog = false
                                        slotParaPreencher = null
                                    },
                                    onDismiss = {
                                        showEscolherSlotDialog = false
                                        slotParaPreencher = null
                                    },
                                    onConfirm = { motorista ->
                                        onPreencherSlot(ondaIndexSlot, slotParaPreencher!!, motorista)
                                        showEscolherSlotDialog = false
                                        slotParaPreencher = null
                                    }
                                )
                            } else {
                                showEscolherSlotDialog = false
                                slotParaPreencher = null
                            }
                        }

                        // Modal de ações (chamar para vaga/estacionamento + editar/excluir)
                        if (showActionsDialog && selectedMotoristaForActions != null) {
                            val ondaAtualIndexParaActions = ondas.indexOfFirst { it.itens.contains(selectedMotoristaForActions!!) }
                            if (ondaAtualIndexParaActions >= 0) {
                                // Buscar telefone do motorista (com trim para evitar problemas de espaços)
                                val motoristaIdBuscado = selectedMotoristaForActions!!.motoristaId.trim()
                                val telefoneMotorista = motoristasDisponiveis
                                    .firstOrNull { it.id.trim() == motoristaIdBuscado }
                                    ?.telefone
                                    ?.takeIf { it.isNotBlank() } // Garantir que o telefone não está vazio
                                
                                DriverActionsDialog(
                                    motorista = selectedMotoristaForActions!!,
                                    ondas = ondas,
                                    ondaIndex = ondaAtualIndexParaActions,
                                    telefone = telefoneMotorista,
                                    onDismiss = {
                                        showActionsDialog = false
                                        selectedMotoristaForActions = null
                                    },
                                onSaveChanges = { vaga, rota, sacas ->
                                    // Salvar as alterações dos campos
                                    onUpdateDriver(selectedMotoristaForActions!!, vaga, rota, sacas)
                                },
                                onChamarParaVaga = { vaga, rota ->
                                    // Atualizar vaga e rota se mudaram
                                    if (vaga != selectedMotoristaForActions!!.vaga || rota != selectedMotoristaForActions!!.rota) {
                                        onUpdateDriver(selectedMotoristaForActions!!, vaga, rota, selectedMotoristaForActions!!.sacas)
                                    }
                                    // Chamar motorista para vaga com vaga e rota atualizadas
                                    onCallDriverWithVagaRota(selectedMotoristaForActions!!, vaga, rota)
                                },
                                onCallDriverWithVagaRota = onCallDriverWithVagaRota,
                                onChamarParaEstacionamento = {
                                    onCallToParking(selectedMotoristaForActions!!)
                                },
                                onMarcarComoConcluido = {
                                    onMarcarComoConcluido(selectedMotoristaForActions!!)
                                },
                                onResetarStatus = {
                                    onResetarStatus(selectedMotoristaForActions!!)
                                },
                                onEdit = {
                                    showEditDialog = true
                                },
                                onRemove = {
                                    // Chamar diretamente onRemoveDriver sem abrir segundo dialog
                                    // O primeiro dialog já foi confirmado dentro do DriverActionsDialog
                                    onRemoveDriver(selectedMotoristaForActions!!.motoristaId)
                                },
                                onMoverParaOnda = { destinoOndaIndex ->
                                    onMoverParaOnda(
                                        ondas.indexOfFirst { it.itens.contains(selectedMotoristaForActions!!) },
                                        selectedMotoristaForActions!!,
                                        destinoOndaIndex
                                    )
                                }
                            )
                            }
                        }
                        
                        // Dialog de edição (aberto pelo modal de ações)
                        if (showEditDialog && selectedMotoristaForActions != null) {
                            val ondaAtualIndex = ondas.indexOfFirst { it.itens.contains(selectedMotoristaForActions!!) }
                            if (ondaAtualIndex >= 0) {
                                EditDriverDialog(
                                    motorista = selectedMotoristaForActions!!,
                                    ondas = ondas,
                                    ondaIndex = ondaAtualIndex,
                                    onDismiss = { showEditDialog = false },
                                    onSave = { novaVaga, novaRota, novasSacas ->
                                        onUpdateDriver(selectedMotoristaForActions!!, novaVaga, novaRota, novasSacas)
                                        showEditDialog = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    
    // Dialog de edição de onda
    if (showEditWaveDialog) {
        EditWaveDialog(
            onda = onda,
            onDismiss = { showEditWaveDialog = false },
            onSave = { nome, horario, tipo ->
                onUpdateWave(nome, horario, tipo)
                showEditWaveDialog = false
            }
        )
    }

    
    // Dialog de confirmação de exclusão de onda
    if (showConfirmDeleteWaveDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDeleteWaveDialog = false },
            containerColor = Color.White,
            title = {
                Text("Excluir Onda", color = TextBlack, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Tem certeza que deseja excluir a onda \"${onda.nome}\"?\n\nEsta ação não pode ser desfeita.",
                    color = TextGrayLightMode
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        Vibrar.impacto(context)
                        onRemoveWave(ondaIndex)
                        showConfirmDeleteWaveDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusError,
                        contentColor = Color.White
                    )
                ) {
                    Text("EXCLUIR", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDeleteWaveDialog = false }) {
                    Text("Cancelar", color = MeliBlue)
                }
            }
        )
    }
}

private fun iniciaisMotorista(nome: String): String {
    val partes = nome.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        partes.size >= 2 -> "${partes.first().first()}${partes.last().first()}"
        partes.size == 1 -> partes.first().take(2)
        else -> "?"
    }.uppercase()
}

private fun rotuloStatus(estado: String): String = when (estado) {
    "CARREGANDO" -> "Carregando"
    "CONCLUIDO" -> "Concluído"
    "CHEGUEI" -> "Chegou"
    "ESTACIONAMENTO" -> "Estacionamento"
    "IR_ESTACIONAMENTO" -> "Ir p/ estac."
    "PROXIMO" -> "Próximo"
    else -> "A caminho"   // A_CAMINHO, A CAMINHO e o legado AGUARDANDO
}

@Composable
private fun ResumoNumero(valor: String, rotulo: String, cor: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(valor, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = cor)
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode, maxLines = 1)
    }
}

@Composable
private fun PilulaStatus(texto: String, cor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cor.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            texto,
            color = cor,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
fun DriverOperationRow(
    motorista: OndaItem,
    status: StatusMotorista?,
    onCardClick: () -> Unit
) {
    val interacao = remember { MutableInteractionSource() }

    // Slot da importação (rota sem motorista): toque escolhe o motorista
    if (motorista.isSlot) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .pressionar(interacao)
                .fillMaxWidth()
                .clickable(interactionSource = interacao, indication = LocalIndication.current) { onCardClick() }
                .padding(vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(StatusWarning.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Rota ${motorista.rota}".trim(),
                    color = TextBlack,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        motorista.vaga.takeIf { it.isNotBlank() }?.let { "Vaga $it" },
                        "Escolher motorista"
                    ).joinToString(" · "),
                    color = TextGrayLightMode,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Spacer(Modifier.width(8.dp))
            PilulaStatus("Livre", StatusWarning)
        }
        return
    }

    val estadoAtual = status?.estado?.takeIf { it.isNotBlank() } ?: "A_CAMINHO"
    val isConcluido = estadoAtual == "CONCLUIDO"
    val corStatus = statusColor(estadoAtual)
    val confirmado = status?.confirmadoEm != null &&
        (estadoAtual == "CARREGANDO" || estadoAtual == "IR_ESTACIONAMENTO")

    val detalhes = listOfNotNull(
        motorista.vaga.takeIf { it.isNotBlank() }?.let { "Vaga $it" },
        motorista.rota.takeIf { it.isNotBlank() },
        motorista.sacas?.let { "$it sacas" }
    ).joinToString(" · ").ifBlank { "Sem vaga e rota" }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressionar(interacao)
            .fillMaxWidth()
            .alpha(if (isConcluido) 0.55f else 1f)
            .clickable(interactionSource = interacao, indication = LocalIndication.current) { onCardClick() }
            .padding(vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(corStatus.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                iniciaisMotorista(motorista.nome),
                color = corStatus,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = motorista.nome,
                color = TextBlack,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (isConcluido) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detalhes,
                color = TextGrayLightMode,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (confirmado) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Confirmado",
                        tint = StatusSuccess,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                PilulaStatus(rotuloStatus(estadoAtual), corStatus)
            }
            if (motorista.modalidade.isNotBlank()) {
                Text(
                    motorista.modalidade.lowercase().replaceFirstChar { it.uppercase() },
                    color = modalidadeColor(motorista.modalidade),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Escolher motorista para preencher um slot de rota vindo da importação.
 * Disponíveis primeiro; indisponíveis aparecem com aviso.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EscolherMotoristaSlotDialog(
    slot: OndaItem,
    motoristas: List<AdminMotoristaCardData>,
    disponibilidadeMap: Map<String, Boolean?>,
    ondas: List<Onda> = emptyList(),
    ondaAtualIndex: Int = -1,
    onMoverSlot: (destinoOndaIndex: Int) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (AdminMotoristaCardData) -> Unit
) {
    var busca by remember { mutableStateOf("") }
    var mostrarOndas by remember { mutableStateOf(false) }

    val lista = motoristas
        .filter { it.papel != "admin" }
        .sortedWith(
            compareBy<AdminMotoristaCardData> {
                when (disponibilidadeMap[it.id]) {
                    true -> 0
                    null -> 1
                    false -> 2
                }
            }.thenBy { it.nome }
        )
        .filter {
            busca.isBlank() || it.nome.contains(busca, ignoreCase = true) ||
                it.telefone.contains(busca, ignoreCase = true)
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LightBackground,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            item {
                Column {
                CabecalhoFolha(
                    titulo = "Quem pega a rota ${slot.rota}?",
                    subtitulo = listOfNotNull(
                        slot.vaga.takeIf { it.isNotBlank() }?.let { "Vaga $it" },
                        ondas.getOrNull(ondaAtualIndex)?.nome
                    ).joinToString(" · "),
                    onFechar = onDismiss
                )
                Spacer(Modifier.height(12.dp))
                CampoAcesso(
                    value = busca,
                    onValueChange = { busca = it },
                    label = "Buscar motorista",
                    icone = Icons.Default.Search,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                )
                Spacer(Modifier.height(12.dp))
                }
            }
            if (lista.isEmpty()) {
                item {
                    Text(
                        "Nenhum motorista encontrado.",
                        color = TextGrayLightMode,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                }
            } else {
                items(lista.size, key = { lista[it].id }) { index ->
                    val m = lista[index]
                    val (detalhe, cor) = detalheDisponibilidade(disponibilidadeMap[m.id])
                    LinhaMotoristaFolha(
                        nome = m.nome,
                        detalhe = detalhe,
                        corDetalhe = cor,
                        primeira = index == 0,
                        ultima = index == lista.lastIndex,
                        onClick = { onConfirm(m) }
                    )
                }
            }
            // Mover esta rota livre para outra onda
            item {
                Column {
                Spacer(Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                    Column {
                        LinhaOpcao(
                            Icons.Default.SwapVert,
                            "Mover rota para outra onda",
                            if (mostrarOndas) "Escolha a onda abaixo" else null,
                            { mostrarOndas = !mostrarOndas }
                        )
                        if (mostrarOndas) {
                            // Ondas reais (sem a PRÉ-ESCALA). O destino vira o índice
                            // posicional, que é o que o ViewModel usa
                            val ondasReais = ondas.filter { !it.nome.equals("PRÉ-ESCALA", true) }
                            ondasReais.forEachIndexed { destinoIdx, ondaDestino ->
                                val destinoPosicional = ondas.indicePosicional(destinoIdx)
                                if (destinoPosicional != ondaAtualIndex) {
                                    Surface(onClick = { onMoverSlot(destinoPosicional); onDismiss() }, color = LightBackground) {
                                        Text(
                                            ondaDestino.nome,
                                            color = TextBlack,
                                            modifier = Modifier.fillMaxWidth().padding(start = 70.dp, top = 12.dp, bottom = 12.dp, end = 16.dp)
                                        )
                                    }
                                }
                            }
                            Surface(onClick = { onMoverSlot(ondas.indicePosicional(ondasReais.size)); onDismiss() }, color = LightBackground) {
                                Text(
                                    "Nova onda",
                                    color = MeliBlue,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.fillMaxWidth().padding(start = 70.dp, top = 12.dp, bottom = 12.dp, end = 16.dp)
                                )
                            }
                        }
                    }
                    }
            }
            }
        }
    }
}

// ===== Peças das folhas da Operação (estilo Logistics: fundo cinza, cartões brancos) =====

@Composable
private fun CabecalhoFolha(titulo: String, subtitulo: String?, onFechar: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextBlack)
            if (!subtitulo.isNullOrBlank()) {
                Text(subtitulo, style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode)
            }
        }
        IconButton(onClick = onFechar) {
            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = TextGrayLightMode)
        }
    }
}

/** Uma linha de motorista dentro de um cartão-lista; arredonda a primeira e a última */
@Composable
private fun LinhaMotoristaFolha(
    nome: String,
    detalhe: String,
    corDetalhe: Color,
    primeira: Boolean,
    ultima: Boolean,
    onClick: () -> Unit
) {
    val forma = RoundedCornerShape(
        topStart = if (primeira) 12.dp else 0.dp, topEnd = if (primeira) 12.dp else 0.dp,
        bottomStart = if (ultima) 12.dp else 0.dp, bottomEnd = if (ultima) 12.dp else 0.dp
    )
    Surface(onClick = onClick, shape = forma, color = Color.White, modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(LightSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(iniciaisMotorista(nome), color = TextBlack, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(nome, style = MaterialTheme.typography.bodyLarge, color = TextBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(detalhe, style = MaterialTheme.typography.bodySmall, color = corDetalhe, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextGrayLightMode)
            }
            if (!ultima) HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(start = 70.dp))
        }
    }
}

@Composable
private fun PilulaFiltroFolha(texto: String, selecionada: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selecionada) MeliBlue else Color.White,
        contentColor = if (selecionada) Color.White else TextBlack,
        border = if (selecionada) null else BorderStroke(1.dp, CardBorderLight)
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selecionada) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun CampoCarga(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    erro: String?,
    numerico: Boolean,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        interactionSource = interactionSource,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = TextDisabled) },
        singleLine = true,
        isError = erro != null,
        supportingText = erro?.let { { Text(it, color = StatusError) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (numerico) KeyboardType.Number else KeyboardType.Text),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextBlack,
            unfocusedTextColor = TextBlack,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = MeliBlue,
            unfocusedBorderColor = CardBorderLight,
            focusedLabelColor = MeliBlue,
            unfocusedLabelColor = TextGrayLightMode,
            errorBorderColor = StatusError,
            errorLabelColor = StatusError,
            cursorColor = MeliBlue
        ),
        modifier = modifier.fillMaxWidth()
    )
}

private fun detalheDisponibilidade(d: Boolean?): Pair<String, Color> = when (d) {
    true -> "Disponível neste turno" to StatusSuccess
    false -> "Indisponível neste turno" to StatusError
    else -> "Sem resposta" to TextGrayLightMode
}

/**
 * Badge de status consolidado
 */
@Composable
fun StatusBadge(count: Int, label: String, color: Color) {    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Número
            Text(
                text = count.toString(),
                color = color,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            // Label
            Text(
                text = label,
                color = color,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/**
 * Formata a rota automaticamente: converte para maiúsculas e adiciona traço após as letras
 * Ex: "M12" -> "M-12", "MD12" -> "MD-12", "M-12" -> "M-12"
 * Preserva a ordem dos caracteres digitados
 */
fun formatarRota(input: String): String {
    if (input.isBlank()) return ""
    
    val trimmed = input.trim().uppercase()

    // Código da planilha (I13_AM1): já é o código completo da rota — não mexe
    // (a formatação abaixo o transformaria em "I-131")
    if (trimmed.contains('_')) return trimmed
    
    // Se já está no formato correto (letra(s)-número(s)), manter como está
    val formatoCorreto = Regex("^[A-Z]+-\\d+$")
    if (formatoCorreto.matches(trimmed)) {
        return trimmed
    }
    
    // Remover traços e espaços existentes, mas preservar a ordem dos caracteres
    val cleanInput = trimmed.replace("-", "").replace(" ", "")
    
    // Separar letras (início) e números (fim), preservando a ordem
    val letters = StringBuilder()
    val numbers = StringBuilder()
    
    var encontrouNumero = false
    for (char in cleanInput) {
        when {
            char.isLetter() -> {
                if (encontrouNumero) {
                    // Se já encontrou número e aparece letra, ignorar (formato inválido)
                    continue
                }
                letters.append(char)
            }
            char.isDigit() -> {
                encontrouNumero = true
                numbers.append(char) // Preserva a ordem dos dígitos
            }
        }
    }
    
    return when {
        letters.isNotEmpty() && numbers.isNotEmpty() -> "$letters-$numbers"
        letters.isNotEmpty() -> letters.toString()
        numbers.isNotEmpty() -> numbers.toString()
        else -> cleanInput
    }
}

/**
 * Formata a vaga para garantir 2 dígitos (01, 02, 03, etc.)
 * Se for um único dígito (1-9), adiciona zero à esquerda
 * Se já tiver 2+ dígitos, mantém como está
 */
fun formatarVaga(vaga: String): String {
    if (vaga.isBlank()) return ""
    
    // Remove espaços e caracteres não numéricos
    val vagaLimpa = vaga.trim().filter { it.isDigit() }
    
    if (vagaLimpa.isEmpty()) return ""
    
    val numero = vagaLimpa.toIntOrNull()
    return if (numero != null && numero in 1..9) {
        // Formata números de 1-9 para 01-09
        String.format("%02d", numero)
    } else {
        // Mantém valores com 2+ dígitos como estão
        vagaLimpa
    }
}

/**
 * Modal de ações do motorista (chamar para vaga ou estacionamento + editar/excluir)
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun DriverActionsDialog(
    motorista: OndaItem,
    ondas: List<Onda>,
    ondaIndex: Int,
    telefone: String? = null, // Telefone do motorista para WhatsApp
    onDismiss: () -> Unit,
    onSaveChanges: (vaga: String, rota: String, sacas: Int?) -> Unit,
    onChamarParaVaga: (vaga: String, rota: String) -> Unit,
    onCallDriverWithVagaRota: (OndaItem, String, String) -> Unit,
    onChamarParaEstacionamento: () -> Unit,
    onMarcarComoConcluido: () -> Unit,
    onResetarStatus: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onMoverParaOnda: (destinoOndaIndex: Int) -> Unit
) {
    val context = LocalContext.current

    // Função para abrir WhatsApp
    fun abrirWhatsApp(telefone: String) {
        try {
            // Remove caracteres não numéricos do telefone
            val telefoneLimpo = telefone.filter { it.isDigit() }
            if (telefoneLimpo.isNotEmpty()) {
                // Adiciona código do país (55 para Brasil) se não tiver
                val telefoneFormatado = if (telefoneLimpo.startsWith("55")) {
                    telefoneLimpo
                } else {
                    "55$telefoneLimpo"
                }
                val uri = Uri.parse("https://wa.me/$telefoneFormatado")
                val intent = Intent(Intent.ACTION_VIEW, uri)
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            Log.e("DriverActionsDialog", "Erro ao abrir WhatsApp: ${e.message}")
        }
    }

    var vagaEditavel by remember { mutableStateOf(motorista.vaga) }
    var rotaEditavel by remember { mutableStateOf(formatarRota(motorista.rota)) }
    var sacasEditavel by remember { mutableStateOf(motorista.sacas?.toString() ?: "") }
    var showConfirmDelete by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var erroVaga by remember { mutableStateOf<String?>(null) }
    var erroRota by remember { mutableStateOf<String?>(null) }

    // Valida vaga/rota; retorna o par formatado (vazio = inválido)
    fun validarCampos(): Pair<String, String> {
        val vagaFormatada = formatarVaga(vagaEditavel)
        val rotaFormatada = formatarRota(rotaEditavel)
        val (vagaValida, mensagemVaga) = validarVagaNaOnda(ondas, ondaIndex, vagaFormatada, motorista.motoristaId)
        val (rotaValida, mensagemRota) = validarRotaNoTurno(ondas, rotaFormatada, motorista.motoristaId)
        erroVaga = mensagemVaga
        erroRota = mensagemRota
        return if (vagaValida && rotaValida) vagaFormatada to rotaFormatada else "" to ""
    }

    // Dialog de confirmação de exclusão
    if (showConfirmDelete) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            containerColor = Color.White,
            title = {
                Text("Tirar ${motorista.nome} da onda?", color = TextBlack, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Ele sai desta onda. O cadastro do motorista continua na equipe.",
                    color = TextGrayLightMode
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        Vibrar.impacto(context)
                        showConfirmDelete = false
                        onRemove()
                        onDismiss()
                    }
                ) {
                    Text("Tirar da onda", color = StatusError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) {
                    Text("Cancelar", color = MeliBlue)
                }
            }
        )
    }

    // Dialog de ajuda
    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = MeliBlue,
                        modifier = Modifier.size(24.dp)
                    )
                    Text("Ações do motorista", color = TextBlack, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "Como funciona este painel:",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextBlack,
                        fontWeight = FontWeight.Bold
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Edição dos campos",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextBlack,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("• Vaga: Edite a vaga de carregamento do motorista", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• Rota: Edite a rota do motorista", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• Sacas: Informe a quantidade de sacas (opcional)", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• Toque em Salvar alterações para confirmar", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Ações do motorista",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextBlack,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("• Chamar para a vaga: avisa o motorista para subir na vaga", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• Chamar para o estacionamento: avisa para aguardar no estacionamento", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• WhatsApp: Abre conversa no WhatsApp do motorista (se disponível)", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• Marcar como concluído: encerra o carregamento", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• Voltar para \"A caminho\": desfaz a chamada e o status atual", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        Text("• Tirar da onda: remove o motorista desta onda", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) {
                    Text("Entendi", color = MeliBlue)
                }
            },
            titleContentColor = TextBlack,
            textContentColor = TextGrayLightMode
        )
    }

    // ===== Painel principal (bottom sheet rolável, no estilo da parada do Logistics) =====
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LightBackground,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            // Cartão do motorista: iniciais, nome, carga atual e WhatsApp
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(LightSurfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                iniciaisMotorista(motorista.nome),
                                color = TextBlack,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                motorista.nome,
                                color = TextBlack,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                listOfNotNull(
                                    ondas.getOrNull(ondaIndex)?.nome,
                                    motorista.modalidade.takeIf { it.isNotBlank() }
                                        ?.lowercase()?.replaceFirstChar { it.uppercase() }
                                ).joinToString(" · "),
                                color = TextGrayLightMode,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { showHelpDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.HelpOutline, contentDescription = "Ajuda", tint = TextGrayLightMode, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = TextGrayLightMode, modifier = Modifier.size(20.dp))
                        }
                    }
                    telefone?.takeIf { it.isNotBlank() }?.let { tel ->
                        BotaoSecundario(
                            texto = "WhatsApp",
                            icone = Icons.Default.Message,
                            onClick = { abrirWhatsApp(tel) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Chamar: vaga é a ação principal; estacionamento, a secundária
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Chamar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextBlack)
                    BotaoPrincipal(
                        texto = "Chamar para a vaga",
                        icone = Icons.Default.Directions,
                        onClick = {
                            val (vagaFormatada, rotaFormatada) = validarCampos()
                            if (vagaFormatada.isNotEmpty() && rotaFormatada.isNotEmpty()) {
                                Vibrar.impacto(context)
                                onChamarParaVaga(vagaFormatada, rotaFormatada)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    BotaoSecundario(
                        texto = "Chamar para o estacionamento",
                        icone = Icons.Default.LocalParking,
                        onClick = {
                            Vibrar.impacto(context)
                            onChamarParaEstacionamento()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Carga: vaga, rota e sacas, com salvar
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Carga", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextBlack)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Campo Vaga
                        val vagaInteractionSource = remember { MutableInteractionSource() }
                        val vagaFocused by vagaInteractionSource.collectIsFocusedAsState()
                        LaunchedEffect(vagaFocused) {
                            if (!vagaFocused && vagaEditavel.isNotBlank()) {
                                val vagaFormatada = formatarVaga(vagaEditavel)
                                if (vagaFormatada != vagaEditavel) {
                                    vagaEditavel = vagaFormatada
                                }
                            }
                        }
                        OutlinedTextField(
                            value = if (vagaFocused) vagaEditavel else formatarVaga(vagaEditavel),
                            onValueChange = { newValue ->
                                if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                                    vagaEditavel = newValue
                                    val (_, mensagem) = validarVagaNaOnda(ondas, ondaIndex, newValue, motorista.motoristaId)
                                    erroVaga = mensagem
                                }
                            },
                            interactionSource = vagaInteractionSource,
                            label = { Text("Vaga", color = TextGrayLightMode, style = MaterialTheme.typography.labelSmall) },
                            singleLine = true,
                            isError = erroVaga != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextBlack,
                                unfocusedTextColor = TextBlack,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = if (erroVaga != null) StatusError else MeliBlue,
                                unfocusedBorderColor = if (erroVaga != null) StatusError else CardBorderLight
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        // Campo Rota
                        val rotaInteractionSource = remember { MutableInteractionSource() }
                        val rotaFocused by rotaInteractionSource.collectIsFocusedAsState()
                        LaunchedEffect(rotaFocused) {
                            if (!rotaFocused && rotaEditavel.isNotBlank()) {
                                rotaEditavel = formatarRota(rotaEditavel)
                            }
                        }
                        OutlinedTextField(
                            value = if (rotaFocused) rotaEditavel else formatarRota(rotaEditavel),
                            onValueChange = { newValue ->
                                rotaEditavel = newValue
                                if (!rotaFocused && newValue.isNotBlank()) {
                                    val rotaFormatada = formatarRota(newValue)
                                    val (_, mensagem) = validarRotaNoTurno(ondas, rotaFormatada, motorista.motoristaId)
                                    erroRota = mensagem
                                }
                            },
                            interactionSource = rotaInteractionSource,
                            label = { Text("Rota", color = TextGrayLightMode, style = MaterialTheme.typography.labelSmall) },
                            placeholder = { Text("F-9", color = TextGrayLightMode.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            isError = erroRota != null,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextBlack,
                                unfocusedTextColor = TextBlack,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = if (erroRota != null) StatusError else MeliBlue,
                                unfocusedBorderColor = if (erroRota != null) StatusError else CardBorderLight
                            ),
                            modifier = Modifier.weight(1.4f)
                        )

                        // Campo Sacas
                        OutlinedTextField(
                            value = sacasEditavel,
                            onValueChange = {
                                if (it.isEmpty() || it.all { char -> char.isDigit() })
                                    sacasEditavel = it
                            },
                            label = { Text("Sacas", color = TextGrayLightMode, style = MaterialTheme.typography.labelSmall) },
                            placeholder = { Text("12", color = TextGrayLightMode.copy(alpha = 0.5f), style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextBlack,
                                unfocusedTextColor = TextBlack,
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = StatusWarning,
                                unfocusedBorderColor = CardBorderLight
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Mensagens de erro abaixo dos campos (compactas)
                    if (erroVaga != null || erroRota != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            erroVaga?.let {
                                Text(it, color = StatusError, style = MaterialTheme.typography.labelSmall)
                            }
                            erroRota?.let {
                                Text(it, color = StatusError, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    BotaoSecundario(
                        texto = "Salvar alterações",
                        icone = Icons.Default.Check,
                        onClick = {
                            val (vagaFormatada, rotaFormatada) = validarCampos()
                            if (vagaFormatada.isNotEmpty() && rotaFormatada.isNotEmpty()) {
                                onSaveChanges(vagaFormatada, rotaFormatada, sacasEditavel.toIntOrNull())
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Situação, troca de onda e exclusão, como linhas de menu
            var mostrarOndasDestino by remember { mutableStateOf(false) }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    LinhaOpcao(Icons.Default.CheckCircle, "Marcar como concluído", "Encerra o carregamento", {
                        Vibrar.sucesso(context)
                        onMarcarComoConcluido()
                        onDismiss()
                    }, corIcone = StatusSuccess)
                    DivisoriaOpcao()
                    LinhaOpcao(Icons.Default.Replay, "Voltar para \"A caminho\"", "Desfaz a chamada e o status atual", {
                        Vibrar.toque(context)
                        onResetarStatus()
                        onDismiss()
                    })
                    DivisoriaOpcao()
                    LinhaOpcao(
                        Icons.Default.SwapVert,
                        "Mover para outra onda",
                        if (mostrarOndasDestino) "Escolha a onda abaixo" else null,
                        { mostrarOndasDestino = !mostrarOndasDestino }
                    )
                    if (mostrarOndasDestino) {
                        // Ondas reais são indexadas sem a PRÉ-ESCALA; o destino vira o
                        // índice posicional, que é o que o ViewModel usa
                        val ondasReaisDestino = ondas.filter { !it.nome.equals("PRÉ-ESCALA", true) }
                        ondasReaisDestino.forEachIndexed { destinoIdx, ondaDestino ->
                            val destinoPosicional = ondas.indicePosicional(destinoIdx)
                            if (destinoPosicional != ondaIndex) {
                                Surface(
                                    onClick = {
                                        onMoverParaOnda(destinoPosicional)
                                        onDismiss()
                                    },
                                    color = LightBackground
                                ) {
                                    Text(
                                        ondaDestino.nome,
                                        color = TextBlack,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.fillMaxWidth().padding(start = 70.dp, top = 12.dp, bottom = 12.dp, end = 16.dp)
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = {
                                onMoverParaOnda(ondas.indicePosicional(ondasReaisDestino.size))
                                onDismiss()
                            },
                            color = LightBackground
                        ) {
                            Text(
                                "Nova onda",
                                color = MeliBlue,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.fillMaxWidth().padding(start = 70.dp, top = 12.dp, bottom = 12.dp, end = 16.dp)
                            )
                        }
                    }
                    DivisoriaOpcao()
                    LinhaOpcao(
                        Icons.Default.DeleteOutline,
                        "Tirar da onda",
                        null,
                        { showConfirmDelete = true },
                        corIcone = StatusError,
                        corTitulo = StatusError
                    )
                }
            }
        }
    }
}
/** Etapa 2 de adicionar: vaga, rota e sacas do motorista escolhido */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FillDriverDetailsDialog(
    motorista: AdminMotoristaCardData,
    targetName: String,
    ondas: List<Onda>,
    ondaIndex: Int,
    onDismiss: () -> Unit,
    onConfirm: (vaga: String, rota: String, sacas: Int?) -> Unit
) {
    var vaga by remember { mutableStateOf("") }
    var rota by remember { mutableStateOf("") }
    var sacas by remember { mutableStateOf("") }
    var erroVaga by remember { mutableStateOf<String?>(null) }
    var erroRota by remember { mutableStateOf<String?>(null) }

    val vagaInteraction = remember { MutableInteractionSource() }
    val vagaFocada by vagaInteraction.collectIsFocusedAsState()
    LaunchedEffect(vagaFocada) {
        if (!vagaFocada && vaga.isNotBlank()) {
            val formatada = formatarVaga(vaga)
            if (formatada != vaga) vaga = formatada
        }
    }
    val rotaInteraction = remember { MutableInteractionSource() }
    val rotaFocada by rotaInteraction.collectIsFocusedAsState()
    LaunchedEffect(rotaFocada) {
        if (!rotaFocada && rota.isNotBlank()) {
            rota = formatarRota(rota)
            erroRota = validarRotaNoTurno(ondas, rota).second
        }
    }

    val podeAdicionar = vaga.isNotBlank() && rota.isNotBlank() && erroVaga == null && erroRota == null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LightBackground,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            CabecalhoFolha("Adicionar à $targetName", null, onDismiss)

            AppCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(LightSurfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(iniciaisMotorista(motorista.nome), color = TextBlack, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(motorista.nome, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack)
                        Text(
                            motorista.modalidade.lowercase().replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.bodySmall,
                            color = modalidadeColor(motorista.modalidade),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Carga", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextBlack)
                    Spacer(Modifier.height(8.dp))
                    CampoCarga(
                        value = if (vagaFocada) vaga else formatarVaga(vaga),
                        onValueChange = { novo ->
                            if (novo.isEmpty() || novo.all { it.isDigit() }) {
                                vaga = novo
                                erroVaga = validarVagaNaOnda(ondas, ondaIndex, novo).second
                            }
                        },
                        label = "Vaga",
                        placeholder = "Ex.: 01",
                        erro = erroVaga,
                        numerico = true,
                        interactionSource = vagaInteraction
                    )
                    Spacer(Modifier.height(4.dp))
                    CampoCarga(
                        value = if (rotaFocada) rota else formatarRota(rota),
                        onValueChange = { novo ->
                            rota = novo
                            if (!rotaFocada && novo.isNotBlank()) {
                                erroRota = validarRotaNoTurno(ondas, formatarRota(novo)).second
                            }
                        },
                        label = "Rota",
                        placeholder = "Ex.: T-15",
                        erro = erroRota,
                        numerico = false,
                        interactionSource = rotaInteraction
                    )
                    Spacer(Modifier.height(4.dp))
                    CampoCarga(
                        value = sacas,
                        onValueChange = { if (it.isEmpty() || it.all { c -> c.isDigit() }) sacas = it },
                        label = "Sacas (opcional)",
                        placeholder = "Ex.: 12",
                        erro = null,
                        numerico = true
                    )
                }
            }

            BotaoPrincipal(
                texto = "Adicionar à onda",
                icone = Icons.Default.Add,
                enabled = podeAdicionar,
                onClick = {
                    val vagaFormatada = formatarVaga(vaga)
                    val rotaFormatada = formatarRota(rota)
                    val (vagaValida, mensagemVaga) = validarVagaNaOnda(ondas, ondaIndex, vagaFormatada)
                    val (rotaValida, mensagemRota) = validarRotaNoTurno(ondas, rotaFormatada)
                    erroVaga = mensagemVaga
                    erroRota = mensagemRota
                    if (vagaFormatada.isNotBlank() && rota.isNotBlank() && vagaValida && rotaValida) {
                        onConfirm(vagaFormatada, rotaFormatada, sacas.toIntOrNull())
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Etapa 1 de adicionar: escolher o motorista (busca + modalidade) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDriverDialog(
    motoristas: List<AdminMotoristaCardData>,
    targetName: String,
    onDismiss: () -> Unit,
    onSelect: (AdminMotoristaCardData) -> Unit
) {
    var modalidade by remember { mutableStateOf<String?>(null) }
    var busca by remember { mutableStateOf("") }

    // Admins não entram em onda; ordem alfabética
    val candidatos = remember(motoristas) {
        motoristas.filter { it.papel != "admin" }.sortedBy { it.nome.uppercase() }
    }
    val filtrados = remember(candidatos, busca, modalidade) {
        candidatos.filter { m ->
            (busca.isBlank() || m.nome.contains(busca.trim(), ignoreCase = true) || m.telefone.contains(busca.trim())) &&
                (modalidade == null || m.modalidade == modalidade)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LightBackground,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().imePadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            item {
                Column {
                CabecalhoFolha("Adicionar motorista", "na $targetName", onDismiss)
                Spacer(Modifier.height(12.dp))
                CampoAcesso(
                    value = busca,
                    onValueChange = { busca = it },
                    label = "Nome ou telefone",
                    icone = Icons.Default.Search,
                    imeAction = androidx.compose.ui.text.input.ImeAction.Search
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    PilulaFiltroFolha("Todos", modalidade == null) { modalidade = null }
                    listOf("FROTA" to "Frota", "PASSEIO" to "Passeio", "DEDICADO" to "Dedicado", "UTILITARIO" to "Utilitário")
                        .forEach { (valor, rotulo) ->
                            PilulaFiltroFolha(rotulo, modalidade == valor) {
                                modalidade = if (modalidade == valor) null else valor
                            }
                        }
                }
                Spacer(Modifier.height(12.dp))
                }
            }
            if (filtrados.isEmpty()) {
                item {
                    Text(
                        "Nenhum motorista encontrado.",
                        color = TextGrayLightMode,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(24.dp)
                    )
                }
            } else {
                items(filtrados.size, key = { filtrados[it].id }) { i ->
                    val m = filtrados[i]
                    LinhaMotoristaFolha(
                        nome = m.nome,
                        detalhe = listOfNotNull(
                            m.modalidade.takeIf { it.isNotBlank() }?.lowercase()?.replaceFirstChar { it.uppercase() },
                            m.telefone.takeIf { it.isNotBlank() }?.let { telefoneLegivel(it) }
                        ).joinToString(" · "),
                        corDetalhe = TextGrayLightMode,
                        primeira = i == 0,
                        ultima = i == filtrados.lastIndex,
                        onClick = { onSelect(m) }
                    )
                }
            }
        }
    }
}
