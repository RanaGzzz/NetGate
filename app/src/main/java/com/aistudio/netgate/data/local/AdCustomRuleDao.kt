package com.aistudio.netgate.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AdCustomRuleDao {
    @Query("SELECT * FROM ad_custom_rules ORDER BY createdAt DESC")
    fun observeAllRules(): Flow<List<AdCustomRuleEntity>>

    @Query("SELECT * FROM ad_custom_rules ORDER BY createdAt DESC")
    suspend fun getAllRulesOnce(): List<AdCustomRuleEntity>

    @Query("SELECT * FROM ad_custom_rules WHERE profileId = :profileId ORDER BY createdAt DESC")
    fun observeRulesForProfile(profileId: String): Flow<List<AdCustomRuleEntity>>

    @Query("SELECT * FROM ad_custom_rules WHERE profileId = :profileId ORDER BY createdAt DESC")
    suspend fun getRulesForProfileOnce(profileId: String): List<AdCustomRuleEntity>

    @Query("SELECT * FROM ad_custom_rules WHERE id = :id")
    suspend fun getRuleById(id: String): AdCustomRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(rule: AdCustomRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<AdCustomRuleEntity>)

    @Query("UPDATE ad_custom_rules SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setRuleEnabled(id: String, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM ad_custom_rules WHERE id = :id")
    suspend fun deleteRule(id: String)

    @Query("DELETE FROM ad_custom_rules WHERE profileId = :profileId")
    suspend fun deleteRulesForProfile(profileId: String)

    @Query("DELETE FROM ad_custom_rules")
    suspend fun clearAllRules()
}
