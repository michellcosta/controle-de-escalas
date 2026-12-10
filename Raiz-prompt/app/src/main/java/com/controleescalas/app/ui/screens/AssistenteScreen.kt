package com.controleescalas.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.controleescalas.app.ui.components.AppTopBar
import com.controleescalas.app.ui.components.AppCard
import com.controleescalas.app.ui.components.DivisoriaOpcao
import com.controleescalas.app.ui.components.GrupoOpcoes
import com.controleescalas.app.ui.components.LinhaOpcao
import com.controleescalas.app.ui.components.PremiumBackground
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.controleescalas.app.ui.theme.*
import com.controleescalas.app.ui.viewmodels.AssistenteViewModel
import com.controleescalas.app.ui.viewmodels.ChatMessage
import com.controleescalas.app.ui.viewmodels.OnAddToScaleAction
import com.controleescalas.app.ui.viewmodels.OnUpdateInScaleAction
import com.controleescalas.app.ui.viewmodels.OnBulkScaleActions
import com.controleescalas.app.ui.viewmodels.OnSendNotification
import com.controleescalas.app.ui.viewmodels.OnRemoveFromScaleAction
import com.controleescalas.app.ui.viewmodels.BulkScaleAction
import java.util.Locale
import java.io.File
import android.Manifest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistenteScreen(
    baseId: String,
    userId: String = "",
    userRole: String = "",
    onBack: () -> Unit = {},
    onAddToScaleAction: OnAddToScaleAction? = null,
    onUpdateInScaleAction: OnUpdateInScaleAction? = null,
    onBulkActions: OnBulkScaleActions? = null,
    onSendNotification: OnSendNotification? = null,
    onRemoveFromScaleAction: OnRemoveFromScaleAction? = null,
    onInputFocusChange: (Boolean) -> Unit = {},
    turno: String = "AM",
    viewModel: AssistenteViewModel = viewModel()
) {
    val context = LocalContext.current
    LaunchedEffect(onAddToScaleAction) { viewModel.setOnAddToScaleAction(onAddToScaleAction) }
    LaunchedEffect(onUpdateInScaleAction) { viewModel.setOnUpdateInScaleAction(onUpdateInScaleAction) }
    LaunchedEffect(onBulkActions) { viewModel.setOnBulkActions(onBulkActions) }
    LaunchedEffect(onSendNotification) { viewModel.setOnSendNotification(onSendNotification) }
    LaunchedEffect(onRemoveFromScaleAction) { viewModel.setOnRemoveFromScaleAction(onRemoveFromScaleAction) }
    LaunchedEffect(turno) { viewModel.setCurrentTurno(turno) }
    LaunchedEffect(userId, userRole) {
        viewModel.setUserIdentity(userId, userRole)
    }
    val messages by viewModel.messages.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    var inputText by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lastPhotoPath = remember { mutableStateOf<String?>(null) }
    var isListening by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    var requestFocusAfterSpeech by remember { mutableStateOf(false) }

    fun runRecognition() {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isListening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                recognizer.destroy()
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Nenhuma fala reconhecida. Tente novamente."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tempo esgotado. Fale novamente."
                    SpeechRecognizer.ERROR_AUDIO -> "Erro de áudio."
                    SpeechRecognizer.ERROR_CLIENT -> "Erro no reconhecimento."
                    else -> "Não foi possível ouvir. Tente novamente."
                }
                scope.launch { snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short) }
            }
            override fun onResults(bundle: Bundle?) {
                val results = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = results?.firstOrNull()?.trim()
                recognizer.destroy()
                scope.launch {
                    isListening = false
                    if (!text.isNullOrBlank()) inputText = text
                    requestFocusAfterSpeech = true
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val results = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = results?.firstOrNull()?.trim()
                if (!partial.isNullOrBlank()) {
                    scope.launch { inputText = partial }
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("pt", "BR"))
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale sua mensagem")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
    }

    LaunchedEffect(requestFocusAfterSpeech) {
        if (requestFocusAfterSpeech) {
            requestFocusAfterSpeech = false
            delay(100)
            focusRequester.requestFocus()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) runRecognition()
        else scope.launch { snackbarHostState.showSnackbar(message = "Permissão de microfone necessária para falar.", duration = SnackbarDuration.Short) }
    }

    fun startSpeechRecognition() {
        when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED ->
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            SpeechRecognizer.isRecognitionAvailable(context) -> runRecognition()
            else -> scope.launch { snackbarHostState.showSnackbar(message = "Reconhecimento de voz não disponível neste dispositivo.", duration = SnackbarDuration.Short) }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        try {
            if (success) {
                val path = lastPhotoPath.value
                if (!path.isNullOrBlank()) {
                    selectedImageUri = Uri.parse("file://$path")
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AssistenteScreen", "TakePicture result: ${e.message}", e)
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) selectedImageUri = uri
    }

    fun launchCamera() {
        val photoFile = File(context.cacheDir, "assistente_foto_${System.currentTimeMillis()}.jpg")
        lastPhotoPath.value = photoFile.absolutePath
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        takePictureLauncher.launch(uri)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val canSend = !isLoading && (inputText.isNotBlank() || selectedImageUri != null)
    fun enviar() {
        if (!canSend) return
        selectedImageUri?.let { uri ->
            viewModel.sendMessageWithImage(baseId, inputText.ifBlank { null }, uri)
            selectedImageUri = null
            inputText = ""
        } ?: run {
            viewModel.sendMessage(inputText, baseId)
            inputText = ""
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { dados ->
                Snackbar(snackbarData = dados, containerColor = TextBlack, contentColor = Color.White)
            }
        },
        topBar = {
            AppTopBar(
                title = "Assistente",
                subtitle = "Turno $turno · pergunte ou peça mudanças",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                onNavigationClick = onBack
            )
        },
        containerColor = Color.Transparent
    ) { paddingValues ->
        PremiumBackground(modifier = Modifier.fillMaxSize().padding(top = paddingValues.calculateTopPadding())) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (messages.isEmpty()) {
                    // Início: o que o assistente faz + atalhos que só preenchem o campo
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AppCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(MeliBlue.copy(alpha = 0.12f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.AutoAwesome, null, tint = MeliBlue, modifier = Modifier.size(24.dp))
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Como posso ajudar?",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextBlack
                                    )
                                    Text(
                                        "Escreva, fale ou mande a foto da escala. Antes de mudar algo, eu mostro o que vou fazer.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextGrayLightMode
                                    )
                                }
                            }
                        }
                        GrupoOpcoes("Experimente") {
                            SUGESTOES_ASSISTENTE.forEachIndexed { idx, (icone, texto) ->
                                if (idx > 0) DivisoriaOpcao()
                                LinhaOpcao(icone, texto, null, {
                                    inputText = texto
                                    requestFocusAfterSpeech = true
                                })
                            }
                            DivisoriaOpcao()
                            LinhaOpcao(Icons.Default.AddPhotoAlternate, "Mandar a foto da escala", "Da galeria do celular", {
                                pickImageLauncher.launch("image/*")
                            })
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(messages) { msg ->
                            MessageBubble(msg = msg)
                        }
                        if (isLoading) {
                            item { TypingIndicator() }
                        }
                    }
                }

                // Barra de escrever
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedImageUri != null) {
                        Surface(shape = RoundedCornerShape(12.dp), color = Color.White, shadowElevation = 1.dp) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Image, null, tint = MeliBlue, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Foto anexada", color = TextBlack, style = MaterialTheme.typography.bodyMedium)
                                IconButton(onClick = { selectedImageUri = null }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Close, "Tirar foto", tint = TextGrayLightMode, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = Color.White,
                            shape = RoundedCornerShape(24.dp),
                            shadowElevation = 2.dp
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                                BasicTextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { onInputFocusChange(it.isFocused) }
                                        .padding(start = 12.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextBlack),
                                    cursorBrush = SolidColor(MeliBlue),
                                    maxLines = 5,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    decorationBox = { inner ->
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            if (inputText.isEmpty()) {
                                                Text(
                                                    if (isListening) "Ouvindo…" else "Mensagem",
                                                    maxLines = 1,
                                                    color = if (isListening) StatusError else TextGrayLightMode,
                                                    style = MaterialTheme.typography.bodyLarge
                                                )
                                            }
                                            inner()
                                        }
                                    }
                                )
                                IconButton(onClick = { pickImageLauncher.launch("image/*") }, enabled = !isLoading) {
                                    Icon(Icons.Default.AddPhotoAlternate, "Galeria", tint = if (isLoading) TextDisabled else TextGrayLightMode)
                                }
                                IconButton(onClick = { launchCamera() }, enabled = !isLoading) {
                                    Icon(Icons.Default.CameraAlt, "Câmera", tint = if (isLoading) TextDisabled else TextGrayLightMode)
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        // Sem texto: microfone. Com texto ou foto: enviar
                        val modoEnviar = inputText.isNotBlank() || selectedImageUri != null
                        val corBotao = when {
                            isListening -> StatusError
                            modoEnviar && !canSend -> TextDisabled
                            isLoading -> TextDisabled
                            else -> MeliBlue
                        }
                        Surface(
                            onClick = { if (modoEnviar) enviar() else startSpeechRecognition() },
                            enabled = !isLoading,
                            shape = CircleShape,
                            color = corBotao,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (modoEnviar) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                                    if (modoEnviar) "Enviar" else if (isListening) "Ouvindo" else "Falar",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val SUGESTOES_ASSISTENTE: List<Pair<ImageVector, String>> = listOf(
    Icons.Default.Groups to "Quem está escalado neste turno?",
    Icons.Default.EventAvailable to "Quem está disponível hoje?",
    Icons.Default.PersonAdd to "Coloque um motorista na 1ª onda",
    Icons.Default.Campaign to "Chame os motoristas da 1ª onda"
)

@Composable
fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == "user"
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val movimentoLigado = rememberMovimentoLigado()

    AnimatedVisibility(
        visible = visible,
        enter = if (movimentoLigado)
            slideInVertically(tween(Duracao.Conteudo, easing = MovEaseOut)) { it / 3 } + fadeIn(tween(Duracao.Conteudo))
        else fadeIn(tween(Duracao.Pequeno))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            if (!isUser) {
                AvatarIcon(Icons.Default.AutoAwesome, MeliBlue)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Surface(
                modifier = Modifier.widthIn(max = 300.dp),
                shape = RoundedCornerShape(
                    topStart = if (isUser) 16.dp else 4.dp, topEnd = if (isUser) 4.dp else 16.dp,
                    bottomStart = 16.dp, bottomEnd = 16.dp
                ),
                color = if (isUser) MeliBlue else Color.White,
                shadowElevation = if (isUser) 0.dp else 1.dp
            ) {
                Text(
                    text = msg.text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = if (isUser) Color.White else TextBlack,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp)
                )
            }
        }
    }
}

@Composable
fun AvatarIcon(icon: ImageVector, color: Color) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .background(color.copy(alpha = 0.12f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(18.dp))
    }
}

@Composable
fun TypingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val movimentoLigado = rememberMovimentoLigado()

    @Composable
    fun animateDot(delay: Int): Float {
        return infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = if (movimentoLigado) -4f else 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(500, delayMillis = delay, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot"
        ).value
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        AvatarIcon(Icons.Default.AutoAwesome, MeliBlue)
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp),
            color = Color.White,
            shadowElevation = 1.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Dot(animateDot(0))
                Dot(animateDot(150))
                Dot(animateDot(300))
            }
        }
    }
}

@Composable
fun Dot(offsetY: Float) {
    Box(
        modifier = Modifier
            .offset(y = offsetY.dp)
            .size(7.dp)
            .background(TextGrayLightMode.copy(alpha = 0.6f), CircleShape)
    )
}
