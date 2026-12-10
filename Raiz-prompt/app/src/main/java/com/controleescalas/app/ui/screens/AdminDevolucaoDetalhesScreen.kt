package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.data.models.Devolucao
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.components.CampoAcesso
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.DevolucaoViewModel
import kotlinx.coroutines.delay

private fun qtdPacotes(n: Int) = if (n == 1) "1 pacote" else "$n pacotes"

private val PERIODOS = listOf<Pair<String?, String>>(null to "Tudo", "hoje" to "Hoje", "semana" to "Semana", "mes" to "Mês")

/** Devoluções de um motorista, agrupadas por dia; tocar abre os IDs dos pacotes */
@Composable
fun AdminDevolucaoDetalhesScreen(
    baseId: String,
    motoristaId: String,
    motoristaNome: String,
    onDismiss: () -> Unit,
    viewModel: DevolucaoViewModel = viewModel()
) {
    var periodo by remember { mutableStateOf<String?>(null) }
    var buscaId by remember { mutableStateOf("") }
    var selecionada by remember { mutableStateOf<Devolucao?>(null) }

    val todas by viewModel.devolucoesMotorista.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val message by viewModel.message.collectAsState()

    val snackbar = remember { SnackbarHostState() }

    // O ViewModel é o mesmo da lista: ignora o que sobrou de outro motorista
    val devolucoes = remember(todas, motoristaId) {
        todas.filter { it.motoristaId == motoristaId }.sortedByDescending { it.timestamp }
    }

    LaunchedEffect(periodo, buscaId) {
        if (buscaId.isNotEmpty()) delay(350)
        viewModel.carregarDevolucoesMotorista(
            baseId = baseId,
            motoristaId = motoristaId,
            filtroData = periodo,
            idPacoteFiltro = buscaId.trim().takeIf { it.isNotEmpty() }
        )
    }
    LaunchedEffect(message, error) {
        val texto = error ?: message
        if (!texto.isNullOrBlank()) {
            viewModel.limparMensagem()
            snackbar.showSnackbar(texto)
        }
    }

    // Pacotes por dia, na ordem do mais recente
    val porDia = remember(devolucoes) {
        devolucoes.groupBy { it.data }.toList()
    }
    val totalPacotes = devolucoes.sumOf { it.quantidade }
    val filtrando = periodo != null || buscaId.isNotBlank()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = motoristaNome.ifBlank { "Devoluções" },
                subtitle = "Devoluções",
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
                                        if (filtrando) "Pacotes no filtro" else "Pacotes devolvidos",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextGrayLightMode
                                    )
                                    Text(
                                        if (isLoading && devolucoes.isEmpty()) "…" else "$totalPacotes",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextBlack
                                    )
                                }
                                Text(
                                    qtdDevolucoes(devolucoes.size),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextGrayLightMode,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                PERIODOS.forEach { (valor, rotulo) ->
                                    val sel = periodo == valor
                                    Surface(
                                        onClick = { periodo = valor },
                                        shape = RoundedCornerShape(50),
                                        color = if (sel) MeliBlue else LightSurfaceVariant,
                                        contentColor = if (sel) Color.White else TextBlack
                                    ) {
                                        Text(
                                            rotulo,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                            CampoAcesso(
                                value = buscaId,
                                onValueChange = { buscaId = it },
                                label = "Buscar ID do pacote",
                                icone = Icons.Default.Search,
                                imeAction = ImeAction.Search,
                                trailing = if (buscaId.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { buscaId = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Limpar busca", tint = TextGrayLightMode)
                                        }
                                    }
                                } else null
                            )
                        }
                    }
                }

                when {
                    devolucoes.isEmpty() && isLoading -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MeliBlue)
                        }
                    }
                    devolucoes.isEmpty() -> item {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (filtrando) "Nenhuma devolução com esse filtro." else "Nenhuma devolução registrada.",
                                color = TextGrayLightMode,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    else -> porDia.forEach { (dia, doDia) ->
                        item(key = "dia-$dia") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp)
                            ) {
                                Text(
                                    dia,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextBlack,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    qtdPacotes(doDia.sumOf { it.quantidade }),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextGrayLightMode
                                )
                            }
                        }
                        item(key = "lista-$dia") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                shadowElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    doDia.forEachIndexed { i, dev ->
                                        if (i > 0) HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(start = 70.dp))
                                        LinhaDevolucao(dev) { selecionada = dev }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selecionada?.let { dev ->
        DialogoPacotes(dev) { selecionada = null }
    }
}

@Composable
private fun LinhaDevolucao(dev: Devolucao, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(LightSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Inventory2, contentDescription = null, tint = MeliBlue, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(qtdPacotes(dev.quantidade), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = TextBlack)
                Text("às ${dev.hora}", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Ver IDs dos pacotes", tint = TextGrayLightMode)
        }
    }
}

@Composable
private fun DialogoPacotes(dev: Devolucao, onFechar: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    var copiado by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onFechar,
        containerColor = Color.White,
        title = {
            Column {
                Text(qtdPacotes(dev.idsPacotes.size), color = TextBlack, fontWeight = FontWeight.Bold)
                Text("${dev.data} às ${dev.hora}", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
            }
        },
        text = {
            if (dev.idsPacotes.isEmpty()) {
                Text("Sem IDs registrados nesta devolução.", color = TextGrayLightMode)
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dev.idsPacotes.forEachIndexed { i, id ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(LightSurfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = TextGrayLightMode, modifier = Modifier.width(24.dp))
                            Text(id, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = TextBlack)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onFechar) { Text("Fechar", color = MeliBlue, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = if (dev.idsPacotes.isNotEmpty()) {
            {
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(dev.idsPacotes.joinToString("\n")))
                    copiado = true
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = MeliBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copiado) "Copiado" else "Copiar IDs", color = MeliBlue)
                }
            }
        } else null
    )
}
