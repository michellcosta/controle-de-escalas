package com.controleescalas.app.ui.screens

/** Área (galpão ou estacionamento) como a tela de Local edita */
data class GeofenceUi(
    val lat: Double,
    val lng: Double,
    val raioM: Int,
    val ativo: Boolean = true,
    val pontos: List<com.controleescalas.app.data.models.GeoPonto> = emptyList()
)
