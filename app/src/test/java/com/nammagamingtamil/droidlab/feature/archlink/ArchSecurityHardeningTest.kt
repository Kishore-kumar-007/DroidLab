package com.nammagamingtamil.droidlab.feature.archlink

import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.file.Files
import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test

class ArchSecurityHardeningTest {
    @Test fun displayNameTruncatesByUtf8ByteBudgetWithoutSplittingSurrogates() {
        val ascii = "A".repeat(64)
        assertEquals(64, sanitizeArchDisplayName(ascii, 240, "DroidLab").toByteArray(Charsets.UTF_8).size)

        // 64 four-byte emoji would be 256 UTF-8 bytes (> 255 TXT record limit).
        val sixtyFourEmoji = "😀".repeat(64)
        val sanitized = sanitizeArchDisplayName(sixtyFourEmoji, 240, "DroidLab")
        val txtEntry = "name=$sanitized"
        assertTrue(txtEntry.toByteArray(Charsets.UTF_8).size <= 255)
        assertFalse(Character.isHighSurrogate(sanitized.last()))

        // Preserves valid Tamil/CJK names while stripping bidi/ISO controls.
        val mixed = "  தமிழ்\u202E சாதனம்\u0007  "
        assertEquals("தமிழ் சாதனம்", sanitizeArchDisplayName(mixed, 240, "DroidLab"))
        assertEquals("DroidLab", sanitizeArchDisplayName("\u202E\u0007", 240, "DroidLab"))
    }

    @Test fun slowlorisByteTrickleTripsAbsoluteMonotonicReadDeadline() {
        val trickling = object : InputStream() {
            override fun read(): Int {
                Thread.sleep(15)
                return 'a'.code
            }
        }
        val deadline = System.nanoTime() + 45_000_000L
        assertThrows(SocketTimeoutException::class.java) {
            readArchPacket(trickling, maxBytes = 1024, deadlineNanos = deadline)
        }
    }

    @Test fun unrelatedConnectionDoesNotAbortTrustedPayloadAcceptLoop() {
        val loopback = InetAddress.getByName("127.0.0.1")
        ServerSocket(0, 8, loopback).use { server ->
            val port = server.localPort
            val interloperClosed = CountDownLatch(1)
            val trustedAccepted = CountDownLatch(1)

            val clientThread = thread {
                // 1) First connection simulates an unrelated LAN host failing verification.
                Socket(loopback, port).use { rogue ->
                    rogue.soTimeout = 1_500
                    // Wait until server closes rogue connection or short read EOFs.
                    rogue.getInputStream().read()
                    interloperClosed.countDown()
                }
                // 2) Legitimate peer connects second and completes payload upgrade.
                Socket(loopback, port).use { legitimate ->
                    legitimate.getOutputStream().write(1)
                    legitimate.getOutputStream().flush()
                    assertEquals(2, legitimate.getInputStream().read())
                    trustedAccepted.countDown()
                }
            }

            val tracked = mutableSetOf<Closeable>()
            var attempts = 0
            val deadline = System.nanoTime() + 3_000_000_000L
            val (acceptedSocket, payload) = acceptTrustedPayload(
                server = server,
                deadlineNanos = deadline,
                isExpectedAddress = { true },
                trackSocket = { tracked += it },
                untrackSocket = { tracked -= it },
                onCheckActive = {},
                upgradeAndVerify = { socket ->
                    attempts++
                    if (attempts == 1) throw IOException("Unrelated host failed TLS verification")
                    assertEquals(1, socket.getInputStream().read())
                    socket.getOutputStream().write(2)
                    socket.getOutputStream().flush()
                    Closeable { socket.close() }
                },
            )
            payload.close()
            acceptedSocket.close()
            clientThread.join(2_000)

            assertEquals(2, attempts)
            assertTrue(interloperClosed.await(1, TimeUnit.SECONDS))
            assertTrue(trustedAccepted.await(1, TimeUnit.SECONDS))
        }
    }

