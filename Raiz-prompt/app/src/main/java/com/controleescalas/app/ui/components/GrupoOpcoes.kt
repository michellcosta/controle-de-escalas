package com.controleescalas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.controleescalas.app.ui.theme.*

/**
 * Menu de opções no estilo do "Mais" do Mercado Pago: título do grupo em cinza
 * e as opções num mesmo cartão branco, separadas por divisórias.
 */
@Composable
fun GrupoOpcoes(titulo: String, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            titulo,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = TextGrayLightMode,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = conteudo)
        }
    }
}

@Composable
fun LinhaOpcao(
    icone: ImageVector,
    titulo: String,
    subtitulo: String?,
    onClick: () -> Unit,
    corIcone: Color = MeliBlue,
    corTitulo: Color = TextBlack
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(LightSurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(icone, contentDescription = null, tint = corIcone, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge, color = corTitulo)
            if (subtitulo != null) {
                Text(
                    subtitulo,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            tint = TextGrayLightMode,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun DivisoriaOpcao() {
    HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(start = 70.dp))
}

/** Cartão de perfil: iniciais num círculo amarelo, nome, linha extra e selo do papel */
@Composable
fun CartaoPerfil(nome: String, selo: String, detalhe: String? = null) {
    val iniciais = nome.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { p ->
        when {
            p.size >= 2 -> "${p.first().first()}${p.last().first()}"
            p.size == 1 -> p.first().take(1)
            else -> "?"
        }
    }.uppercase()

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(MeliYellow),
                contentAlignment = Alignment.Center
            ) {
                Text(iniciais, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextBlack)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    nome,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!detalhe.isNullOrBlank()) {
                    Text(
                        detalhe,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MeliBlue.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(selo, style = MaterialTheme.typography.labelMedium, color = MeliBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * Botão secundário no estilo do Logistics ("Ligar", "WhatsApp", "Não consegui
 * entregar"): fundo claro da cor e texto na cor. O principal continua azul cheio.
 */
@Composable
fun BotaoSecundario(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icone: ImageVector? = null,
    cor: Color = MeliBlue,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(8.dp),
        elevation = null,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = cor.copy(alpha = 0.12f),
            contentColor = cor,
            disabledContainerColor = LightSurfaceVariant,
            disabledContentColor = TextDisabled
        )
    ) {
        if (icone != null) {
            Icon(icone, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(texto, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Botão principal: azul cheio, cantos de 8dp, como o "Entregar" do Logistics */
@Composable
fun BotaoPrincipal(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icone: ImageVector? = null,
    cor: Color = MeliBlue,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = cor, contentColor = Color.White)
    ) {
        if (icone != null) {
            Icon(icone, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(texto, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
