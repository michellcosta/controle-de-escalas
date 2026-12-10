package com.controleescalas.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.controleescalas.app.ui.theme.*

/**
 * Esconde o menu ao rolar para baixo e mostra ao rolar para cima.
 * Usa só a rolagem que de fato aconteceu: em tela curta (que não rola)
 * o menu nunca some, e puxar para baixo no topo sempre traz ele de volta.
 */
class OcultarMenuAoRolar : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
    var oculto by mutableStateOf(false)

    override fun onPostScroll(
        consumed: androidx.compose.ui.geometry.Offset,
        available: androidx.compose.ui.geometry.Offset,
        source: androidx.compose.ui.input.nestedscroll.NestedScrollSource
    ): androidx.compose.ui.geometry.Offset {
        if (consumed.y < -6f) oculto = true
        else if (consumed.y > 6f || available.y > 6f) oculto = false
        return androidx.compose.ui.geometry.Offset.Zero
    }
}

data class ItemMenuFlutuante(
    val rota: String,
    val icone: ImageVector,
    val rotulo: String
)

/**
 * Menu flutuante: pílula amarela que desliza até a aba tocada,
 * bolinha vermelha nas abas com pendência e barra que some ao rolar.
 *
 * @param comAviso rotas que mostram a bolinha de pendência
 * @param oculto quando true, a barra desce para fora da tela (sem mudar o layout)
 */
@Composable
fun MenuFlutuante(
    itens: List<ItemMenuFlutuante>,
    rotaAtual: String?,
    onSelecionar: (ItemMenuFlutuante) -> Unit,
    comAviso: Set<String> = emptySet(),
    oculto: Boolean = false
) {
    val haptico = LocalHapticFeedback.current
    val densidade = LocalDensity.current

    // Posição/largura de cada aba, medidas a cada frame: como o peso da aba
    // selecionada é animado, a pílula acompanha e desliza entre as abas
    val posicoes = remember { mutableStateMapOf<String, Pair<Float, Float>>() }

    var alturaBarraPx by remember { mutableIntStateOf(0) }
    val deslocamento by animateFloatAsState(
        targetValue = if (oculto) alturaBarraPx.toFloat() else 0f,
        animationSpec = tween(220, easing = MovEaseOut),
        label = "ocultarMenu"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { alturaBarraPx = it.height }
            .graphicsLayer { translationY = deslocamento }
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp)
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = CircleShape,
            color = Color.White,
            border = BorderStroke(width = 0.5.dp, color = CardBorderLight),
            shadowElevation = 4.dp
        ) {
            Box(Modifier.fillMaxSize().padding(horizontal = 4.dp), contentAlignment = Alignment.CenterStart) {
                // Pílula amarela única, desenhada atrás das abas
                posicoes[rotaAtual]?.let { (x, largura) ->
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(x.toInt(), 0) }
                            .width(with(densidade) { largura.toDp() })
                            .height(48.dp)
                            .padding(horizontal = 2.dp)
                            .clip(CircleShape)
                            .background(MeliYellow)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itens.forEach { item ->
                        val selecionado = rotaAtual == item.rota

                        val peso by animateFloatAsState(
                            targetValue = if (selecionado) 2.2f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                            label = "peso"
                        )
                        val cor by animateColorAsState(
                            targetValue = if (selecionado) TextBlack else TextGrayLightMode,
                            label = "cor"
                        )

                        Box(
                            modifier = Modifier
                                .weight(peso)
                                .height(48.dp)
                                .onPlaced { c ->
                                    posicoes[item.rota] = c.positionInParent().x to c.size.width.toFloat()
                                }
                                .clip(CircleShape)
                                .clickable {
                                    if (!selecionado) {
                                        haptico.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onSelecionar(item)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            ) {
                                Box {
                                    Icon(
                                        imageVector = item.icone,
                                        contentDescription = item.rotulo,
                                        tint = cor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    if (item.rota in comAviso) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 3.dp, y = (-2).dp)
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(Color.White)
                                                .padding(1.5.dp)
                                                .clip(CircleShape)
                                                .background(StatusError)
                                        )
                                    }
                                }
                                AnimatedVisibility(
                                    visible = selecionado,
                                    enter = fadeIn(tween(Duracao.Pequeno)) + expandHorizontally(),
                                    exit = fadeOut(tween(Duracao.Press)) + shrinkHorizontally()
                                ) {
                                    Row {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = item.rotulo,
                                            color = cor,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.2.sp,
                                                fontSize = 12.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
