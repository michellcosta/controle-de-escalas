package com.controleescalas.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.border
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.components.AppTopBar
import androidx.compose.material.icons.filled.Check
import java.util.Calendar
import androidx.lifecycle.viewmodel.compose.viewModel
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.controleescalas.app.ui.components.DisponibilidadePainel
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.AppButton
import com.controleescalas.app.ui.components.SectionHeader
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.DisponibilidadeViewModel
import com.controleescalas.app.ui.viewmodels.PnrViewModel
import com.controleescalas.app.data.DestinoNotificacao
import com.controleescalas.app.data.NotificationService
import com.controleescalas.app.ui.viewmodels.QuinzenaViewModel
import com.controleescalas.app.ui.viewmodels.DriverViewModel
import com.controleescalas.app.data.repositories.EscalaRepository
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel

private const val ROTA_PNR_MOTORISTA = "driver_pnr"

/**
 * Scaffold principal para o app dos motoristas com navegação inferior
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverAppScaffold(
    motoristaId: String,
    baseId: String,
    onLogout: () -> Unit
) {
    // VALIDAÇÃO: Se os valores estiverem vazios, mostrar erro e redirecionar
    if (motoristaId.isBlank() || baseId.isBlank()) {
        LaunchedEffect(Unit) {
            println("❌ DriverAppScaffold: motoristaId ou baseId está vazio! motoristaId='$motoristaId', baseId='$baseId'")
            android.util.Log.e("DriverAppScaffold", "❌ motoristaId ou baseId está vazio! motoristaId='$motoristaId', baseId='$baseId'")
            // Redirecionar para login
            onLogout()
        }
        // Mostrar mensagem de erro temporariamente
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Erro: Dados de login inválidos. Redirecionando...",
                color = Color.Red
            )
        }
        return
    }
    
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val viewModel: DriverViewModel = viewModel()
    val motoristaNome by viewModel.motoristaNome.collectAsState()
    val nestedComTopoProprio = currentRoute == "driver_identificacao"
        || currentRoute == "driver_devolucao"
        || currentRoute?.startsWith(ROTA_PNR_MOTORISTA) == true
        || currentRoute == "driver_devolucao_historico"
        || currentRoute?.startsWith("driver_devolucao_detalhes") == true
    val isSubtela = nestedComTopoProprio || currentRoute == "driver_quinzena"

    // Disponibilidade compartilhada entre a aba e o aviso do menu
    val disponibilidadeViewModel: DisponibilidadeViewModel = viewModel()
    val minhaDisponibilidadeMenu by disponibilidadeViewModel.minhaDisponibilidade.collectAsState()
    val turnosDaBaseMenu by disponibilidadeViewModel.turnosDaBase.collectAsState()
    val statusMenu by viewModel.statusInfo.collectAsState()
    val pnrViewModel: PnrViewModel = viewModel()
    val pnrs by pnrViewModel.pnrs.collectAsState()
    val pnrsPendentes = pnrs.orEmpty().count { it.faltaCiente }
    // Tocou na notificação de PNR: abre direto na tela
    val destino by DestinoNotificacao.pendente.collectAsState()
    val navegacaoPronta = currentRoute != null // navegar antes disso derruba o app
    LaunchedEffect(destino, navegacaoPronta) {
        if (navegacaoPronta && destino == NotificationService.TYPE_PNR) {
            DestinoNotificacao.pendente.value = null
            navController.navigate(ROTA_PNR_MOTORISTA) { launchSingleTop = true }
        }
    }
    val comAviso = buildSet {
        if (pnrsPendentes > 0) add(DriverNavItem.Home.route)
        // Turno de amanhã ainda sem resposta
        if (turnosDaBaseMenu.isNotEmpty() &&
            turnosDaBaseMenu.any { minhaDisponibilidadeMenu?.estadoNoTurno(it) == null }
        ) add(DriverNavItem.Availability.route)
        // Chamado (vaga ou estacionamento) e ainda não confirmou
        val estadoMenu = statusMenu?.estado
        if ((estadoMenu == "CARREGANDO" || estadoMenu == "IR_ESTACIONAMENTO") && statusMenu?.confirmadoEm == null)
            add(DriverNavItem.Home.route)
    }

    // Menu some ao rolar para baixo e volta ao rolar para cima
    // (só quando a tela realmente rola: em tela curta o menu nunca some)
    val rolagemMenu = remember { com.controleescalas.app.ui.components.OcultarMenuAoRolar() }
    LaunchedEffect(currentRoute) { rolagemMenu.oculto = false }
    val menuOculto = rolagemMenu.oculto
    
    // Permissões centralizadas na MainActivity - carregar dados diretamente
    LaunchedEffect(motoristaId, baseId) {
        android.util.Log.i("DriverAppScaffold", "🚀 [MOTORISTA] Iniciando - motoristaId=$motoristaId, baseId=$baseId")
        viewModel.observeMotoristaNome(motoristaId, baseId)
        viewModel.observeEscalaMotorista(motoristaId, baseId)
        viewModel.observeStatusMotorista(motoristaId, baseId)
        viewModel.loadDriverData(motoristaId, baseId)
        pnrViewModel.observarMotorista(baseId, motoristaId)
        disponibilidadeViewModel.carregarTurnosDaBase(baseId)
        disponibilidadeViewModel.carregarMinhaDisponibilidade(baseId, motoristaId)
    }
    
    DisposableEffect(motoristaNome) {
        android.util.Log.d("DriverAppScaffold", "📝 motoristaNome mudou para: $motoristaNome")
        onDispose { }
    }
    
    Scaffold(
        topBar = {
            if (!nestedComTopoProprio) {
                when (currentRoute) {
                    DriverNavItem.Config.route -> AppTopBar(title = "Perfil")
                    DriverNavItem.Availability.route -> AppTopBar(title = "Disponibilidade")
                    "driver_quinzena" -> AppTopBar(
                        title = "Quinzena",
                        navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                        onNavigationClick = { navController.popBackStack() }
                    )
                    else -> AppTopBar(
                        title = motoristaNome ?: "Minha Jornada",
                        subtitle = if (motoristaNome != null) "Minha Jornada" else null
                    )
                }
            }
        },
        bottomBar = {
            if (!isSubtela) {
                DriverBottomNavigationBar(
                    navController = navController,
                    comAviso = comAviso,
                    oculto = menuOculto
                )
            }
        },
        containerColor = Color.Transparent
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = DriverNavItem.Home.route,
            modifier = Modifier
                .padding(top = if (nestedComTopoProprio) 0.dp else paddingValues.calculateTopPadding())
                .nestedScroll(rolagemMenu), // telas com topo próprio já tratam a barra de status
            enterTransition = { fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut)) },
            exitTransition = { fadeOut(tween(Duracao.Press, easing = MovEaseOut)) },
            popEnterTransition = { fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut)) },
            popExitTransition = { fadeOut(tween(Duracao.Press, easing = MovEaseOut)) }
        ) {
            composable(DriverNavItem.Home.route) {
                val quinzenaHomeViewModel: QuinzenaViewModel = viewModel()
                DriverHomeContent(
                    motoristaId = motoristaId,
                    baseId = baseId,
                    viewModel = viewModel,
                    onConfirmarChamada = {
                        viewModel.confirmarChamada(motoristaId, baseId)
                    },
                    quinzenaViewModel = quinzenaHomeViewModel,
                    espacoInferior = paddingValues.calculateBottomPadding(),
                    onQuinzena = { navController.navigate("driver_quinzena") },
                    onDevolucao = { navController.navigate("driver_devolucao") },
                    pnrs = pnrs.orEmpty(),
                    onPnr = { navController.navigate(ROTA_PNR_MOTORISTA) },
                    onIdentificacao = { navController.navigate("driver_identificacao") }
                )
            }
            
            composable(DriverNavItem.Availability.route) {
                DriverAvailabilityScreen(
                    baseId = baseId,
                    motoristaId = motoristaId,
                    viewModel = disponibilidadeViewModel
                )
            }
            
            composable(DriverNavItem.Config.route) {
                var showSobreApp by remember { mutableStateOf(false) }
                var showAjuda by remember { mutableStateOf(false) }
                var showTermos by remember { mutableStateOf(false) }
                var showNotificacoes by remember { mutableStateOf(false) }
                
                DriverConfigScreen(
                    baseId = baseId,
                    motoristaId = motoristaId,
                    onIdentificacaoClick = {
                        navController.navigate("driver_identificacao")
                    },
                    onQuinzenaClick = {
                        navController.navigate("driver_quinzena")
                    },
                    onDevolucaoClick = {
                        navController.navigate("driver_devolucao")
                    },
                    onNotificacoesClick = { showNotificacoes = true },
                    onSobreAppClick = { showSobreApp = true },
                    onAjudaClick = { showAjuda = true },
                    onTermosClick = { showTermos = true },
                    onLogout = {
                        viewModel.pararMonitoramentoAoSair()
                        onLogout()
                    },
                    motoristaNome = motoristaNome
                )
                
                // Diálogos
                if (showSobreApp) {
                    SobreAppDialog(onDismiss = { showSobreApp = false })
                }
                if (showAjuda) {
                    AjudaDialog(onDismiss = { showAjuda = false })
                }
                if (showTermos) {
                    TermosDialog(onDismiss = { showTermos = false })
                }
                if (showNotificacoes) {
                    NotificacoesDialog(onDismiss = { showNotificacoes = false })
                }
            }
            
            // Rota para Identificação (acessada via Config)
            composable("driver_identificacao") {
                DriverIdentificacaoScreen(
                    motoristaId = motoristaId,
                    onDismiss = { navController.popBackStack() }
                )
            }
            
            // Rota separada para Quinzena (acessada via Config)
            composable("driver_quinzena") {
                val quinzenaViewModel: QuinzenaViewModel = viewModel()
                DriverQuinzenaScreen(
                    baseId = baseId,
                    motoristaId = motoristaId,
                    viewModel = quinzenaViewModel
                )
            }
            
            // Rota para Devolução (acessada via Config)
            composable("driver_devolucao") {
                val devolucaoViewModel: com.controleescalas.app.ui.viewmodels.DevolucaoViewModel = viewModel()
                DriverDevolucaoScreen(
                    baseId = baseId,
                    motoristaId = motoristaId,
                    motoristaNome = motoristaNome ?: "Motorista",
                    onNavigateToHistorico = {
                        navController.navigate("driver_devolucao_historico")
                    },
                    onDismiss = {
                        navController.popBackStack()
                    },
                    viewModel = devolucaoViewModel
                )
            }
            
            composable(ROTA_PNR_MOTORISTA) {
                PnrMotoristaScreen(
                    baseId = baseId,
                    motoristaId = motoristaId,
                    viewModel = pnrViewModel,
                    onAbrir = { id -> navController.navigate("$ROTA_PNR_MOTORISTA/$id") },
                    onVoltar = { navController.popBackStack() }
                )
            }
            composable("$ROTA_PNR_MOTORISTA/{pnrId}") { entrada ->
                PnrDetalheScreen(
                    baseId = baseId,
                    pnrId = entrada.arguments?.getString("pnrId").orEmpty(),
                    viewModel = pnrViewModel,
                    onVoltar = { navController.popBackStack() }
                )
            }

            // Rota para Histórico de Devoluções
            composable("driver_devolucao_historico") {
                val devolucaoViewModel: com.controleescalas.app.ui.viewmodels.DevolucaoViewModel = viewModel()
                DriverDevolucaoHistoricoScreen(
                    baseId = baseId,
                    motoristaId = motoristaId,
                    onDismiss = {
                        navController.popBackStack()
                    },
                    onNavigateToDetalhes = { devolucaoId ->
                        // Codificar o ID apenas se tiver caracteres especiais que precisam ser codificados
                        // Usar URL encoding para garantir que funciona com qualquer caractere
                        val encodedId = java.net.URLEncoder.encode(devolucaoId, "UTF-8")
                        println("🔍 DriverAppScaffold: Navegando para detalhes - ID original: $devolucaoId, ID codificado: $encodedId")
                        navController.navigate("driver_devolucao_detalhes/$encodedId")
                    },
                    viewModel = devolucaoViewModel
                )
            }
            
            // Rota para Detalhes da Devolução
            composable("driver_devolucao_detalhes/{devolucaoId}") { backStackEntry ->
                val devolucaoViewModel: com.controleescalas.app.ui.viewmodels.DevolucaoViewModel = viewModel()
                val devolucaoIdEncoded = backStackEntry.arguments?.getString("devolucaoId") ?: ""
                // Decodificar usando URL decoding
                val devolucaoId = try {
                    java.net.URLDecoder.decode(devolucaoIdEncoded, "UTF-8")
                } catch (e: Exception) {
                    // Se falhar, usar o valor original
                    devolucaoIdEncoded
                }
                
                println("🔍 DriverAppScaffold: DevolucaoId decodificado: $devolucaoId (original: $devolucaoIdEncoded)")
                
                DriverDevolucaoDetalhesScreen(
                    devolucaoId = devolucaoId,
                    baseId = baseId,
                    motoristaId = motoristaId,
                    onDismiss = {
                        navController.popBackStack()
                    },
                    viewModel = devolucaoViewModel
                )
            }
        }
    }
}


/**
 * Itens de navegação para motoristas
 */
