package com.controleescalas.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomNavItem(val route: String, val icon: ImageVector, val label: String) {
    object Operation : BottomNavItem("operation", Icons.Default.LocalShipping, "Operação")
    object Availability : BottomNavItem("availability", Icons.Default.EventAvailable, "Disponibilidade")
    object Configuration : BottomNavItem("configuration", Icons.Default.GridView, "Mais")
    // Assistente acessível apenas pelo botão Chat em Operações do Dia
    object Assistente : BottomNavItem("assistente", Icons.AutoMirrored.Filled.Chat, "Assistente")
}
