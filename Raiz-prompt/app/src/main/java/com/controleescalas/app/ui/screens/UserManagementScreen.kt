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
import androidx.compose.material.icons.filled.*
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
import androidx.navigation.NavController
import com.controleescalas.app.data.models.AdminMotoristaCardData
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.AdminViewModel

private enum class FiltroEquipe(val rotulo: String) { TODOS("Todos"), MOTORISTAS("Motoristas"), GESTAO("Gestão") }

private fun pinValido(pin: String) = pin.length in 4..8
private fun telefoneValido(tel: String) = tel.filter { it.isDigit() }.length >= 10

/** Telefone em formato de leitura: (21) 99999-9999 */
internal fun telefoneLegivel(tel: String): String {
    val d = tel.filter { it.isDigit() }.let { if (it.length > 11 && it.startsWith("55")) it.drop(2) else it }
    return when (d.length) {
        11 -> "(${d.take(2)}) ${d.substring(2, 7)}-${d.takeLast(4)}"
        10 -> "(${d.take(2)}) ${d.substring(2, 6)}-${d.takeLast(4)}"
        else -> tel
    }
}

private fun rotuloPapel(papel: String) = when (papel) {
    "admin" -> "Admin"
    "auxiliar" -> "Auxiliar"
    else -> "Motorista"
}

internal fun rotuloModalidade(m: String) = when (m.uppercase()) {
    "FROTA" -> "Frota"
    "PASSEIO" -> "Passeio"
    "DEDICADO" -> "Dedicado"
    "UTILITARIO" -> "Utilitário"
    else -> m
}

@Composable
fun UserManagementScreen(
    navController: NavController,
    viewModel: AdminViewModel,
    baseId: String,
    currentUserId: String
) {
    val motoristas by viewModel.motoristas.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val message by viewModel.message.collectAsState()

    var mostrarNovo by remember { mutableStateOf(false) }
    var editando by remember { mutableStateOf<AdminMotoristaCardData?>(null) }
    var excluindo by remember { mutableStateOf<AdminMotoristaCardData?>(null) }
    var busca by remember { mutableStateOf("") }
    var filtro by remember { mutableStateOf(FiltroEquipe.TODOS) }
    var carregouUmaVez by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(baseId) { viewModel.loadMotoristas(baseId) }
    // Só conta como carregado depois de uma carga de verdade (isLoading nasce false)
    var viuCarregando by remember { mutableStateOf(false) }
    LaunchedEffect(isLoading) {
        if (isLoading) viuCarregando = true else if (viuCarregando) carregouUmaVez = true
    }
    LaunchedEffect(message, error) {
        val texto = error ?: message
        if (texto != null) {
            viewModel.clearMessages()
            snackbar.showSnackbar(texto)
        }
    }

    val qtdMotoristas = motoristas.count { it.papel == "motorista" }
    val qtdGestao = motoristas.size - qtdMotoristas

    val lista = remember(motoristas, busca, filtro) {
        val q = busca.trim().lowercase()
        val qDigitos = q.filter { it.isDigit() }
        motoristas
            .filter {
                when (filtro) {
                    FiltroEquipe.TODOS -> true
                    FiltroEquipe.MOTORISTAS -> it.papel == "motorista"
                    FiltroEquipe.GESTAO -> it.papel != "motorista"
                }
            }
            .filter {
                q.isEmpty() || it.nome.lowercase().contains(q) ||
                    (qDigitos.isNotEmpty() && it.telefone.contains(qDigitos))
            }
            .sortedBy { it.nome.lowercase() }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = "Equipe",
                subtitle = "${motoristas.size} pessoas na base",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = { navController.popBackStack() }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { mostrarNovo = true },
                containerColor = MeliBlue,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                text = { Text("Adicionar", fontWeight = FontWeight.SemiBold) },
                modifier = Modifier.navigationBarsPadding()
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
                    bottom = 96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CampoAcesso(
                                value = busca,
                                onValueChange = { busca = it },
                                label = "Buscar por nome ou telefone",
                                icone = Icons.Default.Search,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Search,
                                trailing = if (busca.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { busca = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Limpar busca", tint = TextGrayLightMode)
                                        }
                                    }
                                } else null
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                FiltroEquipe.entries.forEach { f ->
                                    val qtd = when (f) {
                                        FiltroEquipe.TODOS -> motoristas.size
                                        FiltroEquipe.MOTORISTAS -> qtdMotoristas
                                        FiltroEquipe.GESTAO -> qtdGestao
                                    }
                                    PilulaFiltro("${f.rotulo} ($qtd)", filtro == f) { filtro = f }
                                }
                            }
                        }
                    }
                }

                when {
                    motoristas.isEmpty() && (!carregouUmaVez || isLoading) -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MeliBlue)
                        }
                    }
                    lista.isEmpty() -> item {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (busca.isNotBlank()) "Ninguém encontrado com \"$busca\"."
                                else "Ninguém cadastrado aqui ainda. Toque em Adicionar.",
                                color = TextGrayLightMode,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    else -> items(lista, key = { it.id }) { pessoa ->
                        CartaoPessoa(
                            pessoa = pessoa,
                            souEu = pessoa.id == currentUserId,
                            onEditar = { editando = pessoa },
                            onExcluir = { excluindo = pessoa }
                        )
                    }
                }
            }
        }
    }

    if (mostrarNovo) {
        AddUserDialog(
            onDismiss = { mostrarNovo = false },
            onConfirm = { nome, telefone, pin, papel, modalidade ->
                viewModel.createMotorista(
                    baseId = baseId,
                    nome = nome,
                    telefone = telefone,
                    pin = pin,
                    papel = papel,
                    modalidade = if (papel == "admin") "" else modalidade,
                    criadoPor = currentUserId
                )
                mostrarNovo = false
            }
        )
    }

    editando?.let { pessoa ->
        EditUserDialog(
            motorista = pessoa,
            podeMudarFuncao = pessoa.id != currentUserId,
            onDismiss = { editando = null },
            onConfirm = { nome, telefone, modalidade, pin, funcao ->
                viewModel.updateMotorista(
                    motoristaId = pessoa.id,
                    baseId = baseId,
                    nome = nome,
                    telefone = telefone,
                    modalidade = modalidade,
                    pin = pin,
                    funcao = funcao
                )
                editando = null
            }
        )
    }

    excluindo?.let { pessoa ->
        AlertDialog(
            onDismissRequest = { excluindo = null },
            containerColor = Color.White,
            title = { Text("Remover ${pessoa.nome}?", color = TextBlack, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "${rotuloPapel(pessoa.papel)} sai da base e não consegue mais entrar no app. " +
                        "O histórico de escalas continua salvo.",
                    color = TextGrayLightMode
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeUser(pessoa.id, baseId)
                    excluindo = null
                }) { Text("Remover", color = StatusError, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { excluindo = null }) { Text("Cancelar", color = MeliBlue) }
            }
        )
    }
}

