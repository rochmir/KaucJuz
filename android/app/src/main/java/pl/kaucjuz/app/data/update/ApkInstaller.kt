package pl.kaucjuz.app.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/** Wynik próby uruchomienia instalacji. */
enum class InstallStart { STARTED, NEEDS_PERMISSION, FAILED }

object ApkInstaller {

    /**
     * Uruchamia systemowy instalator dla pobranego APK (FileProvider + ACTION_VIEW).
     * Bez zgody „instaluj nieznane aplikacje” przekierowuje do właściwych ustawień systemu
     * i zwraca [InstallStart.NEEDS_PERMISSION].
     */
    fun install(context: Context, apk: File): InstallStart {
        if (!context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return if (runCatching { context.startActivity(settings) }.isSuccess) {
                InstallStart.NEEDS_PERMISSION
            } else {
                InstallStart.FAILED
            }
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            InstallStart.STARTED
        }.getOrDefault(InstallStart.FAILED)
    }
}
