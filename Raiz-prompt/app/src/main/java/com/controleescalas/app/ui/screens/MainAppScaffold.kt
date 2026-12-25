package com.controleescalas.app.ui.screens

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.controleescalas.app.data.repositories.BaseRepository
import com.controleescalas.app.data.repositories.MotoristaRepository
import com.controleescalas.app.data.repositories.SistemaRepository
import com.controleescalas.app.navigation.Routes
import com.controleescalas.app.ui.components.ItemMenuFlutuante
import com.controleescalas.app.ui.components.MenuFlutuante
import com.controleescalas.app.ui.components.OcultarMenuAoRolar
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.navigation.BottomNavItem
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.AdminViewModel
import com.controleescalas.app.ui.viewmodels.DevolucaoViewModel
import com.controleescalas.app.ui.viewmodels.DisponibilidadeViewModel
import com.controleescalas.app.ui.viewmodels.OperationalViewModel
import com.controleescalas.app.ui.viewmodels.PnrViewModel
import com.controleescalas.app.ui.viewmodels.QuinzenaViewModel

private const val ROTA_LOCAL = "admin_local"
private const val ROTA_EQUIPE = "admin_equipe"
private const val ROTA_QUINZENA = "quinzena_list"
private const val ROTA_PNR = "admin_pnr"
private const val ROTA_PNR_NOVO = "admin_pnr_novo"
private const val ROTA_PNR_DO_MOTORISTA = "admin_pnr_motorista"
private const val ROTA_QUINZENA_MOTORISTA = "quinzena_motorista"

private val ABAS = listOf(BottomNavItem.Operation, BottomNavItem.Availability, BottomNavItem.Configuration)

/**
 * App do administrador: três abas (Operação, Disponibilidade, Mais) com o menu
 * flutuante. Todas as telas ficam neste mesmo gráfico de navegação; as telas
 * internas (com seta de voltar) escondem o menu.
 */
