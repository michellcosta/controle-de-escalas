package com.controleescalas.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.models.AdminMotoristaCardData
import com.controleescalas.app.data.models.DecisaoPnr
import com.controleescalas.app.data.models.DevolucaoDoPacote
import com.controleescalas.app.data.models.Pnr
import com.controleescalas.app.data.models.TAMANHO_CODIGO_PACOTE
import com.controleescalas.app.data.models.RascunhoPnr
import com.controleescalas.app.data.models.emReais
import com.controleescalas.app.data.repositories.PnrRepository
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.PnrViewModel
import com.controleescalas.app.ui.viewmodels.ORDEM_ALFABETICA

/** Anulados só aparecem no filtro deles: assim o total é sempre o que está em jogo */
private enum class FiltroPnr(val rotulo: String, val aceita: (Pnr) -> Boolean) {
    ATIVOS("Ativos", { !it.anulado }),
    ENVIADOS("Enviados", { it.faltaCiente }),
    VISTOS("Vistos", { it.visto && !it.anulado }),
    DESCONTO("Desconto", { it.decisao == DecisaoPnr.DESCONTO }),
    ANULADOS("Anulados", { it.anulado })
}

private enum class OrdemPnr(val rotulo: String) { MODALIDADE("Por modalidade"), NOME("Nome A–Z") }

private val ORDEM_MODALIDADES = listOf("FROTA", "UTILITARIO", "PASSEIO", "DEDICADO")

private class MotoristaComPnr(val id: String, val nome: String, val modalidade: String?, val pnrs: List<Pnr>)

/** PNRs da base resumidos por motorista; tocar no motorista abre os casos dele */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PnrAdminScreen(
    baseId: String,
    viewModel: PnrViewModel,
    onNovo: () -> Unit,
    onMotorista: (String) -> Unit,
    onVoltar: () -> Unit
) {
    LaunchedEffect(baseId) {
        viewModel.observarBase(baseId)
        viewModel.carregarMotoristas(baseId)
    }
    val falhou by viewModel.falhou.collectAsState()
    val pnrs by viewModel.pnrs.collectAsState()
    val motoristas by viewModel.motoristas.collectAsState()
    var busca by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf(FiltroPnr.ATIVOS) }
    var ordem by rememberSaveable { mutableStateOf(OrdemPnr.MODALIDADE) }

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
                filtro.aceita(p) &&
                    (busca.isBlank() || listOf(p.motoristaNome, p.clienteNome, p.codigoPacote).any { it.contains(busca.trim(), ignoreCase = true) })
            }
            val grupos = remember(visiveis, motoristas, ordem) { agrupar(visiveis, motoristas, ordem) }
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bordasPnr()) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column {
                                Text(
                                    "${qtdPnrs(visiveis.size)} · ${emReais(visiveis.sumOf { it.valorCentavos })}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TextBlack
                                )
                                Text(
                                    qtdMotoristas(grupos.sumOf { it.second.size }),
                                    style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode
                                )
                            }
                            CampoAcesso(
                                value = busca,
                                onValueChange = { busca = it },
                                label = "Motorista, cliente ou pacote",
                                icone = Icons.Default.Search,
                                imeAction = ImeAction.Search
                            )
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FiltroPnr.entries.forEach { f -> PilulaPnr(f.rotulo, filtro == f) { filtro = f } }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OrdemPnr.entries.forEach { o -> PilulaPnr(o.rotulo, ordem == o) { ordem = o } }
                            }
                            if (todos.size >= PnrRepository.LIMITE_BASE) {
                                Text(
                                    "Mostrando os ${PnrRepository.LIMITE_BASE} casos mais recentes",
                                    style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode
                                )
                            }
                        }
                    }
                }
                if (visiveis.isEmpty()) {
                    item { Text("Nenhum PNR para mostrar", color = TextGrayLightMode, modifier = Modifier.padding(16.dp)) }
                }
                grupos.forEach { (titulo, lista) ->
                    if (titulo != null) {
                        stickyHeader(key = "titulo-$titulo") {
                            Text(
                                "$titulo · ${qtdMotoristas(lista.size)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextGrayLightMode,
                                modifier = Modifier.fillMaxWidth().background(LightBackground).padding(horizontal = 4.dp, vertical = 10.dp)
                            )
                        }
                    } else {
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                    items(lista, key = { it.id }) { m -> LinhaMotoristaPnr(m) { onMotorista(m.id) } }
                }
            }
        }
    }
}

