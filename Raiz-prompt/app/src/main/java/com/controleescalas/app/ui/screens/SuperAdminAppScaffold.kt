package com.controleescalas.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.controleescalas.app.data.FirebaseManager
import com.controleescalas.app.data.NotificationService
import com.controleescalas.app.data.models.FeedbackStatus
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.components.ItemMenuFlutuante
import com.controleescalas.app.ui.components.MenuFlutuante
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.BaseApprovalViewModel
import com.controleescalas.app.ui.viewmodels.FeedbackViewModel
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.Query

private const val ROTA_TRANSPORTADORAS = "superadmin_transportadoras"
private const val ROTA_FEEDBACKS = "superadmin_feedbacks"
private const val ROTA_CONTA = "superadmin_conta"

private val ITENS_MENU = listOf(
    ItemMenuFlutuante(ROTA_TRANSPORTADORAS, Icons.Default.Business, "Transportadoras"),
    ItemMenuFlutuante(ROTA_FEEDBACKS, Icons.Default.Forum, "Feedbacks"),
    ItemMenuFlutuante(ROTA_CONTA, Icons.Default.Person, "Conta")
)

/**
 * App do Super Admin, enxuto em três abas: Transportadoras, Feedbacks e Conta.
 * As listas ficam em ViewModels deste nível, então os avisos do menu (pendentes,
 * feedbacks novos) acompanham na hora o que é aprovado ou lido.
 */
