package com.controleescalas.app.data.models

import java.text.NumberFormat
import java.util.Locale

/** PNR (paguei e não recebi) em bases/{baseId}/pnrs. Criado só pelo backend. */
data class Pnr(
    val id: String,
    val motoristaId: String,
    val motoristaNome: String,
    val valorCentavos: Long,
    val clienteNome: String,
    val clienteContato: String,
    val clienteEndereco: String,
    val visto: Boolean,
    val criadoEm: Long?,
    val cienteEm: Long?
)

/** Caso ainda não enviado: o admin digita ou confere antes de enviar. */
data class RascunhoPnr(
    val id: String,
    val motoristaId: String = "",
    val motoristaNome: String = "",
    val valorCentavos: Long = 0,
    val clienteNome: String = "",
    val clienteContato: String = "",
    val clienteEndereco: String = ""
) {
    val vazio: Boolean
        get() = copy(id = "") == RascunhoPnr(id = "")

    /** Mesmas exigências do backend (_validar_caso_pnr). */
    val completo: Boolean
        get() = motoristaId.isNotBlank() && valorCentavos in 1..10_000_000 && clienteNome.isNotBlank() &&
            clienteContato.count { it.isDigit() } in 10..13 && clienteEndereco.isNotBlank()
}

fun emReais(centavos: Long): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(centavos / 100.0)