private fun qtdMotoristas(n: Int) = if (n == 1) "1 motorista" else "$n motoristas"

/** Grupos na ordem de exibição; título null = lista única. Nomes sempre de A a Z. */
private fun agrupar(
    pnrs: List<Pnr>,
    motoristas: List<AdminMotoristaCardData>,
    ordem: OrdemPnr
): List<Pair<String?, List<MotoristaComPnr>>> {
    val cadastro = motoristas.associateBy { it.id }
    val linhas = pnrs.groupBy { it.motoristaId }
        .map { (id, casos) ->
            val m = cadastro[id]
            MotoristaComPnr(id, m?.nome ?: casos.first().motoristaNome, m?.modalidade?.uppercase(), casos)
        }
        .sortedWith(compareBy(ORDEM_ALFABETICA) { it.nome })
    if (ordem == OrdemPnr.NOME) return if (linhas.isEmpty()) emptyList() else listOf(null to linhas)
    return linhas.groupBy { it.modalidade }.entries
        // Quem saiu da base não tem modalidade e fica por último
        .sortedBy { (mod, _) ->
            if (mod == null) Int.MAX_VALUE else ORDEM_MODALIDADES.indexOf(mod).let { if (it < 0) ORDEM_MODALIDADES.size else it }
        }
        .map { (mod, lista) -> (mod?.let { rotuloModalidade(it) } ?: "Fora da equipe") to lista }
}

@Composable
private fun PilulaPnr(rotulo: String, marcada: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = marcada,
        onClick = onClick,
        label = { Text(rotulo) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MeliBlue, selectedLabelColor = Color.White)
    )
}

@Composable
private fun LinhaMotoristaPnr(m: MotoristaComPnr, onClick: () -> Unit) {
    val semCiencia = m.pnrs.count { it.faltaCiente }
    val anulados = m.pnrs.all { it.anulado }
    Column(Modifier.fillMaxWidth().background(Color.White).clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    m.nome, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                    color = TextBlack, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${qtdPnrs(m.pnrs.size)} · ${emReais(m.pnrs.sumOf { it.valorCentavos })}",
                    style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode
                )
            }
            Text(
                if (anulados) "Anulado" else if (semCiencia == 0) "Visto" else "$semCiencia sem ver",
                style = MaterialTheme.typography.labelLarge,
                color = if (anulados) TextGrayLightMode else if (semCiencia == 0) StatusSuccess else StatusError
            )
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MeliBlue)
        }
        HorizontalDivider(color = CardBorderLight)
    }
}

