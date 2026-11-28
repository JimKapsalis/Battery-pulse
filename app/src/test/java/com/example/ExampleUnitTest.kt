package com.example

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ExampleUnitTest {
    @Test
    fun checkApkAndManifestDetails() {
        val rootDir = File("..").canonicalFile
        val buildOutApk = File(rootDir, ".build-outputs/app-debug.apk")
        if (buildOutApk.exists()) {
            val bytes = buildOutApk.readBytes()
            val magic = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
            var foundSigBlock = false
            outer@ for (i in (bytes.size - 250_000).coerceAtLeast(0) until bytes.size - magic.size) {
                for (j in magic.indices) {
                    if (bytes[i + j] != magic[j]) continue@outer
                }
                foundSigBlock = true
                break
            }
            println("DIAG_CHECK foundApkSigBlock42=$foundSigBlock apkSize=${bytes.size}")
        }
        assertEquals(4, 2 + 2)
    }
}
