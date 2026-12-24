package dev.pi0trdotsys.systemhud.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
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

    @Test fun requestSaysNothingAboutThePhone() {
        val received = CopyOnWriteArrayList<String>()
        withServer(http("200 OK", "[]"), received) { url -> assertEquals("[]", OnlineSources.fetch(url)) }
        val agents = received.filter { it.startsWith("User-Agent:", ignoreCase = true) }
        assertEquals(listOf("User-Agent: System-Stats-Widget"), agents)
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
        assertEquals("ping 24ms", OnlineStatus(true, 24, null).downLine(polish = false))
        assertEquals("ping 1.8s", OnlineStatus(true, 1_840, null).downLine(polish = false))
        assertEquals("offline", OnlineStatus(false, 24, null).downLine(polish = false))
        assertEquals("ping 24ms", OnlineStatus(true, 24, null).downLine(polish = true))
        assertEquals("ping 1,8s", OnlineStatus(true, 1_840, null).downLine(polish = true))
        assertEquals("brak sieci", OnlineStatus(false, 24, null).downLine(polish = true))
        for (polish in listOf(true, false)) {
            assertNull(OnlineStatus(true, null, null).downLine(polish))
            assertNull(OnlineStatus(true, 24, null).supportLabel(polish))
        }
        val labels = listOf(AndroidSupport(true), AndroidSupport(false, "2026-02-02"), AndroidSupport(false))
            .map { OnlineStatus(true, 24, it) }
        assertEquals(listOf("supported", "updates ended 2026-02", "no updates"), labels.map { it.supportLabel(polish = false) })
        assertEquals(listOf("wspierany", "bez łatek od 2026-02", "bez aktualizacji"), labels.map { it.supportLabel(polish = true) })
    }

    /** The widget cuts off what doesn't fit, and it would cut the warning: it comes last. */
    @Test fun linesFitOnTheWidget() {
        for (polish in listOf(true, false)) {
            for (ms in listOf(1, 24, 184, 999, 1_000, 1_840, 2_000)) {
                val line = checkNotNull(OnlineStatus(true, ms, null).downLine(polish))
                assertTrue(line, line.length <= 10)
            }
            assertTrue(checkNotNull(OnlineStatus(false, null, null).downLine(polish)).length <= 10)
            val ended = OnlineStatus(true, null, AndroidSupport(false, "2026-02-02"))
            for (version in listOf("7.1.2", "8.1.0", "9", "13")) {
                val line = ended.osLine(device(version, "Tiramisu", 33), polish)
                assertTrue(line, line.length <= 35 && line.endsWith(" 2026-02"))
            }
        }
        val supported = OnlineStatus(true, null, AndroidSupport(true))
        val phone = device("15", "Vanilla Ice Cream", 35)
        assertEquals("Android 15 · API 35 · supported", supported.osLine(phone, polish = false))
        assertEquals("Android 15 · API 35 · wspierany", supported.osLine(phone, polish = true))
    }

    private fun device(version: String, codename: String?, apiLevel: Int) = DeviceInfo(
        osVersion = version,
        osCodename = codename,
        apiLevel = apiLevel,
        deviceName = "Phone",
        deviceModel = "PH-1",
        socName = null,
        socVendor = null,
        cpuCores = 8,
        cpuMaxMhz = null,
    )

    private fun http(status: String, body: String) =
        "HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body"

    /**
     * A server that gives everyone the same [answer], or accepts and stays silent when it's null.
     * The lines of the requests go to [received].
     */
    private fun withServer(
        answer: String?,
        received: MutableList<String> = CopyOnWriteArrayList(),
        test: (url: String) -> Unit,
    ) {
        val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress())
        thread(isDaemon = true) {
            try {
                while (true) {
                    val socket = server.accept()
                    if (answer == null) continue
                    socket.use {
                        val request = it.getInputStream().bufferedReader()
                        while (true) {
                            val line = request.readLine()
                            if (line.isNullOrEmpty()) break
                            received += line
                        }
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
