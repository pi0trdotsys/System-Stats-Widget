package dev.pi0trdotsys.systemhud.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Runs on an answer of endoflife.date saved on 2026-12-24 and on servers started by the test. */
class OnlineSourcesTest {
    private val saved = checkNotNull(javaClass.getResource("/endoflife-android.json")).readText()
    private val today = "2026-12-24"

    @Test fun readsSupportFromTheSavedAnswer() {
        assertEquals(AndroidSupport(true), OnlineSources.support(saved, 37, today))
        assertEquals(AndroidSupport(true), OnlineSources.support(saved, 34, today))
        assertEquals(AndroidSupport(false, "2026-02-02"), OnlineSources.support(saved, 33, today))
        assertEquals(AndroidSupport(false, "2025-03-03"), OnlineSources.support(saved, 32, today))
    }

    @Test fun supportLastsUntilTheAnnouncedDay() {
        assertEquals(AndroidSupport(true), OnlineSources.support(saved, 33, "2026-02-01"))
        assertEquals(AndroidSupport(false, "2026-02-02"), OnlineSources.support(saved, 33, "2026-02-02"))
        assertEquals(AndroidSupport(false), OnlineSources.support("""[{"apiVersion":"30","eol":true}]""", 30, today))
    }

    @Test fun sayNothingWhenTheAnswerDoesNotTell() {
        assertNull("no connection", OnlineSources.support(null, 37, today))
        assertNull("version not on the list", OnlineSources.support(saved, 99, today))
        assertNull("error page", OnlineSources.support("<html>502 Bad Gateway</html>", 37, today))
        assertNull("empty body", OnlineSources.support("", 37, today))
        assertNull("another shape", OnlineSources.support("""{"result":[]}""", 37, today))
        assertNull("no date", OnlineSources.support("""[{"apiVersion":"37","eol":"soon"}]""", 37, today))
        assertNull("no field", OnlineSources.support("""[{"apiVersion":"37"},null,7]""", 37, today))
    }

    @Test fun fetchReturnsOnlySuccessfulAnswers() {
        withServer(http("200 OK", "[]")) { url -> assertEquals("[]", OnlineSources.fetch(url)) }
        withServer(http("500 Internal Server Error", "[]")) { url -> assertNull(OnlineSources.fetch(url)) }
        withServer(http("429 Too Many Requests", "[]")) { url -> assertNull(OnlineSources.fetch(url)) }
        withServer(null) { url -> assertNull("no answer in time", OnlineSources.fetch(url, timeoutMs = 300)) }
        var closed = ""
        withServer(null) { url -> closed = url }
        assertNull("nobody listens", OnlineSources.fetch(closed, timeoutMs = 300))
    }

    @Test fun latencyIsMeasuredOnlyWhenTheServerAnswers() {
        val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        val port = server.localPort
        server.use {
            val latency = OnlineSources.latencyMs("127.0.0.1", port)
            assertNotNull(latency)
            assertTrue("round trip on this computer: $latency ms", latency!! in 1..500)
        }
        assertNull(OnlineSources.latencyMs("127.0.0.1", port, timeoutMs = 300))
    }

    @Test fun labelsAreShortAndNeverInvented() {
        assertEquals("24 ms", OnlineStatus(true, 24, null).linkLabel)
        assertEquals("offline", OnlineStatus(false, 24, null).linkLabel)
        assertNull(OnlineStatus(true, null, null).linkLabel)
        assertNull(OnlineStatus(true, 24, null).supportLabel)
        assertEquals("supported", OnlineStatus(false, null, AndroidSupport(true)).supportLabel)
        assertEquals("no updates since 2026-02", OnlineStatus(true, 24, AndroidSupport(false, "2026-02-02")).supportLabel)
        assertEquals("no updates", OnlineStatus(true, 24, AndroidSupport(false)).supportLabel)
    }

    private fun http(status: String, body: String) =
        "HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"

    /** A server that gives everyone the same [answer], or accepts and stays silent when it's null. */
    private fun withServer(answer: String?, test: (url: String) -> Unit) {
        val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            try {
                while (true) {
                    val socket = server.accept()
                    if (answer == null) continue
                    socket.use {
                        val request = it.getInputStream().bufferedReader()
                        while (!request.readLine().isNullOrEmpty()) Unit
                        it.getOutputStream().write(answer.toByteArray())
                    }
                }
            } catch (e: IOException) {
                // The test is over and has closed the server.
            }
        }
        server.use { test("http://127.0.0.1:${it.localPort}/") }
    }
}
