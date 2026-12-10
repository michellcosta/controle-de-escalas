package com.controleescalas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.controleescalas.app.ui.theme.Duracao
import com.controleescalas.app.ui.theme.MeliBlue
import com.controleescalas.app.ui.theme.MovEaseOut
import com.controleescalas.app.ui.theme.TextBlack
import com.controleescalas.app.ui.theme.TextGrayLightMode
import com.controleescalas.app.ui.theme.rememberMovimentoLigado

/**
 * Padrão de dialog do app — o mesmo nível do card de chamada do motorista:
 * entrada com scale+fade (ease-out, ~300ms), ícone/marca no cabeçalho com
 * título + subtítulo e saída rápida. Com "remover animações" do sistema,
 * a entrada vira só fade.
 *
 * O conteúdo rola por conta do chamador (heightIn + verticalScroll).
 */
@Composable
fun DialogoAnimado(
    onDismiss: () -> Unit,
    titulo: String,
    subtitulo: String? = null,
    icone: ImageVector? = null,
    badge: (@Composable () -> Unit)? = null,
    ocupado: Boolean = false,
    acaoFechar: (() -> Unit)? = null,
    conteudo: @Composable ColumnScope.() -> Unit,
    acoes: (@Composable RowScope.() -> Unit)? = null
) {
    val movimentoLigado = rememberMovimentoLigado()
    Dialog(
        onDismissRequest = { if (!ocupado) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val entrada = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            entrada.animateTo(
                1f,
                tween(
                    if (movimentoLigado) Duracao.Painel else Duracao.Pequeno,
                    easing = MovEaseOut
                )
            )
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .imePadding()
                .graphicsLayer {
                    val p = entrada.value
                    alpha = p
                    if (movimentoLigado) {
                        scaleX = 0.92f + 0.08f * p
                        scaleY = 0.92f + 0.08f * p
                        translationY = (1f - p) * 24.dp.toPx()
                    }
                }
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when {
                        badge != null -> badge()
                        icone != null -> Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MeliBlue.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icone, null, tint = MeliBlue, modifier = Modifier.size(22.dp))
                        }
                    }
                    if (badge != null || icone != null) Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            titulo,
                            color = TextBlack,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (subtitulo != null) {
                            Text(
                                subtitulo,
                                color = TextGrayLightMode,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    if (acaoFechar != null) {
                        IconButton(onClick = acaoFechar) {
                            Icon(Icons.Default.Close, "Fechar", tint = TextGrayLightMode)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                conteudo()
                if (acoes != null) {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        acoes()
                    }
                }
            }
        }
    }
}
