package com.controleescalas.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.data.ServidorAuth
import com.controleescalas.app.data.SessionManager
import com.controleescalas.app.data.models.SavedSession
import com.controleescalas.app.ui.components.CustomTextField
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.AppButton
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.LoginViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Tela de seleção de conta/transportadora
 * Mostra todas as transportadoras e contas do usuário
 */
@Composable
fun AccountSelectionScreen(
    onAccountSelected: (SavedSession) -> Unit,
    onAddNewAccount: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager(context) }
    val scope = rememberCoroutineScope()
    val loginViewModel: LoginViewModel = viewModel()
    
    val userSessions by sessionManager.userSessionsFlow.collectAsState(initial = com.controleescalas.app.data.models.UserSessions())
    
    // Estado para sessões válidas (bases que ainda existem)
    // IMPORTANTE: Inicializar com todas as sessões para mostrar imediatamente
    var validSessions by remember { mutableStateOf<List<com.controleescalas.app.data.models.SavedSession>>(emptyList()) }
    var isValidating by remember { mutableStateOf(false) }
    var lastValidationTime by remember { mutableStateOf(0L) }
    
    // Atualizar validSessions imediatamente quando userSessions mudar
    LaunchedEffect(userSessions.sessions.size) {
        if (userSessions.sessions.isNotEmpty() && validSessions.isEmpty()) {
            // Primeira vez ou após limpar: mostrar todas as sessões imediatamente
            validSessions = userSessions.sessions
            println("📋 AccountSelectionScreen: Mostrando ${userSessions.sessions.size} sessões imediatamente")
        }
    }
    
    // Validar sessões quando a lista mudar (com debounce para evitar loops)
    LaunchedEffect(userSessions.sessions) {
        if (userSessions.sessions.isEmpty()) {
            println("ℹ️ AccountSelectionScreen: Nenhuma sessão salva")
            validSessions = emptyList()
            isValidating = false
            return@LaunchedEffect
        }
        
        // Debounce: não validar se já validou há menos de 2 segundos
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastValidationTime < 2000) {
            println("⏭️ AccountSelectionScreen: Validação ignorada (muito recente)")
            return@LaunchedEffect
        }
        
        // Evitar validação simultânea
        if (isValidating) {
            println("⏭️ AccountSelectionScreen: Validação já em andamento, ignorando")
            return@LaunchedEffect
        }
        
    println("🔍 AccountSelectionScreen: Validando ${userSessions.sessions.size} sessões...")
    isValidating = true
    lastValidationTime = currentTime
    
    // Remover duplicatas antes de validar
    sessionManager.removeDuplicateSessions()
    
    // Adicionar delay para garantir que Firebase está pronto
    kotlinx.coroutines.delay(500L)
    
    val valid = mutableListOf<com.controleescalas.app.data.models.SavedSession>()
    val invalid = mutableListOf<com.controleescalas.app.data.models.SavedSession>()
    
    // ✅ VALIDAR TODAS as sessões, independente de quando foram salvas
    for (session in userSessions.sessions) {
        try {
            val isValid = sessionManager.validateSession(session)
            if (isValid) {
                valid.add(session)
                println("✅ AccountSelectionScreen: Sessão válida - ${session.baseName} (${session.userName})")
            } else {
                invalid.add(session)
                println("⚠️ AccountSelectionScreen: Sessão inválida (base não aprovada) - ${session.baseName} (${session.userName})")
            }
        } catch (e: Exception) {
            println("❌ AccountSelectionScreen: Erro ao validar sessão ${session.baseName}: ${e.message}")
            e.printStackTrace()
            // Em caso de erro, considerar inválida para forçar revalidação
            invalid.add(session)
            println("⚠️ AccountSelectionScreen: Sessão marcada como inválida devido a erro de validação")
        }
    }
        
        validSessions = valid
        isValidating = false
        
        println("✅ AccountSelectionScreen: Validação concluída - ${valid.size} válidas, ${invalid.size} inválidas")
        
        // Remover sessões inválidas APENAS se realmente inválidas (não por erro)
        if (invalid.isNotEmpty()) {
            println("⚠️ AccountSelectionScreen: Removendo ${invalid.size} sessões inválidas...")
            // Remover em batch para evitar múltiplos disparos do LaunchedEffect
            scope.launch {
                invalid.forEach { session ->
                    sessionManager.removeSession(session.userId, session.baseId)
                }
                // Pequeno delay após remoção para evitar loop
                kotlinx.coroutines.delay(1000L)
            }
        }
    }
    
    // Usar sessões válidas ao invés de todas as sessões
    val groupedSessions = remember(validSessions) {
        validSessions.groupBy { it.baseId }
    }
    
    // Estado para controlar o diálogo de login
    var showLoginDialog by remember { mutableStateOf(false) }
    var telefone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var confirmarPinDe by remember { mutableStateOf<String?>(null) }
    
    val isLoading by loginViewModel.isLoading.collectAsState()
    val error by loginViewModel.error.collectAsState()
    val loginResult by loginViewModel.loginResult.collectAsState()
    
    // Processar resultado do login
    LaunchedEffect(loginResult) {
        loginResult?.let { result ->
            when (result) {
                is com.controleescalas.app.data.LoginResult.Success -> {
                    // Salvar sessão
                    // IMPORTANTE: Usar motoristaId (ID do documento), não telefone
                    val session = SavedSession(
                        userId = result.motoristaId, // ID do documento do motorista/admin
                        baseId = result.baseId,
                        baseName = result.baseName.ifBlank { "Transportadora" },
                        userName = result.nome,
                        userRole = result.papel,
                        telefone = telefone.filter { it.isDigit() }
                    )

                    // Aguardar salvamento antes de navegar
                    scope.launch {
                        sessionManager.saveSession(session)
                        println("✅ AccountSelectionScreen: Sessão salva - ${session.baseName} (${session.userName})")
                        
                        // Fechar diálogo e limpar campos
                        showLoginDialog = false
                        val telefoneSalvo = telefone
                        telefone = ""
                        pin = ""
                        loginViewModel.clearMessages()
                        confirmarPinDe = null
                        
                        // Navegar para a tela apropriada
                        onAccountSelected(session)
                    }
                }
                is com.controleescalas.app.data.LoginResult.Error -> {
                    // Erro será mostrado no diálogo
                }
            }
        }
    }
    
    val fecharFormulario = {
        showLoginDialog = false
        telefone = ""
        pin = ""
        loginViewModel.clearMessages()
        confirmarPinDe = null
    }
    val entrar = {
        if (telefone.isNotBlank() && pin.isNotBlank() && !isLoading) {
            loginViewModel.login(telefone, pin)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            com.controleescalas.app.ui.components.AppTopBar(
                title = "Entrar",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onBack
            )
        }
    ) { paddingValues ->
        PremiumBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding()),
            faixaAmarela = true
        ) {
            if (groupedSessions.isEmpty()) {
                // Sem conta salva: o formulário já aparece na tela
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                "Entre na sua conta",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextBlack
                            )
                            Text(
                                "Use o telefone e o PIN que a sua base cadastrou para você.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextGrayLightMode
                            )
                            FormularioEntrar(
                                telefone = telefone,
                                onTelefone = { if (!isLoading) telefone = it },
                                pin = pin,
                                onPin = { if (!isLoading) pin = it },
                                erro = error,
                                carregando = isLoading,
                                onEntrar = entrar
                            )
                        }
                    }
                    Text(
                        "Esqueceu o PIN? Peça para o administrador da sua base.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, top = 8.dp, end = 16.dp,
                        bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Escolha uma conta",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TextBlack
                                )
                                Text(
                                    "Contas que já entraram neste celular.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextGrayLightMode
                                )
                            }
                        }
                    }
                    groupedSessions.forEach { (_, sessions) ->
                        item {
                            TransportadoraCard(
                                baseName = sessions.first().baseName,
                                accounts = sessions,
                                onAccountClick = { session ->
                                    scope.launch {
                                        if (!ServidorAuth.temAcesso(session.baseId, session.userId)) {
                                            // Conta salva antes do login no servidor: confirmar o PIN uma vez
                                            telefone = session.telefone
                                            pin = ""
                                            confirmarPinDe = session.userName
                                            showLoginDialog = true
                                            return@launch
                                        }
                                        sessionManager.saveSession(session)
                                        onAccountSelected(session)
                                    }
                                },
                                onRemoveAccount = { session ->
                                    scope.launch {
                                        sessionManager.removeSession(session.userId, session.baseId)
                                        ServidorAuth.sair(session.baseId)
                                    }
                                }
                            )
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = { showLoginDialog = true },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MeliBlue),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MeliBlue)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Entrar com outra conta", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // Entrar com outra conta / confirmar PIN de conta antiga
    if (showLoginDialog) {
        AlertDialog(
            onDismissRequest = fecharFormulario,
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    if (confirmarPinDe != null) "Confirme seu PIN" else "Entrar com outra conta",
                    color = TextBlack,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                ) {
                    confirmarPinDe?.let { nome ->
                        Text(
                            "Por segurança, digite o PIN de $nome uma vez para continuar.",
                            color = TextGrayLightMode,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    FormularioEntrar(
                        telefone = telefone,
                        onTelefone = { if (!isLoading) telefone = it },
                        pin = pin,
                        onPin = { if (!isLoading) pin = it },
                        erro = error,
                        carregando = isLoading,
                        onEntrar = entrar,
                        telefoneTravado = confirmarPinDe != null
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = fecharFormulario) {
                    Text("Cancelar", color = TextGrayLightMode)
                }
            }
        )
    }
}