/** Casos de um motorista, vistos pelo admin */
@Composable
fun PnrDoMotoristaScreen(baseId: String, motoristaId: String, viewModel: PnrViewModel, onVoltar: () -> Unit) {
    val pnrs by viewModel.pnrs.collectAsState()
    val casos = pnrs.orEmpty().filter { it.motoristaId == motoristaId }
        .sortedWith(compareBy({ it.anulado }, { it.decisao != null }, { it.visto }))
    val ativos = casos.filterNot { it.anulado }
    val nome = remember { casos.firstOrNull()?.motoristaNome.orEmpty() }
    var excluindo by remember { mutableStateOf<Pnr?>(null) }

    TelaPnr(nome.ifBlank { "PNR" }, "${qtdPnrs(ativos.size)} · ${emReais(ativos.sumOf { it.valorCentavos })}", viewModel, onVoltar) {
        when {
            pnrs == null -> Carregando()
            casos.isEmpty() -> AvisoVazio("Nenhum PNR", "Este motorista não tem mais casos.")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = bordasPnr(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(casos, key = { it.id }) { pnr ->
                    CartaoPnr(pnr) {
                        if (pnr.decisao == null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BotaoSecundario("Anular", { viewModel.decidir(baseId, pnr.id, DecisaoPnr.ANULADO) }, Modifier.weight(1f))
                                BotaoSecundario("Descontar", { viewModel.decidir(baseId, pnr.id, DecisaoPnr.DESCONTO) }, Modifier.weight(1f))
                            }
                        } else {
                            BotaoSecundario(
                                if (pnr.anulado) "Desfazer anulação" else "Tirar do desconto",
                                { viewModel.decidir(baseId, pnr.id, null) }, Modifier.fillMaxWidth()
                            )
                        }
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
    val editando by viewModel.editando.collectAsState()
    val imagem by viewModel.imagem.collectAsState()
    val context = LocalContext.current
    var vendoImagem by remember { mutableStateOf(false) }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.escolherImagem(context, uri)
    }
    var confirmarEnvio by remember { mutableStateOf(false) }
    var confirmarSaida by remember { mutableStateOf(false) }

    imagem?.takeIf { vendoImagem }?.let {
        ImagemCheia(it) { vendoImagem = false }
        return
    }
    editando?.let { caso ->
        FormularioCaso(
            baseId = baseId,
            caso = caso,
            motoristas = motoristas,
            viewModel = viewModel,
            temImagem = imagem != null,
            onVerImagem = { vendoImagem = true }
        )
        return
    }

    val sair = {
        when {
            enviando -> Unit
            rascunhos.isEmpty() -> { viewModel.descartarEnvio(); onVoltar() }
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
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        imagem?.let {
                            Image(
                                bitmap = it,
                                contentDescription = "Imagem dos PNRs. Toque para ampliar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(8.dp)).clickable { vendoImagem = true }
                            )
                        }
                        BotaoSecundario(
                            texto = if (imagem == null) "Adicionar imagem" else "Trocar imagem",
                            onClick = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth(),
                            icone = Icons.Default.AddPhotoAlternate,
                            enabled = !enviando
                        )
                        Text(
                            if (imagem == null) "Use a imagem para consultar os dados enquanto preenche. Ela não é enviada nem guardada."
                            else "Toque na imagem para ampliar. Ela não é enviada nem guardada.",
                            style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode
                        )
                    }
                }
            }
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
                AppCard(modifier = Modifier.fillMaxWidth(), onClick = { if (!enviando) viewModel.editar(r) }) {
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
                    onClick = { viewModel.editar(viewModel.novoRascunho()) },
                    modifier = Modifier.fillMaxWidth(),
                    icone = Icons.Default.Add,
                    enabled = !enviando
                )
            }
        }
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
                TextButton(onClick = { confirmarSaida = false; viewModel.descartarEnvio(); onVoltar() }) { Text("Sair", color = StatusError) }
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

/** Tela inteira, não janela: o "voltar" do Android fecha o teclado antes de sair */
@Composable
private fun FormularioCaso(
    baseId: String,
    caso: RascunhoPnr,
    motoristas: List<AdminMotoristaCardData>,
    viewModel: PnrViewModel,
    temImagem: Boolean,
    onVerImagem: () -> Unit
) {
    var escolhendo by rememberSaveable(caso.id) { mutableStateOf(caso.motoristaId.isBlank()) }
    val voltar = { if (escolhendo && !caso.vazio) escolhendo = false else viewModel.fecharEdicao() }
    BackHandler(onBack = voltar)

    if (escolhendo) {
        EscolherMotorista(motoristas, viewModel, voltar) { m ->
            viewModel.editar(caso.copy(motoristaId = m.id, motoristaNome = m.nome))
            escolhendo = false
        }
        return
    }
    TelaPnr("Dados do caso", "Se você sair, o caso fica na lista", viewModel, voltar, rodape = {
        RodapePnr { BotaoPrincipal("Salvar caso", viewModel::fecharEdicao, Modifier.fillMaxWidth(), enabled = caso.completo) }
    }) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppCard(modifier = Modifier.fillMaxWidth(), onClick = { escolhendo = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { DadoPnr("Motorista", caso.motoristaNome) }
                    Text("Trocar", color = MeliBlue, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (temImagem) BotaoSecundario("Ver imagem", onVerImagem, Modifier.fillMaxWidth(), Icons.Default.Image)
            CampoAcesso(
                value = caso.codigoPacote,
                onValueChange = { t -> viewModel.editar(caso.copy(codigoPacote = t.filter { it.isDigit() }.take(TAMANHO_CODIGO_PACOTE))) },
                label = "Código do pacote (11 números)",
                icone = Icons.Default.Inventory2,
                teclado = KeyboardType.Number
            )
            ConferenciaDevolucao(baseId, caso.codigoPacote, viewModel)
            CampoAcesso(
                value = if (caso.valorCentavos == 0L) "" else caso.valorCentavos.toString(),
                onValueChange = { t -> viewModel.editar(caso.copy(valorCentavos = t.filter { it.isDigit() }.take(8).toLongOrNull() ?: 0)) },
                label = "Valor do pacote",
                icone = Icons.Default.AttachMoney,
                teclado = KeyboardType.Number,
                transformacao = MascaraReais
            )
            CampoAcesso(caso.clienteNome, { viewModel.editar(caso.copy(clienteNome = it.take(120))) }, "Nome do cliente", icone = Icons.Default.Person)
            CampoTelefone(caso.clienteContato, { viewModel.editar(caso.copy(clienteContato = it)) }, label = "Contato do cliente com DDD")
            CampoAcesso(
                caso.clienteEndereco, { viewModel.editar(caso.copy(clienteEndereco = it.take(300))) }, "Endereço",
                icone = Icons.Default.LocationOn, imeAction = ImeAction.Done
            )
        }
    }
}

/** Mostra antes do envio se algum motorista já registrou a devolução do pacote */
@Composable
private fun ConferenciaDevolucao(baseId: String, codigo: String, viewModel: PnrViewModel) {
    if (codigo.length != TAMANHO_CODIGO_PACOTE) return
    var resultado by remember(codigo) { mutableStateOf<Result<DevolucaoDoPacote?>?>(null) }
    LaunchedEffect(codigo) { resultado = viewModel.buscarDevolucao(baseId, codigo) }
    val r = resultado ?: return
    val devolucao = r.getOrNull()
    if (devolucao != null) {
        AvisoDevolucao(devolucao)
    } else {
        Text(
            if (r.isSuccess) "Nenhuma devolução registrada com este código." else "Não deu para conferir as devoluções agora.",
            style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode
        )
    }
}

@Composable
private fun EscolherMotorista(
    motoristas: List<AdminMotoristaCardData>,
    viewModel: PnrViewModel,
    onVoltar: () -> Unit,
    onEscolher: (AdminMotoristaCardData) -> Unit
) {
    var busca by rememberSaveable { mutableStateOf("") }
    TelaPnr("Quem entregou?", "Escolha o motorista", viewModel, onVoltar) {
        val achados = motoristas.filter { it.nome.contains(busca.trim(), ignoreCase = true) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = bordasPnr()) {
            item {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    CampoAcesso(busca, { busca = it }, "Buscar motorista", icone = Icons.Default.Search, imeAction = ImeAction.Search)
                }
            }
            if (achados.isEmpty()) {
                item { Text("Nenhum motorista encontrado", color = TextGrayLightMode, modifier = Modifier.padding(16.dp)) }
            }
            items(achados, key = { it.id }) { m ->
                // Telefone junto do nome: separa motoristas com nomes parecidos
                Column(Modifier.fillMaxWidth().background(Color.White).clickable { onEscolher(m) }) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(m.nome, style = MaterialTheme.typography.bodyLarge, color = TextBlack)
                        Text(
                            "${rotuloModalidade(m.modalidade)} · ${telefoneLegivel(m.telefone)}",
                            style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode
                        )
                    }
                    HorizontalDivider(color = CardBorderLight)
                }
            }
        }
    }
}

/** Imagem em tela cheia, com zoom de pinça */
@Composable
private fun ImagemCheia(imagem: ImageBitmap, onFechar: () -> Unit) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var desloc by remember { mutableStateOf(Offset.Zero) }
    BackHandler(onBack = onFechar)
    Box(
        Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().clipToBounds().pointerInput(Unit) {
            detectTransformGestures { _, arrasto, fator, _ ->
                zoom = (zoom * fator).coerceIn(1f, 6f)
                val limite = Offset(size.width * (zoom - 1) / 2, size.height * (zoom - 1) / 2)
                desloc = Offset(
                    (desloc.x + arrasto.x).coerceIn(-limite.x, limite.x),
                    (desloc.y + arrasto.y).coerceIn(-limite.y, limite.y)
                )
            }
        }
    ) {
        Image(
            bitmap = imagem,
            contentDescription = "Imagem dos PNRs",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom; scaleY = zoom; translationX = desloc.x; translationY = desloc.y
            }
        )
        IconButton(
            onClick = onFechar,
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Fechar imagem", tint = Color.White)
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
