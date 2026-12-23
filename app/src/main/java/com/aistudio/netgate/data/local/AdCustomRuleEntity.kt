package com.aistudio.netgate.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object AdCustomRuleType {
    const val ALLOW = "ALLOW"
    const val BLOCK = "BLOCK"
}

@Entity(
    tableName = "ad_custom_rules",
    indices = [Index(value = ["profileId"])]
)
data class AdCustomRuleEntity(
    @PrimaryKey val id: String,
    val ruleType: String,
    val domain: String? = null,
    val appPackage: String? = null,
    val isEnabled: Boolean = true,
    val profileId: String = "default",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
