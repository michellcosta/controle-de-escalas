package com.controleescalas.app.data.models

/**
 * Representa os dados de quinzena de um motorista
 */
data class QuinzenaMotorista(
    val motoristaId: String = "",
    val motoristaNome: String = "",
    val baseId: String = "",
    val mes: Int = 0,  // 1-12
    val ano: Int = 0,  // ex: 2024
    val primeiraQuinzena: QuinzenaDetalhes = QuinzenaDetalhes(),
    val segundaQuinzena: QuinzenaDetalhes = QuinzenaDetalhes(),
    val atualizadoEm: Long = 0L
)

/**
 * Detalhes de uma quinzena específica (1-15 ou 16-fim do mês)
 */
data class QuinzenaDetalhes(
    val diasTrabalhados: Int = 0,
    val datas: List<String> = emptyList(),  // Uma entrada por turno trabalhado ("dd/MM/yyyy"; repete se trabalhou mais de um turno no dia)
    val registros: List<String> = emptyList()  // Chaves "dd/MM/yyyy|TURNO" já contadas: o mesmo turno não conta duas vezes
)

/**
 * DTO para exibir resumo de quinzena
 */
data class QuinzenaResumo(
    val motoristaId: String,
    val motoristaNome: String,
    val primeiraQuinzenaDias: Int,
    val segundaQuinzenaDias: Int,
    val totalDias: Int
)
