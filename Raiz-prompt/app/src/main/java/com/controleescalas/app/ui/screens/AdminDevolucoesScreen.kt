package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.components.CampoAcesso
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.DevolucaoViewModel
import kotlinx.coroutines.delay

internal fun qtdDevolucoes(n: Int) = if (n == 1) "1 devolução" else "$n devoluções"

/** Motoristas que registraram devoluções na base; busca por nome ou ID de pacote */
@Composable
fun AdminDevolucoesScreen(
    baseId: String,
    onDismiss: () -> Unit,
    onMotoristaClick: (String, String) -> Unit, // motoristaId, motoristaNome
    viewModel: DevolucaoViewModel = viewModel()
) {
    var busca by remember { mutableStateOf("") }
    val motoristas by viewModel.motoristasComDevolucoes.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val message by viewModel.message.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    var carregouUmaVez by remember { mutableStateOf(false) }

    // Busca com espera curta para não consultar a cada letra
    LaunchedEffect(busca) {
        if (busca.isNotEmpty()) delay(350)
        viewModel.carregarMotoristasComDevolucoes(baseId, busca.trim().takeIf { it.isNotEmpty() })
    }
    // Só conta como carregado depois de uma carga de verdade (isLoading nasce false)
    var viuCarregando by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) {
        if (isLoading) viuCarregando = true else if (viuCarregando) carregouUmaVez = true
    }
    LaunchedEffect(message, error) {
        val texto = error ?: message
        if (!texto.isNullOrBlank()) {
            viewModel.limparMensagem()
            snackbar.showSnackbar(texto)
        }
    }

    val totalRegistros = motoristas.sumOf { it.totalDevolucoes }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = "Devoluções",
                subtitle = "Pacotes devolvidos pelos motoristas",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onDismiss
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
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, top = 16.dp, end = 16.dp,
                    bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (busca.isBlank()) "Devoluções na base" else "Devoluções encontradas",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextGrayLightMode
                                    )
                                    Text(
                                        if (!carregouUmaVez && motoristas.isEmpty()) "…" else "$totalRegistros",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextBlack
                                    )
                                }
                                Text(
                                    if (motoristas.size == 1) "1 motorista" else "${motoristas.size} motoristas",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextGrayLightMode,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            CampoAcesso(
                                value = busca,
                                onValueChange = { busca = it },
                                label = "Motorista ou ID do pacote",
                                icone = Icons.Default.Search,
                                imeAction = ImeAction.Search,
                                trailing = if (busca.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { busca = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Limpar busca", tint = TextGrayLightMode)
                                        }
                                    }
                                } else null
                            )
                        }
                    }
                }

                when {
                    motoristas.isEmpty() && (!carregouUmaVez || isLoading) -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MeliBlue)
                        }
                    }
                    motoristas.isEmpty() -> item {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (busca.isNotBlank()) "Nada encontrado para \"$busca\"."
                                else "Nenhuma devolução registrada ainda. Quando um motorista devolver pacotes pelo app, ele aparece aqui.",
                                color = TextGrayLightMode,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    else -> items(motoristas, key = { it.motoristaId }) { m ->
                        CartaoMotoristaDevolucao(
                            nome = m.motoristaNome,
                            total = m.totalDevolucoes,
                            onClick = { onMotoristaClick(m.motoristaId, m.motoristaNome) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CartaoMotoristaDevolucao(nome: String, total: Int, onClick: () -> Unit) {
    val iniciais = nome.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { p ->
        when {
            p.size >= 2 -> "${p.first().first()}${p.last().first()}"
            p.size == 1 -> p.first().take(1)
            else -> "?"
        }
    }.uppercase()

    AppCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(MeliYellow),
                contentAlignment = Alignment.Center
            ) {
                Text(iniciais, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextBlack)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    nome,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(qtdDevolucoes(total), style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Ver devoluções de $nome", tint = TextGrayLightMode)
        }
    }
}