sealed class DriverNavItem(
    val route: String,
    val icon: ImageVector,
    val label: String
) {
    object Home : DriverNavItem(
        route = "driver_home",
        icon = Icons.Default.Home,
        label = "Início"
    )

    object Availability : DriverNavItem(
        route = "driver_availability",
        icon = Icons.Default.EventAvailable, // calendário com ✓ (Quinzena usa o calendário comum)
        label = "Disponibilidade"
    )

    object Config : DriverNavItem(
        route = "driver_config",
        icon = Icons.Default.Person,
        label = "Perfil"
    )
}

/**
 * Menu flutuante do motorista: pílula amarela que desliza até a aba tocada,
 * bolinha vermelha nas abas com pendência e barra que some ao rolar para baixo.
 *
 * @param comAviso rotas que mostram a bolinha de pendência
 * @param oculto quando true, a barra desce para fora da tela (sem mudar o layout)
 */
@Composable
fun DriverBottomNavigationBar(
    navController: NavHostController,
    comAviso: Set<String> = emptySet(),
    oculto: Boolean = false
) {
    val itens = listOf(DriverNavItem.Home, DriverNavItem.Availability, DriverNavItem.Config)
        .map { com.controleescalas.app.ui.components.ItemMenuFlutuante(it.route, it.icon, it.label) }
    val navBackStackEntry by navController.currentBackStackEntryAsState()

    com.controleescalas.app.ui.components.MenuFlutuante(
        itens = itens,
        rotaAtual = navBackStackEntry?.destination?.route,
        comAviso = comAviso,
        oculto = oculto,
        onSelecionar = { item ->
            navController.navigate(item.rota) {
                popUpTo(navController.graph.startDestinationId) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    )
}

/**
 * Conteúdo da tela Home do motorista (sem Scaffold próprio)
 */
@Composable
fun DriverHomeContent(
    motoristaId: String,
    baseId: String,
    viewModel: com.controleescalas.app.ui.viewmodels.DriverViewModel,
    onConfirmarChamada: (() -> Unit)? = null,
    quinzenaViewModel: QuinzenaViewModel? = null,
    espacoInferior: androidx.compose.ui.unit.Dp = 100.dp,
    onQuinzena: () -> Unit = {},
    onDevolucao: () -> Unit = {},
    pnrs: List<com.controleescalas.app.data.models.Pnr> = emptyList(),
    onPnr: () -> Unit = {},
    onIdentificacao: () -> Unit = {}
) {
    val minhaQuinzena by (quinzenaViewModel?.minhaQuinzena ?: kotlinx.coroutines.flow.MutableStateFlow(null)).collectAsState()
    LaunchedEffect(baseId, motoristaId) {
        quinzenaViewModel?.carregarMinhaQuinzena(baseId, motoristaId)
    }
    val escalaInfo by viewModel.escalaInfo.collectAsState()
    val statusInfo by viewModel.statusInfo.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    
    // Garantir que o nome seja observado também aqui
    val motoristaNome by viewModel.motoristaNome.collectAsState()
    
    // Os listeners já são iniciados no DriverAppScaffold, não precisamos iniciar novamente aqui
    // Apenas observamos os StateFlows que já estão sendo atualizados pelos listeners
    
    // Debug: Log quando statusInfo mudar
    LaunchedEffect(statusInfo) {
        println("🎨 DriverHomeContent: statusInfo atualizado - estado=${statusInfo?.estado}, mensagem=${statusInfo?.mensagem}")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        PremiumBackground(modifier = Modifier.fillMaxSize(), faixaAmarela = true) {
                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MeliBlue
                        )
                    }
                } else {
                    val estado = statusInfo?.estado
                    val chamado = estado == "CARREGANDO" || estado == "IR_ESTACIONAMENTO"
                    val confirmado = statusInfo?.confirmadoEm != null
                    val acao: Pair<String, () -> Unit>? = when {
                        escalaInfo == null -> null
                        chamado && !confirmado -> "Entendi" to { viewModel.confirmarChamada(motoristaId, baseId) }
                        estado == "CARREGANDO" && confirmado -> "Concluir carregamento" to { viewModel.concluirCarregamento(motoristaId, baseId) }
                        else -> null
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 16.dp, top = 8.dp, end = 16.dp,
                                bottom = espacoInferior + if (acao != null) 88.dp else 24.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (escalaInfo != null) {
                            StatusCard(statusInfo = statusInfo, mostrarBotoes = false)
                        }
                        if (pnrs.any { !it.anulado }) TotalPnrCard(pnrs, onPnr)
                        EscalaCompactCard(escalaInfo = escalaInfo)
                        AtalhosMotorista(
                            onQuinzena = onQuinzena,
                            onDevolucao = onDevolucao,
                            onPnr = onPnr,
                            onIdentificacao = onIdentificacao
                        )
                        if (quinzenaViewModel != null) {
                            ResumoQuinzenaCard(quinzena = minhaQuinzena, onVerDetalhes = onQuinzena)
                        }
                    }

                    // Botão de ação fixo, onde o polegar alcança (acima do menu)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = acao != null,
                        enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(start = 16.dp, end = 16.dp, bottom = espacoInferior + 12.dp)
                    ) {
                        acao?.let { (texto, onClick) ->
                            AppButton(
                                text = texto,
                                onClick = onClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(6.dp, RoundedCornerShape(12.dp))
                            )
                        }
                    }
                    }
                }
            }

        error?.let { errorMessage ->
            Snackbar(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 100.dp, start = 16.dp, end = 16.dp),
                containerColor = Color.Red,
                contentColor = TextWhite
            ) {
                Text(errorMessage)
            }
        }
    }
}