@Composable
private fun PilulaFiltro(texto: String, selecionado: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selecionado) MeliBlue else LightSurfaceVariant,
        contentColor = if (selecionado) Color.White else TextBlack
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selecionado) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun Selo(texto: String, cor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cor.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(texto, style = MaterialTheme.typography.labelSmall, color = cor, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CartaoPessoa(
    pessoa: AdminMotoristaCardData,
    souEu: Boolean,
    onEditar: () -> Unit,
    onExcluir: () -> Unit
) {
    val iniciais = pessoa.nome.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { p ->
        when {
            p.size >= 2 -> "${p.first().first()}${p.last().first()}"
            p.size == 1 -> p.first().take(1)
            else -> "?"
        }
    }.uppercase()
    val gestao = pessoa.papel != "motorista"

    AppCard(modifier = Modifier.fillMaxWidth(), onClick = onEditar) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (gestao) MeliBlue.copy(alpha = 0.12f) else MeliYellow),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    iniciais,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (gestao) MeliBlue else TextBlack
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        pessoa.nome,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (souEu) {
                        Spacer(Modifier.width(6.dp))
                        Text("(você)", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                    }
                }
                Text(telefoneLegivel(pessoa.telefone), style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                    if (gestao) Selo(rotuloPapel(pessoa.papel), MeliBlue)
                    if (pessoa.papel != "admin" && pessoa.modalidade.isNotBlank()) {
                        Selo(rotuloModalidade(pessoa.modalidade), modalidadeColor(pessoa.modalidade))
                    }
                }
            }
            if (!souEu) {
                IconButton(onClick = onExcluir) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remover ${pessoa.nome}", tint = TextGrayLightMode)
                }
            } else {
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextGrayLightMode)
            }
        }
    }
}

