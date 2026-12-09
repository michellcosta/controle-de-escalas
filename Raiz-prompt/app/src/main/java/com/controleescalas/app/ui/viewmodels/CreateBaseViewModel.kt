package com.controleescalas.app.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.controleescalas.app.data.ServidorAuth
import com.controleescalas.app.ui.screens.CreateBaseData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * CreateBaseViewModel - Gerencia estado da tela de criação de base
 */
class CreateBaseViewModel : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    private val _success = MutableStateFlow<String?>(null)
    val success: StateFlow<String?> = _success.asStateFlow()
    
    /**
     * Criar nova base
     */
    fun createBase(baseData: CreateBaseData) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            _success.value = null
            
            try {
                // Servidor cria base + admin e define o trial; o PIN não passa pelo Firestore
                val resposta = ServidorAuth.criarBase(
                    nomeTransportadora = baseData.nomeTransportadora,
                    nomeBase = baseData.nomeBase,
                    telefoneAdmin = baseData.telefoneAdmin,
                    pinAdmin = baseData.pinAdmin,
                    corTema = baseData.corTema
                )
                if (resposta.ok) {
                    _success.value = "SUCCESS" // Flag para mostrar diálogo de aprovação pendente
                } else {
                    _error.value = resposta.erro
                }
            } catch (e: Exception) {
                _error.value = "Erro ao criar base: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    /**
     * Limpar mensagens
     */
    fun clearMessages() {
        _error.value = null
        _success.value = null
    }
}