/** Telefone + PIN + erro + botão Entrar (usado na tela e no diálogo). */
@Composable
private fun FormularioEntrar(
    telefone: String,
    onTelefone: (String) -> Unit,
    pin: String,
    onPin: (String) -> Unit,
    erro: String?,
    carregando: Boolean,
    onEntrar: () -> Unit,
    telefoneTravado: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        com.controleescalas.app.ui.components.CampoTelefone(
            value = telefone,
            onValueChange = onTelefone,
            enabled = !carregando && !telefoneTravado
        )
        com.controleescalas.app.ui.components.CampoPin(
            value = pin,
            onValueChange = onPin,
            enabled = !carregando,
            onDone = onEntrar
        )
        if (erro != null) {
            Surface(
                color = StatusError.copy(alpha = 0.08f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ErrorOutline, null, tint = StatusError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(erro, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        }
        AppButton(
            text = "Entrar",
            onClick = onEntrar,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = telefone.isNotBlank() && pin.isNotBlank() && !carregando,
            isLoading = carregando
        )
    }
}

private fun rotuloPapel(papel: String): String = when (papel.lowercase()) {
    "admin" -> "Admin"
    "auxiliar" -> "Auxiliar"
    "superadmin" -> "Superadmin"
    else -> "Motorista"
}

private fun corPapel(papel: String): Color = when (papel.lowercase()) {
    "admin", "superadmin" -> MeliBlue
    "auxiliar" -> StatusAmber
    else -> NeonGreen
}

/** Uma base com as contas salvas dela, sempre abertas (antes ficavam recolhidas). */
@Composable
fun TransportadoraCard(
    baseName: String,
    accounts: List<SavedSession>,
    onAccountClick: (SavedSession) -> Unit,
    onRemoveAccount: (SavedSession) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp)
        ) {
            Icon(Icons.Default.Warehouse, null, tint = TextGrayLightMode, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                baseName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextGrayLightMode
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                accounts.forEachIndexed { i, account ->
                    if (i > 0) HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(start = 72.dp))
                    AccountRowCard(
                        account = account,
                        onClick = { onAccountClick(account) },
                        onRemove = { onRemoveAccount(account) }
                    )
                }
            }
        }
    }
}