/**
 * Versão da tela de disponibilidade adaptada para motoristas
 */
@Composable
fun DriverAvailabilityScreen(
    baseId: String,
    motoristaId: String,
    viewModel: DisponibilidadeViewModel
) {
    val disponibilidade by viewModel.disponibilidade.collectAsState()
    val message by viewModel.message.collectAsState()
    val erro by viewModel.error.collectAsState()
    val minhaDisponibilidade by viewModel.minhaDisponibilidade.collectAsState()
    val turnosDaBase by viewModel.turnosDaBase.collectAsState()

    // Sucesso não precisa de aviso: a própria linha do turno já muda na hora
    // (pílula colorida + "Disponível"/"Não posso"). Só some com a mensagem.
    LaunchedEffect(message) {
        if (message != null && erro == null) viewModel.clearMessage()
    }
    // Erro ao salvar: a marcação volta ao que era, então avisa e some sozinho
    LaunchedEffect(erro) {
        if (erro != null) {
            kotlinx.coroutines.delay(4000)
            viewModel.clearMessage()
        }
    }
    
    LaunchedEffect(baseId, motoristaId) {
    
        viewModel.carregarTurnosDaBase(baseId)
    
        viewModel.carregarMinhaDisponibilidade(baseId, motoristaId)
    
        viewModel.observarDisponibilidade(baseId, motoristaId = motoristaId)
    
    }

    DisposableEffect(baseId, motoristaId) {
        onDispose {
            viewModel.pararObservacaoDisponibilidade()
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        PremiumBackground(modifier = Modifier.fillMaxSize(), faixaAmarela = true) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 84.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
            ) {
                // Disponibilidade POR TURNO para amanhã
                DisponibilidadePainel(
                    data = disponibilidade?.data ?: "",
                    turnos = turnosDaBase,
                    minhaResposta = minhaDisponibilidade,
                    onMarcarTurno = { turno, disponivel ->
                        viewModel.marcarDisponibilidadeTurno(baseId, motoristaId, turno, disponivel)
                    }
                )
            }
        }
        
        // Aviso só de erro, escuro e discreto (estilo Mercado Livre), acima do menu flutuante
        androidx.compose.animation.AnimatedVisibility(
            visible = erro != null,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    bottom = 116.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                    start = 16.dp,
                    end = 16.dp
                )
        ) {
            Snackbar(
                containerColor = TextBlack,
                contentColor = Color.White,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Não deu para salvar sua resposta. Confira a internet e tente de novo.")
            }
        }
    }
}

