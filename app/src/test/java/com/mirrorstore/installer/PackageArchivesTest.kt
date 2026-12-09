package com.mirrorstore.installer

import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PackageArchivesTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun extractsOnlyApkMembersToGeneratedFlatPaths() = runBlocking {
        val apk = zip("AndroidManifest.xml" to binaryManifest(), "lib/arm64-v8a/libtest.so" to byteArrayOf(1))
        val bundle = temp.newFile("bundle.apkm").apply { writeBytes(zip("nested/feature.apk" to apk, "meta.json" to byteArrayOf(2))) }
        val dir = temp.newFolder()
        val parts = PackageArchives.unpack(bundle, dir).apks
        assertEquals(listOf(File(dir, "split-0.apk")), parts)
        val part = PackageArchives.readPart(parts.single())
        assertEquals(setOf("arm64-v8a"), part.nativeAbis)
        assertEquals("feature", part.manifest.splitName)
    }

    @Test fun reportsObbWithoutExtractingGameData() = runBlocking {
        val apk = zip("AndroidManifest.xml" to binaryManifest())
        val bundle = temp.newFile("game.xapk").apply { writeBytes(zip("base.apk" to apk, "main.obb" to byteArrayOf(0))) }
        val dir = temp.newFolder()
        val contents = PackageArchives.unpack(bundle, dir)
        assertEquals(true, contents.hasObb)
        assertEquals(listOf("split-0.apk"), dir.list()?.toList())
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use { zip -> entries.forEach { (name, data) ->
            zip.putNextEntry(ZipEntry(name)); zip.write(data); zip.closeEntry()
        } }
    }.toByteArray()
}