    @Test fun shareStagingEnforcesByteBudgetAndCleansUpOnSuccessFailureAndSweep() {
        val dir = Files.createTempDirectory("arch_stage_test").toFile()
        try {
            val payload = ByteArray(1024) { 0x2A }
            val staged = ArchShareStaging.stage(
                stagingDir = dir,
                sources = listOf(
                    ArchStageSource("report.bin", payload.size.toLong()) { ByteArrayInputStream(payload) },
                ),
                maxTotalBytes = 4096L,
            )
            assertEquals(1, staged.size)
            assertTrue(staged.single().file.isFile)
            assertEquals(payload.size.toLong(), staged.single().size)

            ArchShareStaging.cleanup(staged)
            assertFalse(staged.single().file.exists())

            // Exceeding byte budget throws and leaves no leftover temp files.
            assertThrows(IOException::class.java) {
                ArchShareStaging.stage(
                    stagingDir = dir,
                    sources = listOf(
                        ArchStageSource("first.bin", 2048L) { ByteArrayInputStream(ByteArray(2048)) },
                        ArchStageSource("too-big.bin", 3072L) { ByteArrayInputStream(ByteArray(3072)) },
                    ),
                    maxTotalBytes = 4096L,
                )
            }
            assertTrue(dir.listFiles().orEmpty().isEmpty())

            // Stale partial files are cleared by sweep().
            File(dir, "orphaned.part").writeText("leftover")
            ArchShareStaging.sweep(dir)
            assertTrue(dir.listFiles().orEmpty().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun safeNameAndSystemVolumeRejectBidiControlsWhilePreservingMultilingualText() {
        assertTrue(ArchFileWire.safeName("மாதிரி_2026.txt"))
        assertTrue(ArchFileWire.safeName("レポート.pdf"))
        assertTrue(ArchFileWire.safeName("résumé café.docx"))

        // U+202E RIGHT-TO-LEFT OVERRIDE and U+200F RIGHT-TO-LEFT MARK are Character.FORMAT (Cf)
        assertFalse(ArchFileWire.safeName("invoice\u202Efdp.exe"))
        assertFalse(ArchFileWire.safeName("report\u200F.pdf"))
        assertFalse(ArchFileWire.safeName("line\u2028sep.txt"))

        val packet = ArchPacket(
            ArchSystemVolume.IN,
            mapOf(
                "sinkList" to listOf(
                    mapOf(
                        "name" to "bad\u202E_sink",
                        "description" to "Spoofed sink",
                        "volume" to 50,
                        "maxVolume" to 100,
                        "muted" to false,
                        "enabled" to true,
                    ),
                    mapOf(
                        "name" to "analog_output",
                        "description" to "Desktop\u202E Speakers\u0007",
                        "volume" to 50,
                        "maxVolume" to 100,
                        "muted" to false,
                        "enabled" to true,
                    ),
                ),
            ),
        )
        val sinks = ArchSystemVolume.update(emptyList(), packet)
        assertEquals(1, sinks.size)
        assertEquals("analog_output", sinks.single().name)
        assertEquals("Desktop Speakers", sinks.single().description)
    }

    @Test fun withdrawingReceiveConsentAbortsActiveReceiveAndUnpairedFloodIsCapped() {
        // Active outgoing transfer stays unaffected when receive consent turns false.
        verifyTransferActive(cancelled = false, stillTrusted = true, receiving = false, canReceive = false)
        // Active inbound transfer cancels immediately when receive consent is withdrawn before publish.
        assertThrows(CancellationException::class.java) {
            verifyTransferActive(cancelled = false, stillTrusted = true, receiving = true, canReceive = false)
        }

        val budget = ArchUnpairedBudget(maxPackets = ARCH_MAX_UNPAIRED_PACKETS)
        repeat(ARCH_MAX_UNPAIRED_PACKETS) {
            assertTrue(budget.tryConsume(paired = false))
        }
        assertFalse(budget.tryConsume(paired = false))
        assertTrue(budget.tryConsume(paired = true))
    }
}
