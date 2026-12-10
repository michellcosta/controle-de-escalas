package com.controleescalas.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.models.DisponibilidadeMotorista
import com.controleescalas.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Tela de disponibilidade do motorista (aba Disponibilidade), estilo Mercado Livre:
 * cartão do dia com o progresso das respostas e um cartão com uma linha por turno,
 * cada uma com o seletor Sim / Não.
 */
@Composable
fun DisponibilidadePainel(
    data: String, // YYYY-MM-DD (amanhã)
    turnos: List<String>,
    minhaResposta: DisponibilidadeMotorista?,
    onMarcarTurno: (turno: String, disponivel: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val diaPorExtenso = remember(data) { dataPorExtenso(data) }
    val respondidos = turnos.count { minhaResposta?.estadoNoTurno(it) != null }
    val disponiveis = turnos.count { minhaResposta?.estadoNoTurno(it) == true }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Cartão do dia
        AppCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(MeliYellow),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.EventAvailable, null, tint = TextBlack, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Amanhã", style = MaterialTheme.typography.bodyMedium, color = TextGrayLightMode)
                        Text(
                            diaPorExtenso,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TextBlack
                        )
                    }
                }
                Text(
                    "Em quais turnos você pode trabalhar?",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextBlack
                )
                if (turnos.isNotEmpty()) {
                    val completo = respondidos == turnos.size
                    LinearProgressIndicator(
                        progress = { respondidos.toFloat() / turnos.size },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                        color = if (completo) NeonGreen else MeliBlue,
                        trackColor = LightSurfaceVariant
                    )
                    Text(
                        when {
                            respondidos == 0 -> "Nenhum turno respondido ainda"
                            completo && disponiveis == 0 -> "Tudo respondido · sem turnos disponíveis"
                            completo -> "Tudo respondido · disponível em $disponiveis de ${turnos.size}"
                            else -> "$respondidos de ${turnos.size} turnos respondidos"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (completo) NeonGreen else TextGrayLightMode,
                        fontWeight = if (completo) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        // Turnos
        if (turnos.isEmpty()) {
            AppCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Nenhum turno cadastrado pela transportadora.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGrayLightMode
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    turnos.forEachIndexed { i, turno ->
                        if (i > 0) HorizontalDivider(color = CardBorderLight, modifier = Modifier.padding(horizontal = 16.dp))
                        LinhaTurno(
                            turno = turno,
                            estado = minhaResposta?.estadoNoTurno(turno),
                            onMarcar = { onMarcarTurno(turno, it) }
                        )
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(horizontal = 4.dp)) {
            Icon(Icons.Outlined.Info, null, tint = TextGrayLightMode, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Sua resposta vai direto para o admin da base e ajuda a montar a escala de amanhã.",
                style = MaterialTheme.typography.bodySmall,
                color = TextGrayLightMode
            )
        }
    }
}

@Composable
private fun LinhaTurno(turno: String, estado: Boolean?, onMarcar: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(turno, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TextBlack)
            val (texto, cor) = when (estado) {
                true -> "Disponível" to NeonGreen
                false -> "Não posso" to StatusError
                null -> "Sem resposta" to TextGrayLightMode
            }
            Text(texto, style = MaterialTheme.typography.bodySmall, color = cor, fontWeight = FontWeight.Medium)
        }
        // Seletor em pílula: Sim | Não
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .border(1.dp, CardBorderLight, RoundedCornerShape(50))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SegmentoEscolha("Sim", Icons.Default.Check, estado == true, NeonGreen) { onMarcar(true) }
            SegmentoEscolha("Não", Icons.Default.Close, estado == false, StatusError) { onMarcar(false) }
        }
    }
}

@Composable
private fun SegmentoEscolha(
    texto: String,
    icone: ImageVector,
    selecionado: Boolean,
    corSelecionado: Color,
    onClick: () -> Unit
) {
    val fundo by animateColorAsState(if (selecionado) corSelecionado else Color.Transparent, label = "fundoSegmento")
    val conteudo by animateColorAsState(if (selecionado) Color.White else TextGrayLightMode, label = "corSegmento")
    // Largura fixa: marcar um lado não faz a pílula mudar de tamanho
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(fundo)
            .clickable(onClick = onClick)
            .width(84.dp)
            .heightIn(min = 40.dp)
            .padding(vertical = 8.dp)
    ) {
        if (selecionado) {
            Icon(icone, null, tint = conteudo, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(texto, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = conteudo)
    }
}

private fun dataPorExtenso(data: String): String = try {
    val ptBr = Locale.forLanguageTag("pt-BR")
    // Sem documento do dia ainda: a pergunta é sempre sobre amanhã
    val d = if (data.isBlank()) java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_MONTH, 1) }.time
            else SimpleDateFormat("yyyy-MM-dd", ptBr).parse(data)
    if (d == null) data else SimpleDateFormat("EEEE, d 'de' MMMM", ptBr).format(d)
        .replaceFirstChar { it.uppercase() }
} catch (e: Exception) {
    data
}
