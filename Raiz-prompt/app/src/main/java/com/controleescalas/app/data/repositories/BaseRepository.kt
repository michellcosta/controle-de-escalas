package com.controleescalas.app.data.repositories

import com.controleescalas.app.data.FirebaseManager
import com.controleescalas.app.data.ServidorAuth
import com.controleescalas.app.data.models.Base
import kotlinx.coroutines.tasks.await

/**
 * Repository para operações de Base
 */
class BaseRepository {
    private val firestore = FirebaseManager.firestore
    
    // ✅ Cache de bases (10 minutos)
    private var cachedBases: List<Base>? = null
    private var cacheTimestamp: Long = 0
    private val CACHE_DURATION_MS = 10 * 60 * 1000L // 10 minutos

    companion object {
    }

    /**
     * Buscar base por ID
     */
    suspend fun getBase(baseId: String): Base? {
        return try {
            val doc = firestore.collection("bases").document(baseId).get().await()
            doc.toObject(Base::class.java)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Buscar base por ID lançando erro de leitura.
     * Retorna null APENAS se o documento realmente não existe.
     * Diferente do getBase(), que engole falhas de rede/cota e também retorna null —
     * essa ambiguidade fazia o SessionManager apagar sessões válidas quando o
     * Firestore estava inacessível, deslogando o usuário sem motivo.
     */
    suspend fun getBaseOuErro(baseId: String): Base? {
        val doc = firestore.collection("bases").document(baseId).get().await()
        return if (doc.exists()) doc.toObject(Base::class.java)?.copy(id = doc.id) else null
    }
    
    /**
     * Buscar todas as bases (para Super Admin) - com cache
     */
    suspend fun getAllBases(forceRefresh: Boolean = false): List<Base> {
        // Verificar cache
        val now = System.currentTimeMillis()
        if (!forceRefresh && cachedBases != null && (now - cacheTimestamp) < CACHE_DURATION_MS) {
            println("✅ BaseRepository: Retornando bases do cache (${cachedBases!!.size} bases)")
            return cachedBases!!
        }
        
        return try {
            println("🔄 BaseRepository: Buscando bases do banco...")
            val snapshot = firestore.collection("bases").get().await()
            val bases = snapshot.documents.mapNotNull { doc ->
                doc.toObject(Base::class.java)?.copy(id = doc.id)
            }
            
            // Atualizar cache
            cachedBases = bases
            cacheTimestamp = now
            
            println("✅ BaseRepository: ${bases.size} bases carregadas e cache atualizado")
            bases
        } catch (e: Exception) {
            println("❌ BaseRepository: Erro ao buscar todas as bases: ${e.message}")
            // Retornar cache antigo se houver erro
            cachedBases ?: emptyList()
        }
    }
    
    /**
     * Invalidar cache de bases
     */
    fun invalidateBasesCache() {
        cachedBases = null
        cacheTimestamp = 0
        println("🔄 BaseRepository: Cache de bases invalidado")
    }
    
    /**
     * Buscar bases por status de aprovação
     */
    suspend fun getBasesPorStatus(status: String): List<Base> {
        return try {
            val snapshot = firestore.collection("bases")
                .whereEqualTo("statusAprovacao", status)
                .get()
                .await()
            snapshot.documents.mapNotNull { doc ->
                doc.toObject(Base::class.java)?.copy(id = doc.id)
            }
        } catch (e: Exception) {
            println("❌ BaseRepository: Erro ao buscar bases por status: ${e.message}")
            emptyList()
        }
    }
    
    /**
     * Aprovar base (Super Admin)
     */
    suspend fun aprovarBase(baseId: String, superAdminId: String): Boolean {
        invalidateBasesCache() // ✅ Invalidar cache ao modificar
        return try {
            firestore.collection("bases").document(baseId)
                .update(
                    mapOf(
                        "statusAprovacao" to "ativa",
                        "aprovadoPor" to superAdminId,
                        "aprovadoEm" to System.currentTimeMillis()
                    )
                )
                .await()
            println("✅ BaseRepository: Base $baseId aprovada por super admin $superAdminId")
            true
        } catch (e: Exception) {
            println("❌ BaseRepository: Erro ao aprovar base: ${e.message}")
            false
        }
    }
    
    /**
     * Rejeitar base (Super Admin)
     * ATENÇÃO: Rejeitar = Excluir completamente a base e todos os dados relacionados
     */
    suspend fun rejeitarBase(baseId: String, superAdminId: String): Boolean {
        // ✅ PROTEÇÃO: Não permitir rejeitar a base do superadmin
        if (baseId == "super_admin_base") {
            println("🚫 BaseRepository: Não é possível rejeitar a base do superadmin!")
            return false
        }
        
        // Rejeitar = Excluir completamente
        invalidateBasesCache() // ✅ Invalidar cache ao modificar
        println("🗑️ BaseRepository: Rejeitando base $baseId (excluindo completamente)")
        return deleteBase(baseId)
    }
    
    /**
     * Buscar bases disponíveis para um usuário
     * - Admin normal: apenas bases ativas onde ele é admin
     * - Super Admin: todas as bases (ativas, pendentes, rejeitadas)
     */
    suspend fun getBasesDisponiveisParaUsuario(motoristaId: String, papel: String): List<Base> {
        return try {
            if (papel == "superadmin") {
                // Super Admin vê todas as bases
                getAllBases()
            } else {
                // Admin normal vê apenas bases ativas onde ele é admin
                val basesSnapshot = firestore.collection("bases")
                    .whereEqualTo("statusAprovacao", "ativa")
                    .get()
                    .await()
                
                val bases = basesSnapshot.documents.mapNotNull { doc ->
                    doc.toObject(Base::class.java)?.copy(id = doc.id)
                }
                
                // Filtrar apenas bases onde o usuário é admin
                val basesDoUsuario = mutableListOf<Base>()
                for (base in bases) {
                    val motoristaDoc = firestore
                        .collection("bases")
                        .document(base.id)
                        .collection("motoristas")
                        .document(motoristaId)
                        .get()
                        .await()
                    
                    if (motoristaDoc.exists()) {
                        val motorista = motoristaDoc.toObject(com.controleescalas.app.data.models.Motorista::class.java)
                        if (motorista != null && motorista.papel == "admin" && motorista.ativo) {
                            basesDoUsuario.add(base)
                        }
                    }
                }
                
                basesDoUsuario
            }
        } catch (e: Exception) {
            println("❌ BaseRepository: Erro ao buscar bases disponíveis: ${e.message}")
            emptyList()
        }
    }
    
    /**
     * Deletar base (Super Admin). O servidor apaga a base e todos os dados dela,
     * inclusive PINs, que nenhum aparelho acessa.
     */
    suspend fun deleteBase(baseId: String): Boolean {
        val resposta = ServidorAuth.excluirBase(baseId)
        if (!resposta.ok) println("❌ BaseRepository: Erro ao deletar base: ${resposta.erro}")
        invalidateBasesCache()
        return resposta.ok
    }
}
