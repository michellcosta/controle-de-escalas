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
    val cienteEm: Long?,
    val codigoPacote: String = "",
    val decisao: DecisaoPnr? = null,
    val devolucao: DevolucaoDoPacote? = null
) {
    /** Anulado sai de todos os totais e não pede mais nada ao motorista. */
    val anulado get() = decisao == DecisaoPnr.ANULADO
    val faltaCiente get() = !visto && !anulado
}

/** Decisão do admin; null = em aberto */
enum class DecisaoPnr { ANULADO, DESCONTO }

/** Última devolução registrada com o código do pacote do PNR */
data class DevolucaoDoPacote(val motoristaId: String, val motoristaNome: String, val data: String, val hora: String)

/** Caso ainda não enviado: o admin digita ou confere antes de enviar. */
data class RascunhoPnr(
    val id: String,
    val motoristaId: String = "",
    val motoristaNome: String = "",
    val valorCentavos: Long = 0,
    val clienteNome: String = "",
    val clienteContato: String = "",
    val clienteEndereco: String = "",
    val codigoPacote: String = ""
) {
    val vazio: Boolean
        get() = copy(id = "") == RascunhoPnr(id = "")

    /** Mesmas exigências do backend (_validar_caso_pnr). */
    val completo: Boolean
        get() = motoristaId.isNotBlank() && valorCentavos in 1..10_000_000 && clienteNome.isNotBlank() &&
            clienteContato.count { it.isDigit() } in 10..13 && clienteEndereco.isNotBlank() &&
            codigoPacote.length in setOf(0, TAMANHO_CODIGO_PACOTE)
}

const val TAMANHO_CODIGO_PACOTE = 11

fun emReais(centavos: Long): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(centavos / 100.0)
