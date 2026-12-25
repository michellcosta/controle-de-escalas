package com.controleescalas.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.models.AdminMotoristaCardData
import com.controleescalas.app.data.models.Pnr
import com.controleescalas.app.data.models.RascunhoPnr
import com.controleescalas.app.data.models.emReais
import com.controleescalas.app.data.repositories.PnrRepository
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.PnrViewModel

/** Todos os PNRs da base, com a situação de cada um */
@Composable
fun PnrAdminScreen(baseId: String, viewModel: PnrViewModel, onNovo: () -> Unit, onVoltar: () -> Unit) {
    LaunchedEffect(baseId) { viewModel.observarBase(baseId) }
    val falhou by viewModel.falhou.collectAsState()
    val pnrs by viewModel.pnrs.collectAsState()
    var busca by remember { mutableStateOf("") }
    var filtroVisto by remember { mutableStateOf<Boolean?>(null) }
    var excluindo by remember { mutableStateOf<Pnr?>(null) }

    TelaPnr("PNR", "Paguei e não recebi", viewModel, onVoltar, rodape = {
        RodapePnr { BotaoPrincipal("Novo PNR", onNovo, Modifier.fillMaxWidth(), Icons.Default.Add) }
    }) {
        val todos = pnrs
        if (falhou) {
            AvisoVazio("Não deu para carregar", "Confira a internet, volte e abra de novo.")
        } else if (todos == null) {
            Carregando()
        } else {
            val visiveis = todos.filter { p ->
                (filtroVisto == null || p.visto == filtroVisto) &&
                    (busca.isBlank() || listOf(p.motoristaNome, p.clienteNome).any { it.contains(busca.trim(), ignoreCase = true) })
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = bordasPnr(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "${qtdPnrs(visiveis.size)} · ${emReais(visiveis.sumOf { it.valorCentavos })}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextBlack
                            )
                            CampoAcesso(
                                value = busca,
                                onValueChange = { busca = it },
                                label = "Motorista ou cliente",
                                icone = Icons.Default.Search,
                                imeAction = ImeAction.Search
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(null to "Todos", false to "Enviados", true to "Vistos").forEach { (valor, rotulo) ->
                                    FilterChip(
                                        selected = filtroVisto == valor,
                                        onClick = { filtroVisto = valor },
                                        label = { Text(rotulo) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MeliBlue, selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                            if (todos.size >= PnrRepository.LIMITE_BASE) {
                                Text(
                                    "Mostrando os ${PnrRepository.LIMITE_BASE} mais recentes",
                                    style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode
                                )
                            }
                        }
                    }
                }
                items(visiveis, key = { it.id }) { pnr ->
                    CartaoPnr(pnr, mostrarMotorista = true) {
                        TextButton(onClick = { excluindo = pnr }, modifier = Modifier.fillMaxWidth()) {
                            Text("Excluir", color = StatusError)
                        }
                    }
                }
            }
        }
    }

    excluindo?.let { pnr ->
        AlertDialog(
            onDismissRequest = { excluindo = null },
            containerColor = Color.White,
            title = { Text("Excluir este PNR?") },
            text = { Text("O caso de ${emReais(pnr.valorCentavos)} some do seu app e do app de ${pnr.motoristaNome}. Não dá para desfazer.") },
            confirmButton = {
                TextButton(onClick = { viewModel.excluir(baseId, pnr.id); excluindo = null }) { Text("Excluir", color = StatusError) }
            },
            dismissButton = { TextButton(onClick = { excluindo = null }) { Text("Cancelar", color = MeliBlue) } }
        )
    }
}

/** Monta um ou vários casos, confere e envia todos de uma vez */
@Composable
fun PnrNovoScreen(baseId: String, viewModel: PnrViewModel, onVoltar: () -> Unit) {
    LaunchedEffect(baseId) { viewModel.carregarMotoristas(baseId) }
    val rascunhos by viewModel.rascunhos.collectAsState()
    val motoristas by viewModel.motoristas.collectAsState()
    val enviando by viewModel.enviando.collectAsState()
    var editando by remember { mutableStateOf<RascunhoPnr?>(null) }
    var confirmarEnvio by remember { mutableStateOf(false) }
    var confirmarSaida by remember { mutableStateOf(false) }

    val sair = {
        when {
            enviando -> Unit
            rascunhos.isEmpty() -> onVoltar()
            else -> confirmarSaida = true
        }
    }
    BackHandler(onBack = sair)

    TelaPnr("Novo PNR", "Confira os dados antes de enviar", viewModel, sair, rodape = {
        RodapePnr {
            BotaoPrincipal(
                texto = when {
                    enviando -> "Enviando…"
                    rascunhos.isEmpty() -> "Enviar"
                    else -> "Enviar ${qtdPnrs(rascunhos.size)}"
                },
                onClick = { confirmarEnvio = true },
                enabled = !enviando && rascunhos.isNotEmpty() && rascunhos.all { it.completo },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = bordasPnr(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (rascunhos.isEmpty()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Adicione os casos. Você pode juntar vários motoristas e enviar tudo de uma vez.",
                            style = MaterialTheme.typography.bodyLarge, color = TextBlack
                        )
                    }
                }
            }
            items(rascunhos, key = { it.id }) { r ->
                AppCard(modifier = Modifier.fillMaxWidth(), onClick = { if (!enviando) editando = r }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                r.motoristaNome.ifBlank { "Escolha o motorista" },
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack
                            )
                            Text(
                                "${emReais(r.valorCentavos)} · ${r.clienteNome.ifBlank { "Cliente não informado" }}",
                                style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode
                            )
                            if (!r.completo) {
                                Text("Faltam dados. Toque para completar.", style = MaterialTheme.typography.bodySmall, color = StatusError)
                            }
                        }
                        IconButton(onClick = { viewModel.removerRascunho(r.id) }, enabled = !enviando) {
                            Icon(Icons.Default.Close, contentDescription = "Tirar este caso", tint = TextGrayLightMode)
                        }
                    }
                }
            }
            item {
                BotaoSecundario(
                    texto = "Adicionar caso",
                    onClick = { editando = viewModel.novoRascunho() },
                    modifier = Modifier.fillMaxWidth(),
                    icone = Icons.Default.Add,
                    enabled = !enviando
                )
            }
        }
    }

    editando?.let { r ->
        FolhaCaso(r, motoristas, onSalvar = { viewModel.salvarRascunho(it); editando = null }, onFechar = { editando = null })
    }
    if (confirmarEnvio) {
        val nomes = rascunhos.map { it.motoristaNome }.distinct()
        AlertDialog(
            onDismissRequest = { confirmarEnvio = false },
            containerColor = Color.White,
            title = { Text("Enviar ${qtdPnrs(rascunhos.size)}?") },
            text = { Text("Vai para: ${nomes.joinToString(", ")}. Cada motorista vê só os próprios casos, com contato e endereço do cliente.") },
            confirmButton = {
                TextButton(onClick = { confirmarEnvio = false; viewModel.enviar(baseId, onVoltar) }) { Text("Enviar", color = MeliBlue) }
            },
            dismissButton = { TextButton(onClick = { confirmarEnvio = false }) { Text("Revisar", color = TextGrayLightMode) } }
        )
    }
    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            containerColor = Color.White,
            title = { Text("Sair sem enviar?") },
            text = { Text("Os casos que você preencheu serão perdidos.") },
            confirmButton = {
                TextButton(onClick = { confirmarSaida = false; viewModel.descartarRascunhos(); onVoltar() }) { Text("Sair", color = StatusError) }
            },
            dismissButton = { TextButton(onClick = { confirmarSaida = false }) { Text("Continuar aqui", color = MeliBlue) } }
        )
    }
}

