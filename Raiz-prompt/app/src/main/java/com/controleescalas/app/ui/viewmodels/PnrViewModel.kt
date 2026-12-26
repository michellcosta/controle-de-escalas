package com.controleescalas.app.ui.viewmodels

import android.content.ContentResolver
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.controleescalas.app.data.Repository
import com.controleescalas.app.data.ServidorAuth
import com.controleescalas.app.data.models.AdminMotoristaCardData
import com.controleescalas.app.data.models.DecisaoPnr
import com.controleescalas.app.data.models.DevolucaoDoPacote
import com.controleescalas.app.data.models.Pnr
import com.controleescalas.app.data.models.RascunhoPnr
import com.controleescalas.app.data.repositories.PnrRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import java.util.UUID

/** Ordem de A a Z do português: "Ágata" junto de "Ana", não no fim. */
val ORDEM_ALFABETICA: Comparator<Any> = Collator.getInstance(Locale("pt", "BR"))

class PnrViewModel : ViewModel() {
    private val repository = PnrRepository()

    /** null = ainda carregando */
    private val _pnrs = MutableStateFlow<List<Pnr>?>(null)
    val pnrs = _pnrs.asStateFlow()

    /** A lista não carregou (ou parou de atualizar) */
    private val _falhou = MutableStateFlow(false)
    val falhou = _falhou.asStateFlow()

    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem = _mensagem.asStateFlow()

    /** Casos em que o "Estou ciente" está sendo gravado */
    private val _confirmando = MutableStateFlow<Set<String>>(emptySet())
    val confirmando = _confirmando.asStateFlow()

    private var ouvinte: Job? = null
    private var chaveOuvinte: String? = null

    fun limparMensagem() { _mensagem.value = null }

    fun observarBase(baseId: String) = observar("base/$baseId") { repository.observarDaBase(baseId) }

    fun observarMotorista(baseId: String, motoristaId: String) =
        observar("$baseId/$motoristaId") { repository.observarDoMotorista(baseId, motoristaId) }

    private fun observar(chave: String, fonte: () -> Flow<List<Pnr>>) {
        if (chave == chaveOuvinte && ouvinte?.isActive == true) return
        if (chave != chaveOuvinte) _pnrs.value = null
        chaveOuvinte = chave
        ouvinte?.cancel()
        _falhou.value = false
        ouvinte = viewModelScope.launch {
            fonte()
                .catch { e ->
                    android.util.Log.e("PnrViewModel", "observar: ${e.message}")
                    _falhou.value = true
                }
                .collect { _pnrs.value = it }
        }
    }

    fun marcarCiente(baseId: String, pnrId: String) {
        if (pnrId in _confirmando.value) return
        _confirmando.update { it + pnrId }
        gravar("Não deu para confirmar. Tente de novo.", { _confirmando.update { it - pnrId } }) {
            repository.marcarCiente(baseId, pnrId)
        }
    }

    /** null desfaz a decisão */
    fun decidir(baseId: String, pnrId: String, decisao: DecisaoPnr?) =
        gravar("Não deu para salvar. Tente de novo.") { repository.decidir(baseId, pnrId, decisao) }

