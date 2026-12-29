package my.id.nurqalam.app

import my.id.nurqalam.app.data.AiModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.net.ConnectException
import java.net.SocketTimeoutException

class AiErrorMessageTest {
    @Test fun rawConnectErrorNeverShown() {
        val msg = AiModule.humanError(
            ConnectException("failed to connect to host/1.2.3.4 (port 443) after 20000ms"))
        assertEquals(
            "Koneksi ke Nura terputus. Periksa internet, lalu coba lagi.", msg)
        assertFalse(msg.contains("1.2.3.4"))
        assertFalse(msg.contains("20000"))
    }

    @Test fun timeoutAndOfflineAreClear() {
        assertEquals(
            "Koneksi ke Nura terlalu lama. Periksa internet, lalu coba lagi.",
            AiModule.humanError(SocketTimeoutException("timeout")))
        assertEquals(
            "Kamu sedang offline. Sambungkan internet, lalu coba lagi.",
            AiModule.humanError(ConnectException("x"), online = false))
    }
}
