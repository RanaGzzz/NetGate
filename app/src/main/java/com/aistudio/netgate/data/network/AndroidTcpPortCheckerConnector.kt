package com.aistudio.netgate.data.network

import java.io.IOException
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

/** Opens a single TCP connection and reports its outcome. */
class AndroidTcpPortCheckerConnector : PortCheckerConnector {
    override fun connect(address: InetAddress, port: Int, timeoutMs: Int): PortCheckOutcome {
        var socket: Socket? = null
        return try {
            socket = Socket()
            socket.connect(InetSocketAddress(address, port), timeoutMs)
            PortCheckOutcome.OPEN
        } catch (refused: ConnectException) {
            PortCheckOutcome.CLOSED
        } catch (timedOut: SocketTimeoutException) {
            PortCheckOutcome.FILTERED
        } catch (io: IOException) {
            val message = io.message.orEmpty()
            if (message.contains("refused", ignoreCase = true) ||
                message.contains("ECONNREFUSED", ignoreCase = true)
            ) {
                PortCheckOutcome.CLOSED
            } else {
                PortCheckOutcome.FILTERED
            }
        } finally {
            runCatching { socket?.close() }
        }
    }
}
