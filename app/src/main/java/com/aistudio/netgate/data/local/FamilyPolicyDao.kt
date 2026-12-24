package com.aistudio.netgate.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyPolicyDao {
    @Query("SELECT * FROM family_protection_policies ORDER BY profileId ASC")
    fun observeAllPolicies(): Flow<List<FamilyPolicyEntity>>

    @Query("SELECT * FROM family_protection_policies WHERE profileId = :profileId LIMIT 1")
    fun observePolicy(profileId: String): Flow<FamilyPolicyEntity?>

    @Query("SELECT * FROM family_protection_policies WHERE profileId = :profileId LIMIT 1")
    suspend fun getPolicy(profileId: String): FamilyPolicyEntity?

    @Query("SELECT * FROM family_protection_policies")
    suspend fun getAllPoliciesOnce(): List<FamilyPolicyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPolicy(policy: FamilyPolicyEntity)

    @Query("DELETE FROM family_protection_policies WHERE profileId = :profileId")
    suspend fun deletePolicy(profileId: String)

    @Query("DELETE FROM family_protection_policies")
    suspend fun clearAllPolicies()
}