@Composable
fun MainAppScaffold(
    baseId: String,
    userId: String = "",
    userRole: String = "",
    onLogout: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    var trialExpirado by remember { mutableStateOf(false) }
    var planosHabilitados by remember { mutableStateOf(false) }

    LaunchedEffect(baseId) {
        if (baseId.isNotEmpty()) {
            val base = BaseRepository().getBase(baseId)
            trialExpirado = base?.trialExpirado() == true
        }
        planosHabilitados = SistemaRepository().getConfiguracao().planosHabilitados
    }

    // Menu só nas abas; some ao rolar para baixo (só quando a tela rola de verdade)
    val emAba = ABAS.any { it.route == currentRoute }
    val rolagemMenu = remember { OcultarMenuAoRolar() }
    LaunchedEffect(currentRoute) { rolagemMenu.oculto = false }

    Scaffold(
        bottomBar = {
            if (emAba) {
                MenuFlutuante(
                    itens = ABAS.map { ItemMenuFlutuante(it.route, it.icon, it.label) },
                    rotaAtual = currentRoute,
                    oculto = rolagemMenu.oculto,
                    onSelecionar = { item ->
                        navController.navigate(item.rota) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        },
        containerColor = Color.Transparent
    ) { _ ->
        Column(modifier = Modifier.fillMaxSize()) {
            // Aviso de teste grátis encerrado (só quando os planos estão ligados)
            if (trialExpirado && planosHabilitados) {
                Surface(
                    color = StatusAmber.copy(alpha = 0.18f),
                    modifier = Modifier.fillMaxWidth().statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = StatusAmber, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "O período de teste acabou. Escolha um plano para continuar.",
                            color = TextBlack,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { navController.navigate(Routes.Planos.route) }) {
                            Text("Ver planos", color = MeliBlue)
                        }
                    }
                }
            }
            PremiumBackground(modifier = Modifier.weight(1f)) {
                // Abas são pares (100+ por dia): só fade rápido. Telas empurradas
                // (Assistente) deslizam da direita. Referência: emilkowalski/skills
                val movimentoLigado = rememberMovimentoLigado()
                val fadeAba = tween<Float>(Duracao.Pequeno, easing = MovEaseOut)
                NavHost(
                    navController = navController,
                    startDestination = BottomNavItem.Operation.route,
                    modifier = Modifier.fillMaxSize().nestedScroll(rolagemMenu),
                    enterTransition = { fadeIn(fadeAba) },
                    exitTransition = { fadeOut(tween(Duracao.Press, easing = MovEaseOut)) },
                    popEnterTransition = { fadeIn(fadeAba) },
                    popExitTransition = { fadeOut(tween(Duracao.Press, easing = MovEaseOut)) }
                ) {
                    composable(
                        BottomNavItem.Assistente.route,
                        enterTransition = {
                            if (movimentoLigado)
                                slideInHorizontally(tween(Duracao.Painel, easing = MovEaseInOut)) { it } +
                                    fadeIn(tween(Duracao.Press))
                            else fadeIn(fadeAba)
                        },
                        popExitTransition = {
                            if (movimentoLigado)
                                slideOutHorizontally(tween(Duracao.Painel, easing = MovEaseInOut)) { it } +
                                    fadeOut(tween(Duracao.Press))
                            else fadeOut(tween(Duracao.Press))
                        }
                    ) {
                        val operationEntry = remember(it) { navController.getBackStackEntry(BottomNavItem.Operation.route) }
                        val operationalViewModel: OperationalViewModel = viewModel(operationEntry)
                        val currentTurno by operationalViewModel.turnoAtual.collectAsState()
                        AssistenteScreen(
                            baseId = baseId,
                            userId = userId,
                            userRole = userRole,
                            onBack = { navController.popBackStack(BottomNavItem.Operation.route, false) },
                            onAddToScaleAction = { motoristaId, nome, ondaIndex, vaga, rota, sacas ->
                                operationalViewModel.addMotoristaToOndaWithDetails(ondaIndex, motoristaId, nome, vaga, rota, sacas)
                            },
                            onUpdateInScaleAction = { motoristaId, ondaIndex, vaga, rota, sacas ->
                                operationalViewModel.updateMotoristaInOndaByDetails(ondaIndex, motoristaId, vaga, rota, sacas)
                            },
                            onBulkActions = { actions ->
                                operationalViewModel.bulkApplyScaleActions(actions)
                            },
                            onSendNotification = { motoristaId, nome, body ->
                                operationalViewModel.sendNotificationBatch(motoristaId, nome, body)
                            },
                            onRemoveFromScaleAction = { motoristaId, ondaIndex ->
                                operationalViewModel.removeMotoristaFromOnda(ondaIndex, motoristaId)
                            },
                            onInputFocusChange = { },
                            turno = currentTurno
                        )
                    }
                    composable(BottomNavItem.Operation.route) {
                        OperationalDashboardScreen(
                            baseId = baseId,
                            onOpenAssistente = { navController.navigate(BottomNavItem.Assistente.route) }
                        )
                    }
                    composable(BottomNavItem.Availability.route) {
                        val disponibilidadeViewModel: DisponibilidadeViewModel = viewModel()
                        AvailabilityScreen(
                            baseId = baseId,
                            viewModel = disponibilidadeViewModel
                        )
                    }
                    composable(BottomNavItem.Configuration.route) {
                        AdminPanelScreen(
                            baseId = baseId,
                            userId = userId,
                            userRole = userRole,
                            onLocationConfigClick = { navController.navigate(ROTA_LOCAL) },
                            onUserManagementClick = { navController.navigate(ROTA_EQUIPE) },
                            onQuinzenaClick = { navController.navigate(ROTA_QUINZENA) },
                            onDevolucaoClick = { navController.navigate(Routes.AdminDevolucoes.route) },
                            onPnrClick = { navController.navigate(ROTA_PNR) },
                            onPlanosClick = { navController.navigate(Routes.Planos.route) },
                            showPlanosButton = planosHabilitados,
                            onFeedbackClick = { navController.navigate(Routes.AdminFeedback.route) },
                            onLogout = onLogout
                        )
                    }
                    composable(ROTA_LOCAL) {
                        LocationConfigOSMScreen(
                            baseId = baseId,
                            onVoltar = { navController.popBackStack() }
                        )
                    }
                    composable(ROTA_EQUIPE) {
                        val adminViewModel: AdminViewModel = viewModel()
                        UserManagementScreen(
                            navController = navController,
                            viewModel = adminViewModel,
                            baseId = baseId,
                            currentUserId = userId
                        )
                    }
                    composable(Routes.Planos.route) {
                        PlanosScreen(
                            baseId = baseId,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(ROTA_QUINZENA) {
                        QuinzenaListScreen(
                            baseId = baseId,
                            onBack = { navController.popBackStack() },
                            onMotoristaClick = { motoristaId ->
                                navController.navigate("$ROTA_QUINZENA_MOTORISTA/$motoristaId")
                            }
                        )
                    }
                    composable("$ROTA_QUINZENA_MOTORISTA/{motoristaId}") { backStackEntry ->
                        val motoristaId = backStackEntry.arguments?.getString("motoristaId") ?: ""
                        val quinzenaViewModel: QuinzenaViewModel = viewModel()
                        DriverQuinzenaScreen(
                            baseId = baseId,
                            motoristaId = motoristaId,
                            viewModel = quinzenaViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.AdminFeedback.route) {
                        AdminFeedbackScreen(
                            baseId = baseId,
                            adminId = userId,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    // PNR: lista e envio compartilham o ViewModel (a mensagem de
                    // "enviado" aparece ao voltar para a lista)
                    composable(ROTA_PNR) { entrada ->
                        PnrAdminScreen(
                            baseId = baseId,
                            viewModel = viewModel<PnrViewModel>(entrada),
                            onNovo = { navController.navigate(ROTA_PNR_NOVO) },
                            onMotorista = { id -> navController.navigate("$ROTA_PNR_DO_MOTORISTA/$id") },
                            onVoltar = { navController.popBackStack() }
                        )
                    }
                    composable("$ROTA_PNR_DO_MOTORISTA/{motoristaId}") { entrada ->
                        val listaEntry = remember(entrada) { navController.getBackStackEntry(ROTA_PNR) }
                        PnrDoMotoristaScreen(
                            baseId = baseId,
                            motoristaId = entrada.arguments?.getString("motoristaId").orEmpty(),
                            viewModel = viewModel<PnrViewModel>(listaEntry),
                            onVoltar = { navController.popBackStack(ROTA_PNR, false) }
                        )
                    }
                    composable(ROTA_PNR_NOVO) { entrada ->
                        val listaEntry = remember(entrada) { navController.getBackStackEntry(ROTA_PNR) }
                        PnrNovoScreen(
                            baseId = baseId,
                            viewModel = viewModel<PnrViewModel>(listaEntry),
                            onVoltar = { navController.popBackStack(ROTA_PNR, false) }
                        )
                    }

                    // Devolução: lista e detalhes compartilham o mesmo ViewModel
                    // (escopo da entrada da lista), sem recarregar tudo ao abrir um motorista
                    composable(Routes.AdminDevolucoes.route) { entrada ->
                        val devolucaoViewModel: DevolucaoViewModel = viewModel(entrada)
                        AdminDevolucoesScreen(
                            baseId = baseId,
                            onDismiss = { navController.popBackStack() },
                            onMotoristaClick = { motoristaId, _ ->
                                navController.navigate("${Routes.AdminDevolucaoDetalhes.route}/$motoristaId")
                            },
                            viewModel = devolucaoViewModel
                        )
                    }
                    composable("${Routes.AdminDevolucaoDetalhes.route}/{motoristaId}") { backStackEntry ->
                        val listaEntry = remember(backStackEntry) { navController.getBackStackEntry(Routes.AdminDevolucoes.route) }
                        val devolucaoViewModel: DevolucaoViewModel = viewModel(listaEntry)
                        val motoristaId = backStackEntry.arguments?.getString("motoristaId") ?: ""
                        var motoristaNome by remember { mutableStateOf("") }
                        LaunchedEffect(motoristaId, baseId) {
                            if (motoristaId.isNotEmpty() && baseId.isNotEmpty()) {
                                motoristaNome = MotoristaRepository().getMotoristaNome(motoristaId, baseId) ?: "Motorista"
                            }
                        }
                        AdminDevolucaoDetalhesScreen(
                            baseId = baseId,
                            motoristaId = motoristaId,
                            motoristaNome = motoristaNome,
                            onDismiss = { navController.popBackStack() },
                            viewModel = devolucaoViewModel
                        )
                    }
                }
            }
        }
    }
}
