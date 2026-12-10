package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.FirebaseManager
import com.controleescalas.app.data.ServidorAuth
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.CampoPin
import com.controleescalas.app.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Conta do Super Admin: perfil, troca de PIN, atualização do app e sair.
 * O perfil vem de 1 leitura direta (a base da conta sai do login), sem varrer bases.
 */
@Composable
fun SuperAdminContaScreen(
    superAdminId: String,
    onLogout: () -> Unit,
    espacoInferior: Dp = 0.dp
) {
    var nome by remember { mutableStateOf<String?>(null) }
    var telefone by remember { mutableStateOf<String?>(null) }
    var trocarPin by remember { mutableStateOf(false) }
    var confirmarSaida by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(superAdminId) {
        try {
            val baseId = ServidorAuth.baseDaConta(superAdminId) ?: return@LaunchedEffect
            val doc = FirebaseManager.firestore.collection("bases").document(baseId)
                .collection("motoristas").document(superAdminId).get().await()
            nome = doc.getString("nome")
            telefone = doc.getString("telefone")
        } catch (e: Exception) {
            println("⚠️ Conta do super admin: perfil indisponível: ${e.message}")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + espacoInferior),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CartaoPerfilSuperAdmin(nome, telefone)

            GrupoConta("Segurança") {
                LinhaConta(Icons.Default.Lock, "Trocar meu PIN", "Use um PIN que só você sabe") { trocarPin = true }
            }

            GrupoConta("Aplicativo") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Versão ${com.controleescalas.app.BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextBlack
                    )
                    com.controleescalas.app.ui.components.BotaoBuscarAtualizacao()
                }
            }

            AppCard(modifier = Modifier.fillMaxWidth(), onClick = { confirmarSaida = true }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = StatusError, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Text("Sair da conta", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = StatusError)
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = espacoInferior)
        )
    }

    if (trocarPin) {
        TrocarPinDialog(
            superAdminId = superAdminId,
            onFechar = { trocarPin = false },
            onSucesso = {
                trocarPin = false
                scope.launch { snackbar.showSnackbar("PIN alterado. Use o novo PIN na próxima entrada.") }
            }
        )
    }

    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair da conta?") },
            text = { Text("Você vai precisar do PIN para entrar de novo.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarSaida = false
                    onLogout()
                }) { Text("Sair", color = StatusError, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSaida = false }) { Text("Cancelar", color = MeliBlue) }
            },
            containerColor = Color.White
        )
    }
}

@Composable
private fun CartaoPerfilSuperAdmin(nome: String?, telefone: String?) {
    val nomeExibido = nome?.takeIf { it.isNotBlank() } ?: "Super Admin"
    val iniciais = nomeExibido.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { p ->
        if (p.size >= 2) "${p.first().first()}${p.last().first()}" else p.firstOrNull()?.take(1) ?: "S"
    }.uppercase()

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(MeliYellow),
                contentAlignment = Alignment.Center
            ) {
                Text(iniciais, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextBlack)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    nomeExibido,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!telefone.isNullOrBlank()) {
                    Text(telefone, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MeliBlue.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text("Super Admin", style = MaterialTheme.typography.labelMedium, color = MeliBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun GrupoConta(titulo: String, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            titulo,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = TextGrayLightMode,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) { Column(content = conteudo) }
    }
}

@Composable
private fun LinhaConta(icone: androidx.compose.ui.graphics.vector.ImageVector, titulo: String, subtitulo: String?, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(LightSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icone, contentDescription = null, tint = MeliBlue, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge, color = TextBlack)
            if (subtitulo != null) Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = TextGrayLightMode, modifier = Modifier.size(22.dp))
    }
}

/** Troca de PIN conferida no servidor (o PIN atual é verificado lá) */
@Composable
private fun TrocarPinDialog(superAdminId: String, onFechar: () -> Unit, onSucesso: () -> Unit) {
    var atual by remember { mutableStateOf("") }
    var novo by remember { mutableStateOf("") }
    var confirmar by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var enviando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun salvar() {
        erro = when {
            atual.isBlank() -> "Digite o PIN atual."
            novo.length !in 4..8 -> "O novo PIN precisa ter de 4 a 8 números."
            novo != confirmar -> "A confirmação não bate com o novo PIN."
            novo == atual -> "O novo PIN precisa ser diferente do atual."
            else -> null
        }
        if (erro != null) return
        scope.launch {
            enviando = true
            try {
                val baseId = ServidorAuth.baseDaConta(superAdminId)
                if (baseId == null) {
                    erro = "Sua sessão expirou. Saia e entre de novo para trocar o PIN."
                    return@launch
                }
                val resposta = ServidorAuth.trocarMeuPin(baseId, atual, novo)
                if (resposta.ok) onSucesso() else erro = resposta.erro ?: "Não deu para trocar o PIN."
            } catch (e: Exception) {
                erro = "Não deu para trocar o PIN. Confira a internet."
            } finally {
                enviando = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!enviando) onFechar() },
        title = { Text("Trocar meu PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CampoPin(value = atual, onValueChange = { atual = it; erro = null }, label = "PIN atual", tamanho = null, enabled = !enviando)
                CampoPin(value = novo, onValueChange = { novo = it; erro = null }, label = "Novo PIN", tamanho = null, enabled = !enviando)
                CampoPin(
                    value = confirmar,
                    onValueChange = { confirmar = it; erro = null },
                    label = "Repita o novo PIN",
                    tamanho = null,
                    enabled = !enviando,
                    onDone = { salvar() }
                )
                erro?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = StatusError, textAlign = TextAlign.Start)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { salvar() }, enabled = !enviando) {
                if (enviando) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MeliBlue)
                else Text("Salvar", color = MeliBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onFechar, enabled = !enviando) { Text("Cancelar", color = TextGrayLightMode) }
        },
        containerColor = Color.White
    )
}
