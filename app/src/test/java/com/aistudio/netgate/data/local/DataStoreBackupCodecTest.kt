package com.aistudio.netgate.data.local

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DataStoreBackupCodecTest {

    @Test
    fun `valid preference encoding and decoding`() {
        val source = mutablePreferencesOf(
            booleanPreferencesKey("flag") to true,
            intPreferencesKey("count") to 7,
            longPreferencesKey("total") to 42L,
            floatPreferencesKey("ratio") to 1.5f,
            stringPreferencesKey("name") to "netgate"
        )

        val encoded = DataStoreBackupCodec.encode(source)
        assertEquals("b:true", encoded["flag"])
        assertEquals("i:7", encoded["count"])
        assertEquals("l:42", encoded["total"])
        assertEquals("f:1.5", encoded["ratio"])
        assertEquals("s:netgate", encoded["name"])

        val target = mutablePreferencesOf()
        DataStoreBackupCodec.apply(target, encoded)

        assertEquals(true, target[booleanPreferencesKey("flag")])
        assertEquals(7, target[intPreferencesKey("count")])
        assertEquals(42L, target[longPreferencesKey("total")])
        assertEquals(1.5f, target[floatPreferencesKey("ratio")])
        assertEquals("netgate", target[stringPreferencesKey("name")])
    }

    @Test
    fun `json string set round trips`() {
        val values = setOf("alpha", "beta", "gamma")
        val source = mutablePreferencesOf(stringSetPreferencesKey("tags") to values)

        val encoded = DataStoreBackupCodec.encode(source)
        assertTrue(encoded["tags"]!!.startsWith("ss:["))

        val target = mutablePreferencesOf()
        DataStoreBackupCodec.apply(target, encoded)

        assertEquals(values, target[stringSetPreferencesKey("tags")])
    }

    @Test
    fun `legacy string set decoding`() {
        val encoded = mapOf("tags" to "ss:alpha\u0001beta")

        val target = mutablePreferencesOf()
        DataStoreBackupCodec.apply(target, encoded)

        assertEquals(setOf("alpha", "beta"), target[stringSetPreferencesKey("tags")])
    }

    @Test
    fun `unsupported preference types`() {
        val source = mutablePreferencesOf(floatPreferencesKey("nan") to Float.NaN)
        val encoded = DataStoreBackupCodec.encode(source)
        assertTrue(encoded.isEmpty())

        try {
            DataStoreBackupCodec.apply(mutablePreferencesOf(), mapOf("unknown" to "x:value"))
            throw AssertionError("Expected unsupported type failure")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.contains("Unsupported preference value type"))
        }
    }

    @Test
    fun `malformed and unknown entries`() {
        val cases = listOf(
            mapOf("" to "s:value"),
            mapOf("name" to "x"),
            mapOf("name" to "b:maybe"),
            mapOf("name" to "i:not-a-number"),
            mapOf("name" to "l:not-a-number"),
            mapOf("name" to "f:not-a-number"),
            mapOf("name" to "ss:[")
        )

        for (encoded in cases) {
            try {
                DataStoreBackupCodec.apply(mutablePreferencesOf(), encoded)
                throw AssertionError("Expected failure for $encoded")
            } catch (error: IllegalArgumentException) {
                // Expected.
            }
        }
    }

    @Test
    fun `invalid values and corrupted input`() {
        try {
            DataStoreBackupCodec.apply(mutablePreferencesOf(), mapOf("name" to "f:NaN"))
            throw AssertionError("Expected non-finite float failure")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.contains("Invalid float preference value"))
        }

        try {
            DataStoreBackupCodec.apply(mutablePreferencesOf(), mapOf("name" to "ss:["))
            throw AssertionError("Expected corrupted string-set failure")
        } catch (error: IllegalArgumentException) {
            // Expected.
        }
    }
}
