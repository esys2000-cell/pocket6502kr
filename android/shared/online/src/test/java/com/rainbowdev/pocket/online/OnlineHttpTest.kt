package com.rainbowdev.pocket.online

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

/** What the online libraries' requests say of themselves ([OnlineHttp]). */
class OnlineHttpTest {
    private val agents = mutableListOf<String?>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            agents += exchange.requestHeaders.getFirst("User-Agent")
            val body = "hello".toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }
    private val url = "http://127.0.0.1:${server.address.port}/page"

    @After
    fun stop() = server.stop(0)

    @Test
    fun aPageAndADownloadBothNameTheAppAsItsUserAgent() = runBlocking {
        val http = OnlineHttp("Pocket6502/1.2.3 (+https://example.org)")
        assertEquals("hello", http.text(url))
        val file = File.createTempFile("download", ".bin").apply { deleteOnExit() }
        http.fetch(url, file) { _, _ -> }
        assertEquals("hello", file.readText())
        assertEquals(listOf("Pocket6502/1.2.3 (+https://example.org)", "Pocket6502/1.2.3 (+https://example.org)"), agents)
    }
}
