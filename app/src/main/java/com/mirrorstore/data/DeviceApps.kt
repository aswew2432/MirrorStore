package com.mirrorstore.data

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import androidx.core.content.pm.PackageInfoCompat
import com.mirrorstore.domain.model.InstalledApp
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

@Singleton
class DeviceApps @Inject constructor(@ApplicationContext context: Context) {
    private val manager = context.packageManager
    private val revision = MutableStateFlow(0)
    val changes = revision

    fun refresh() { revision.update { it + 1 } }

    suspend fun installed(packages: List<String>): Map<String, InstalledApp> = withContext(Dispatchers.IO) {
        packages.mapNotNull { pkg ->
            info(pkg)?.let { pkg to InstalledApp(it.versionName, PackageInfoCompat.getLongVersionCode(it)) }
        }.toMap()
    }

    suspend fun icon(pkg: String): Drawable? = withContext(Dispatchers.IO) {
        try { manager.getApplicationIcon(pkg) } catch (_: PackageManager.NameNotFoundException) { null }
        catch (_: RuntimeException) { null }
    }

    @Suppress("DEPRECATION")
    private fun info(pkg: String): PackageInfo? = try { manager.getPackageInfo(pkg, 0) }
    catch (_: PackageManager.NameNotFoundException) { null }
    catch (_: SecurityException) { null }
}
