package com.controleescalas.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.controleescalas.app.data.SessionManager
import com.controleescalas.app.data.models.SavedSession
import com.controleescalas.app.data.repositories.BaseRepository
import com.controleescalas.app.ui.screens.*
import com.controleescalas.app.ui.screens.DriverAppScaffold
import com.controleescalas.app.ui.viewmodels.DevolucaoViewModel
import com.controleescalas.app.ui.theme.ControleEscalasTheme
import com.controleescalas.app.ui.theme.Duracao
import com.controleescalas.app.ui.theme.MovEaseInOut
import com.controleescalas.app.ui.theme.MovEaseOut
import com.controleescalas.app.ui.theme.Movimento
import com.controleescalas.app.ui.viewmodels.AdminViewModel
import com.controleescalas.app.ui.viewmodels.CreateBaseViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.launch

/**
 * AppNavHost
 *
 * Navegação básica entre as telas.
 * Gerencia o estado de autenticação e roteamento.
 */

sealed class Routes(val route: String) {
    object Splash : Routes("splash")
    object AccountSelection : Routes("account_selection")
    object Main : Routes("main")
    object CreateBase : Routes("create_base")
    object DriverHome : Routes("driver_home")
    object OperationalDashboard : Routes("operational_dashboard")
    object AdminFeedback : Routes("admin_feedback")
    object SuperAdminApp : Routes("superadmin_app") // ✅ NOVO: App dedicado do Super Admin
    object AdminDevolucoes : Routes("admin_devolucoes")
    object AdminDevolucaoDetalhes : Routes("admin_devolucao_detalhes")
    object Planos : Routes("planos")
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionManager = remember { SessionManager(context) }

    // Estado para manter os dados do usuário logado na memória durante a sessão
    val currentUserId = remember { mutableStateOf<String?>(FirebaseAuth.getInstance().currentUser?.uid) }
    val currentUserBaseId = remember { mutableStateOf<String?>(null) }
    val currentUserRole = remember { mutableStateOf<String?>(null) }
    val isLoggingOut = remember { mutableStateOf(false) }

