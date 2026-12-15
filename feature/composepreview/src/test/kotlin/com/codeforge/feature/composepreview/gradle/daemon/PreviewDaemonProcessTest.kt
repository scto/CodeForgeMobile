// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle.daemon

import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Spielt das Protokoll gegen einen kleinen Python-Daemon durch (Rahmung, Handshake, Anfragen, Meldungen). */
class PreviewDaemonProcessTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val fake = """
        import json, sys
        out = sys.stdout.buffer
        inp = sys.stdin.buffer
        def send(o):
            b = json.dumps(o).encode()
            out.write(b"Content-Length: %d\r\n\r\n" % len(b) + b); out.flush()
        def read():
            n = -1
            while True:
                line = inp.readline()
                if not line: return None
                line = line.strip()
                if not line:
                    if n >= 0: break
                    continue
                if line.lower().startswith(b"content-length:"): n = int(line.split(b":")[1])
            return json.loads(inp.read(n))
        while True:
            m = read()
            if m is None: sys.exit(1)
            meth, mid, p = m.get("method"), m.get("id"), m.get("params") or {}
            if meth == "initialize":
                assert p["protocolVersion"] == 2 and p["capabilities"]["bootProgress"]
                send({"jsonrpc":"2.0","id":mid,"result":{"protocolVersion":2,"booting":True,
                      "capabilities":{"backend":"android"},"manifest":{"path":"x","previewCount":3}}})
                send({"jsonrpc":"2.0","method":"bootProgress","params":{"phase":"ready","readySlots":1,"totalSlots":1}})
            elif meth == "renderNow":
                send({"jsonrpc":"2.0","id":mid,"result":{"queued":p["previews"],"rejected":[]}})
                for i in p["previews"]:
                    send({"jsonrpc":"2.0","method":"renderStarted","params":{"id":i,"queuedMs":1}})
                    send({"jsonrpc":"2.0","method":"renderFinished","params":{"id":i,"pngPath":"/r/"+i+".png","tookMs":42}})
            elif meth == "compileSources":
                send({"jsonrpc":"2.0","id":mid,"result":{"result":"ok","durationMs":len(p["sources"])}})
            elif meth == "shutdown":
                send({"jsonrpc":"2.0","id":mid,"result":None})
            elif meth == "exit":
                sys.exit(0)
            elif mid is not None:
                send({"jsonrpc":"2.0","id":mid,"error":{"code":-32601,"message":"nope"}})
    """.trimIndent()

    @Test
    fun handshakeRenderCompileShutdown() = runBlocking {
        val python = listOf("/usr/bin/python3", "/usr/local/bin/python3").map(::File).firstOrNull { it.canExecute() }
        assumeTrue(python != null)
        val dir = tmp.newFolder("fake")
        val script = File(dir, "daemon.py").apply { writeText(fake) }
        // Steht für `java`: ignoriert die JVM-Argumente und startet den Python-Daemon.
        val java = File(dir, "java").apply {
            writeText("#!/bin/sh\nexec ${python!!.absolutePath} ${script.absolutePath}\n")
            setExecutable(true)
        }
        val descriptor = DaemonLaunchDescriptor(
            modulePath = ":app", enabled = true, mainClass = "Main", javaLauncher = null,
            classpath = listOf("/a.jar"), jvmArgs = emptyList(), systemProperties = emptyMap(),
            workingDirectory = dir.absolutePath, manifestPath = "", sourceDirs = emptyList(), buildFiles = emptyList(),
            inProcessCompile = true
        )
        val (daemon, handshake) = withTimeout(10_000) {
            PreviewDaemon.start(descriptor, java.absolutePath, System.getenv(), dir.absolutePath, tmp.newFolder("t"))
        }
        assertTrue(handshake.booting)
        assertEquals("android", handshake.backend)
        assertEquals(3, handshake.previewCount)
        withTimeout(5_000) { daemon.events.filterIsInstance<DaemonEvent.Boot>().first { it.phase == "ready" } }

        val queued = daemon.renderNow(listOf("p#A"))
        assertEquals(listOf("p#A"), queued.queued)
        val finished = withTimeout(5_000) { daemon.events.filterIsInstance<DaemonEvent.RenderFinished>().first() }
        assertEquals("/r/p#A.png", finished.pngPath)

        assertEquals(DaemonCompileOutcome.Ok(2), daemon.compileSources(listOf("/a.kt", "/b.kt"), listOf("/a.kt")))
        // Unbekannte Methode: Fehler kommt als Ausnahme zurück, der Kanal bleibt nutzbar.
        assertTrue(runCatching { daemon.request("nope") }.isFailure)

        daemon.shutdown()
        val exited = withTimeout(5_000) { daemon.events.filterIsInstance<DaemonEvent.Exited>().first() }
        assertEquals(0, exited.code)
    }
}