@Composable
fun AccountRowCard(
    account: SavedSession,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val ultimoAcesso = remember(account.lastAccessTimestamp) {
        SimpleDateFormat("dd/MM 'às' HH:mm", Locale.forLanguageTag("pt-BR"))
            .format(Date(account.lastAccessTimestamp))
    }
    val iniciais = remember(account.userName) {
        account.userName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { p ->
            when {
                p.size >= 2 -> "${p.first().first()}${p.last().first()}"
                p.size == 1 -> p.first().take(1)
                else -> "?"
            }
        }.uppercase()
    }
    val cor = corPapel(account.userRole)
    var showDeleteDialog by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(MeliYellow),
            contentAlignment = Alignment.Center
        ) {
            Text(iniciais, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextBlack)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                account.userName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = TextBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                rotuloPapel(account.userRole),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = cor,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(cor.copy(alpha = 0.12f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Último acesso em $ultimoAcesso",
                style = MaterialTheme.typography.bodySmall,
                color = TextGrayLightMode,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = { showDeleteDialog = true }) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Remover conta", tint = TextGrayLightMode)
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            title = { Text("Remover conta?", color = TextBlack, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "${account.userName} sai da lista deste celular. Para entrar de novo, vai precisar do telefone e do PIN.",
                    color = TextGrayLightMode
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRemove()
                    showDeleteDialog = false
                }) { Text("Remover", color = StatusError, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancelar", color = MeliBlue) }
            }
        )
    }
}