/**
 * Versão da tela de quinzena adaptada para motoristas
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun DriverQuinzenaScreen(
    baseId: String,
    motoristaId: String,
    viewModel: QuinzenaViewModel,
    onBack: (() -> Unit)? = null // Opcional: para quando usado no contexto do admin
) {
    val minhaQuinzena by viewModel.minhaQuinzena.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    // Estado para controlar mês/ano selecionado
    val calendarAtual = remember { Calendar.getInstance() }
    var mesSelecionado by remember { mutableIntStateOf(calendarAtual.get(Calendar.MONTH)) } // 0-11
    var anoSelecionado by remember { mutableIntStateOf(calendarAtual.get(Calendar.YEAR)) }
    
    // Estado para controlar diálogo de informação
    var showInfoDialog by remember { mutableStateOf(false) }
    
    // Carregar quinzena quando mudar mês/ano
    LaunchedEffect(baseId, motoristaId, mesSelecionado, anoSelecionado) {
        viewModel.carregarMinhaQuinzenaPorMes(
            baseId, 
            motoristaId, 
            mesSelecionado + 1, // Converter para 1-12
            anoSelecionado
        )
    }
    
    // Nome do mês (compacto)
    val nomeMes = remember(mesSelecionado) {
        val months = arrayOf(
            "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez"
        )
        months[mesSelecionado]
    }
    
    // Último dia do mês
    val ultimoDiaMes = remember(mesSelecionado, anoSelecionado) {
        val cal = Calendar.getInstance()
        cal.set(anoSelecionado, mesSelecionado, 1)
        cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    
    // Lista de datas trabalhadas (concluídas) - permite duplicação para detectar múltiplas marcações
    val datasTrabalhadas = remember(minhaQuinzena) {
        val primeira = minhaQuinzena?.primeiraQuinzena?.datas ?: emptyList()
        val segunda = minhaQuinzena?.segundaQuinzena?.datas ?: emptyList()
        primeira + segunda // Mantém como List para permitir duplicação
    }
    
    // Lista de datas escaladas (mas não necessariamente concluídas)
    val escalaRepository = remember { EscalaRepository() }
    var datasEscaladas by remember { mutableStateOf<Set<String>>(emptySet()) }
    
    // Buscar escalas do mês quando mudar mês/ano (nos turnos cadastrados da base)
    val configRepository = remember { com.controleescalas.app.data.repositories.ConfigRepository() }
    LaunchedEffect(baseId, motoristaId, mesSelecionado, anoSelecionado) {
        val turnos = configRepository.getTurnosBase(baseId)
        val escalas = escalaRepository.getEscalasDoMes(
            baseId = baseId,
            motoristaId = motoristaId,
            mes = mesSelecionado + 1, // Converter para 1-12
            ano = anoSelecionado,
            turnos = turnos
        )
        datasEscaladas = escalas
    }
    
    // Detectar se é modo admin (editável)
    val isEditable = onBack != null

    // Nome do motorista: o documento da quinzena pode não existir ainda no mês
    // (sem turnos), então no modo admin busca no cadastro
    var nomeCadastro by remember(motoristaId) { mutableStateOf<String?>(null) }
    LaunchedEffect(baseId, motoristaId, isEditable) {
        if (isEditable && motoristaId.isNotBlank()) {
            nomeCadastro = com.controleescalas.app.data.repositories.MotoristaRepository()
                .getMotoristaNome(motoristaId, baseId)
        }
    }
    val nomeMotorista = minhaQuinzena?.motoristaNome?.takeIf { it.isNotBlank() } ?: nomeCadastro ?: ""
    
    // Coroutine scope para chamadas suspensas
    val coroutineScope = rememberCoroutineScope()
    
    // Função para incrementar/remover dia trabalhado (apenas no modo admin)
    val onDayClick: (String) -> Unit = { data ->
        if (isEditable && minhaQuinzena != null) {
            coroutineScope.launch {
                try {
                    // Verificar quantas vezes o dia já está marcado
                    val vezesMarcado = datasTrabalhadas.count { it == data }
                    
                    if (vezesMarcado >= 3) {
                        // 4º toque: limpa o dia (até 3 turnos por dia)
                        println("🗑️ Removendo todos os dias trabalhados do dia $data (já estava marcado $vezesMarcado vezes)")
                        viewModel.removerDiaTrabalhado(
                            baseId = baseId,
                            motoristaId = motoristaId,
                            motoristaNome = nomeMotorista.ifBlank { minhaQuinzena!!.motoristaNome },
                            data = data
                        )
                    } else {
                        // 1º a 3º toque: soma mais um turno trabalhado no dia
                        println("➕ Adicionando dia trabalhado no dia $data (já estava marcado $vezesMarcado vezes)")
                        viewModel.incrementarDiaTrabalhado(
                            baseId = baseId,
                            motoristaId = motoristaId,
                            motoristaNome = nomeMotorista.ifBlank { minhaQuinzena!!.motoristaNome },
                            data = data,
                            manual = true
                        )
                    }
                    
                    // Recarregar a quinzena após a edição
                    viewModel.carregarMinhaQuinzenaPorMes(
                        baseId,
                        motoristaId,
                        mesSelecionado + 1,
                        anoSelecionado
                    )
                } catch (e: Exception) {
                    // Log do erro (pode adicionar um snackbar se necessário)
                    println("Erro ao editar dia trabalhado: ${e.message}")
                }
            }
        }
    }
    
    // Funções de navegação
    fun irParaMesAnterior() {
        if (mesSelecionado == 0) {
            mesSelecionado = 11
            anoSelecionado--
        } else {
            mesSelecionado--
        }
    }
    
    fun irParaProximoMes() {
        if (mesSelecionado == 11) {
            mesSelecionado = 0
            anoSelecionado++
        } else {
            mesSelecionado++
        }
    }
    
    // Conteúdo principal da tela
    val nomeMesCompleto = remember(mesSelecionado) {
        arrayOf(
            "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
        )[mesSelecionado]
    }
    val totalNoMes = datasTrabalhadas.count { data ->
        data.endsWith("/" + (mesSelecionado + 1).toString().padStart(2, '0') + "/" + anoSelecionado)
    }
    val screenContent = @Composable {
        Box(
            modifier = Modifier
                .fillMaxSize()
        ) {
            PremiumBackground(modifier = Modifier.fillMaxSize()) {
                // Desconta a barra de botões do Android: sem isso a legenda do fim
                // ficava escondida atrás dela
                val espacoBarraSistema = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp + espacoBarraSistema),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Mês + total, no estilo do saldo do Mercado Pago
                    item {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { irParaMesAnterior() }) {
                                        Icon(Icons.Default.ChevronLeft, contentDescription = "Mês anterior", tint = MeliBlue)
                                    }
                                    Text(
                                        "$nomeMesCompleto de $anoSelecionado",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextBlack,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { irParaProximoMes() }) {
                                        Icon(Icons.Default.ChevronRight, contentDescription = "Próximo mês", tint = MeliBlue)
                                    }
                                }
                                HorizontalDivider(color = CardBorderLight)
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Turnos trabalhados no mês", style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode)
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            if (isLoading) {
                                                CircularProgressIndicator(color = MeliBlue, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                                            } else {
                                                Text("$totalNoMes", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = TextBlack)
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    if (totalNoMes == 1) "turno" else "turnos",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = TextBlack,
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    TextButton(onClick = { showInfoDialog = true }) {
                                        Text("Como funciona?", color = MeliBlue, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        QuinzenaCalendarSection(
                            titulo = "1ª quinzena",
                            diasInicio = 1,
                            diasFim = 15,
                            mes = mesSelecionado + 1, // Calendar usa 0-11, precisamos 1-12
                            ano = anoSelecionado,
                            datasTrabalhadas = datasTrabalhadas,
                            datasEscaladas = datasEscaladas,
                            cor = MeliBlue,
                            isEditable = isEditable,
                            onDayClick = if (isEditable) onDayClick else null
                        )
                    }

                    item {
                        QuinzenaCalendarSection(
                            titulo = "2ª quinzena",
                            diasInicio = 16,
                            diasFim = ultimoDiaMes,
                            mes = mesSelecionado + 1,
                            ano = anoSelecionado,
                            datasTrabalhadas = datasTrabalhadas,
                            datasEscaladas = datasEscaladas,
                            cor = MeliBlue,
                            isEditable = isEditable,
                            onDayClick = if (isEditable) onDayClick else null
                        )
                    }

                    // Legenda sempre à vista (antes só no diálogo)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendaDia(cor = NeonGreen, cheio = true, texto = "Trabalhado")
                            LegendaDia(cor = NeonGreen, cheio = true, texto = "Mais de um turno", marca = "3")
                            LegendaDia(cor = MeliBlue, cheio = false, texto = "Escalado")
                        }
                        if (isEditable) {
                            Text(
                                "Cada toque soma um turno no dia (até 3). O 4º toque limpa o dia.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextGrayLightMode,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    
    // Se onBack for fornecido, usar Scaffold com TopAppBar (contexto do admin)
    if (onBack != null) {
        Scaffold(
            topBar = {
                AppTopBar(
                    title = nomeMotorista.ifBlank { "Quinzena" },
                    subtitle = "Toque num dia para somar um turno",
                    navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                    onNavigationClick = onBack
                )
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding())
            ) {
                screenContent()
            }
        }
    } else {
        // Caso contrário, usar apenas o conteúdo (contexto do motorista)
        screenContent()
    }
    
    // Diálogo de informação sobre a quinzena
    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = {
                Text(
                    text = "Como funciona a quinzena",
                    color = TextBlack,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Aqui ficam os turnos que você trabalhou no mês, dia a dia, separados em duas quinzenas: do dia 1 ao 15 e do 16 ao fim do mês. O dia de hoje aparece em amarelo.",
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    
                    Text(
                        text = "Legenda das cores:",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    
                    // Legenda Laranja
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    color = NeonGreen,
                                    shape = CircleShape
                                )
                                .border(
                                    width = 2.dp,
                                    color = NeonGreen,
                                    shape = CircleShape
                                )
                        )
                        Text(
                            text = "Verde: trabalhou um turno no dia",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    // Legenda Vermelho
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    color = NeonGreen,
                                    shape = CircleShape
                                )
                                .border(
                                    width = 2.dp,
                                    color = TextBlack,
                                    shape = MaterialTheme.shapes.small
                                )
                        )
                        Text(
                            text = "Verde com número: quantos turnos trabalhou no dia (ex.: 3 = AM0, AM1 e PM1)",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    // Legenda Azul
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    color = Color.Transparent,
                                    shape = CircleShape
                                )
                                .border(
                                    width = 2.dp,
                                    color = MeliBlue,
                                    shape = MaterialTheme.shapes.small
                                )
                        )
                        Text(
                            text = "Contorno azul: escalado, ainda sem conclusão",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showInfoDialog = false }
                ) {
                    Text("Fechar", color = MeliBlue)
                }
            },
            containerColor = Color.White,
            titleContentColor = TextBlack,
            textContentColor = TextBlack,
            shape = MaterialTheme.shapes.large
        )
}
}

/**
 * Componente de calendário para uma seção de quinzena
 */