@Composable
fun SuperAdminAppScaffold(
    superAdminId: String,
    onNavigateToBase: (String) -> Unit,
    onLogout: () -> Unit
) {
    val navController = rememberNavController()
    val rotaAtual = navController.currentBackStackEntryAsState().value?.destination?.route
    val context = LocalContext.current
    val notificacoes = remember { NotificationService(context) }

    val basesVm: BaseApprovalViewModel = viewModel()
    val feedbackVm: FeedbackViewModel = viewModel()

    val bases by basesVm.bases.collectAsState()
    val carregandoBases by basesVm.isLoading.collectAsState()
    val processando by basesVm.processando.collectAsState()
    val mensagem by basesVm.message.collectAsState()
    val erro by basesVm.error.collectAsState()
    val feedbacks by feedbackVm.feedbacks.collectAsState()

    var detalheId by rememberSaveable { mutableStateOf<String?>(null) }
    val baseDetalhe = bases.find { it.id == detalheId }

    // Rejeitar/excluir nos detalhes remove a base da lista: volta para a lista
    LaunchedEffect(detalheId, baseDetalhe, carregandoBases) {
        if (detalheId != null && baseDetalhe == null && !carregandoBases) detalheId = null
    }
    BackHandler(enabled = detalheId != null) { detalheId = null }

    LaunchedEffect(Unit) {
        basesVm.loadBases()
        feedbackVm.carregarTodosFeedbacks()
    }

    // Avisos de novidade: a primeira leitura só registra o que já existe;
    // o que chegar depois gera notificação e recarrega a lista correspondente
    DisposableEffect(Unit) {
        val firestore = FirebaseManager.firestore
        var primeiraBases = true
        var primeiraFeedbacks = true

        val ouvinteBases = firestore.collection("bases")
            .whereEqualTo("statusAprovacao", "pendente")
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener
                if (primeiraBases) { primeiraBases = false; return@addSnapshotListener }
                val novas = snap.documentChanges.filter { it.type == DocumentChange.Type.ADDED }
                if (novas.isEmpty()) return@addSnapshotListener
                novas.forEach { mudanca ->
                    notificacoes.sendSuperAdminNovaBaseNotification(
                        transportadoraNome = mudanca.document.getString("transportadora") ?: "Transportadora",
                        baseNome = mudanca.document.getString("nome") ?: "Base"
                    )
                }
                basesVm.loadBases(forcar = true)
            }

        val ouvinteFeedbacks = firestore.collection("feedbacks")
            .orderBy("data", Query.Direction.DESCENDING)
            .limit(10)
            .addSnapshotListener { snap, e ->
                if (e != null || snap == null) return@addSnapshotListener
                if (primeiraFeedbacks) { primeiraFeedbacks = false; return@addSnapshotListener }
                val novos = snap.documentChanges.filter { it.type == DocumentChange.Type.ADDED }
                if (novos.isEmpty()) return@addSnapshotListener
                novos.forEach { mudanca ->
                    notificacoes.sendSuperAdminNovoFeedbackNotification(
                        adminNome = mudanca.document.getString("adminNome") ?: "Admin",
                        baseNome = mudanca.document.getString("baseNome") ?: "Base",
                        mensagem = mudanca.document.getString("mensagem") ?: ""
                    )
                }
                feedbackVm.carregarTodosFeedbacks()
            }

        onDispose {
            ouvinteBases.remove()
            ouvinteFeedbacks.remove()
        }
    }

    val comAviso = buildSet {
        if (bases.any { it.statusAprovacao == "pendente" }) add(ROTA_TRANSPORTADORAS)
        if (feedbacks.any { it.status == FeedbackStatus.NOVO }) add(ROTA_FEEDBACKS)
    }

    // Menu some ao rolar para baixo e volta ao rolar para cima
    val rolagemMenu = remember { com.controleescalas.app.ui.components.OcultarMenuAoRolar() }
    LaunchedEffect(rotaAtual, detalheId) { rolagemMenu.oculto = false }
    val menuOculto = rolagemMenu.oculto

    // Avisos das ações (aprovar, rejeitar...) num snackbar escuro acima do menu
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(mensagem, erro) {
        val texto = erro ?: mensagem ?: return@LaunchedEffect
        basesVm.clearMessages()
        snackbar.showSnackbar(texto)
    }

    val espacoInferior = 84.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val emDetalhe = detalheId != null && baseDetalhe != null && rotaAtual == ROTA_TRANSPORTADORAS

    Scaffold(
        topBar = {
            when {
                emDetalhe -> AppTopBar(
                    title = "Detalhes",
                    navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                    onNavigationClick = { detalheId = null }
                )
                rotaAtual == ROTA_CONTA -> AppTopBar(title = "Minha conta")
                else -> AppTopBar(title = "Super Admin")
            }
        },
        bottomBar = {
            if (!emDetalhe) {
                MenuFlutuante(
                    itens = ITENS_MENU,
                    rotaAtual = rotaAtual,
                    comAviso = comAviso,
                    oculto = menuOculto,
                    onSelecionar = { item ->
                        detalheId = null
                        navController.navigate(item.rota) {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        },
        snackbarHost = {
            SnackbarHost(snackbar) { dados ->
                Snackbar(
                    snackbarData = dados,
                    containerColor = TextBlack,
                    contentColor = Color.White,
                    modifier = Modifier.padding(bottom = if (emDetalhe) 0.dp else 72.dp)
                )
            }
        },
        containerColor = Color.Transparent
    ) { padding ->
        PremiumBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            faixaAmarela = true
        ) {
            NavHost(
                navController = navController,
                startDestination = ROTA_TRANSPORTADORAS,
                modifier = Modifier.nestedScroll(rolagemMenu),
                enterTransition = { fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut)) },
                exitTransition = { fadeOut(tween(Duracao.Press, easing = MovEaseOut)) },
                popEnterTransition = { fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut)) },
                popExitTransition = { fadeOut(tween(Duracao.Press, easing = MovEaseOut)) }
            ) {
                composable(ROTA_TRANSPORTADORAS) {
                    val base = baseDetalhe
                    if (detalheId != null && base != null) {
                        SuperAdminBaseDetalhesScreen(
                            base = base,
                            processando = processando == base.id,
                            onEntrar = { onNavigateToBase(base.id) },
                            onAprovar = { basesVm.aprovarBase(base.id, superAdminId) },
                            onRejeitar = { basesVm.rejeitarBase(base.id, superAdminId) },
                            onExcluir = { basesVm.deletarBase(base.id, superAdminId) },
                            onEditar = { nome, transportadora ->
                                basesVm.editarBase(base.id, nome, transportadora, superAdminId)
                            },
                            espacoInferior = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                        )
                    } else {
                        SuperAdminTransportadorasScreen(
                            bases = bases,
                            carregando = carregandoBases,
                            processando = processando,
                            onAtualizar = { basesVm.loadBases(forcar = true) },
                            onEntrar = onNavigateToBase,
                            onVerDetalhes = { detalheId = it },
                            onAprovar = { basesVm.aprovarBase(it.id, superAdminId) },
                            onRejeitar = { basesVm.rejeitarBase(it.id, superAdminId) },
                            espacoInferior = espacoInferior
                        )
                    }
                }

                composable(ROTA_FEEDBACKS) {
                    SuperAdminFeedbackScreen(
                        superAdminId = superAdminId,
                        viewModel = feedbackVm,
                        espacoInferior = espacoInferior
                    )
                }

                composable(ROTA_CONTA) {
                    SuperAdminContaScreen(
                        superAdminId = superAdminId,
                        onLogout = onLogout,
                        espacoInferior = espacoInferior
                    )
                }
            }
        }
    }
}
