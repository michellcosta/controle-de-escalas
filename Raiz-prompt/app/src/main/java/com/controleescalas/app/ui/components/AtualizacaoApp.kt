package com.controleescalas.app.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.controleescalas.app.data.AppUpdateChecker
import com.controleescalas.app.data.AtualizacaoRemota
import com.controleescalas.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Aviso "Nova versão disponível": mostra as novidades, baixa o APK da
 * release do GitHub (com barra de progresso) e abre o instalador.
 *
 * Portado do MainActivity para ser reutilizado em dois lugares: o aviso
 * automático de abertura e o botão manual "Buscar atualização" (Sobre o App /
 * Configurações).
 */
@Composable
fun DialogAtualizacao(
    nova: AtualizacaoRemota,
    versaoInstaladaNome: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val escopo = rememberCoroutineScope()
    var baixandoAtualizacao by remember { mutableStateOf(false) }
    var progressoAtualizacao by remember { mutableIntStateOf(0) }
    var erroAtualizacao by remember { mutableStateOf<String?>(null) }
    var precisaPermissao by remember { mutableStateOf(false) }

    fun iniciarDownload() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            // Android pede licença para instalar apps fora da loja
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )
            precisaPermissao = true
            return
        }
        precisaPermissao = false
        baixandoAtualizacao = true
        progressoAtualizacao = 0
        erroAtualizacao = null
        escopo.launch {
            val arquivo = AppUpdateChecker.baixar(
                context,
                nova.apkUrl,
                onProgress = { pct -> progressoAtualizacao = pct },
                sha256Esperado = nova.sha256.takeIf { it.isNotBlank() }
            )
            baixandoAtualizacao = false
            if (arquivo == null) {
                erroAtualizacao = if (nova.sha256.isNotBlank()) {
                    "O arquivo baixado não passou na verificação. Tente de novo."
                } else {
                    "Não deu para baixar a atualização. Confira a internet e tente de novo."
                }
            } else {
                AppUpdateChecker.abrirInstalador(context, arquivo)
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!baixandoAtualizacao) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !baixandoAtualizacao,
            dismissOnClickOutside = !baixandoAtualizacao,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = LightBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .heightIn(max = 620.dp)
        ) {
            Column {
                // Cabeçalho amarelo, como o topo das telas
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MeliYellow)
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SystemUpdate, null, tint = MeliBlue, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Nova versão disponível",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextBlack,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Versão ${nova.versaoNome} · você tem a $versaoInstaladaNome",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextBlack.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (nova.novidades.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(12.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "O que mudou",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextBlack
                                )
                                nova.novidades.forEach { item ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(
                                            Icons.Default.CheckCircle, null,
                                            tint = StatusSuccess,
                                            modifier = Modifier.padding(top = 1.dp).size(18.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(item, style = MaterialTheme.typography.bodyMedium, color = TextBlack)
                                    }
                                }
                            }
                        }
                    }

                    if (baixandoAtualizacao) {
                        Surface(shape = RoundedCornerShape(12.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Baixando",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextBlack,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "$progressoAtualizacao%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MeliBlue
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progressoAtualizacao / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = MeliBlue,
                                    trackColor = LightSurfaceVariant
                                )
                                Text(
                                    "Não feche o app. O instalador abre sozinho no fim.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextGrayLightMode
                                )
                            }
                        }
                    }

                    if (precisaPermissao && !baixandoAtualizacao) {
                        Text(
                            "Ative \"Permitir desta fonte\" na tela que abriu, volte aqui e toque em Atualizar agora.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextGrayLightMode
                        )
                    }

                    erroAtualizacao?.let { erro ->
                        Text(erro, style = MaterialTheme.typography.bodySmall, color = StatusError)
                    }
                }

                if (!baixandoAtualizacao) {
                    Column(
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BotaoPrincipal(
                            texto = if (erroAtualizacao != null) "Tentar de novo" else "Atualizar agora",
                            onClick = { iniciarDownload() },
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                            Text("Agora não", color = TextGrayLightMode)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Botão "Buscar atualização" para Configurações / Sobre o App.
 *
 * Verifica o versao.json no GitHub sob demanda:
 * - versão nova disponível → abre [DialogAtualizacao] (download + instalação);
 * - já atualizado → confirma com a versão instalada;
 * - falha de rede → mensagem de erro.
 */
@Composable
fun BotaoBuscarAtualizacao(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val escopo = rememberCoroutineScope()
    var verificando by remember { mutableStateOf(false) }
    var mensagem by remember { mutableStateOf<String?>(null) }
    var atualizacaoEncontrada by remember { mutableStateOf<AtualizacaoRemota?>(null) }
    val versaoInstaladaNome = remember { AppUpdateChecker.versaoNomeInstalada(context) }

    Column(modifier = modifier) {
        BotaoSecundario(
            texto = if (verificando) "Verificando…" else "Buscar atualização",
            icone = if (verificando) null else Icons.Default.SystemUpdate,
            enabled = !verificando,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                verificando = true
                mensagem = null
                escopo.launch {
                    val remota = AppUpdateChecker.buscar()
                    verificando = false
                    when {
                        remota == null -> {
                            mensagem = "Não deu para verificar. Confira a internet."
                        }
                        remota.versaoCodigo > AppUpdateChecker.versaoInstalada(context) -> {
                            atualizacaoEncontrada = remota
                        }
                        else -> {
                            mensagem = "Você já está na versão mais nova ($versaoInstaladaNome)"
                        }
                    }
                }
            }
        )

        mensagem?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(
                msg,
                style = MaterialTheme.typography.bodySmall,
                color = if (msg.startsWith("Não")) StatusError else TextGrayLightMode,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    atualizacaoEncontrada?.let { nova ->
        DialogAtualizacao(
            nova = nova,
            versaoInstaladaNome = versaoInstaladaNome,
            onDismiss = { atualizacaoEncontrada = null }
        )
    }
}