@Composable
private fun RodapePnr(conteudo: @Composable () -> Unit) {
    Surface(color = Color.White, shadowElevation = 8.dp) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) { conteudo() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolhaCaso(
    inicial: RascunhoPnr,
    motoristas: List<AdminMotoristaCardData>,
    onSalvar: (RascunhoPnr) -> Unit,
    onFechar: () -> Unit
) {
    var caso by remember(inicial.id) { mutableStateOf(inicial) }
    var escolhendo by remember { mutableStateOf(inicial.motoristaId.isBlank()) }
    var busca by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onFechar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LightBackground
    ) {
        if (escolhendo) {
            Column(
                Modifier.fillMaxWidth().fillMaxHeight(0.85f).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Quem entregou?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextBlack)
                CampoAcesso(busca, { busca = it }, "Buscar motorista", icone = Icons.Default.Search, imeAction = ImeAction.Search)
                val achados = motoristas.filter { it.nome.contains(busca.trim(), ignoreCase = true) }
                if (achados.isEmpty()) Text("Nenhum motorista encontrado", color = TextGrayLightMode)
                LazyColumn(Modifier.weight(1f)) {
                    items(achados, key = { it.id }) { m ->
                        // Telefone junto do nome: separa motoristas com nomes parecidos
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { caso = caso.copy(motoristaId = m.id, motoristaNome = m.nome); escolhendo = false }
                                .padding(vertical = 12.dp)
                        ) {
                            Text(m.nome, style = MaterialTheme.typography.bodyLarge, color = TextBlack)
                            Text(telefoneLegivel(m.telefone), style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                        }
                        HorizontalDivider(color = CardBorderLight)
                    }
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Dados do caso", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextBlack)
                AppCard(modifier = Modifier.fillMaxWidth(), onClick = { escolhendo = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { DadoPnr("Motorista", caso.motoristaNome) }
                        Text("Trocar", color = MeliBlue, style = MaterialTheme.typography.labelLarge)
                    }
                }
                CampoAcesso(
                    value = if (caso.valorCentavos == 0L) "" else caso.valorCentavos.toString(),
                    onValueChange = { t -> caso = caso.copy(valorCentavos = t.filter { it.isDigit() }.take(8).toLongOrNull() ?: 0) },
                    label = "Valor do pacote",
                    icone = Icons.Default.AttachMoney,
                    teclado = KeyboardType.Number,
                    transformacao = MascaraReais
                )
                CampoAcesso(caso.clienteNome, { caso = caso.copy(clienteNome = it.take(120)) }, "Nome do cliente", icone = Icons.Default.Person)
                CampoTelefone(caso.clienteContato, { caso = caso.copy(clienteContato = it) }, label = "Contato do cliente com DDD")
                CampoAcesso(
                    caso.clienteEndereco, { caso = caso.copy(clienteEndereco = it.take(300)) }, "Endereço",
                    icone = Icons.Default.LocationOn, imeAction = ImeAction.Done
                )
                BotaoPrincipal("Salvar caso", { onSalvar(caso) }, Modifier.fillMaxWidth(), enabled = caso.completo)
            }
        }
    }
}

/** Digita só números (centavos) e mostra "R$ 129,90"; o cursor fica sempre no fim */
private object MascaraReais : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val saida = text.text.toLongOrNull()?.let { emReais(it) }.orEmpty()
        return TransformedText(AnnotatedString(saida), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = saida.length
            override fun transformedToOriginal(offset: Int) = text.length
        })
    }
}
