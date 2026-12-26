package com.controleescalas.app.data.repositories

import com.controleescalas.app.data.FirebaseManager
import com.controleescalas.app.data.models.DecisaoPnr
import com.controleescalas.app.data.models.DevolucaoDoPacote
import com.controleescalas.app.data.models.Pnr
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class PnrRepository {
    private fun pnrs(baseId: String) =
        FirebaseManager.firestore.collection("bases").document(baseId).collection("pnrs")

    /** Os mais recentes da base (só admin lê). */
    fun observarDaBase(baseId: String): Flow<List<Pnr>> =
        observar(pnrs(baseId).orderBy("criadoEm", Query.Direction.DESCENDING).limit(LIMITE_BASE))

    /** Ordena aqui, não na consulta, para não precisar de índice composto. */
    fun observarDoMotorista(baseId: String, motoristaId: String): Flow<List<Pnr>> =
        observar(pnrs(baseId).whereEqualTo("motoristaId", motoristaId))

    private fun observar(consulta: Query): Flow<List<Pnr>> = callbackFlow {
        val ouvinte = consulta.addSnapshotListener { dados, erro ->
            if (erro != null) {
                close(erro)
            } else if (dados != null) {
                trySend(dados.documents.map { it.paraPnr() }.sortedByDescending { it.criadoEm ?: Long.MAX_VALUE })
            }
        }
        awaitClose { ouvinte.remove() }
    }

    suspend fun marcarCiente(baseId: String, pnrId: String) {
        pnrs(baseId).document(pnrId)
            .update("status", "VISTO", "cienteEm", FieldValue.serverTimestamp()).await()
    }

    suspend fun decidir(baseId: String, pnrId: String, decisao: DecisaoPnr?) {
        pnrs(baseId).document(pnrId)
            .update("decisao", decisao?.name, "decididoEm", FieldValue.serverTimestamp()).await()
    }

    /** Prévia para o admin; quem grava a devolução no PNR é o backend. */
    suspend fun buscarDevolucao(baseId: String, codigoPacote: String): DevolucaoDoPacote? =
        FirebaseManager.firestore.collection("bases").document(baseId).collection("devolucoes")
            .whereArrayContains("idsPacotes", codigoPacote).get().await()
            .documents.maxByOrNull { it.getLong("timestamp") ?: 0 }
            ?.data?.paraDevolucao()

    private fun Map<*, *>.paraDevolucao() = DevolucaoDoPacote(
        motoristaId = this["motoristaId"] as? String ?: "",
        motoristaNome = this["motoristaNome"] as? String ?: "",
        data = this["data"] as? String ?: "",
        hora = this["hora"] as? String ?: ""
    )

    suspend fun excluir(baseId: String, pnrId: String) {
        pnrs(baseId).document(pnrId).delete().await()
    }

    private fun DocumentSnapshot.paraPnr(): Pnr {
        val estimar = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        return Pnr(
            id = id,
            motoristaId = getString("motoristaId").orEmpty(),
            motoristaNome = getString("motoristaNome").orEmpty(),
            valorCentavos = getLong("valorCentavos") ?: 0,
            clienteNome = getString("clienteNome").orEmpty(),
            clienteContato = getString("clienteContato").orEmpty(),
            clienteEndereco = getString("clienteEndereco").orEmpty(),
            visto = getString("status") == "VISTO",
            criadoEm = getTimestamp("criadoEm", estimar)?.toDate()?.time,
            cienteEm = getTimestamp("cienteEm", estimar)?.toDate()?.time,
            codigoPacote = getString("codigoPacote").orEmpty(),
            decisao = DecisaoPnr.entries.find { it.name == getString("decisao") },
            devolucao = (get("devolucao") as? Map<*, *>)?.paraDevolucao()
        )
    }

    companion object {
        const val LIMITE_BASE = 300L
    }
}
