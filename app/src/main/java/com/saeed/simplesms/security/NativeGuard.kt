package com.saeed.simplesms.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest
import kotlin.system.exitProcess

object NativeGuard {
    init {
        System.loadLibrary("secure_core")
    }

    private external fun verifyIntegrity(runtimeSha256: String): Boolean

    fun enforce(context: Context) {
        try {
            val sha256 = getSigningCertSha256(context)
            if (sha256.isEmpty() || !verifyIntegrity(sha256)) {
                exitProcess(0)
            }
        } catch (_: Throwable) {
            exitProcess(0)
        }
    }

    private fun getSigningCertSha256(context: Context): String {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return ""
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        } ?: return ""

        val certBytes = signatures.firstOrNull()?.toByteArray() ?: return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString("") { "%02X".format(it) }
    }
}
