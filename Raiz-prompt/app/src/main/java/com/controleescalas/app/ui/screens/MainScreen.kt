package com.controleescalas.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.controleescalas.app.R
import com.controleescalas.app.ui.components.AppButton
import com.controleescalas.app.ui.theme.*

/**
 * Boas-vindas, no estilo da abertura dos apps do Mercado Livre: topo amarelo com a
 * marca e o que o app faz; embaixo, uma folha branca com as duas ações.
 * Entrar é a ação principal (quase todo mundo já tem conta); criar transportadora
 * é a secundária.
 */
@Composable
fun MainScreen(
    onCreateBaseClick: () -> Unit,
    onExistingAccountClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MeliYellow)
    ) {
        // Topo amarelo: marca + proposta
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .statusBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            // Ícone do app: o launcher é adaptativo (XML), então monta o fundo
            // aqui e usa só a camada do desenho (PNG)
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .shadow(6.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFFFD600)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(72.dp).scale(1.45f)
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "Controle de Escalas",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TextBlack
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "A operação do galpão na palma da mão.",
                style = MaterialTheme.typography.titleMedium,
                color = TextBlack.copy(alpha = 0.75f)
            )
            Spacer(Modifier.height(28.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Destaque(Icons.Default.FormatListNumbered, "Escala do dia por ondas, com vaga e rota")
                Destaque(Icons.Default.Campaign, "Motorista chamado na hora, direto no celular")
                Destaque(Icons.Default.MyLocation, "Status de cada motorista até o carregamento")
            }
        }

        // Folha branca com as ações
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Bem-vindo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextBlack
                )
                Text(
                    "Entre com o telefone e o PIN que a sua base cadastrou.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
                Spacer(Modifier.height(4.dp))
                AppButton(
                    text = "Entrar",
                    onClick = onExistingAccountClick,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                )
                OutlinedButton(
                    onClick = onCreateBaseClick,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MeliBlue),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MeliBlue)
                ) {
                    Text("Criar transportadora", fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "Criar transportadora é para quem vai administrar uma base nova.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun Destaque(icone: ImageVector, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icone, contentDescription = null, tint = TextBlack, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(texto, style = MaterialTheme.typography.bodyLarge, color = TextBlack)
    }
}
