package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.models.Base
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.TransportadoraCardSkeleton
import com.controleescalas.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * Lista de transportadoras do Super Admin: resumo no topo, pendentes com
 * Aprovar/Rejeitar e ativas com atalho para entrar.
 * Os dados vêm de uma única leitura da coleção de bases (sem varrer motoristas).
 */
@Composable
fun SuperAdminTransportadorasScreen(
    bases: List<Base>,
    carregando: Boolean,
    processando: String?,
    onAtualizar: () -> Unit,
    onEntrar: (String) -> Unit,
    onVerDetalhes: (String) -> Unit,
    onAprovar: (Base) -> Unit,
    onRejeitar: (Base) -> Unit,
    espacoInferior: androidx.compose.ui.unit.Dp = 0.dp
) {
    var busca by remember { mutableStateOf("") }
    var paraRejeitar by remember { mutableStateOf<Base?>(null) }

    val pendentes = remember(bases) {
        bases.filter { it.statusAprovacao == "pendente" }.sortedByDescending { it.criadoEm }
    }
    val ativas = remember(bases) {
        bases.filter { it.statusAprovacao == "ativa" }.sortedBy { it.nome.lowercase() }
    }
    val ativasFiltradas = remember(ativas, busca) {
        val termo = busca.trim().lowercase()
        if (termo.isEmpty()) ativas
        else ativas.filter { it.nome.lowercase().contains(termo) || it.transportadora.lowercase().contains(termo) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + espacoInferior),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "resumo") {
            CartaoResumo(
                ativas = ativas.size,
                pendentes = pendentes.size,
                carregando = carregando,
                onAtualizar = onAtualizar
            )
        }

        if (carregando && bases.isEmpty()) {
            items(3) { TransportadoraCardSkeleton() }
            return@LazyColumn
        }

        if (pendentes.isNotEmpty()) {
            item(key = "titulo_pendentes") {
                TituloSecao("Aguardando aprovação", pendentes.size, StatusAmber)
            }
            items(pendentes, key = { "p_" + it.id }) { base ->
                CartaoPendente(
                    base = base,
                    ocupado = processando == base.id,
                    bloqueado = processando != null,
                    onAbrir = { onVerDetalhes(base.id) },
                    onAprovar = { onAprovar(base) },
                    onRejeitar = { paraRejeitar = base }
                )
            }
        }

        item(key = "titulo_ativas") {
            TituloSecao("Transportadoras ativas", ativas.size, MeliBlue)
        }

        if (ativas.size > 5) {
            item(key = "busca") {
                OutlinedTextField(
                    value = busca,
                    onValueChange = { busca = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar por nome", color = TextGrayLightMode) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextGrayLightMode) },
                    trailingIcon = {
                        if (busca.isNotEmpty()) {
                            IconButton(onClick = { busca = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpar busca", tint = TextGrayLightMode)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedTextColor = TextBlack,
                        unfocusedTextColor = TextBlack,
                        focusedBorderColor = MeliBlue,
                        unfocusedBorderColor = CardBorderLight
                    )
                )
            }
        }

        if (ativasFiltradas.isEmpty()) {
            item(key = "vazio") {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (busca.isNotBlank()) "Nenhuma transportadora com esse nome."
                        else "Nenhuma transportadora ativa ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGrayLightMode
                    )
                }
            }
        } else {
            item(key = "lista_ativas") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ativasFiltradas.forEachIndexed { i, base ->
                            if (i > 0) HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(start = 72.dp))
                            LinhaAtiva(
                                base = base,
                                onAbrir = { onVerDetalhes(base.id) },
                                onEntrar = { onEntrar(base.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    paraRejeitar?.let { base ->
        ConfirmarRejeicaoDialog(
            nome = base.nome,
            onConfirmar = {
                paraRejeitar = null
                onRejeitar(base)
            },
            onCancelar = { paraRejeitar = null }
        )
    }
}

@Composable
private fun CartaoResumo(ativas: Int, pendentes: Int, carregando: Boolean, onAtualizar: () -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Transportadoras",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextBlack
                    )
                    Text(
                        if (pendentes > 0) "Há cadastros esperando sua aprovação."
                        else "Tudo em dia por aqui.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGrayLightMode
                    )
                }
                if (carregando) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = MeliBlue)
                } else {
                    IconButton(onClick = onAtualizar) {
                        Icon(Icons.Default.Refresh, contentDescription = "Atualizar", tint = MeliBlue)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumeroResumo("Ativas", ativas, MeliBlue, Modifier.weight(1f))
                NumeroResumo("Pendentes", pendentes, if (pendentes > 0) StatusAmber else TextGrayLightMode, Modifier.weight(1f))
                NumeroResumo("Total", ativas + pendentes, TextBlack, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NumeroResumo(rotulo: String, valor: Int, cor: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LightSurfaceVariant)
            .padding(vertical = 10.dp, horizontal = 12.dp)
    ) {
        Text(
            valor.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = cor
        )
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
    }
}

@Composable
private fun TituloSecao(titulo: String, quantidade: Int, cor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    ) {
        Text(
            titulo,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = TextGrayLightMode
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(cor.copy(alpha = 0.12f))
                .padding(horizontal = 8.dp, vertical = 1.dp)
        ) {
            Text(
                quantidade.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = cor
            )
        }
    }
}

@Composable
private fun CartaoPendente(
    base: Base,
    ocupado: Boolean,
    bloqueado: Boolean,
    onAbrir: () -> Unit,
    onAprovar: () -> Unit,
    onRejeitar: () -> Unit
) {
    val criadaEm = remember(base.criadoEm) {
        SimpleDateFormat("dd/MM 'às' HH:mm", Locale("pt", "BR")).format(Date(base.criadoEm))
    }
    AppCard(modifier = Modifier.fillMaxWidth(), onClick = onAbrir) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarBase(base.nome, StatusAmber.copy(alpha = 0.18f))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        base.nome,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextBlack,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        base.transportadora,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Cadastrada em $criadaEm",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onRejeitar,
                    enabled = !bloqueado,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                ) { Text("Rejeitar", fontWeight = FontWeight.SemiBold) }
                Button(
                    onClick = onAprovar,
                    enabled = !bloqueado,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MeliBlue, contentColor = Color.White)
                ) {
                    if (ocupado) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Aprovar", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LinhaAtiva(base: Base, onAbrir: () -> Unit, onEntrar: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAbrir)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        AvatarBase(base.nome, MeliYellow)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                base.nome,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = TextBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                base.transportadora,
                style = MaterialTheme.typography.bodySmall,
                color = TextGrayLightMode,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(MeliBlue.copy(alpha = 0.10f))
                .clickable(onClick = onEntrar)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                "Entrar",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MeliBlue
            )
        }
    }
}

@Composable
internal fun AvatarBase(nome: String, fundo: Color) {
    val inicial = nome.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(fundo),
        contentAlignment = Alignment.Center
    ) {
        Text(inicial, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextBlack)
    }
}

@Composable
internal fun ConfirmarRejeicaoDialog(nome: String, onConfirmar: () -> Unit, onCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Rejeitar $nome?") },
        text = {
            Text("O cadastro e tudo o que já foi criado nessa base serão apagados. Não dá para desfazer.")
        },
        confirmButton = {
            TextButton(onClick = onConfirmar) {
                Text("Rejeitar", color = StatusError, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar", color = MeliBlue) }
        },
        containerColor = Color.White
    )
}
