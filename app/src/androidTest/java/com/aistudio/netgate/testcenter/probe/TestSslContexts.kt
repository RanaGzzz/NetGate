package com.aistudio.netgate.testcenter.probe

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object TestSslContexts {
    fun serverSslContext(context: Context): SSLContext {
        val instrumentationContext = InstrumentationRegistry.getInstrumentation().context
        val keyStore = KeyStore.getInstance("PKCS12")
        val resourceId = instrumentationContext.resources.getIdentifier(
            "netgate_test_keystore", "raw", instrumentationContext.packageName
        )
        require(resourceId != 0) { "netgate_test_keystore raw resource is missing" }
        instrumentationContext.resources.openRawResource(resourceId).use { input ->
            keyStore.load(input, "changeit".toCharArray())
        }
        val keyManagerFactory = KeyManagerFactory.getInstance(
            KeyManagerFactory.getDefaultAlgorithm()
        )
        keyManagerFactory.init(keyStore, "changeit".toCharArray())
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(keyManagerFactory.keyManagers, null, null)
        return sslContext
    }

    fun clientSslContext(): SSLContext {
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) = Unit
            override fun checkServerTrusted(chain: Array<java.security.cert.X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<java.security.cert.X509Certificate> = emptyArray()
        })
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustAll, java.security.SecureRandom())
        return sslContext
    }
}
