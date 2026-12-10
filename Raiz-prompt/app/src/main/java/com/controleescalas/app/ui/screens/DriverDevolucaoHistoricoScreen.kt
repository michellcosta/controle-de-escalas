package com.controleescalas.app.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.data.DevolucaoImageManager
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.components.AppTopBar
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.controleescalas.app.ui.components.PremiumBackground
import com.controleescalas.app.ui.viewmodels.DevolucaoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DriverDevolucaoHistoricoScreen(
    baseId: String,
    motoristaId: String,
    onDismiss: () -> Unit,
    onNavigateToDetalhes: (String) -> Unit = {},
    viewModel: DevolucaoViewModel = viewModel()
) {
    var filtroData by remember { mutableStateOf<String?>(null) } // "hoje", "semana", "mes"
    var idPacoteFiltro by remember { mutableStateOf("") }
    val devolucoes by viewModel.minhasDevolucoes.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val message by viewModel.message.collectAsState()
    var showConfirmDelete by remember { mutableStateOf<String?>(null) }
    
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val imageManager = remember { DevolucaoImageManager(context) }
    
    // Estado para gerenciar seleção de fotos por devolução
    var devolucaoSelecionadaParaFoto by remember { mutableStateOf<String?>(null) }
    var refreshFotos by remember { mutableStateOf(0) } // Para forçar atualização das fotos
    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) } // URI temporária para foto da câmera
    
    // Verificar se há filtros ativos
    val temFiltrosAtivos = filtroData != null || idPacoteFiltro.isNotBlank()
    
    // Debounce para busca de ID
    var debounceJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    
    // Função para recarregar dados
    fun recarregarDados() {
        viewModel.carregarMinhasDevolucoesComFiltros(
            baseId = baseId,
            motoristaId = motoristaId,
            filtroData = filtroData,
            idPacoteFiltro = idPacoteFiltro.takeIf { it.isNotBlank() }
        )
    }
    
    LaunchedEffect(filtroData, idPacoteFiltro) {
        debounceJob?.cancel()
        debounceJob = launch {
            delay(300)
            recarregarDados()
        }
    }
    
    LaunchedEffect(Unit) {
        recarregarDados()
    }
    
    // Mensagens de sucesso/erro
    LaunchedEffect(message) {
        message?.let { msg ->
            if (msg.isNotBlank()) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        message = msg,
                        duration = SnackbarDuration.Short
                    )
                    delay(3500)
                    viewModel.limparMensagem()
                }
            }
        }
    }
    
    LaunchedEffect(error) {
        error?.let { errorMsg ->
            if (errorMsg.isNotBlank()) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        message = errorMsg,
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }
    
    var showFilterMenu by remember { mutableStateOf(false) }
    var showShareDropdown by remember { mutableStateOf<String?>(null) } // ID da devolução para qual o dropdown está aberto
    
    // Launcher para câmera (usa TakePicture para alta qualidade)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success) {
            tempPhotoUri?.let { uri ->
                devolucaoSelecionadaParaFoto?.let { devolucaoId ->
                    coroutineScope.launch {
                        val index = imageManager.addFotoFromUri(devolucaoId, uri)
                        if (index != null) {
                            imageManager.limparCacheMiniaturas()
                            refreshFotos++ // Forçar atualização
                            snackbarHostState.showSnackbar(
                                message = "Foto adicionada com sucesso",
                                duration = SnackbarDuration.Short
                            )
                        } else {
                            snackbarHostState.showSnackbar(
                                message = "Erro ao salvar foto",
                                duration = SnackbarDuration.Short
                            )
                        }
                    }
                }
                devolucaoSelecionadaParaFoto = null
                tempPhotoUri = null
            }
        } else {
            devolucaoSelecionadaParaFoto = null
            tempPhotoUri = null
        }
    }
    
    // Launcher para galeria
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
                devolucaoSelecionadaParaFoto?.let { devolucaoId ->
                    coroutineScope.launch {
                        val index = imageManager.addFotoFromUri(devolucaoId, it)
                        if (index != null) {
                            imageManager.limparCacheMiniaturas()
                            refreshFotos++ // Forçar atualização
                        snackbarHostState.showSnackbar(
                            message = "Foto adicionada com sucesso",
                            duration = SnackbarDuration.Short
                        )
                    } else {
                        snackbarHostState.showSnackbar(
                            message = "Erro ao salvar foto",
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            }
            devolucaoSelecionadaParaFoto = null
        }
    }
    
    // Função para compartilhar apenas as fotos (sem legenda)
    fun compartilharFotos(devolucao: com.controleescalas.app.data.models.Devolucao) {
        try {
            val fotosUris = imageManager.getAllFotosUris(devolucao.id)
            println("📤 DriverDevolucaoHistoricoScreen: Compartilhando apenas fotos - ${fotosUris.size} foto(s)")
            
            if (fotosUris.isNotEmpty()) {
                // Conceder permissões ANTES de criar o Intent
                fotosUris.forEachIndexed { index, uri ->
                    try {
                        context.grantUriPermission(
                            "com.whatsapp",
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (e: Exception) {
                        println("⚠️ Erro ao conceder permissão para WhatsApp: ${e.message}")
                    }
                }
                
                val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/*"
                    setPackage("com.whatsapp")
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(fotosUris))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else {
                    // Fallback genérico
                    fotosUris.forEach { uri ->
                        try {
                            context.grantUriPermission(null, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } catch (e: Exception) {}
                    }
                    
                    val intentGenerico = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "image/*"
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(fotosUris))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intentGenerico, "Compartilhar via"))
                }
            } else {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        message = "Nenhuma foto para compartilhar",
                        duration = SnackbarDuration.Short
                    )
                }
            }
        } catch (e: Exception) {
            println("❌ Erro ao compartilhar fotos: ${e.message}")
            e.printStackTrace()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Erro ao compartilhar fotos: ${e.message}",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
    
    // Função para compartilhar apenas a legenda (sem fotos)
    fun compartilharLegenda(devolucao: com.controleescalas.app.data.models.Devolucao) {
        try {
            // Formatar o texto conforme solicitado
            val texto = buildString {
                appendLine("PACOTES DEVOLVIDOS")
                appendLine("🗓 ${devolucao.data} - ${devolucao.hora}")
                appendLine("📦 ${devolucao.quantidade} ${if (devolucao.quantidade == 1) "Unidade" else "Unidades"}")
                appendLine("_________________________")
                devolucao.idsPacotes.forEach { id ->
                    // Adicionar espaços à esquerda para alinhar os IDs
                    appendLine("     $id")
                }
            }
            println("📤 DriverDevolucaoHistoricoScreen: Compartilhando apenas legenda")
            
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage("com.whatsapp")
                putExtra(Intent.EXTRA_TEXT, texto)
            }
            
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
            } else {
                val intentGenerico = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, texto)
                }
                context.startActivity(Intent.createChooser(intentGenerico, "Compartilhar via"))
            }
        } catch (e: Exception) {
            println("❌ Erro ao compartilhar legenda: ${e.message}")
            e.printStackTrace()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Erro ao compartilhar legenda: ${e.message}",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
    
    // Função para compartilhar no WhatsApp (mantida para compatibilidade, mas não será mais usada)
    fun compartilharNoWhatsApp(devolucao: com.controleescalas.app.data.models.Devolucao) {
        try {
            val fotosUris = imageManager.getFotosUris(devolucao.id)
            println("📤 DriverDevolucaoHistoricoScreen: Compartilhando - ${fotosUris.size} foto(s)")
            
            // Formatar o texto conforme solicitado
            val texto = buildString {
                appendLine("PACOTES DEVOLVIDOS")
                appendLine("🗓 ${devolucao.data} - ${devolucao.hora}")
                appendLine("📦 ${devolucao.quantidade} ${if (devolucao.quantidade == 1) "Unidade" else "Unidades"}")
                appendLine("_________________________")
                devolucao.idsPacotes.forEach { id ->
                    appendLine("📦 $id")
                }
            }
            println("📤 DriverDevolucaoHistoricoScreen: Texto formatado:\n$texto")
            
            if (fotosUris.isNotEmpty()) {
                // Compartilhar com fotos
                println("📤 DriverDevolucaoHistoricoScreen: Preparando compartilhamento com ${fotosUris.size} foto(s)")
                
                // Conceder permissões ANTES de criar o Intent
                fotosUris.forEachIndexed { index, uri ->
                    try {
                        println("📤 Concedendo permissão para URI $index: $uri")
                        context.grantUriPermission(
                            "com.whatsapp",
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                        println("✅ Permissão concedida para WhatsApp: $uri")
                    } catch (e: Exception) {
                        println("⚠️ Erro ao conceder permissão para WhatsApp: ${e.message}")
                        e.printStackTrace()
                    }
                }
                
                // Usar ACTION_SEND_MULTIPLE para enviar as fotos
                // Nota: O WhatsApp não suporta texto associado a uma foto específica
                // quando há múltiplas imagens. O texto será aplicado a todas ou a nenhuma.
                // Vamos tentar adicionar o texto via ClipData, mas pode aparecer em todas as fotos.
                val clipData = android.content.ClipData.newUri(
                    context.contentResolver,
                    "Imagem",
                    fotosUris[0]
                )
                // Adicionar outras imagens ao ClipData
                for (i in 1 until fotosUris.size) {
                    clipData.addItem(android.content.ClipData.Item(fotosUris[i]))
                }
                // Adicionar texto ao ClipData (será associado à última imagem se possível)
                clipData.addItem(android.content.ClipData.Item(texto))
                
                val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/*"
                    setPackage("com.whatsapp")
                    
                    // Adicionar todas as URIs das fotos
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(fotosUris))
                    
                    // Adicionar ClipData com texto
                    setClipData(clipData)
                    
                    // Conceder permissões de leitura
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                
                println("📤 DriverDevolucaoHistoricoScreen: Intent criado, verificando se WhatsApp está disponível...")
                
                if (intent.resolveActivity(context.packageManager) != null) {
                    println("✅ WhatsApp encontrado, iniciando compartilhamento...")
                    context.startActivity(intent)
                } else {
                    println("⚠️ WhatsApp não encontrado, usando compartilhamento genérico...")
                    // Se WhatsApp não estiver instalado, usar compartilhamento genérico
                    // Conceder permissões para qualquer app
                    fotosUris.forEach { uri ->
                        try {
                            context.grantUriPermission(
                                null,
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        } catch (e: Exception) {
                            println("⚠️ Erro ao conceder permissão genérica: ${e.message}")
                        }
                    }
                    
                    // Para compartilhamento genérico, usar ACTION_SEND_MULTIPLE
                    val intentGenerico = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                        type = "image/*"
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(fotosUris))
                        putExtra(Intent.EXTRA_TEXT, texto)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    
                    val chooser = Intent.createChooser(intentGenerico, "Compartilhar via")
                    chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(chooser)
                }
            } else {
                // Se não houver fotos, compartilhar apenas texto
                println("📤 DriverDevolucaoHistoricoScreen: Compartilhando apenas texto (sem fotos)")
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage("com.whatsapp")
                    putExtra(Intent.EXTRA_TEXT, texto)
                }
                
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else {
                    val intentGenerico = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, texto)
                    }
                    context.startActivity(Intent.createChooser(intentGenerico, "Compartilhar via"))
                }
            }
        } catch (e: Exception) {
            println("❌ DriverDevolucaoHistoricoScreen: Erro ao compartilhar: ${e.message}")
            e.printStackTrace()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    message = "Erro ao compartilhar: ${e.message}",
                    duration = SnackbarDuration.Short
                )
            }
        }
    }
    
    Scaffold(
        topBar = {
            AppTopBar(
                title = "Minhas devoluções",
                navigationIcon = Icons.Default.ArrowBack,
                onNavigationClick = onDismiss
            )
        },
        containerColor = Color.Transparent
    ) { paddingValues ->
        PremiumBackground(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp)
                ) {
                    // Busca + filtros por período
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = idPacoteFiltro,
                                onValueChange = { idPacoteFiltro = it.filter { c -> c.isDigit() } },
                                placeholder = { Text("Buscar pelo código do pacote", color = TextGrayLightMode) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextGrayLightMode) },
                                trailingIcon = {
                                    if (idPacoteFiltro.isNotBlank()) {
                                        IconButton(onClick = { idPacoteFiltro = "" }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Limpar busca", tint = TextGrayLightMode)
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                                ),
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = TextBlack,
                                    unfocusedTextColor = TextBlack,
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White,
                                    focusedBorderColor = MeliBlue,
                                    unfocusedBorderColor = CardBorderLight
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val filtros = listOf(null to "Todas", "hoje" to "Hoje", "semana" to "Esta semana", "mes" to "Este mês")
                                items(filtros.size) { i ->
                                    val (valor, rotulo) = filtros[i]
                                    FiltroPilula(rotulo, selecionado = filtroData == valor) { filtroData = valor }
                                }
                            }
                        }
                    }

                    when {
                        isLoading && devolucoes.isEmpty() -> item {
                            Box(Modifier.fillMaxWidth().padding(vertical = 64.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = MeliBlue)
                            }
                        }
                        devolucoes.isEmpty() -> item {
                            EstadoVazioDevolucoes(comFiltro = temFiltrosAtivos)
                        }
                        else -> {
                            item {
                                val totalPacotes = devolucoes.sumOf { it.quantidade }
                                Text(
                                    "${devolucoes.size} ${if (devolucoes.size == 1) "devolução" else "devoluções"} · " +
                                        "$totalPacotes ${if (totalPacotes == 1) "pacote" else "pacotes"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextGrayLightMode,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                            items(devolucoes, key = { it.id }) { devolucao ->
                                // Miniaturas carregadas FORA da composição (IO): decodificar
                                // foto em resolução cheia na thread principal travava o scroll.
                                var todasFotos by remember(devolucao.id, refreshFotos) {
                                    mutableStateOf<List<Pair<Int, Bitmap>>>(emptyList())
                                }
                                LaunchedEffect(devolucao.id, refreshFotos) {
                                    todasFotos = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        imageManager.getAllFotosMiniaturas(devolucao.id)
                                    }
                                }

                                AppCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        // Cabeçalho: toca para ver os detalhes
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onNavigateToDetalhes(devolucao.id) },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(MeliYellow),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Default.Inventory2, contentDescription = null, tint = TextBlack, modifier = Modifier.size(22.dp))
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    "${devolucao.quantidade} ${if (devolucao.quantidade == 1) "pacote devolvido" else "pacotes devolvidos"}",
                                                    color = TextBlack,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    "${devolucao.data} às ${devolucao.hora}",
                                                    color = TextGrayLightMode,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            IconButton(onClick = { showConfirmDelete = devolucao.id }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Excluir devolução", tint = TextGrayLightMode)
                                            }
                                        }

                                        // Fotos (se houver)
                                        if (todasFotos.isNotEmpty()) {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(todasFotos.size, key = { i -> todasFotos[i].first }) { index ->
                                                    val (fotoIndex, bitmap) = todasFotos[index]
                                                    Box(
                                                        modifier = Modifier
                                                            .size(88.dp)
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(LightSurfaceVariant)
                                                    ) {
                                                        Image(
                                                            bitmap = bitmap.asImageBitmap(),
                                                            contentDescription = "Foto ${fotoIndex + 1}",
                                                            modifier = Modifier.fillMaxSize(),
                                                            contentScale = ContentScale.Crop
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(4.dp)
                                                                .size(24.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.Black.copy(alpha = 0.55f))
                                                                .clickable {
                                                                    coroutineScope.launch {
                                                                        imageManager.removeFoto(devolucao.id, fotoIndex)
                                                                        imageManager.limparCacheMiniaturas()
                                                                        refreshFotos++
                                                                        snackbarHostState.showSnackbar("Foto removida")
                                                                    }
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(Icons.Default.Close, contentDescription = "Remover foto", tint = Color.White, modifier = Modifier.size(14.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        HorizontalDivider(color = CardBorderLight)

                                        // Ações com texto: dá para entender sem adivinhar o ícone
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { devolucaoSelecionadaParaFoto = devolucao.id },
                                                modifier = Modifier.weight(1f).height(44.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                border = androidx.compose.foundation.BorderStroke(1.dp, MeliBlue),
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MeliBlue),
                                                contentPadding = PaddingValues(horizontal = 8.dp)
                                            ) {
                                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Foto", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            }

                                            Box(modifier = Modifier.weight(1f)) {
                                                Button(
                                                    onClick = {
                                                        showShareDropdown = if (showShareDropdown == devolucao.id) null else devolucao.id
                                                    },
                                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = VerdeWhatsApp, contentColor = Color.White),
                                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("WhatsApp", fontWeight = FontWeight.SemiBold, maxLines = 1)
                                                }
                                                DropdownMenu(
                                                    expanded = showShareDropdown == devolucao.id,
                                                    onDismissRequest = { showShareDropdown = null },
                                                    modifier = Modifier.background(Color.White)
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("Enviar as fotos") },
                                                        onClick = {
                                                            showShareDropdown = null
                                                            compartilharFotos(devolucao)
                                                        },
                                                        leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Enviar a lista de pacotes") },
                                                        onClick = {
                                                            showShareDropdown = null
                                                            compartilharLegenda(devolucao)
                                                        },
                                                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) }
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

                // SnackbarHost para mensagens
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) { snackbarData ->
                    val messageText = snackbarData.visuals.message
                    val isError = error != null || messageText.contains("erro", ignoreCase = true)
                    Snackbar(
                        snackbarData = snackbarData,
                        containerColor = if (isError) StatusError else TextBlack,
                        contentColor = TextWhite
                    )
                }
            }
        }
        
        // Dialog para escolher câmera ou galeria (quando uma foto é selecionada)
        if (devolucaoSelecionadaParaFoto != null) {
            AlertDialog(
                onDismissRequest = { devolucaoSelecionadaParaFoto = null },
                containerColor = Color.White,
                title = {
                    Text("Adicionar foto", color = TextBlack, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Tire uma foto agora ou escolha uma da galeria.",
                            color = TextBlack
                        )
                    }
                },
                confirmButton = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                // Criar URI temporária para a foto em alta qualidade
                                try {
                                    val photoFile = File(context.cacheDir, "temp_photo_${System.currentTimeMillis()}.jpg")
                                    val photoUri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        photoFile
                                    )
                                    tempPhotoUri = photoUri
                                    cameraLauncher.launch(photoUri)
                                } catch (e: Exception) {
                                    println("❌ Erro ao criar URI temporária para foto: ${e.message}")
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = "Erro ao abrir câmera",
                                            duration = SnackbarDuration.Short
                                        )
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MeliBlue,
                                contentColor = TextWhite
                            )
                        ) {
                            Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Câmera")
                        }
                        Button(
                            onClick = {
                                galleryLauncher.launch("image/*")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MeliBlue,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Galeria")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { devolucaoSelecionadaParaFoto = null }) {
                        Text("Cancelar", color = TextGrayLightMode)
                    }
                }
            )
        }
        
        // Dialog de confirmação de exclusão
        showConfirmDelete?.let { devolucaoId ->
            val devolucao = devolucoes.find { it.id == devolucaoId }
            AlertDialog(
                onDismissRequest = { showConfirmDelete = null },
                containerColor = Color.White,
                title = {
                    Text("Excluir devolução?", color = TextBlack, fontWeight = FontWeight.Bold)
                },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            "Ela sai do seu histórico e não dá para desfazer.",
                            color = TextBlack
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        devolucao?.let {
                            Text("${it.quantidade} ${if (it.quantidade == 1) "pacote" else "pacotes"}", color = TextGrayLightMode)
                            Text("Pacotes: ${it.idsPacotes.joinToString(", ")}", color = TextGrayLightMode)
                            Text("${it.data} às ${it.hora}", color = TextGrayLightMode)
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.excluirDevolucao(baseId, devolucaoId, motoristaId)
                            showConfirmDelete = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Excluir", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showConfirmDelete = null }) {
                        Text("Cancelar", color = TextGrayLightMode)
                    }
                }
            )
        }
    }
}

/** Filtro em pílula, como os filtros de lista do app do Mercado Livre. */
@Composable
private fun FiltroPilula(rotulo: String, selecionado: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selecionado) MeliBlue.copy(alpha = 0.12f) else Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selecionado) MeliBlue else CardBorderLight)
    ) {
        Text(
            rotulo,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selecionado) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selecionado) MeliBlue else TextBlack
        )
    }
}

@Composable
private fun EstadoVazioDevolucoes(comFiltro: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (comFiltro) Icons.Default.SearchOff else Icons.Default.Inventory2,
                contentDescription = null,
                tint = TextGrayLightMode,
                modifier = Modifier.size(36.dp)
            )
        }
        Text(
            if (comFiltro) "Nada encontrado" else "Você ainda não devolveu pacotes",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextBlack,
            textAlign = TextAlign.Center
        )
        Text(
            if (comFiltro) "Confira o código ou escolha outro período."
            else "Quando você registrar uma devolução, ela aparece aqui.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextGrayLightMode,
            textAlign = TextAlign.Center
        )
    }
}
