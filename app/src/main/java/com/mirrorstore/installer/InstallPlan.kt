package com.mirrorstore.installer

import java.io.File
import java.io.IOException

internal const val MAX_PAYLOAD = 2L * 1024 * 1024 * 1024
internal const val MAX_SPLITS = 128
internal const val HEADROOM = 16L * 1024 * 1024

class ApkProblem(val reason: Reason) : IOException(reason.name) {
    enum class Reason { PARSE, STORAGE, ABI, SDK, LOW_TARGET, MISSING_BASE, SPLIT_SET, LIMIT, PERMISSION, SESSION }
}

internal data class ApkManifest(
    val packageName: String,
    val versionCode: Long,
    val versionName: String? = null,
    val splitName: String? = null,
    val configForSplit: String? = null,
    val requiredSplitType: Boolean = false,
    val minSdk: Int = 1,
    val targetSdk: Int? = null
)

internal data class ApkPart(val file: File, val manifest: ApkManifest, val nativeAbis: Set<String> = emptySet())
internal data class InstallPlan(val base: ApkPart, val parts: List<ApkPart>, val abi: String?)

private val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "armeabi", "x86_64", "x86", "riscv64", "mips64", "mips")

internal fun selectParts(
    parts: List<ApkPart>,
    deviceSdk: Int,
    supportedAbis: List<String>,
    preferredAbi: String = "auto"
): InstallPlan {
    val bases = parts.filter { it.manifest.splitName == null }
    if (bases.isEmpty()) throw ApkProblem(ApkProblem.Reason.MISSING_BASE)
    if (parts.size > MAX_SPLITS || bases.size != 1) throw ApkProblem(ApkProblem.Reason.SPLIT_SET)
    val base = bases.single()
    val manifest = base.manifest
    val names = parts.mapNotNull { it.manifest.splitName }.toSet()
    if (names.size != parts.size - 1 || (manifest.requiredSplitType && names.isEmpty()) || parts.any {
        it.manifest.packageName != manifest.packageName || it.manifest.versionCode != manifest.versionCode ||
            it.manifest.configForSplit?.takeIf(String::isNotEmpty)?.let { target -> target !in names } == true
    }) throw ApkProblem(ApkProblem.Reason.SPLIT_SET)

    fun ApkPart.configAbi(): String? {
        val split = this.manifest.splitName ?: return null
        val qualifier = when {
            split.startsWith("config.") -> split.removePrefix("config.")
            ".config." in split -> split.substringAfterLast(".config.")
            else -> return null
        }
        return knownAbis.firstOrNull { it.replace('-', '_') == qualifier }
    }

    // Only filter explicit ABI configuration splits, never independent feature APKs.
    // Every native APK or group of alternative ABI splits must support the same process ABI.
    val config = parts.filter { it.configAbi() != null }
    val mandatory = parts - config.toSet()
    val configGroups = config.groupBy { it.manifest.configForSplit.orEmpty().ifEmpty {
        it.manifest.splitName.orEmpty().substringBefore(".config.", "")
    } }
    val candidates = if (preferredAbi == "auto") supportedAbis else supportedAbis.filter { it == preferredAbi }
    val requiresNative = config.isNotEmpty() || mandatory.any { it.nativeAbis.isNotEmpty() }
    val abi = if (!requiresNative) null else candidates.firstOrNull { candidate ->
        mandatory.all { it.nativeAbis.isEmpty() || candidate in it.nativeAbis } && configGroups.values.all { group ->
            group.all { it.nativeAbis.isEmpty() || it.configAbi() in it.nativeAbis } && group.any { it.configAbi() == candidate }
        }
    } ?: throw ApkProblem(ApkProblem.Reason.ABI)
    val selected = listOf(base) + (mandatory - base) + config.filter { it.configAbi() == abi }
    if (selected.any { it.manifest.minSdk > deviceSdk }) throw ApkProblem(ApkProblem.Reason.SDK)
    return InstallPlan(base, selected, abi)
}

internal fun requireSpace(directory: File, bytes: Long) {
    if (bytes < 0 || bytes > Long.MAX_VALUE - HEADROOM || directory.usableSpace < bytes + HEADROOM) {
        throw ApkProblem(ApkProblem.Reason.STORAGE)
    }
}