@Composable
fun QuinzenaCalendarSection(
    titulo: String,
    diasInicio: Int,
    diasFim: Int,
    mes: Int,
    ano: Int,
    datasTrabalhadas: List<String>, // Uma entrada por turno trabalhado (repete a data se foi mais de um turno)
    datasEscaladas: Set<String>, // Datas escaladas mas não concluídas
    cor: androidx.compose.ui.graphics.Color,
    isEditable: Boolean = false, // Se true, permite clicar nos dias para editar
    onDayClick: ((String) -> Unit)? = null // Callback quando clicar em um dia (apenas se isEditable == true)
) {
    val dias = (diasInicio..diasFim).toList()
    val diasTrabalhadosNestaSecao = dias.sumOf { dia ->
        datasTrabalhadas.count { it == formatarDataParaComparacao(dia, mes, ano) }
    }
    // Dia da semana do primeiro dia da seção (0 = domingo), para alinhar com o cabeçalho
    val deslocamento = remember(diasInicio, mes, ano) {
        val cal = Calendar.getInstance()
        cal.set(ano, mes - 1, diasInicio)
        cal.get(Calendar.DAY_OF_WEEK) - 1
    }
    val hoje = remember { Calendar.getInstance() }
    val diaDeHoje = if (hoje.get(Calendar.YEAR) == ano && hoje.get(Calendar.MONTH) + 1 == mes) hoje.get(Calendar.DAY_OF_MONTH) else -1

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack)
                    Text(
                        "Dias ${diasInicio.toString().padStart(2, '0')} a $diasFim",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode
                    )
                }
                Surface(
                    color = if (diasTrabalhadosNestaSecao > 0) NeonGreen.copy(alpha = 0.12f) else LightSurfaceVariant,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        "$diasTrabalhadosNestaSecao ${if (diasTrabalhadosNestaSecao == 1) "turno" else "turnos"}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (diasTrabalhadosNestaSecao > 0) NeonGreen else TextGrayLightMode
                    )
                }
            }

            // Cabeçalho dos dias da semana
            Row(Modifier.fillMaxWidth()) {
                listOf("D", "S", "T", "Q", "Q", "S", "S").forEach { letra ->
                    Text(
                        letra,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextGrayLightMode
                    )
                }
            }

            val celulas: List<Int?> = List(deslocamento) { null } + dias
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                celulas.chunked(7).forEach { linha ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        linha.forEach { dia ->
                            Box(
                                modifier = Modifier.weight(1f).aspectRatio(1f).padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (dia != null) {
                                    val dataFormatada = formatarDataParaComparacao(dia, mes, ano)
                                    val vezesMarcado = datasTrabalhadas.count { it == dataFormatada }
                                    val concluido = vezesMarcado > 0
                                    val escalado = datasEscaladas.contains(dataFormatada)
                                    val ehHoje = dia == diaDeHoje
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    concluido -> NeonGreen
                                                    ehHoje -> MeliYellow
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .then(
                                                if (escalado && !concluido) Modifier.border(2.dp, MeliBlue, CircleShape)
                                                else Modifier
                                            )
                                            .then(
                                                if (isEditable && onDayClick != null) Modifier.clickable { onDayClick(dataFormatada) }
                                                else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dia.toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (concluido) Color.White else TextBlack,
                                            fontWeight = if (concluido || ehHoje) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                    if (vezesMarcado >= 2) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(TextBlack),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("$vezesMarcado", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - linha.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendaDia(cor: Color, cheio: Boolean, texto: String, marca: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (cheio) cor else Color.Transparent)
                    .then(if (!cheio) Modifier.border(2.dp, cor, CircleShape) else Modifier)
            )
        }
        if (marca != null) {
            Spacer(Modifier.width(2.dp))
            Text(marca, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TextBlack)
        }
        Spacer(Modifier.width(6.dp))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
    }
}

/**
 * Diálogo Sobre o App
 */
@Composable
fun SobreAppDialog(onDismiss: () -> Unit) {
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
        containerColor = Color.White,
        titleContentColor = TextBlack,
        textContentColor = TextGrayLightMode
    )
}

/**
 * Diálogo com instruções para notificações em Xiaomi/Huawei
 */
@Composable
fun NotificacoesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Notificações não aparecem?",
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
                    "Em Xiaomi, Redmi, Huawei e similares, o celular pode bloquear notificações quando o app está fechado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Text(
                    "Para receber chamadas com o app fechado:\n\n" +
                    "1. Configurações → Apps → Controle de Escalas\n" +
                    "2. Economia de bateria → \"Sem restrições\"\n" +
                    "3. Permissões → Inicialização automática → Ative\n" +
                    "4. Notificações → Libere todas",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MeliBlue)
            ) {
                Text("Abrir configurações do app")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar", color = TextGrayLightMode)
            }
        },
        containerColor = Color.White,
        titleContentColor = TextBlack,
        textContentColor = TextGrayLightMode
    )
}

/**
 * Diálogo de Ajuda
 */
@Composable
fun AjudaDialog(onDismiss: () -> Unit) {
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
                    "• Início: Visualize sua escala do dia e status atual\n" +
                    "• Disponibilidade: Responda se está disponível para trabalhar amanhã\n" +
                    "• Configuração: Acesse sua quinzena e outras opções",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Para suporte, entre em contato com o administrador da sua transportadora.",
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
        containerColor = Color.White,
        titleContentColor = TextBlack,
        textContentColor = TextGrayLightMode
    )
}

/**
 * Diálogo de Termos de Uso
 */
@Composable
fun TermosDialog(onDismiss: () -> Unit) {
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
                    "Para mais informações, entre em contato com o administrador.",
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
        containerColor = Color.White,
        titleContentColor = TextBlack,
        textContentColor = TextGrayLightMode
    )
}

/**
 * Formata data no formato "dd/MM/yyyy" para comparação
 */
fun formatarDataParaComparacao(dia: Int, mes: Int, ano: Int): String {
    return String.format("%02d/%02d/%04d", dia, mes, ano)
}