/** Escolha única em pílulas, em linhas de até [porLinha] opções */
@Composable
private fun EscolhaPilulas(
    titulo: String,
    opcoes: List<Pair<String, String>>,
    selecionada: String,
    onEscolher: (String) -> Unit,
    porLinha: Int = 3
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(titulo, style = MaterialTheme.typography.labelLarge, color = TextGrayLightMode)
        opcoes.chunked(porLinha).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                linha.forEach { (valor, rotulo) ->
                    val sel = valor.equals(selecionada, ignoreCase = true)
                    Surface(
                        onClick = { onEscolher(valor) },
                        shape = RoundedCornerShape(50),
                        color = if (sel) MeliBlue else LightSurfaceVariant,
                        contentColor = if (sel) Color.White else TextBlack,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            rotulo,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    }
                }
                repeat(porLinha - linha.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private val OPCOES_FUNCAO = listOf("motorista" to "Motorista", "auxiliar" to "Auxiliar", "admin" to "Admin")
private val OPCOES_MODALIDADE = listOf(
    "FROTA" to "Frota", "PASSEIO" to "Passeio", "DEDICADO" to "Dedicado", "UTILITARIO" to "Utilitário"
)

@Composable
fun AddUserDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, String) -> Unit
) {
    var nome by remember { mutableStateOf("") }
    var telefone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var papel by remember { mutableStateOf("motorista") }
    var modalidade by remember { mutableStateOf("FROTA") }

    val pronto = nome.isNotBlank() && telefoneValido(telefone) && pinValido(pin)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Adicionar à equipe", color = TextBlack, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CampoAcesso(value = nome, onValueChange = { nome = it }, label = "Nome", icone = Icons.Default.Person)
                CampoTelefone(value = telefone, onValueChange = { telefone = it })
                CampoPin(
                    value = pin,
                    onValueChange = { pin = it.take(8) },
                    label = "PIN (4 a 8 dígitos)"
                )
                EscolhaPilulas("Função", OPCOES_FUNCAO, papel, { papel = it })
                if (papel != "admin") {
                    EscolhaPilulas("Modalidade", OPCOES_MODALIDADE, modalidade, { modalidade = it }, porLinha = 2)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(nome.trim(), telefone, pin, papel, modalidade) },
                enabled = pronto
            ) { Text("Adicionar", color = if (pronto) MeliBlue else TextGrayLightMode, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextGrayLightMode) }
        }
    )
}

@Composable
fun EditUserDialog(
    motorista: AdminMotoristaCardData,
    podeMudarFuncao: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String?, String) -> Unit // nome, telefone, modalidade, pin (opcional), funcao
) {
    var nome by remember { mutableStateOf(motorista.nome) }
    var telefone by remember { mutableStateOf(motorista.telefone) }
    var modalidade by remember { mutableStateOf(motorista.modalidade.ifBlank { "FROTA" }) }
    var pin by remember { mutableStateOf("") }
    var funcao by remember { mutableStateOf(motorista.papel) }

    val pronto = nome.isNotBlank() && telefoneValido(telefone) && (pin.isEmpty() || pinValido(pin))

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Editar ${rotuloPapel(motorista.papel).lowercase()}", color = TextBlack, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CampoAcesso(value = nome, onValueChange = { nome = it }, label = "Nome", icone = Icons.Default.Person)
                CampoTelefone(value = telefone, onValueChange = { telefone = it })
                CampoPin(
                    value = pin,
                    onValueChange = { pin = it.take(8) },
                    label = "Novo PIN (deixe vazio para manter)"
                )
                if (podeMudarFuncao && motorista.papel != "superadmin") {
                    EscolhaPilulas("Função", OPCOES_FUNCAO, funcao, { funcao = it })
                }
                if (funcao != "admin") {
                    EscolhaPilulas("Modalidade", OPCOES_MODALIDADE, modalidade, { modalidade = it }, porLinha = 2)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(nome.trim(), telefone, modalidade, pin.ifBlank { null }, funcao) },
                enabled = pronto
            ) { Text("Salvar", color = if (pronto) MeliBlue else TextGrayLightMode, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextGrayLightMode) }
        }
    )
}
