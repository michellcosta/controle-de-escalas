package com.controleescalas.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.FirebaseManager
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Aba "Mais" do administrador, no mesmo estilo do Perfil do motorista:
 * cartão de perfil no topo e grupos de opções.
 */
@Composable
fun AdminPanelScreen(
    baseId: String,
    userId: String = "",
    userRole: String = "",
    onEscalaClick: () -> Unit = {},
    onLocationConfigClick: () -> Unit,
    onUserManagementClick: () -> Unit,
    onQuinzenaClick: () -> Unit,
    onDevolucaoClick: () -> Unit,
    onPlanosClick: () -> Unit = {},
    showPlanosButton: Boolean = false,
    onFeedbackClick: () -> Unit = {},
    onPnrClick: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    var showSobreApp by remember { mutableStateOf(false) }
    var showAjuda by remember { mutableStateOf(false) }
    var showTermos by remember { mutableStateOf(false) }
    var showNotificationSettings by remember { mutableStateOf(false) }
    var showTurnosDialog by remember { mutableStateOf(false) }
    var confirmarSaida by remember { mutableStateOf(false) }

    // Turnos cadastrados da base (dirigem Operação e Disponibilidade)
    val escopo = rememberCoroutineScope()
    val configRepository = remember { com.controleescalas.app.data.repositories.ConfigRepository() }
    var turnosDaBase by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(baseId) {
        turnosDaBase = configRepository.getTurnosBase(baseId)
    }

    // Perfil: 2 leituras diretas (base e o próprio usuário)
    var nome by remember { mutableStateOf<String?>(null) }
    var nomeBase by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(baseId, userId) {
        if (baseId.isBlank()) return@LaunchedEffect
        try {
            val fs = FirebaseManager.firestore
            nomeBase = fs.collection("bases").document(baseId).get().await().getString("nome")
            if (userId.isNotBlank()) {
                nome = fs.collection("bases").document(baseId).collection("motoristas")
                    .document(userId).get().await().getString("nome")
            }
        } catch (e: Exception) {
            println("⚠️ AdminPanel: perfil indisponível: ${e.message}")
        }
    }

    val selo = when (userRole) {
        "auxiliar" -> "Auxiliar"
        "superadmin" -> "Super Admin"
        else -> "Administrador"
    }
    val resumoTurnos = when (turnosDaBase.size) {
        0 -> "Nenhum turno cadastrado"
        else -> turnosDaBase.joinToString(" · ")
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = { AppTopBar(title = "Mais") }
    ) { paddingValues ->
        PremiumBackground(
            modifier = Modifier.fillMaxSize().padding(top = paddingValues.calculateTopPadding()),
            faixaAmarela = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp, top = 16.dp, end = 16.dp,
                        bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CartaoPerfil(
                    nome = nome?.takeIf { it.isNotBlank() } ?: selo,
                    selo = selo,
                    detalhe = nomeBase?.let { "Base $it" }
                )

                GrupoOpcoes(titulo = "Minha base") {
                    LinhaOpcao(Icons.Default.Groups, "Equipe e motoristas", "Cadastrar, editar e trocar PIN", onUserManagementClick)
                    DivisoriaOpcao()
                    LinhaOpcao(Icons.Default.Schedule, "Turnos da base", resumoTurnos, { showTurnosDialog = true })
                    DivisoriaOpcao()
                    LinhaOpcao(Icons.Default.LocationOn, "Local do galpão", "Onde fica a base e o estacionamento", onLocationConfigClick)
                }

                GrupoOpcoes(titulo = "Acompanhamento") {
                    LinhaOpcao(Icons.Default.CalendarMonth, "Quinzena", "Turnos trabalhados por motorista", onQuinzenaClick)
                    DivisoriaOpcao()
                    LinhaOpcao(Icons.Default.Inventory2, "Devoluções", "Pacotes devolvidos pelos motoristas", onDevolucaoClick)
                    if (userRole == "admin" || userRole == "superadmin") {
                        DivisoriaOpcao()
                        LinhaOpcao(Icons.Default.ReportProblem, "PNR", "Cliente pagou e não recebeu", onPnrClick)
                    }
                }

                GrupoOpcoes(titulo = "Ajustes") {
                    LinhaOpcao(Icons.Default.NotificationsActive, "Notificações", "O que avisar neste celular", { showNotificationSettings = true })
                    if (showPlanosButton) {
                        DivisoriaOpcao()
                        LinhaOpcao(Icons.Default.Star, "Planos e assinatura", null, onPlanosClick)
                    }
                }

                GrupoOpcoes(titulo = "Ajuda") {
                    LinhaOpcao(Icons.AutoMirrored.Filled.HelpOutline, "Central de ajuda", "Como usar o app", { showAjuda = true })
                    DivisoriaOpcao()
                    LinhaOpcao(Icons.Default.Forum, "Enviar sugestão", "Fale com quem faz o app", onFeedbackClick)
                    DivisoriaOpcao()
                    LinhaOpcao(Icons.Default.Info, "Sobre o app", "Versão e atualização", { showSobreApp = true })
                    DivisoriaOpcao()
                    LinhaOpcao(Icons.Default.Description, "Termos de uso", null, { showTermos = true })
                }

                AppCard(modifier = Modifier.fillMaxWidth(), onClick = { confirmarSaida = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = StatusError, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(14.dp))
                        Text("Sair da conta", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = StatusError)
                    }
                }

                Text(
                    "Versão ${com.controleescalas.app.BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showSobreApp) AdminSobreAppDialog(onDismiss = { showSobreApp = false })
    if (showAjuda) AdminAjudaDialog(onDismiss = { showAjuda = false })
    if (showTermos) AdminTermosDialog(onDismiss = { showTermos = false })

    if (showTurnosDialog) {
        TurnosDaBaseDialog(
            baseId = baseId,
            turnosAtuais = turnosDaBase,
            configRepository = configRepository,
            escopo = escopo,
            onDismiss = { showTurnosDialog = false },
            onSalvo = { novos ->
                turnosDaBase = novos
                showTurnosDialog = false
            }
        )
    }

    if (confirmarSaida) {
        AlertDialog(
            onDismissRequest = { confirmarSaida = false },
            title = { Text("Sair da conta?") },
            text = { Text("Você vai precisar do telefone e do PIN para entrar de novo.") },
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

    // Tela de configurações de notificações (por cima da aba)
    if (showNotificationSettings) {
        AdminNotificationSettingsScreen(onBack = { showNotificationSettings = false })
    }
}

/**
 * Diálogo para o admin montar a lista de turnos da base.
 * Esses turnos dirigem os botões da Operação e as opções que os
 * motoristas marcam na Disponibilidade.
 */
@Composable
fun TurnosDaBaseDialog(
    baseId: String,
    turnosAtuais: List<String>,
    configRepository: com.controleescalas.app.data.repositories.ConfigRepository,
    escopo: kotlinx.coroutines.CoroutineScope,
    onDismiss: () -> Unit,
    onSalvo: (List<String>) -> Unit
) {
    var turnosEditaveis by remember { mutableStateOf(turnosAtuais) }
    var novoTurno by remember { mutableStateOf("") }
    var salvando by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Turnos da Base",
                color = TextBlack,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Esses turnos aparecem como botões na Operação e como opções que os motoristas marcam na Disponibilidade.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode
                )

                if (turnosEditaveis.isEmpty()) {
                    Text(
                        "Nenhum turno. Adicione pelo menos um.",
                        color = StatusError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Renomear: índice do turno em edição + valor corrente do campo
                var editandoIndex by remember { mutableStateOf(-1) }
                var valorEdicao by remember { mutableStateOf("") }

                turnosEditaveis.forEachIndexed { index, turno ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (editandoIndex == index) {
                            OutlinedTextField(
                                value = valorEdicao,
                                onValueChange = { valorEdicao = it.uppercase() },
                                label = { Text("Renomear turno") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val limpo = valorEdicao.trim().uppercase()
                                    val duplicado = limpo != turno && limpo in turnosEditaveis
                                    if (limpo.isNotBlank() && !duplicado) {
                                        turnosEditaveis = turnosEditaveis.mapIndexed { j, t ->
                                            if (j == index) limpo else t
                                        }
                                        editandoIndex = -1
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = "Confirmar renomear",
                                    tint = MeliBlue
                                )
                            }
                            IconButton(onClick = { editandoIndex = -1 }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Cancelar renomear",
                                    tint = TextGrayLightMode
                                )
                            }
                        } else {
                            Text(
                                text = turno,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextBlack,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                valorEdicao = turno
                                editandoIndex = index
                            }) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Renomear $turno",
                                    tint = MeliBlue
                                )
                            }
                            IconButton(onClick = { turnosEditaveis = turnosEditaveis - turno }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remover $turno",
                                    tint = StatusError
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = novoTurno,
                        onValueChange = { novoTurno = it },
                        label = { Text("Novo turno") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val limpo = novoTurno.trim().uppercase()
                            if (limpo.isNotBlank() && limpo !in turnosEditaveis) {
                                turnosEditaveis = turnosEditaveis + limpo
                                novoTurno = ""
                            }
                        },
                        enabled = novoTurno.isNotBlank()
                    ) {
                        Text("Add")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    salvando = true
                    escopo.launch {
                        val ok = configRepository.salvarTurnosBase(baseId, turnosEditaveis)
                        salvando = false
                        if (ok) onSalvo(turnosEditaveis)
                    }
                },
                enabled = turnosEditaveis.isNotEmpty() && !salvando
            ) {
                if (salvando) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextGrayLightMode)
            }
        },
        containerColor = Color.White,
        titleContentColor = TextBlack,
        textContentColor = TextBlack
    )
}

