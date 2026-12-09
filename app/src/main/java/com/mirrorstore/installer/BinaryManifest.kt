package com.mirrorstore.installer

import java.io.InputStream

/** Reads only the fields required for preflight from Android's compiled XML (little endian). */
internal object BinaryManifest {
    private const val STRING_POOL = 0x0001
    private const val XML = 0x0003
    private const val START = 0x0102
    private const val END = 0x0103
    private const val MAX_MANIFEST = 2 * 1024 * 1024
    private const val ATTR_NS = "http://schemas.android.com/apk/res/android"

    fun read(input: InputStream): ApkManifest {
        val bytes = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val n = input.read(buffer)
            if (n == -1) break
            if (n > MAX_MANIFEST - bytes.size()) bad()
            bytes.write(buffer, 0, n)
        }
        return Parser(bytes.toByteArray()).parse()
    }

    private fun bad(): Nothing = throw ApkProblem(ApkProblem.Reason.PARSE)
    private data class Attr(val namespace: String?, val name: String, val type: Int, val data: Int, val text: String?) {
        fun int(): Int? = if (type in 16..31) data else text?.toIntOrNull()
    }

    private class Parser(private val bytes: ByteArray) {
        private var strings: Pool? = null
        private fun u8(offset: Int): Int = bytes.getOrNull(offset)?.toInt()?.and(255) ?: bad()
        private fun u16(offset: Int) = u8(offset) or (u8(offset + 1) shl 8)
        private fun int(offset: Int) = u16(offset) or (u16(offset + 2) shl 16)
        private fun range(start: Int, length: Int, end: Int) {
            if (start < 0 || length < 0 || end > bytes.size || start > end - length) bad()
        }
        private fun str(index: Int): String? = if (index == -1) null else strings?.get(index) ?: bad()

        fun parse(): ApkManifest {
            if (u16(0) != XML) bad()
            var at = u16(2)
            val end = int(4)
            if (at < 8 || end > bytes.size || end <= at) bad()
            var depth = 0
            var manifest: ApkManifest? = null
            while (at < end) {
                range(at, 8, end)
                val type = u16(at)
                val header = u16(at + 2)
                val size = int(at + 4)
                if (header < 8 || size < header) bad()
                range(at, size, end)
                val next = at + size
                when (type) {
                    STRING_POOL -> {
                        if (strings != null || header < 28) bad()
                        strings = Pool(at, header, next)
                    }
                    START -> {
                        val ext = at + header
                        range(ext, 20, next)
                        val name = str(int(ext + 4)) ?: bad()
                        if (depth == 0 || (depth == 1 && name == "uses-sdk")) {
                            val attrs = attributes(ext, next)
                            fun find(key: String, ns: String? = ATTR_NS) = attrs.find { it.name == key && it.namespace == ns }
                            if (depth == 0) {
                                if (name != "manifest" || manifest != null) bad()
                                val pkg = find("package", null)?.text?.takeIf { it.length in 1..240 && it.matches(PACKAGE) } ?: bad()
                                val version = (find("versionCode")?.int()?.toLong() ?: 0) and 0xffffffffL
                                val major = find("versionCodeMajor")?.int()?.toLong() ?: 0
                                manifest = ApkManifest(
                                    pkg, (major shl 32) or version,
                                    versionName = find("versionName")?.text,
                                    splitName = find("split", null)?.text?.takeIf(String::isNotEmpty),
                                    configForSplit = (find("configForSplit", null) ?: find("configForSplit"))?.text,
                                    requiredSplitType = find("isSplitRequired")?.int()?.let { it != 0 } ?: false
                                )
                            } else {
                                val min = find("minSdkVersion")?.let { it.int()?.takeIf { sdk -> sdk > 0 }
                                    ?: throw ApkProblem(ApkProblem.Reason.SDK) } ?: 1
                                val target = find("targetSdkVersion")?.int() ?: min
                                manifest = (manifest ?: bad()).copy(minSdk = min, targetSdk = target)
                            }
                        }
                        depth++
                    }
                    END -> { if (--depth < 0) bad() }
                }
                at = next
            }
            if (depth != 0) bad()
            return manifest ?: bad()
        }

        private fun attributes(ext: Int, end: Int): List<Attr> {
            val first = u16(ext + 8)
            val stride = u16(ext + 10)
            val count = u16(ext + 12)
            if (first < 20 || stride < 20 || count > 2048 || count > (end - ext - first) / stride) bad()
            return List(count) { i ->
                val p = ext + first + i * stride
                range(p, 20, end)
                val ns = str(int(p))
                val name = str(int(p + 4)) ?: bad()
                val raw = int(p + 8)
                val type = u8(p + 15)
                val data = int(p + 16)
                val text = if (type == 3) str(data) else if (raw != -1) str(raw) else null
                Attr(ns, name, type, data, text)
            }
        }

        private inner class Pool(private val start: Int, header: Int, private val end: Int) {
            private val count = int(start + 8)
            private val offsets = start + header
            private val utf8 = int(start + 16) and 0x100 != 0
            private val data = start.toLong() + int(start + 20)
            private val cache = mutableMapOf<Int, String>()

            init {
                if (count < 0 || count > (end - offsets) / 4 || data < offsets + count * 4L || data > end) bad()
            }

            operator fun get(index: Int): String = cache.getOrPut(index) {
                if (index !in 0 until count) bad()
                val pos = data + int(offsets + index * 4)
                if (pos < data || pos >= end) bad()
                var p = pos.toInt()
                if (utf8) {
                    fun len8(): Int {
                        range(p, 1, end)
                        val first = u8(p++)
                        if (first and 0x80 == 0) return first
                        range(p, 1, end)
                        return ((first and 0x7f) shl 8) or u8(p++)
                    }
                    len8() // count of UTF-16 code units
                    val length = len8()
                    range(p, length + 1, end)
                    String(bytes, p, length, Charsets.UTF_8)
                } else {
                    range(p, 2, end)
                    var length = u16(p)
                    p += 2
                    if (length and 0x8000 != 0) {
                        range(p, 2, end)
                        length = ((length and 0x7fff) shl 16) or u16(p)
                        p += 2
                    }
                    if (length > (end - p - 2) / 2) bad()
                    range(p, length * 2 + 2, end)
                    String(bytes, p, length * 2, Charsets.UTF_16LE)
                }
            }
        }
    }
    private val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)*")
}