    suspend fun buscarDevolucao(baseId: String, codigoPacote: String): Result<DevolucaoDoPacote?> = try {
        Result.success(repository.buscarDevolucao(baseId, codigoPacote))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun excluir(baseId: String, pnrId: String) =
        gravar("Não deu para excluir. Tente de novo.") { repository.excluir(baseId, pnrId) }

    private fun gravar(erro: String, aoFim: () -> Unit = {}, acao: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                acao()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("PnrViewModel", "gravar: ${e.message}")
                _mensagem.value = erro
            } finally {
                aoFim()
            }
        }
    }

    // ==== NOVO ENVIO (admin) ====
    // A imagem fica só neste aparelho, enquanto o envio está aberto, para o admin
    // consultar. A leitura automática vai entrar em escolherImagem: basta chamar
    // adicionarRascunhos com um RascunhoPnr por caso encontrado.

    private val _imagem = MutableStateFlow<ImageBitmap?>(null)
    val imagem = _imagem.asStateFlow()

    fun escolherImagem(context: Context, uri: Uri) {
        val resolver = context.applicationContext.contentResolver
        viewModelScope.launch {
            val lida = withContext(Dispatchers.IO) { runCatching { abrirImagem(resolver, uri) } }
            lida.onSuccess { _imagem.value = it }
                .onFailure { _mensagem.value = "Não deu para abrir a imagem. Escolha outra." }
        }
    }

    /** Reduz para no máximo ~3000 px: legível com zoom sem estourar a memória. */
    private fun abrirImagem(resolver: ContentResolver, uri: Uri): ImageBitmap {
        fun reducao(maior: Int): Int { var n = 1; while (maior / n > 3000) n *= 2; return n }
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { dec, info, _ ->
                dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                dec.setTargetSampleSize(reducao(maxOf(info.size.width, info.size.height)))
            }
        } else {
            val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, op) }
            op.inSampleSize = reducao(maxOf(op.outWidth, op.outHeight))
            op.inJustDecodeBounds = false
            checkNotNull(resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, op) })
        }
        return bitmap.asImageBitmap()
    }

    private val _rascunhos = MutableStateFlow<List<RascunhoPnr>>(emptyList())
    val rascunhos = _rascunhos.asStateFlow()

    /** Caso aberto no formulário. Fica aqui, não na tela, para não se perder. */
    private val _editando = MutableStateFlow<RascunhoPnr?>(null)
    val editando = _editando.asStateFlow()

    fun editar(r: RascunhoPnr) { _editando.value = r }

    /** Sair do formulário nunca joga fora o que foi digitado. */
    fun fecharEdicao() {
        _editando.value?.takeIf { !it.vazio }?.let(::salvarRascunho)
        _editando.value = null
    }

    private val _motoristas = MutableStateFlow<List<AdminMotoristaCardData>>(emptyList())
    val motoristas = _motoristas.asStateFlow()

    private val _enviando = MutableStateFlow(false)
    val enviando = _enviando.asStateFlow()

    // Mesmo conteúdo = mesmo envioId: tentar de novo depois de uma queda de
    // internet não duplica. Qualquer edição gera um envio novo.
    private var envio: Pair<List<RascunhoPnr>, String>? = null

    fun carregarMotoristas(baseId: String) {
        viewModelScope.launch {
            _motoristas.value = Repository().getMotoristas(baseId)
                .filter { it.papel == "motorista" }
                .sortedWith(compareBy(ORDEM_ALFABETICA) { it.nome })
        }
    }

    fun novoRascunho() = RascunhoPnr(id = UUID.randomUUID().toString())

    fun adicionarRascunhos(novos: List<RascunhoPnr>) = _rascunhos.update { it + novos }

    private fun salvarRascunho(r: RascunhoPnr) = _rascunhos.update { lista ->
        if (lista.any { it.id == r.id }) lista.map { if (it.id == r.id) r else it } else lista + r
    }

    fun removerRascunho(id: String) = _rascunhos.update { lista -> lista.filterNot { it.id == id } }

    fun descartarEnvio() {
        _rascunhos.value = emptyList()
        _editando.value = null
        _imagem.value = null
    }

    fun enviar(baseId: String, aoConcluir: () -> Unit) {
        val casos = _rascunhos.value
        if (_enviando.value || casos.isEmpty() || casos.any { !it.completo }) return
        val envioId = envio?.takeIf { it.first == casos }?.second ?: UUID.randomUUID().toString()
        envio = casos to envioId
        _enviando.value = true
        viewModelScope.launch {
            val r = ServidorAuth.criarPnrs(baseId, envioId, casos)
            _enviando.value = false
            if (!r.ok) {
                _mensagem.value = r.erro
                return@launch
            }
            envio = null
            descartarEnvio()
            val semAviso = r.dados.optJSONArray("semAviso")
                ?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
            val enviados = if (casos.size == 1) "PNR enviado." else "${casos.size} PNRs enviados."
            _mensagem.value = if (semAviso.isEmpty()) enviados
                else "$enviados A notificação não chegou para: ${semAviso.joinToString(", ")}. O caso aparece no app."
            aoConcluir()
        }
    }
}
