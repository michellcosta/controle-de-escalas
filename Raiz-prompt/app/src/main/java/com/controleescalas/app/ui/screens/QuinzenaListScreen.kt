package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.data.models.QuinzenaResumo
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.components.CampoAcesso
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.QuinzenaViewModel
import java.util.Calendar

private val MESES = arrayOf(
    "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
)

private fun turnos(n: Int) = if (n == 1) "1 turno" else "$n turnos"

/**
 * Quinzena da base (mês atual): total da equipe e um cartão por motorista.
 * Tocar no motorista abre o calendário dele, onde o admin ajusta os turnos.
 */
@Composable
fun QuinzenaListScreen(
    baseId: String,
    onBack: () -> Unit,
    onMotoristaClick: (String) -> Unit,
    quinzenaViewModel: QuinzenaViewModel = viewModel()
) {
    val todasQuinzenas by quinzenaViewModel.todasQuinzenas.collectAsState()
    val isLoading by quinzenaViewModel.isLoading.collectAsState()
    val erro by quinzenaViewModel.error.collectAsState()

    var busca by remember { mutableStateOf("") }

    // Recarrega ao voltar do calendário de um motorista (o admin pode ter ajustado turnos)
    LaunchedEffect(baseId) { quinzenaViewModel.carregarTodasQuinzenas(baseId) }

    val resumos = remember(todasQuinzenas) { quinzenaViewModel.gerarResumos() }
    val filtrados = remember(resumos, busca) {
        val q = busca.trim().lowercase()
        if (q.isEmpty()) resumos else resumos.filter { it.motoristaNome.lowercase().contains(q) }
    }

    val hoje = remember { Calendar.getInstance() }
    val mesAno = "${MESES[hoje.get(Calendar.MONTH)]} de ${hoje.get(Calendar.YEAR)}"
    val naSegunda = hoje.get(Calendar.DAY_OF_MONTH) > 15

    val totalPrimeira = resumos.sumOf { it.primeiraQuinzenaDias }
    val totalSegunda = resumos.sumOf { it.segundaQuinzenaDias }
    val maiorTotal = (resumos.maxOfOrNull { it.totalDias } ?: 0).coerceAtLeast(1)

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = "Quinzena",
                subtitle = mesAno,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onBack
            )
        }
    ) { padding ->
        PremiumBackground(
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
            faixaAmarela = true
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, top = 16.dp, end = 16.dp,
                    bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Resumo da base, no estilo do saldo do Mercado Pago
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Turnos da equipe no mês", style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode)
                            Text(
                                if (isLoading && resumos.isEmpty()) "…" else turnos(totalPrimeira + totalSegunda),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextBlack
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                BlocoQuinzena("1ª quinzena", "dias 1 a 15", totalPrimeira, atual = !naSegunda, modifier = Modifier.weight(1f))
                                BlocoQuinzena("2ª quinzena", "dia 16 ao fim", totalSegunda, atual = naSegunda, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (resumos.size > 5) {
                    item {
                        CampoAcesso(
                            value = busca,
                            onValueChange = { busca = it },
                            label = "Buscar motorista",
                            icone = Icons.Default.Search,
                            imeAction = ImeAction.Search,
                            trailing = if (busca.isNotEmpty()) {
                                {
                                    IconButton(onClick = { busca = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Limpar busca", tint = TextGrayLightMode)
                                    }
                                }
                            } else null,
                            modifier = Modifier.background(Color.White, RoundedCornerShape(12.dp))
                        )
                    }
                }

                item {
                    Text(
                        "Motoristas (${filtrados.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextGrayLightMode,
                        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
                    )
                }

                when {
                    isLoading && resumos.isEmpty() -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MeliBlue)
                        }
                    }
                    erro != null && resumos.isEmpty() -> item {
                        AvisoQuinzena("Não foi possível carregar a quinzena. Verifique a internet e tente de novo.")
                    }
                    filtrados.isEmpty() -> item {
                        AvisoQuinzena(
                            if (busca.isNotBlank()) "Nenhum motorista com \"$busca\"."
                            else "Nenhum motorista ativo na base ainda."
                        )
                    }
                    else -> items(filtrados, key = { it.motoristaId }) { resumo ->
                        CartaoQuinzenaMotorista(
                            resumo = resumo,
                            maiorTotal = maiorTotal,
                            onClick = { onMotoristaClick(resumo.motoristaId) }
                        )
                    }
                }

                item {
                    Text(
                        "Toque num motorista para ver o calendário e corrigir turnos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BlocoQuinzena(titulo: String, periodo: String, total: Int, atual: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (atual) MeliBlue.copy(alpha = 0.08f) else LightSurfaceVariant)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                titulo,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (atual) MeliBlue else TextBlack
            )
            if (atual) {
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(6.dp).clip(CircleShape).background(MeliBlue))
            }
        }
        Text(periodo, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
        Spacer(Modifier.height(4.dp))
        Text(turnos(total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextBlack)
    }
}

@Composable
private fun AvisoQuinzena(texto: String) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            texto,
            color = TextGrayLightMode,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CartaoQuinzenaMotorista(resumo: QuinzenaResumo, maiorTotal: Int, onClick: () -> Unit) {
    val iniciais = resumo.motoristaNome.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { p ->
        when {
            p.size >= 2 -> "${p.first().first()}${p.last().first()}"
            p.size == 1 -> p.first().take(1)
            else -> "?"
        }
    }.uppercase()
    val semTurnos = resumo.totalDias == 0

    AppCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (semTurnos) LightSurfaceVariant else MeliYellow),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    iniciais,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (semTurnos) TextGrayLightMode else TextBlack
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        resumo.motoristaNome,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        turnos(resumo.totalDias),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (semTurnos) TextGrayLightMode else MeliBlue
                    )
                }
                // Barra relativa ao motorista com mais turnos no mês
                LinearProgressIndicator(
                    progress = { resumo.totalDias.toFloat() / maiorTotal },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                    color = MeliBlue,
                    trackColor = LightSurfaceVariant
                )
                Text(
                    "1ª: ${turnos(resumo.primeiraQuinzenaDias)}  ·  2ª: ${turnos(resumo.segundaQuinzenaDias)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextGrayLightMode)
        }
    }
}
