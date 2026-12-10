package com.controleescalas.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.controleescalas.app.ui.components.*
import com.controleescalas.app.ui.theme.*

data class CreateBaseData(
    val nomeTransportadora: String,
    val nomeBase: String,
    val telefoneAdmin: String,
    val pinAdmin: String,
    val corTema: String
)

/**
 * Criar transportadora: cartão de abertura, dados da empresa e acesso do admin
 * em cartões separados, e o botão principal fixo no fim do conteúdo.
 */
@Composable
fun CreateBaseScreen(
    onBackClick: () -> Unit,
    onCreateBaseClick: (CreateBaseData) -> Unit,
    successMessage: String? = null,
    onSuccessAcknowledged: () -> Unit = {},
    isLoading: Boolean = false,
    errorMessage: String? = null
) {
    var nomeTransportadora by remember { mutableStateOf("") }
    var nomeBase by remember { mutableStateOf("") }
    var telefoneAdmin by remember { mutableStateOf("") }
    var pinAdmin by remember { mutableStateOf("") }
    val corTema = "#00FF88"

    val telefoneOk = telefoneAdmin.length >= 10
    val isFormValid = nomeTransportadora.isNotBlank() &&
            nomeBase.isNotBlank() &&
            telefoneOk &&
            pinAdmin.length == 6

    var showSuccessDialog by remember { mutableStateOf(false) }
    LaunchedEffect(successMessage) {
        if (successMessage == "SUCCESS") showSuccessDialog = true
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = "Criar transportadora",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onBackClick
            )
        }
    ) { paddingValues ->
        PremiumBackground(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding()),
            faixaAmarela = true
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Abertura
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(MeliYellow),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Warehouse, null, tint = TextBlack, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Comece em 1 minuto",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = TextBlack
                            )
                            Text(
                                "Cadastre a transportadora e o administrador. Depois você cadastra os motoristas pelo app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextGrayLightMode
                            )
                        }
                    }
                }

                // Empresa
                SecaoFormulario(numero = 1, titulo = "Sua transportadora") {
                    CampoAcesso(
                        value = nomeTransportadora,
                        onValueChange = { nomeTransportadora = it },
                        label = "Nome da transportadora",
                        icone = Icons.Default.Business,
                        enabled = !isLoading
                    )
                    CampoAcesso(
                        value = nomeBase,
                        onValueChange = { nomeBase = it },
                        label = "Nome da base",
                        icone = Icons.Default.LocationOn,
                        ajuda = "Ex.: o galpão ou a cidade onde vocês carregam",
                        enabled = !isLoading
                    )
                }

                // Admin
                SecaoFormulario(numero = 2, titulo = "Acesso do administrador") {
                    Text(
                        "Você vai entrar no app com este telefone e este PIN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextGrayLightMode
                    )
                    CampoTelefone(
                        value = telefoneAdmin,
                        onValueChange = { telefoneAdmin = it },
                        enabled = !isLoading
                    )
                    CampoPin(
                        value = pinAdmin,
                        onValueChange = { pinAdmin = it },
                        label = "Crie um PIN de 6 dígitos",
                        tamanho = 6,
                        enabled = !isLoading
                    )
                }

                if (errorMessage != null) {
                    Surface(
                        color = StatusError.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, null, tint = StatusError, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = StatusError)
                        }
                    }
                }

                AppButton(
                    text = "Criar transportadora",
                    onClick = {
                        onCreateBaseClick(
                            CreateBaseData(
                                nomeTransportadora = nomeTransportadora.trim(),
                                nomeBase = nomeBase.trim(),
                                telefoneAdmin = telefoneAdmin,
                                pinAdmin = pinAdmin,
                                corTema = corTema
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    enabled = isFormValid && !isLoading,
                    isLoading = isLoading
                )
                Text(
                    "Durante o beta, o uso é gratuito.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextGrayLightMode,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (showSuccessDialog) {
            AlertDialog(
                onDismissRequest = {
                    showSuccessDialog = false
                    onSuccessAcknowledged()
                },
                containerColor = Color.White,
                icon = {
                    Icon(Icons.Default.CheckCircle, null, tint = NeonGreen, modifier = Modifier.size(48.dp))
                },
                title = {
                    Text(
                        "Transportadora criada",
                        color = TextBlack,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Text(
                        "Agora é só entrar com o telefone e o PIN que você cadastrou. Durante o beta, o uso é gratuito.",
                        color = TextGrayLightMode,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    AppButton(
                        text = "Entendi",
                        onClick = {
                            showSuccessDialog = false
                            onSuccessAcknowledged()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                shape = RoundedCornerShape(16.dp)
            )
        }
    }
}

@Composable
private fun SecaoFormulario(numero: Int, titulo: String, conteudo: @Composable ColumnScope.() -> Unit) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape).background(MeliBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$numero", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextBlack)
            }
            conteudo()
        }
    }
}
