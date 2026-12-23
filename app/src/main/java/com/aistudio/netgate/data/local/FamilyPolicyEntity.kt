package com.aistudio.netgate.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "family_protection_policies")
data class FamilyPolicyEntity(
    @PrimaryKey val profileId: String,
    val schemaVersion: Int = 1,
    val policyVersion: Int = 1,
    val safeSearchEnabled: Boolean = false,
    val safeSearchMode: String = "OFF",
    val youtubeRestrictionMode: String = "OFF",
    val adultContentFilteringEnabled: Boolean = false,
    val adultContentFilteringMode: String = "OFF",
    val adultContentFilterListIdsCsv: String = "",
    val enabledProviderIdsCsv: String = "",
    val excludedProviderIdsCsv: String = "",
    val exceptionDomainsCsv: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
