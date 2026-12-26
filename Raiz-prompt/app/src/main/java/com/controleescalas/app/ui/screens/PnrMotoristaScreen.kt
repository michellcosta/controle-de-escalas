package com.controleescalas.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.models.DecisaoPnr
import com.controleescalas.app.data.models.DevolucaoDoPacote
import com.controleescalas.app.data.models.Pnr
import com.controleescalas.app.data.models.emReais
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.PnrViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun qtdPnrs(n: Int) = if (n == 1) "1 PNR" else "$n PNRs"

internal fun quando(ms: Long?): String =
    ms?.let { SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date(it)) }.orEmpty()

/** "Falta confirmar 2 PNRs" ou "Você está ciente de todos" */
private fun resumoCiencia(pnrs: List<Pnr>): String {
    val pendentes = pnrs.count { it.faltaCiente }
    return if (pendentes == 0) "Você está ciente de todos" else "Falta confirmar ${qtdPnrs(pendentes)}"
}

/** Total e lista dos PNRs do motorista; cada um abre nos próprios dados */
@Composable
fun PnrMotoristaScreen(
    baseId: String,
    motoristaId: String,
    viewModel: PnrViewModel,
    onAbrir: (String) -> Unit,
    onVoltar: () -> Unit
) {
    // Já vem ouvindo da tela inicial; aqui só religa se a escuta caiu
    LaunchedEffect(baseId, motoristaId) { viewModel.observarMotorista(baseId, motoristaId) }
    val pnrs by viewModel.pnrs.collectAsState()
    val falhou by viewModel.falhou.collectAsState()

    TelaPnr("PNR", "Paguei e não recebi", viewModel, onVoltar) {
        val lista = pnrs
        when {
            falhou -> AvisoVazio("Não deu para carregar", "Confira a internet, volte e abra de novo.")
            lista == null -> Carregando()
            lista.isEmpty() -> AvisoVazio("Nenhum PNR", "Se um cliente reclamar de um pacote seu, o caso aparece aqui.")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = bordasPnr(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item { TotalPnrCard(lista) }
                // Os que faltam confirmar primeiro; anulados no fim
                items(lista.sortedWith(compareBy({ it.anulado }, { it.visto })), key = { it.id }) { pnr ->
                    AppCard(modifier = Modifier.fillMaxWidth(), onClick = { onAbrir(pnr.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(pnr.clienteNome, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack)
                                Text(emReais(pnr.valorCentavos), style = MaterialTheme.typography.bodyLarge, color = TextBlack)
                                Text(quando(pnr.criadoEm), style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                            }
                            val (rotulo, cor) = when {
                                pnr.anulado -> "Anulado" to TextGrayLightMode
                                pnr.faltaCiente -> "Confirmar" to StatusError
                                pnr.decisao == DecisaoPnr.DESCONTO -> "Desconto" to StatusError
                                else -> "Ciente" to StatusSuccess
                            }
                            Text(rotulo, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = cor)
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MeliBlue)
                        }
                    }
                }
            }
        }
    }
}

/** Dados de um PNR, com os contatos do cliente e "Estou ciente" */
@Composable
fun PnrDetalheScreen(baseId: String, pnrId: String, viewModel: PnrViewModel, onVoltar: () -> Unit) {
    val pnrs by viewModel.pnrs.collectAsState()
    val confirmando by viewModel.confirmando.collectAsState()

    TelaPnr("Dados do PNR", "Fale com o cliente para resolver", viewModel, onVoltar) {
        val pnr = pnrs?.find { it.id == pnrId }
        when {
            pnrs == null -> Carregando()
            pnr == null -> AvisoVazio("PNR não encontrado", "Ele pode ter sido excluído pelo admin.")
            else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bordasPnr()) {
                item {
                    CartaoPnr(pnr) {
                        if (pnr.faltaCiente) {
                            BotaoPrincipal(
                                texto = "Estou ciente",
                                onClick = { viewModel.marcarCiente(baseId, pnr.id) },
                                enabled = pnr.id !in confirmando,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Quantidade e valor dos PNRs, sem os anulados. Com onClick, é o card da tela inicial. */
@Composable
fun TotalPnrCard(pnrs: List<Pnr>, onClick: (() -> Unit)? = null) {
    val ativos = pnrs.filterNot { it.anulado }
    val desconto = ativos.filter { it.decisao == DecisaoPnr.DESCONTO }.sumOf { it.valorCentavos }
    val pendente = ativos.any { it.faltaCiente }
    AppCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Total de PNRs", style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode)
                Text(
                    "${qtdPnrs(ativos.size)} · ${emReais(ativos.sumOf { it.valorCentavos })}",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextBlack
                )
                if (desconto > 0) {
                    Text("Vai para desconto: ${emReais(desconto)}", style = MaterialTheme.typography.bodyMedium, color = TextBlack)
                }
                if (ativos.isNotEmpty()) Text(
                    resumoCiencia(ativos),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (pendente) StatusError else StatusSuccess
                )
            }
            if (onClick != null) Icon(Icons.Default.ChevronRight, contentDescription = "Ver PNRs", tint = MeliBlue)
        }
    }
}

// ==== Partes usadas também pelo admin ====

@Composable
internal fun TelaPnr(
    titulo: String,
    subtitulo: String,
    viewModel: PnrViewModel,
    onVoltar: () -> Unit,
    rodape: @Composable () -> Unit = {},
    conteudo: @Composable () -> Unit
) {
    val mensagem by viewModel.mensagem.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensagem) {
        mensagem?.let {
            snackbar.showSnackbar(it, duration = SnackbarDuration.Long)
            viewModel.limparMensagem()
        }
    }
    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = Color.Transparent,
        topBar = {
            AppTopBar(
                title = titulo,
                subtitle = subtitulo,
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onVoltar
            )
        },
        bottomBar = rodape,
        snackbarHost = {
            SnackbarHost(snackbar) { Snackbar(snackbarData = it, containerColor = TextBlack, contentColor = Color.White) }
        }
    ) { padding ->
        PremiumBackground(modifier = Modifier.fillMaxSize().padding(padding), faixaAmarela = true) { conteudo() }
    }
}

@Composable
internal fun bordasPnr() = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp)

@Composable
internal fun Carregando() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MeliBlue) }
}

