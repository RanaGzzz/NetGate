package com.aistudio.netgate.testcenter.probe

import android.content.Context
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory

object TestSslContexts {
    fun serverSslContext(context: Context): SSLContext {
        val keyStore = KeyStore.getInstance("PKCS12")
        val resourceId = context.resources.getIdentifier(
            "netgate_test_keystore", "raw", context.packageName
        )
        require(resourceId != 0) { "netgate_test_keystore raw resource is missing" }
        context.resources.openRawResource(resourceId).use { input ->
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