    NavHost(
        navController = navController,
        startDestination = Routes.Splash.route,
        // Telas empurradas deslizam da direita (300ms, ease-in-out); pop desliza de volta.
        // O splash aparece em fade e, com "remover animações" do sistema, tudo é fade.
        enterTransition = {
            if (Movimento.ligado(context) && initialState.destination.route != Routes.Splash.route)
                slideInHorizontally(tween(Duracao.Painel, easing = MovEaseInOut)) { it } + fadeIn(tween(Duracao.Press))
            else fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut))
        },
        exitTransition = { fadeOut(tween(Duracao.Press, easing = MovEaseOut)) },
        popEnterTransition = { fadeIn(tween(Duracao.Pequeno, easing = MovEaseOut)) },
        popExitTransition = {
            if (Movimento.ligado(context) && targetState.destination.route != Routes.Splash.route)
                slideOutHorizontally(tween(Duracao.Painel, easing = MovEaseInOut)) { it } + fadeOut(tween(Duracao.Press))
            else fadeOut(tween(Duracao.Press, easing = MovEaseOut))
        }
    ) {

            // Splash Screen com auto-login
            composable(Routes.Splash.route) {
                SplashScreen(
                    onNavigateToMain = {
                        navController.navigate(Routes.AccountSelection.route) {
                            popUpTo(Routes.Splash.route) { inclusive = true }
                        }
                    },
                    onNavigateToApp = { userId, baseId, role ->
                        currentUserId.value = userId
                        currentUserBaseId.value = baseId
                        currentUserRole.value = role
                        
                        val destination = when (role) {
                            "motorista" -> Routes.DriverHome.route
                            "superadmin" -> Routes.SuperAdminApp.route // Super admin vai para o app dedicado
                            else -> Routes.OperationalDashboard.route
                        }
                        
                        navController.navigate(destination) {
                            popUpTo(Routes.Splash.route) { inclusive = true }
                        }
                    }
                )
            }

            // Account Selection Screen
            composable(Routes.AccountSelection.route) {
                AccountSelectionScreen(
                    onAccountSelected = { session ->
                        // ✅ NOVO: Verificar status da base antes de permitir acesso
                        scope.launch {
                            try {
                                // Super admin não precisa verificar status (pode acessar tudo)
                                if (session.userRole == "superadmin") {
                                    currentUserId.value = session.userId
                                    currentUserBaseId.value = session.baseId
                                    currentUserRole.value = session.userRole
                                    
                                    navController.navigate(Routes.SuperAdminApp.route) {
                                        popUpTo(Routes.AccountSelection.route) { inclusive = true }
                                    }
                                    return@launch
                                }
                                
                                // Verificar status da base para outros usuários
                                // Achado 10 da auditoria: getBase() retorna null
                                // tanto para "não existe" quanto para erro de
                                // rede — o usuário selecionava a conta e NADA
                                // acontecia, sem mensagem. getBaseOuErro lança
                                // em erro de rede (o catch de baixo avisa).
                                val baseRepository = BaseRepository()
                                val base = baseRepository.getBaseOuErro(session.baseId)

                                if (base == null) {
                                    println("❌ AppNav: Base ${session.baseId} não encontrada")
                                    // Não navegar - a sessão será removida na próxima validação
                                    return@launch
                                }

                                if (base.statusAprovacao != "ativa") {
                                    println("⚠️ AppNav: Base ${session.baseId} não está ativa (status: ${base.statusAprovacao})")
                                    // Não navegar - a sessão será removida na próxima validação
                                    return@launch
                                }
                                
                                // Base está ativa, permitir navegação
                                println("✅ AppNav: Base ${session.baseId} está ativa, permitindo acesso")
                                currentUserId.value = session.userId
                                currentUserBaseId.value = session.baseId
                                currentUserRole.value = session.userRole
                                
                                val destination = when (session.userRole) {
                                    "motorista" -> Routes.DriverHome.route
                                    else -> Routes.OperationalDashboard.route
                                }
                                
                                navController.navigate(destination) {
                                    popUpTo(Routes.AccountSelection.route) { inclusive = true }
                                }
                            } catch (e: Exception) {
                                println("❌ AppNav: Erro ao verificar status da base: ${e.message}")
                                e.printStackTrace()
                                // Achado 10: erro visível ao usuário (antes era
                                // só println — clique morto)
                                android.widget.Toast.makeText(
                                    context,
                                    "Não foi possível validar a conta. Verifique sua conexão e tente novamente.",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                                // Em caso de erro, não navegar (forçar revalidação)
                            }
                        }
                    },
                    onAddNewAccount = {
                        // O diálogo de login será controlado internamente na tela
                        // Não precisa navegar para outra tela
                    },
                    onBack = {
                        navController.navigate(Routes.Main.route)
                    }
                )
            }

            composable(Routes.Main.route) {
                MainScreen(
                    onCreateBaseClick = {
                        navController.navigate(Routes.CreateBase.route)
                    },
                    onExistingAccountClick = {
                        navController.navigate(Routes.AccountSelection.route)
                    }
                )
            }

            composable(Routes.CreateBase.route) {
                val viewModel: CreateBaseViewModel = viewModel()
                val successMessage by viewModel.success.collectAsState()
                val criandoBase by viewModel.isLoading.collectAsState()
                val erroCriarBase by viewModel.error.collectAsState()
                
                CreateBaseScreen(
                    onBackClick = {
                        navController.popBackStack()
                    },
                    onCreateBaseClick = { createBaseData ->
                        viewModel.createBase(createBaseData)
                    },
                    successMessage = successMessage,
                    isLoading = criandoBase,
                    errorMessage = erroCriarBase,
                    onSuccessAcknowledged = {
                        // Navegar de volta para MainScreen
                        navController.navigate(Routes.Main.route) {
                            popUpTo(Routes.CreateBase.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.DriverHome.route) {
                // IMPORTANTE: Verificar flag ANTES de ler qualquer estado
                val isLoggingOutNow = isLoggingOut.value
                if (isLoggingOutNow) {
                    println("⏭️ AppNav: Logout em andamento, não renderizando DriverAppScaffold")
                    return@composable
                }
                
                // Agora sim, ler os estados
                val motoristaId = currentUserId.value ?: ""
                val baseId = currentUserBaseId.value ?: ""
                android.util.Log.i("AppNav", "📋 [MOTORISTA] Tela DriverHome - motoristaId='$motoristaId', baseId='$baseId'")
                println("📋 AppNav: Renderizando DriverAppScaffold - motoristaId='$motoristaId', baseId='$baseId'")
                
                DriverAppScaffold(
                    motoristaId = motoristaId,
                    baseId = baseId,
                    onLogout = {
                        // Capturar valores ANTES de limpar
                        val userIdToUpdate = motoristaId
                        val baseIdToUpdate = baseId
                        
                        // Marcar que está fazendo logout para evitar recomposição
                        isLoggingOut.value = true
                        
                        // Limpar estados ANTES de navegar
                        currentUserId.value = null
                        currentUserBaseId.value = null
                        currentUserRole.value = null
                        
                        // Navegar IMEDIATAMENTE
                        navController.navigate(Routes.AccountSelection.route) {
                            popUpTo(0) { inclusive = true }
                        }
                        
                        // Salvar sessão completa em background (não bloqueia navegação)
                        scope.launch {
                            if (userIdToUpdate.isNotBlank() && baseIdToUpdate.isNotBlank()) {
                                try {
                                    println("🔍 AppNav: Buscando dados do motorista para salvar sessão...")
                                    
                                    // Buscar dados do motorista
                                    val motoristaDoc = FirebaseFirestore.getInstance()
                                        .collection("bases")
                                        .document(baseIdToUpdate)
                                        .collection("motoristas")
                                        .document(userIdToUpdate)
                                        .get()
                                        .await()
                                    
                                    // Buscar dados da base
                                    val baseDoc = FirebaseFirestore.getInstance()
                                        .collection("bases")
                                        .document(baseIdToUpdate)
                                        .get()
                                        .await()
                                    
                                    if (motoristaDoc.exists() && baseDoc.exists()) {
                                        val session = SavedSession(
                                            userId = userIdToUpdate,
                                            baseId = baseIdToUpdate,
                                            baseName = baseDoc.getString("nome") ?: "Transportadora",
                                            userName = motoristaDoc.getString("nome") ?: "Motorista",
                                            userRole = motoristaDoc.getString("papel") ?: "motorista"
                                        )
                                        
                                        sessionManager.saveSession(session)
                                        println("✅ AppNav: Sessão salva no logout - ${session.baseName} (${session.userName})")
                                    } else {
                                        println("⚠️ AppNav: Dados não encontrados no Firestore, apenas atualizando timestamp")
                                        sessionManager.updateSessionTimestamp(userIdToUpdate, baseIdToUpdate)
                                    }
                                } catch (e: Exception) {
                                    println("❌ AppNav: Erro ao salvar sessão: ${e.message}")
                                    e.printStackTrace()
                                    // Fallback: apenas atualizar timestamp
                                    try {
                                        sessionManager.updateSessionTimestamp(userIdToUpdate, baseIdToUpdate)
                                        println("✅ AppNav: Timestamp atualizado como fallback")
                                    } catch (e2: Exception) {
                                        println("❌ AppNav: Erro ao atualizar timestamp: ${e2.message}")
                                    }
                                }
                            } else {
                                println("⚠️ AppNav: userId ou baseId vazio, não salvando sessão")
                            }
                            
                            // Resetar flag SOMENTE após salvar sessão
                            isLoggingOut.value = false
                        }
                    }
                )
            }

            composable(Routes.OperationalDashboard.route) {
                // IMPORTANTE: Verificar flag ANTES de ler qualquer estado
                val isLoggingOutNow = isLoggingOut.value
                if (isLoggingOutNow) {
                    println("⏭️ AppNav: Logout em andamento, não renderizando MainAppScaffold")
                    return@composable
                }
                
                MainAppScaffold(
                    baseId = currentUserBaseId.value ?: "",
                    userId = currentUserId.value ?: "",
                    userRole = currentUserRole.value ?: "",
                    onLogout = {
                        // Capturar valores ANTES de limpar (baseId necessário
                        // para salvar a sessão sem varrer bases — achado 11)
                        val userIdToUpdate = currentUserId.value
                        val baseIdParaSessao = currentUserBaseId.value
                        val baseIdToUpdate = currentUserBaseId.value
                        
                        // Marcar que está fazendo logout para evitar recomposição
                        isLoggingOut.value = true
                        
                        // Limpar estados ANTES de navegar
                        currentUserId.value = null
                        currentUserBaseId.value = null
                        currentUserRole.value = null
                        
                        // Navegar IMEDIATAMENTE
                        navController.navigate(Routes.AccountSelection.route) {
                            popUpTo(0) { inclusive = true }
                        }
                        
                        // Salvar sessão completa em background (não bloqueia navegação)
                        scope.launch {
                            if (userIdToUpdate != null && baseIdToUpdate != null) {
                                try {
                                    println("🔍 AppNav: Buscando dados do admin para salvar sessão...")
                                    
                                    // Buscar dados do usuário (pode ser admin or auxiliar)
                                    val userDoc = FirebaseFirestore.getInstance()
                                        .collection("bases")
                                        .document(baseIdToUpdate)
                                        .collection("usuarios")
                                        .document(userIdToUpdate)
                                        .get()
                                        .await()
                                    
                                    // Buscar dados da base
                                    val baseDoc = FirebaseFirestore.getInstance()
                                        .collection("bases")
                                        .document(baseIdToUpdate)
                                        .get()
                                        .await()
                                    
                                    if (userDoc.exists() && baseDoc.exists()) {
                                        val session = SavedSession(
                                            userId = userIdToUpdate,
                                            baseId = baseIdToUpdate,
                                            baseName = baseDoc.getString("nome") ?: "Transportadora",
                                            userName = userDoc.getString("nome") ?: "Admin",
                                            userRole = userDoc.getString("papel") ?: "admin"
                                        )
                                        
                                        sessionManager.saveSession(session)
                                        println("✅ AppNav: Sessão admin salva no logout - ${session.baseName} (${session.userName})")
                                    } else {
                                        println("⚠️ AppNav: Dados admin não encontrados no Firestore, apenas atualizando timestamp")
                                        sessionManager.updateSessionTimestamp(userIdToUpdate, baseIdToUpdate)
                                    }
                                } catch (e: Exception) {
                                    println("❌ AppNav: Erro ao salvar sessão admin: ${e.message}")
                                    e.printStackTrace()
                                    // Fallback: apenas atualizar timestamp
                                    try {
                                        sessionManager.updateSessionTimestamp(userIdToUpdate, baseIdToUpdate)
                                        println("✅ AppNav: Timestamp admin atualizado como fallback")
                                    } catch (e2: Exception) {
                                        println("❌ AppNav: Erro ao atualizar timestamp admin: ${e2.message}")
                                    }
                                }
                            } else {
                                println("⚠️ AppNav: userId ou baseId null, não salvando sessão admin")
                            }
                            
                            // Resetar flag SOMENTE após salvar sessão
                            isLoggingOut.value = false
                        }
                    }
                )
            }

            // ✅ NOVO: App dedicado do Super Admin
            composable(Routes.SuperAdminApp.route) {
                SuperAdminAppScaffold(
                    superAdminId = currentUserId.value ?: "",
                    onNavigateToBase = { baseId ->
                        // Atualizar o baseId atual para que o superadmin entre como admin na transportadora
                        currentUserBaseId.value = baseId
                        // Navegar para o dashboard operacional
                        navController.navigate(Routes.OperationalDashboard.route) {
                            popUpTo(Routes.SuperAdminApp.route) { inclusive = false }
                        }
                    },
                    onLogout = {
                        // Capturar valores ANTES de limpar (baseId necessário
                        // para salvar a sessão sem varrer bases — achado 11)
                        val userIdToUpdate = currentUserId.value
                        val baseIdParaSessao = currentUserBaseId.value
                        
                        // Marcar que está fazendo logout para evitar recomposição
                        isLoggingOut.value = true
                        
                        // Limpar estados ANTES de navegar
                        currentUserId.value = null
                        currentUserBaseId.value = null
                        currentUserRole.value = null
                        
                        // Navegar IMEDIATAMENTE
                        navController.navigate(Routes.AccountSelection.route) {
                            popUpTo(0) { inclusive = true }
                        }
                        
                        // Salvar sessão completa em background (não bloqueia navegação)
                        scope.launch {
                            if (userIdToUpdate != null) {
                                try {
                                    println("🔍 AppNav: Buscando dados do super admin para salvar sessão...")

                                    // Achado 11 da auditoria: era varredura de
                                    // TODAS as bases + 1 get por base (N+1
                                    // leituras por logout). Com o baseId capturado
                                    // antes de limpar o estado, 2 leituras diretas.
                                    val baseIdSalvo = baseIdParaSessao
                                    if (!baseIdSalvo.isNullOrBlank()) {
                                        val userDoc = FirebaseFirestore.getInstance()
                                            .collection("bases")
                                            .document(baseIdSalvo)
                                            .collection("motoristas")
                                            .document(userIdToUpdate)
                                            .get()
                                            .await()
                                        if (userDoc.exists() && userDoc.getString("papel") == "superadmin") {
                                            val baseDoc = FirebaseFirestore.getInstance()
                                                .collection("bases")
                                                .document(baseIdSalvo)
                                                .get()
                                                .await()
                                            val session = SavedSession(
                                                userId = userIdToUpdate,
                                                baseId = baseIdSalvo,
                                                baseName = baseDoc.getString("nome") ?: "Transportadora",
                                                userName = userDoc.getString("nome") ?: "Super Admin",
                                                userRole = "superadmin"
                                            )
                                            sessionManager.saveSession(session)
                                            println("✅ AppNav: Sessão super admin salva no logout - ${session.baseName} (${session.userName})")
                                        } else {
                                            println("⚠️ AppNav: Super admin não encontrado na base $baseIdSalvo")
                                        }
                                    } else {
                                        println("⚠️ AppNav: Sem baseId em memória para salvar sessão do super admin")
                                    }
                                } catch (e: Exception) {
                                    println("❌ AppNav: Erro ao salvar sessão super admin: ${e.message}")
                                    e.printStackTrace()
                                }
                            } else {
                                println("⚠️ AppNav: userId null, não salvando sessão super admin")
                            }
                            
                            // Resetar flag SOMENTE após salvar sessão
                            isLoggingOut.value = false
                        }
                    }
                )
            }
    }
}

@Preview(showBackground = true, name = "App nav (Main)")
@Composable
private fun AppNavHostPreview() {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager(context) }
    
    ControleEscalasTheme {
        AppNavHost()
    }
}
