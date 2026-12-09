package com.controleescalas.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.controleescalas.app.data.SessionManager
import com.controleescalas.app.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Tela inicial do app com animação e auto-login
 */
@Composable
fun SplashScreen(
    onNavigateToMain: () -> Unit,
    onNavigateToApp: (String, String, String) -> Unit // userId, baseId, role
) {
    val context = LocalContext.current
    val sessionManager = remember { SessionManager(context) }
    
    // Pulso discreto do logo (respiração) — parado quando o sistema pede menos movimento
    val movimentoLigado = rememberMovimentoLigado()
    val scale: Float = if (movimentoLigado) {
        val infiniteTransition = rememberInfiniteTransition(label = "splash_animation")
        val animado by infiniteTransition.animateFloat(
            initialValue = 0.98f,
            targetValue = 1.04f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = MovEaseInOut),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scale_animation"
        )
        animado
    } else {
        1f
    }
    
    // Verificar sessão ativa
    LaunchedEffect(Unit) {
        delay(1500) // Mostrar logo por 1.5 segundos

        // GATE DE VERSÃO: garantir a claim "v" ANTES de qualquer leitura no
        // Firestore (as rules negam leitura de apps sem versão registrada).
        // O MainApp já dispara o registro em paralelo; normalmente o fast path
        // cai aqui e retorna na hora. Na 1ª abertura pode esperar o backend
        // (Render frio: até ~65s — o OkHttp do VersaoGate já tem esse timeout).
        com.controleescalas.app.data.VersaoGate.registrar()

        val lastSession = sessionManager.getLastActiveSession()
        
        if (lastSession != null) {
            // Validar se sessão ainda é válida
            val isValid = sessionManager.validateSession(lastSession)

            if (isValid && !com.controleescalas.app.data.ServidorAuth.temAcesso(lastSession.baseId, lastSession.userId)) {
                // Conta salva antes do login no servidor: a seleção de contas pede o PIN
                onNavigateToMain()
            } else if (isValid) {
                // Auto-login
                onNavigateToApp(
                    lastSession.userId,
                    lastSession.baseId,
                    lastSession.userRole
                )
            } else {
                // Sessão expirada, ir para seleção de contas
                onNavigateToMain()
            }
        } else {
            // Sem sessão, ir para tela principal
            onNavigateToMain()
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MeliYellow, Color.White, Color.White)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Logo/Título com animação
            Text(
                text = "CONTROLE DE\nESCALAS",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 36.sp,
                    lineHeight = 42.sp
                ),
                color = TextBlack,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
            )

            // Indicador de loading
            CircularProgressIndicator(
                color = MeliBlue,
                strokeWidth = 3.dp,
                modifier = Modifier.size(40.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Carregando...",
                style = MaterialTheme.typography.bodyMedium,
                color = TextGrayLightMode
            )
        }
    }
}