/**
 * Diálogo Sobre o App (Admin)
 */
@Composable
fun AdminSobreAppDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Sobre o App",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Controle de Escalas",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Versão ${com.controleescalas.app.BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Text(
                    "Desenvolvido por: Michell Oliveira",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Aplicativo para gestão de escalas de motoristas e controle de disponibilidade.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Spacer(modifier = Modifier.height(8.dp))
                com.controleescalas.app.ui.components.BotaoBuscarAtualizacao()
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = MeliBlue)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = TextGrayLightMode
    )
}

/**
 * Diálogo de Ajuda (Admin)
 */
@Composable
fun AdminAjudaDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Ajuda",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Como usar o app:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "• Operação: Gerencie ondas, escalas e chamadas de motoristas\n" +
                    "• Disponibilidade: Solicite e gerencie disponibilidade da equipe\n" +
                    "• Configurações: Acesse configurações de local, quinzena e gestão de equipe",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Para suporte técnico, entre em contato com o desenvolvedor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode.copy(alpha = 0.7f)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = MeliBlue)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = TextGrayLightMode
    )
}

/**
 * Diálogo de Termos de Uso (Admin)
 */
@Composable
fun AdminTermosDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Termos de Uso",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Ao usar este aplicativo, você concorda com os seguintes termos:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Text(
                    "• O aplicativo é destinado exclusivamente para uso profissional\n" +
                    "• Os dados fornecidos são de responsabilidade do usuário\n" +
                    "• O uso indevido pode resultar em bloqueio da conta\n" +
                    "• Os dados são confidenciais e não devem ser compartilhados com terceiros\n" +
                    "• Os dados coletados são propriedade da transportadora\n" +
                    "• O aplicativo utiliza GPS para localização. Ao usar o app, você autoriza o uso da sua localização\n" +
                    "• O aplicativo pode apresentar interrupções temporárias para manutenção ou melhorias\n" +
                    "• O desenvolvedor se reserva o direito de modificar os termos a qualquer momento",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Para mais informações, entre em contato com o desenvolvedor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode.copy(alpha = 0.7f)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = MeliBlue)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = TextGrayLightMode
    )
}
