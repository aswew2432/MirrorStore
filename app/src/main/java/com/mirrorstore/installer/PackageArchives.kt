package com.mirrorstore.installer

import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal data class ArchiveContents(val apks: List<File>, val hasObb: Boolean = false)

internal object PackageArchives {
    /** No ZIP entry path is written to disk. Only complete APK members are extracted. */
    suspend fun unpack(bundle: File, directory: File): ArchiveContents = ZipFile(bundle).use { zip ->
        if (zip.size() > 8192) throw ApkProblem(ApkProblem.Reason.LIMIT)
        val entries = zip.entries().asSequence().filterNot { it.isDirectory }.toList()
        val apks = entries.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) throw ApkProblem(ApkProblem.Reason.PARSE)
        if (apks.size > MAX_SPLITS || apks.any { it.size !in 1..MAX_PAYLOAD }) throw ApkProblem(ApkProblem.Reason.LIMIT)
        val sum = apks.sumOf { it.size }
        if (sum > MAX_PAYLOAD) throw ApkProblem(ApkProblem.Reason.LIMIT)
        requireSpace(directory, sum)
        val files = apks.mapIndexed { index, entry ->
            val dest = File(directory, "split-$index.apk")
            val size = zip.getInputStream(entry).use { copyApkBytes(it, dest, entry.size) }
            if (size != entry.size) throw ApkProblem(ApkProblem.Reason.PARSE)
            dest
        }
        ArchiveContents(files, entries.any { it.name.endsWith(".obb", ignoreCase = true) })
    }

    fun readPart(file: File): ApkPart = ZipFile(file).use { zip ->
        if (zip.size() > 65536) throw ApkProblem(ApkProblem.Reason.LIMIT)
        val manifestEntry = zip.getEntry("AndroidManifest.xml") ?: throw ApkProblem(ApkProblem.Reason.PARSE)
        val manifest = zip.getInputStream(manifestEntry).use(BinaryManifest::read)
        val abis = zip.entries().asSequence().mapNotNull { entry ->
            val name = entry.name
            if (entry.isDirectory || !name.startsWith("lib/") || !name.endsWith(".so")) null
            else name.removePrefix("lib/").substringBefore('/').takeIf { it.isNotBlank() }
        }.toSet()
        ApkPart(file, manifest, abis)
    }
}

internal suspend fun copyApkBytes(
    input: InputStream,
    file: File,
    limit: Long = MAX_PAYLOAD,
    progress: suspend (Long) -> Unit = {}
): Long {
    return file.outputStream().buffered().use { out ->
        val buffer = ByteArray(64 * 1024)
        var bytes = 0L
        var nextSpaceCheck = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read == -1) break
            bytes += read
            if (bytes > limit) throw ApkProblem(ApkProblem.Reason.LIMIT)
            if (bytes >= nextSpaceCheck) {
                requireSpace(file.parentFile ?: file, buffer.size.toLong())
                nextSpaceCheck = bytes + 8 * 1024 * 1024
            }
            out.write(buffer, 0, read)
            progress(bytes)
        }
        if (bytes == 0L) throw ApkProblem(ApkProblem.Reason.PARSE)
        bytes
    }
}

internal fun extension(name: String) = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
