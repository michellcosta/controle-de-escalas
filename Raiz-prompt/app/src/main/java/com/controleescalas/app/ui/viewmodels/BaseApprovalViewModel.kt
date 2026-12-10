package com.controleescalas.app.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.controleescalas.app.data.FirebaseManager
import com.controleescalas.app.data.SessionManager
import com.controleescalas.app.data.models.AcaoHistorico
import com.controleescalas.app.data.models.Base
import com.controleescalas.app.data.repositories.BaseRepository
import com.controleescalas.app.data.repositories.HistoricoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Transportadoras do Super Admin: lista, aprovação, rejeição, exclusão e edição.
 * Um único lugar para essas ações, compartilhado pela lista e pelos detalhes,
 * para que a lista e o contador de pendentes fiquem sempre em dia.
 */
class BaseApprovalViewModel(application: Application) : AndroidViewModel(application) {
    private val baseRepository = BaseRepository()
    private val historicoRepository = HistoricoRepository()

    private val _bases = MutableStateFlow<List<Base>>(emptyList())
    val bases: StateFlow<List<Base>> = _bases.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /** Base com uma ação em andamento (para mostrar carregando só nela) */
    private val _processando = MutableStateFlow<String?>(null)
    val processando: StateFlow<String?> = _processando.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var carregou = false

    /** Carrega uma vez; chamadas seguintes só recarregam com [forcar] */
    fun loadBases(forcar: Boolean = false) {
        if (carregou && !forcar) return
        carregou = true
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _bases.value = baseRepository.getAllBases(forceRefresh = forcar)
                    .filter { it.id != BASE_SISTEMA }
            } catch (e: Exception) {
                _error.value = "Não deu para carregar as transportadoras. Confira a internet."
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun aprovarBase(baseId: String, superAdminId: String) = acao(baseId) {
        val base = _bases.value.find { it.id == baseId }
        if (!baseRepository.aprovarBase(baseId, superAdminId)) {
            _error.value = "Não deu para aprovar. Tente de novo."
            return@acao
        }
        registrar("aprovacao", baseId, base?.nome, superAdminId, "Transportadora '${base?.nome ?: baseId}' aprovada")
        _bases.value = _bases.value.map {
            if (it.id == baseId) it.copy(statusAprovacao = "ativa") else it
        }
        _message.value = "${base?.nome ?: "Transportadora"} aprovada"
    }

    /** Rejeitar apaga a base e todos os dados dela */
    fun rejeitarBase(baseId: String, superAdminId: String) = acao(baseId) {
        val base = _bases.value.find { it.id == baseId }
        if (!baseRepository.rejeitarBase(baseId, superAdminId)) {
            _error.value = "Não deu para rejeitar. Tente de novo."
            return@acao
        }
        registrar("rejeicao", baseId, base?.nome, superAdminId, "Transportadora '${base?.nome ?: baseId}' rejeitada e excluída")
        removerDaLista(baseId)
        _message.value = "${base?.nome ?: "Transportadora"} rejeitada"
    }

    fun deletarBase(baseId: String, superAdminId: String) = acao(baseId) {
        val base = _bases.value.find { it.id == baseId }
        if (!baseRepository.deleteBase(baseId)) {
            _error.value = "Não deu para excluir. Tente de novo."
            return@acao
        }
        registrar("exclusao", baseId, base?.nome, superAdminId, "Transportadora '${base?.nome ?: baseId}' excluída")
        removerDaLista(baseId)
        _message.value = "${base?.nome ?: "Transportadora"} excluída"
    }

    fun editarBase(baseId: String, nome: String, transportadora: String, superAdminId: String) = acao(baseId) {
        FirebaseManager.firestore.collection("bases").document(baseId)
            .update(mapOf("nome" to nome, "transportadora" to transportadora))
            .await()
        baseRepository.invalidateBasesCache()
        registrar("edicao", baseId, nome, superAdminId, "Dados da transportadora '$nome' editados")
        _bases.value = _bases.value.map {
            if (it.id == baseId) it.copy(nome = nome, transportadora = transportadora) else it
        }
        _message.value = "Dados salvos"
    }

    fun clearMessages() {
        _error.value = null
        _message.value = null
    }

    private fun acao(baseId: String, bloco: suspend () -> Unit) {
        if (baseId == BASE_SISTEMA) {
            _error.value = "A base do sistema não pode ser alterada"
            return
        }
        if (_processando.value != null) return
        viewModelScope.launch {
            _processando.value = baseId
            try {
                bloco()
            } catch (e: Exception) {
                _error.value = "Algo deu errado. Confira a internet e tente de novo."
            } finally {
                _processando.value = null
            }
        }
    }

    private suspend fun removerDaLista(baseId: String) {
        _bases.value = _bases.value.filterNot { it.id == baseId }
        SessionManager(getApplication<Application>().applicationContext).removeSessionsByBaseId(baseId)
    }

    private suspend fun registrar(tipo: String, baseId: String, nome: String?, superAdminId: String, descricao: String) {
        historicoRepository.registrarAcao(
            AcaoHistorico(
                tipo = tipo,
                baseId = baseId,
                baseNome = nome,
                superAdminId = superAdminId,
                descricao = descricao,
                data = System.currentTimeMillis()
            )
        )
    }

    companion object {
        const val BASE_SISTEMA = "super_admin_base"
    }
}
