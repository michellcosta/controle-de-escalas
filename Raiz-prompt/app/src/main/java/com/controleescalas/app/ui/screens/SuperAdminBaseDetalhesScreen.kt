package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.FirebaseManager
import com.controleescalas.app.data.models.Base
import com.controleescalas.app.ui.components.AppButton
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.CampoAcesso
import com.controleescalas.app.ui.theme.*
import com.google.firebase.firestore.AggregateSource
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

/**
 * Detalhes de uma transportadora. As ações (aprovar, rejeitar, excluir, editar)
 * chegam por callback e passam pelo mesmo ViewModel da lista.
 * Os números usam contagem no servidor: 1 leitura cada, sem baixar os documentos.
 */
@Composable
fun SuperAdminBaseDetalhesScreen(
    base: Base,
    processando: Boolean,
    onEntrar: () -> Unit,
    onAprovar: () -> Unit,
    onRejeitar: () -> Unit,
    onExcluir: () -> Unit,
    onEditar: (nome: String, transportadora: String) -> Unit,
    espacoInferior: Dp = 0.dp
) {
    var motoristas by remember(base.id) { mutableStateOf<Long?>(null) }
    var admins by remember(base.id) { mutableStateOf<Long?>(null) }
    var editar by remember { mutableStateOf(false) }
    var confirmarRejeicao by remember { mutableStateOf(false) }
    var confirmarExclusao by remember { mutableStateOf(false) }

    val pendente = base.statusAprovacao == "pendente"

    LaunchedEffect(base.id) {
        try {
            val equipe = FirebaseManager.firestore.collection("bases").document(base.id)
                .collection("motoristas").whereEqualTo("ativo", true)
            motoristas = equipe.whereEqualTo("papel", "motorista").count().get(AggregateSource.SERVER).await().count
            admins = equipe.whereIn("papel", listOf("admin", "auxiliar")).count().get(AggregateSource.SERVER).await().count
        } catch (e: Exception) {
            println("⚠️ Detalhes da base: contagem indisponível: ${e.message}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + espacoInferior),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Cabeçalho
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarBase(base.nome, if (pendente) StatusAmber.copy(alpha = 0.18f) else MeliYellow)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            base.nome,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextBlack,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(base.transportadora, style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode)
                    }
                    Selo(
                        if (pendente) "Pendente" else "Ativa",
                        if (pendente) StatusAmber else NeonGreen
                    )
                }
                Text(
                    "Cadastrada em " + SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR")).format(Date(base.criadoEm)),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Contagem("Motoristas", motoristas, Modifier.weight(1f))
                    Contagem("Admins e auxiliares", admins, Modifier.weight(1f))
                }
            }
        }

        if (pendente) {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Aprovação", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack)
                    Text(
                        "Ao aprovar, o administrador já consegue entrar e cadastrar os motoristas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGrayLightMode
                    )
                    AppButton(
                        text = "Aprovar transportadora",
                        onClick = onAprovar,
                        isLoading = processando,
                        enabled = !processando,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { confirmarRejeicao = true },
                        enabled = !processando,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                    ) { Text("Rejeitar", fontWeight = FontWeight.SemiBold) }
                }
            }
        } else {
            AppButton(
                text = "Entrar como administrador",
                onClick = onEntrar,
                icon = Icons.AutoMirrored.Filled.Login,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                LinhaAcao(Icons.Default.Edit, "Editar nome", TextBlack, MeliBlue, enabled = !processando) { editar = true }
                if (!pendente) {
                    HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(start = 70.dp))
                    LinhaAcao(Icons.Default.DeleteOutline, "Excluir transportadora", StatusError, StatusError, enabled = !processando) {
                        confirmarExclusao = true
                    }
                }
            }
        }
    }

    if (editar) {
        EditarBaseDialog(
            base = base,
            onCancelar = { editar = false },
            onSalvar = { nome, transportadora ->
                editar = false
                onEditar(nome, transportadora)
            }
        )
    }

    if (confirmarRejeicao) {
        ConfirmarRejeicaoDialog(
            nome = base.nome,
            onConfirmar = {
                confirmarRejeicao = false
                onRejeitar()
            },
            onCancelar = { confirmarRejeicao = false }
        )
    }

    if (confirmarExclusao) {
        AlertDialog(
            onDismissRequest = { confirmarExclusao = false },
            title = { Text("Excluir ${base.nome}?") },
            text = {
                Text("A base, os motoristas, as escalas e o histórico dela serão apagados. Ninguém dessa base conseguirá entrar de novo. Não dá para desfazer.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarExclusao = false
                    onExcluir()
                }) { Text("Excluir", color = StatusError, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarExclusao = false }) { Text("Cancelar", color = MeliBlue) }
            },
            containerColor = Color.White
        )
    }
}

@Composable
private fun Selo(texto: String, cor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(cor.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(texto, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = cor)
    }
}

@Composable
private fun Contagem(rotulo: String, valor: Long?, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LightSurfaceVariant)
            .padding(vertical = 10.dp, horizontal = 12.dp)
    ) {
        Text(
            valor?.toString() ?: "–",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextBlack
        )
        Text(rotulo, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LinhaAcao(
    icone: ImageVector,
    titulo: String,
    corTexto: Color,
    corIcone: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(50)).background(LightSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icone, contentDescription = null, tint = corIcone, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(titulo, style = MaterialTheme.typography.bodyLarge, color = corTexto, modifier = Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextGrayLightMode, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun EditarBaseDialog(base: Base, onCancelar: () -> Unit, onSalvar: (String, String) -> Unit) {
    var nome by remember { mutableStateOf(base.nome) }
    var transportadora by remember { mutableStateOf(base.transportadora) }
    val valido = nome.isNotBlank() && transportadora.isNotBlank()

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Editar nome") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CampoAcesso(
                    value = transportadora,
                    onValueChange = { transportadora = it },
                    label = "Nome da transportadora",
                    icone = Icons.Default.Business
                )
                CampoAcesso(
                    value = nome,
                    onValueChange = { nome = it },
                    label = "Nome da base",
                    icone = Icons.Default.Place
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSalvar(nome.trim(), transportadora.trim()) }, enabled = valido) {
                Text("Salvar", color = if (valido) MeliBlue else TextGrayLightMode, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar) { Text("Cancelar", color = TextGrayLightMode) }
        },
        containerColor = Color.White
    )
}
