package com.controleescalas.app.ui.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.controleescalas.app.ui.theme.*

/** Campo de texto no padrão das telas de acesso (borda arredondada, azul no foco). */
@Composable
fun CampoAcesso(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    icone: ImageVector? = null,
    teclado: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    ajuda: String? = null,
    erro: Boolean = false,
    enabled: Boolean = true,
    transformacao: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = icone?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailing,
        supportingText = ajuda?.let { { Text(it) } },
        isError = erro,
        enabled = enabled,
        singleLine = true,
        visualTransformation = transformacao,
        keyboardOptions = KeyboardOptions(keyboardType = teclado, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MeliBlue,
            unfocusedBorderColor = CardBorderLight,
            focusedLabelColor = MeliBlue,
            unfocusedLabelColor = TextGrayLightMode,
            focusedLeadingIconColor = MeliBlue,
            unfocusedLeadingIconColor = TextGrayLightMode,
            cursorColor = MeliBlue,
            focusedTextColor = TextBlack,
            unfocusedTextColor = TextBlack
        ),
        modifier = modifier.fillMaxWidth()
    )
}

/** Telefone: só dígitos (DDD + número; aceita também com 55 na frente). */
@Composable
fun CampoTelefone(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Telefone com DDD",
    enabled: Boolean = true
) {
    CampoAcesso(
        value = value,
        onValueChange = { novo -> onValueChange(novo.filter { it.isDigit() }.take(13)) },
        label = label,
        icone = Icons.Default.Phone,
        teclado = KeyboardType.Phone,
        enabled = enabled,
        modifier = modifier
    )
}

/**
 * PIN escondido por padrão, com o olho para mostrar.
 * @param tamanho quantidade exata de dígitos (mostra o contador); null = livre
 */
@Composable
fun CampoPin(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "PIN",
    tamanho: Int? = null,
    enabled: Boolean = true,
    onDone: (() -> Unit)? = null
) {
    var visivel by remember { mutableStateOf(false) }
    CampoAcesso(
        value = value,
        onValueChange = { novo ->
            val digitos = novo.filter { it.isDigit() }
            onValueChange(if (tamanho != null) digitos.take(tamanho) else digitos)
        },
        label = label,
        icone = Icons.Default.Lock,
        teclado = KeyboardType.NumberPassword,
        imeAction = ImeAction.Done,
        onDone = onDone,
        enabled = enabled,
        ajuda = tamanho?.let { "${value.length}/$it dígitos" },
        transformacao = if (visivel) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            IconButton(onClick = { visivel = !visivel }) {
                Icon(
                    if (visivel) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visivel) "Esconder PIN" else "Mostrar PIN",
                    tint = TextGrayLightMode
                )
            }
        },
        modifier = modifier
    )
}
