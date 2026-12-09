package com.mirrorstore.installer

import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class BinaryManifestTest {
    @Test fun readsAndroidAttributesAndUnsignedVersion() {
        val manifest = BinaryManifest.read(binaryManifest().inputStream())
        assertEquals(ApkManifest("dev.example.app", 0x1ffffffffL, "1.7", "feature", minSdk = 30, targetSdk = 36), manifest)
    }

    @Test fun readsUtf16StringPool() {
        val manifest = BinaryManifest.read(binaryManifest(utf8 = false).inputStream())
        assertEquals("dev.example.app", manifest.packageName)
        assertEquals("1.7", manifest.versionName)
    }

    @Test fun refusesTruncatedAndNonAndroidXml() {
        val data = binaryManifest()
        assertProblem(ApkProblem.Reason.PARSE) { BinaryManifest.read(data.copyOf(data.size - 1).inputStream()) }
        assertProblem(ApkProblem.Reason.PARSE) { BinaryManifest.read("<manifest />".byteInputStream()) }
    }

    @Test fun refusesPreviewMinSdk() {
        assertProblem(ApkProblem.Reason.SDK) { BinaryManifest.read(binaryManifest(preview = true).inputStream()) }
    }
}

internal fun binaryManifest(utf8: Boolean = true, preview: Boolean = false): ByteArray {
    val strings = listOf("manifest", "package", "dev.example.app", "versionCode", "versionCodeMajor", "versionName", "1.7",
        "split", "feature", "uses-sdk", "minSdkVersion", "targetSdkVersion", "http://schemas.android.com/apk/res/android", "Preview")
    fun ByteArrayOutputStream.le(value: Int, size: Int = 4) { repeat(size) { write((value ushr (it * 8)) and 255) } }
    fun ByteArrayOutputStream.chunk(type: Int, header: Int, size: Int) { le(type, 2); le(header, 2); le(size) }
    fun bytes(write: ByteArrayOutputStream.() -> Unit) = ByteArrayOutputStream().apply(write).toByteArray()
    val pool = ByteArrayOutputStream()
    val offsets = strings.map { value -> pool.size().also {
        if (utf8) {
            val data = value.toByteArray(Charsets.UTF_8)
            pool.le(value.length, 1); pool.le(data.size, 1); pool.write(data); pool.le(0, 1)
        } else {
            pool.le(value.length, 2); pool.write(value.toByteArray(Charsets.UTF_16LE)); pool.le(0, 2)
        }
    } }
    val poolStart = 28 + offsets.size * 4
    val poolChunk = bytes {
        chunk(1, 28, poolStart + pool.size()); le(strings.size); le(0); le(if (utf8) 0x100 else 0); le(poolStart); le(0)
        offsets.forEach { le(it) }; write(pool.toByteArray())
    }
    fun Attr(ns: Int, name: Int, type: Int, value: Int) = intArrayOf(ns, name, type, value)
    fun start(name: Int, vararg attrs: IntArray) = bytes {
        chunk(0x102, 16, 36 + attrs.size * 20); le(1); le(-1); le(-1); le(name)
        le(20, 2); le(20, 2); le(attrs.size, 2); le(0, 2); le(0, 2); le(0, 2)
        attrs.forEach { a -> le(a[0]); le(a[1]); le(-1); le(8, 2); le(0, 1); le(a[2], 1); le(a[3]) }
    }
    fun end(name: Int) = bytes { chunk(0x103, 16, 24); le(1); le(-1); le(-1); le(name) }
    val children = poolChunk +
        start(0, Attr(-1, 1, 3, 2), Attr(12, 3, 16, -1), Attr(12, 4, 16, 1), Attr(12, 5, 3, 6), Attr(-1, 7, 3, 8)) +
        start(9, if (preview) Attr(12, 10, 3, 13) else Attr(12, 10, 16, 30), Attr(12, 11, 16, 36)) + end(9) + end(0)
    return bytes { chunk(3, 8, 8 + children.size); write(children) }
}
