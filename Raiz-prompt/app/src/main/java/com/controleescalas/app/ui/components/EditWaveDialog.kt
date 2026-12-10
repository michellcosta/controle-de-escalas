package com.controleescalas.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.composed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.AccessTime // ✅ NOVO: Ícone de relógio
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.controleescalas.app.data.models.Onda
import com.controleescalas.app.ui.theme.*
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditWaveDialog(
    onda: Onda,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit // nome, horario, tipo
) {
    var nome by remember { mutableStateOf(onda.nome) }
    var horario by remember { mutableStateOf(onda.horario) }
    var horarioIndefinido by remember { mutableStateOf(onda.horario.isBlank()) }
    // ✅ Salvar estado inicial da checkbox para restaurar ao cancelar
    val horarioIndefinidoInicial = remember { onda.horario.isBlank() }
    // ✅ NOVO: Estado para controlar TimePicker
    var showTimePicker by remember { mutableStateOf(false) }
    var selectedTime by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    
    // ✅ NOVO: Converter horário atual para hora/minuto se existir
    val (horaAtual, minutoAtual) = remember(horario) {
        if (horario.isNotBlank() && horario.matches(Regex("\\d{2}:\\d{2}"))) {
            val partes = horario.split(":")
            partes[0].toInt() to partes[1].toInt()
        } else {
            Calendar.getInstance().let { 
                it.get(Calendar.HOUR_OF_DAY) to it.get(Calendar.MINUTE)
            }
        }
    }
    
    LaunchedEffect(horarioIndefinido) {
        if (horarioIndefinido) {
            horario = ""
        }
    }
    
    // ✅ NOVO: Quando horário é selecionado no TimePicker
    LaunchedEffect(selectedTime) {
        selectedTime?.let { (hora, minuto) ->
            horario = String.format("%02d:%02d", hora, minuto)
            horarioIndefinido = false
            showTimePicker = false
        }
    }
    
    // ✅ NOVO: TimePicker Dialog
    if (showTimePicker) {
        TimePickerDialog(
            initialHour = horaAtual,
            initialMinute = minutoAtual,
            onTimeSelected = { hora, minuto ->
                selectedTime = hora to minuto
            },
            onDismiss = {
                showTimePicker = false
            }
        )
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = { Text("Editar onda", color = TextBlack, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampoAcesso(
                    value = nome,
                    onValueChange = { nome = it },
                    label = "Nome da onda",
                    erro = nome.isBlank(),
                    ajuda = if (nome.isBlank()) "Dê um nome para a onda" else null
                )

                // Horário: toque abre o relógio; a chave deixa sem horário
                Surface(
                    onClick = {
                        horarioIndefinido = false
                        showTimePicker = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardBorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = if (horarioIndefinido) TextDisabled else MeliBlue
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Horário", style = MaterialTheme.typography.bodySmall, color = TextGrayLightMode)
                            Text(
                                if (horarioIndefinido || horario.isBlank()) "Sem horário" else horario,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (horarioIndefinido || horario.isBlank()) TextGrayLightMode else TextBlack
                            )
                        }
                        Text("Escolher", color = MeliBlue, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Sem horário definido",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextBlack,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = horarioIndefinido,
                        onCheckedChange = {
                            horarioIndefinido = it
                            if (it) horario = ""
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MeliBlue,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = CardBorderLight,
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    // Só o nome é obrigatório; horário é opcional
                    if (nome.isNotBlank()) {
                        onSave(nome.trim(), if (horarioIndefinido) "" else horario, onda.tipo)
                    }
                },
                enabled = nome.isNotBlank()
            ) {
                Text("Salvar", color = if (nome.isNotBlank()) MeliBlue else TextDisabled, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = {
                // Volta tudo ao que era antes de abrir
                horarioIndefinido = horarioIndefinidoInicial
                horario = if (horarioIndefinidoInicial) "" else onda.horario
                nome = onda.nome
                onDismiss()
            }) {
                Text("Cancelar", color = TextGrayLightMode)
            }
        }
    )
}

// ✅ NOVO: Componente TimePickerDialog customizado
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onTimeSelected: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true // Formato 24 horas
    )
    
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text("Escolher horário", color = TextBlack, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // TimePicker do Material 3
                TimePicker(
                    state = timePickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = Color(0xFFF5F5F5),
                        clockDialSelectedContentColor = Color.White,
                        clockDialUnselectedContentColor = TextBlack,
                        selectorColor = MeliBlue,
                        periodSelectorBorderColor = MeliBlue,
                        periodSelectorSelectedContainerColor = MeliBlue,
                        periodSelectorSelectedContentColor = Color.White,
                        timeSelectorSelectedContainerColor = MeliBlue,
                        timeSelectorUnselectedContainerColor = LightSurfaceVariant,
                        timeSelectorSelectedContentColor = Color.White,
                        timeSelectorUnselectedContentColor = TextBlack
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onTimeSelected(timePickerState.hour, timePickerState.minute) }) {
                Text("OK", color = MeliBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextGrayLightMode)
            }
        }
    )
}