@Composable
internal fun AvisoVazio(titulo: String, texto: String) {
    AppCard(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack)
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun CartaoPnr(pnr: Pnr, acoes: @Composable ColumnScope.() -> Unit) {
    val context = LocalContext.current
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    emReais(pnr.valorCentavos),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextBlack,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (pnr.decisao) {
                        DecisaoPnr.ANULADO -> EtiquetaPnr("Anulado", TextGrayLightMode)
                        DecisaoPnr.DESCONTO -> EtiquetaPnr("Desconto", StatusError)
                        null -> {}
                    }
                    if (pnr.visto) EtiquetaPnr("Visto", StatusSuccess)
                    else if (!pnr.anulado) EtiquetaPnr("Enviado", MeliBlue)
                }
            }
            pnr.devolucao?.let { AvisoDevolucao(it) }
            if (pnr.codigoPacote.isNotBlank()) DadoPnr("Código do pacote", pnr.codigoPacote)
            DadoPnr("Cliente", pnr.clienteNome)
            DadoPnr("Contato", telefoneLegivel(pnr.clienteContato))
            DadoPnr("Endereço", pnr.clienteEndereco)
            Text(
                "Enviado em ${quando(pnr.criadoEm)}" + if (pnr.visto) "\nCiente em ${quando(pnr.cienteEm)}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = TextGrayLightMode
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BotaoSecundario("WhatsApp", {
                    context.abrir(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${comPais(pnr.clienteContato)}")))
                }, Modifier.weight(1f), Icons.AutoMirrored.Filled.Chat)
                BotaoSecundario("Ligar", {
                    context.abrir(Intent(Intent.ACTION_DIAL, Uri.parse("tel:+${comPais(pnr.clienteContato)}")))
                }, Modifier.weight(1f), Icons.Default.Call)
            }
            BotaoSecundario("Ver no mapa", {
                context.abrir(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(pnr.clienteEndereco)}")))
            }, Modifier.fillMaxWidth(), Icons.Default.Map)
            acoes()
        }
    }
}

@Composable
private fun EtiquetaPnr(texto: String, cor: Color) {
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = cor,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cor.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
internal fun AvisoDevolucao(d: DevolucaoDoPacote) {
    Text(
        "Este pacote tem devolução registrada por ${d.motoristaNome.ifBlank { "um motorista" }}" +
            (if (d.data.isNotBlank()) " em ${d.data} às ${d.hora}" else "") + ".",
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = TextBlack,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MeliYellow.copy(alpha = 0.35f))
            .padding(12.dp)
    )
}

@Composable
internal fun DadoPnr(rotulo: String, valor: String) {
    Column {
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
        Text(valor.ifBlank { "Não informado" }, style = MaterialTheme.typography.bodyLarge, color = TextBlack)
    }
}

/** wa.me exige o código do país */
private fun comPais(contato: String) = if (contato.length <= 11) "55$contato" else contato

private fun Context.abrir(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(this, "Nenhum aplicativo encontrado para abrir", Toast.LENGTH_SHORT).show()
    }
}
