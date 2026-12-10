package com.controleescalas.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.controleescalas.app.data.NotificationApiService
import com.controleescalas.app.data.models.AdminMotoristaCardData
import com.controleescalas.app.data.models.Onda
import com.controleescalas.app.data.models.OndaItem
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.utils.ParserEscalaTexto
import com.google.firebase.auth.FirebaseAuth
import com.controleescalas.app.data.SessionManager
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Cola a escala como TEXTO (mensagem do WhatsApp) e monta as ondas do turno.
 *
 * Dois analisadores:
 * - LOCAL (ParserEscalaTexto): instantâneo, para os formatos conhecidos
 *   (ondas com docas, planejamento com traços, lista numerada);
 * - IA (Assistente): entende variações e semântica (ex.: Volumosos pertencem
 *   às ondas 1, 2, 3). A prévia aparece antes de aplicar — nada substitui as
 *   ondas do turno sem o toque em APLICAR.
 */
@Composable
fun ColarEscalaDialog(
    baseId: String,
    turno: String,
    motoristas: List<AdminMotoristaCardData>,
    onAplicar: (List<Onda>, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var texto by remember { mutableStateOf("") }
    var ondasResultado by remember { mutableStateOf<List<Onda>?>(null) }
    var fonte by remember { mutableStateOf("") }
    var analisandoLocal by remember { mutableStateOf(false) }
    var analisandoIA by remember { mutableStateOf(false) }
    var erroIA by remember { mutableStateOf<String?>(null) }
    val ocupado = analisandoLocal || analisandoIA

    // Turno citado no texto (ex.: rotas "J8_AM1" = AM1): pode diferir da aba aberta
    val turnoDetectado = remember(texto) { ParserEscalaTexto.detectarTurno(texto) }
    val turnoDiferente = turnoDetectado != null && turnoDetectado != turno

    // Entrada da prévia em escada (ondas 1..5), padrão do card de chamada
    val movimentoLigado = rememberMovimentoLigado()
    var previaVisivel by remember { mutableStateOf(false) }
    LaunchedEffect(ondasResultado) { previaVisivel = ondasResultado != null }

    @Composable
    fun entradaPrevia(escada: Int): EnterTransition {
        val atraso = if (movimentoLigado) escada * 70 else 0
        return if (movimentoLigado)
            slideInVertically(
                tween(Duracao.Conteudo, delayMillis = atraso, easing = MovEaseOut)
            ) { it / 4 } + fadeIn(tween(Duracao.Conteudo, delayMillis = atraso, easing = MovEaseOut))
        else fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut))
    }

    fun analisarLocal() {
        analisandoIA = false
        erroIA = null
        analisandoLocal = true
        fonte = "parser local"
        // pequeno delay para o spinner aparecer em textos grandes
        ondasResultado = ParserEscalaTexto.converterEmOndas(
            ParserEscalaTexto.parse(texto),
            motoristas
        )
        analisandoLocal = false
    }

    fun analisarIA() {
        analisandoIA = true
        erroIA = null
        fonte = "IA"
        ondasResultado = null
        scope.launch {
            try {
                val idToken = FirebaseAuth.getInstance()
                    .currentUser?.getIdToken(true)?.await()?.token
                if (idToken == null) {
                    erroIA = "Sessão expirada — feche e reabra o app para continuar."
                    return@launch
                }
                val sessao = SessionManager(context).getLastActiveSession()
                val prompt = "Monte a escala do turno $turno a partir do TEXTO abaixo, " +
                    "no formato exigido pela ferramenta definir_escala " +
                    "(todas as ondas e todos os itens, sem pular nenhum):\n\n$texto"
                val chat = NotificationApiService().chatWithAssistente(
                    baseId = baseId,
                    text = prompt,
                    base64Image = null,
                    idToken = idToken,
                    userName = sessao?.userName,
                    userRole = sessao?.userRole,
                    turno = turno
                )
                val acao = chat.definirEscalaAction
                if (acao == null || acao.ondas.isEmpty()) {
                    erroIA = "A IA não entendeu a escala nesse texto. " +
                        "Confira se a mensagem tem cabeçalhos de onda e tente o parser local."
                    return@launch
                }
                ondasResultado = acao.ondas.mapIndexed { indice, ondaDef ->
                    Onda(
                        nome = "${indice + 1}ª ONDA",
                        horario = if (indice == 0) acao.inicio.orEmpty() else "",
                        itens = ondaDef.itens.map { item ->
                            if (item.motoristaId != null) {
                                val info = motoristas.firstOrNull { it.id == item.motoristaId }
                                OndaItem(
                                    motoristaId = item.motoristaId!!,
                                    nome = info?.nome ?: item.motoristaNome.orEmpty(),
                                    vaga = item.vaga.orEmpty(),
                                    rota = item.rota.orEmpty(),
                                    modalidade = info?.modalidade ?: item.modalidade ?: "FROTA",
                                    nota = item.nota
                                )
                            } else {
                                OndaItem(
                                    motoristaId = "slot_" + UUID.randomUUID().toString(),
                                    vaga = item.vaga.orEmpty(),
                                    rota = item.rota.orEmpty(),
                                    nota = item.nota
                                )
                            }
                        }.sortedBy { it.vaga.toIntOrNull() ?: Int.MAX_VALUE }
                    )
                }
                fonte = "IA"
            } catch (e: Exception) {
                erroIA = "Falha ao analisar com IA: ${e.message}"
            } finally {
                analisandoIA = false
            }
        }
    }

    DialogoAnimado(
        onDismiss = onDismiss,
        titulo = "Colar escala (texto)",
        subtitulo = "Turno $turno · mensagem do WhatsApp",
        icone = Icons.Default.ContentPaste,
        ocupado = ocupado,
        acaoFechar = { if (!ocupado) onDismiss() },
        conteudo = {
            Column(
                modifier = Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { texto = it },
                    label = { Text("Cole o texto da escala aqui") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 220.dp),
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextBlack,
                        unfocusedTextColor = TextBlack,
                        focusedBorderColor = MeliBlue,
                        unfocusedBorderColor = CardBorderLight
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val interacaoLocal = remember { MutableInteractionSource() }
                    Button(
                        onClick = { analisarLocal() },
                        enabled = texto.isNotBlank() && !ocupado,
                        interactionSource = interacaoLocal,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MeliBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .pressionar(interacaoLocal, habilitado = texto.isNotBlank() && !ocupado)
                    ) {
                        Text("ANALISAR TEXTO", fontWeight = FontWeight.Bold)
                    }
                    val interacaoIA = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = { analisarIA() },
                        enabled = texto.isNotBlank() && !ocupado,
                        interactionSource = interacaoIA,
                        modifier = Modifier
                            .weight(1f)
                            .pressionar(interacaoIA, habilitado = texto.isNotBlank() && !ocupado)
                    ) {
                        if (analisandoIA) {
                            CircularProgressIndicator(
                                color = MeliBlue,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Default.Psychology, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ANALISAR COM IA")
                        }
                    }
                }

                AnimatedVisibility(
                    visible = erroIA != null,
                    enter = expandVertically(tween(Duracao.Pequeno, easing = MovEaseOut)) + fadeIn(tween(Duracao.Pequeno)),
                    exit = shrinkVertically(tween(Duracao.Pequeno)) + fadeOut(tween(Duracao.Pequeno))
                ) {
                    Text(
                        erroIA ?: "",
                        color = StatusError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                ondasResultado?.let { ondas ->
                    val totalItens = ondas.sumOf { it.itens.size }
                    val totalLivres = ondas.sumOf { onda -> onda.itens.count { it.nome.isBlank() } }

                    // Resumo em chips
                    @Composable
                    fun ChipResumo(rotulo: String, destaque: Boolean = false) {
                        Surface(
                            color = if (destaque) MeliBlue.copy(alpha = 0.12f) else LightSurfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                rotulo,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (destaque) MeliBlue else TextGrayLightMode
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChipResumo("${ondas.size} ondas", destaque = true)
                        ChipResumo("$totalItens itens")
                        if (totalLivres > 0) ChipResumo("$totalLivres LIVRE")
                        ChipResumo("via $fonte")
                    }

                    // Texto marcado para outro turno: aplicar troca a aba do admin
                    AnimatedVisibility(
                        visible = turnoDiferente,
                        enter = expandVertically(tween(Duracao.Pequeno, easing = MovEaseOut)) + fadeIn(tween(Duracao.Pequeno)),
                        exit = shrinkVertically(tween(Duracao.Pequeno)) + fadeOut(tween(Duracao.Pequeno))
                    ) {
                        Surface(
                            color = MeliBlue.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    Icons.Default.SwapHoriz, null,
                                    tint = MeliBlue, modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Turno do texto: $turnoDetectado — a escala será aplicada no turno $turnoDetectado.",
                                    color = MeliBlue,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }

                    // Prévia das ondas, em escada
                    ondas.forEachIndexed { indice, onda ->
                        AnimatedVisibility(
                            visible = previaVisivel,
                            enter = entradaPrevia(indice.coerceAtMost(4))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(LightSurfaceVariant, RoundedCornerShape(10.dp))
                                    .padding(10.dp)
                            ) {
                                Text(
                                    "${onda.nome} · ${onda.itens.size} itens" +
                                        (if (onda.horario.isNotBlank()) " · ${onda.horario}" else ""),
                                    color = TextBlack,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                onda.itens.forEach { item ->
                                    Text(
                                        buildString {
                                            append("${item.vaga.ifBlank { "--" }} · ${item.rota}")
                                            append(if (item.nome.isNotBlank()) " · ${item.nome}" else " · LIVRE")
                                            if (!item.nota.isNullOrBlank()) append(" (${item.nota})")
                                        },
                                        fontSize = 12.sp,
                                        color = if (item.nome.isBlank()) TextGrayLightMode else TextBlack,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    "Aplicar substitui as ondas do turno. Motoristas são vinculados pelo nome; " +
                        "sem vínculo, a rota fica LIVRE para você completar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode
                )
            }
        },
        acoes = {
            TextButton(
                onClick = { if (!ocupado) onDismiss() }
            ) {
                Text("CANCELAR", color = TextGrayLightMode)
            }
            val interacaoAplicar = remember { MutableInteractionSource() }
            val podeAplicar = ondasResultado != null && ondasResultado!!.any { it.itens.isNotEmpty() }
            Button(
                onClick = {
                    ondasResultado?.let { ondas ->
                        onAplicar(ondas, turnoDetectado)
                    }
                    onDismiss()
                },
                enabled = podeAplicar,
                interactionSource = interacaoAplicar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MeliBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .pressionar(interacaoAplicar, habilitado = podeAplicar)
            ) {
                Text("APLICAR", fontWeight = FontWeight.Bold)
            }
        }
    )
}
