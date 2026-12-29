package com.aistudio.netgate.data.repository

import com.aistudio.netgate.data.local.FamilyPolicyDao
import com.aistudio.netgate.data.local.FamilyPolicyMapper
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Persistence boundary for profile-scoped family protection policies.
 *
 * The repository validates before writes and never modifies DNS, proxy, or AdBlock enforcement.
 */
class FamilyPolicyRepository(
    private val dao: FamilyPolicyDao
) {
    fun observeAllPolicies(): Flow<List<FamilyProtectionPolicy>> =
        dao.observeAllPolicies().map { entities ->
            entities.map { entity ->
                FamilyPolicyMapper.fromEntity(entity).getOrThrow()
            }
        }

    fun observePolicy(profileId: String): Flow<FamilyProtectionPolicy?> =
        dao.observePolicy(profileId).map { entity ->
            entity?.let { FamilyPolicyMapper.fromEntity(it).getOrThrow() }
        }

    suspend fun getPolicy(profileId: String): FamilyProtectionPolicy? {
        val entity = dao.getPolicy(profileId) ?: return null
        return FamilyPolicyMapper.fromEntity(entity).getOrThrow()
    }

    suspend fun getPolicyOrDefault(profileId: String): Result<FamilyProtectionPolicy> {
        return runCatching {
            getPolicy(profileId) ?: FamilyPolicyValidator.defaultPolicy(profileId).getOrThrow()
        }
    }

    suspend fun savePolicy(policy: FamilyProtectionPolicy): Result<FamilyProtectionPolicy> {
        val validated = FamilyPolicyValidator.validate(policy)
            .getOrElse { return Result.failure(it) }
        val existing = dao.getPolicy(validated.profileId)
        val now = System.currentTimeMillis()
        val entity = FamilyPolicyMapper.toEntity(
            policy = validated,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        return try {
            dao.upsertPolicy(entity)
            Result.success(validated)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePolicy(profileId: String) {
        dao.deletePolicy(profileId)
    }

    suspend fun clearAllPolicies() {
        dao.clearAllPolicies()
    }
}
