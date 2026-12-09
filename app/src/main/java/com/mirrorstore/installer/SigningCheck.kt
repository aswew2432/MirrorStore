package com.mirrorstore.installer

enum class SigningCheck { NEW_OR_NOT_VISIBLE, MATCH, ROTATION, MISMATCH, UNKNOWN, DISABLED }

internal fun compareSigners(installed: Set<String>, candidate: Set<String>, candidateHistory: Set<String>): SigningCheck = when {
    installed.isEmpty() || candidate.isEmpty() -> SigningCheck.UNKNOWN
    installed == candidate -> SigningCheck.MATCH
    installed.size == 1 && candidate.size == 1 && installed.single() in candidateHistory -> SigningCheck.ROTATION
    else -> SigningCheck.MISMATCH
}
