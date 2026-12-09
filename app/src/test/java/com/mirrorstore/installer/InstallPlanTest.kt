package com.mirrorstore.installer

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class InstallPlanTest {
    private val base = part()

    @Test fun pureKotlinAppDoesNotRequirePreferredAbi() {
        val plan = selectParts(listOf(base), 36, listOf("x86_64"), "arm64-v8a")
        assertEquals(listOf(base), plan.parts)
        assertNull(plan.abi)
    }

    @Test fun acceptsOneBaseAndSelectsOneAbiForEveryFeature() {
        val feature = part("editor")
        val arm = part("config.arm64_v8a", "arm64-v8a")
        val x86 = part("config.x86_64", "x86_64")
        val editorArm = part("editor.config.arm64_v8a", "arm64-v8a", configFor = "editor")
        val editorX86 = part("editor.config.x86_64", "x86_64", configFor = "editor")
        val language = part("config.es")
        val plan = selectParts(listOf(feature, arm, base, x86, editorX86, editorArm, language), 35,
            listOf("x86_64", "arm64-v8a"), "arm64-v8a")
        assertEquals("arm64-v8a", plan.abi)
        assertEquals(listOf(base, feature, language, arm, editorArm), plan.parts)
    }

    @Test fun choosesDeviceAbiThatAllNativePartsSupport() {
        val plan = selectParts(listOf(part(abi = "arm64-v8a"), part("config.arm64_v8a"), part("config.x86_64")),
            36, listOf("x86_64", "arm64-v8a"))
        assertEquals("arm64-v8a", plan.abi)
    }

    @Test fun rejectsIncompatibleAbiEvenWhenManifestIsReadable() {
        assertProblem(ApkProblem.Reason.ABI) {
            selectParts(listOf(part(abi = "arm64-v8a")), 35, listOf("x86_64"))
        }
    }

    @Test fun rejectsMinSdkFromSelectedSplit() {
        assertProblem(ApkProblem.Reason.SDK) {
            selectParts(listOf(base, part("feature", sdk = 36)), 34, listOf("x86_64"))
        }
    }

    @Test fun rejectsMissingBaseAndMixedVersions() {
        assertProblem(ApkProblem.Reason.MISSING_BASE) { selectParts(listOf(part("config.es")), 36, emptyList()) }
        assertProblem(ApkProblem.Reason.SPLIT_SET) { selectParts(listOf(base, part("config.es", version = 9)), 36, emptyList()) }
    }

    @Test fun rejectsMissingRequiredSplitSetAndDuplicateSplitNames() {
        assertProblem(ApkProblem.Reason.SPLIT_SET) {
            selectParts(listOf(base.copy(manifest = base.manifest.copy(requiredSplitType = true))), 36, emptyList())
        }
        assertProblem(ApkProblem.Reason.SPLIT_SET) {
            selectParts(listOf(base, part("config.es"), part("config.es")), 36, emptyList())
        }
    }

    private fun part(split: String? = null, abi: String? = null, sdk: Int = 26, version: Long = 8, configFor: String? = null) =
        ApkPart(File("${split ?: "base"}.apk"), ApkManifest("dev.example.app", version, splitName = split, configForSplit = configFor, minSdk = sdk),
            listOfNotNull(abi).toSet())
}

internal fun assertProblem(expected: ApkProblem.Reason, block: () -> Unit) {
    try { block(); fail("Expected $expected") }
    catch (e: ApkProblem) { assertEquals(expected, e.reason) }
}
