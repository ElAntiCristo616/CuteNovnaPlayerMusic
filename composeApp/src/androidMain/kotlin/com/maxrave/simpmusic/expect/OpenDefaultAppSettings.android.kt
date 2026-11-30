package com.maxrave.simpmusic.expect

import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.os.Build
import android.provider.Settings
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import org.koin.mp.KoinPlatform.getKoin

actual fun openDefaultAppSettings() {
    val context: AppCompatActivity = getKoin().get()
    // ACTION_APP_OPEN_BY_DEFAULT_SETTINGS exists since API 31; older versions fall back to
    // the app details screen, which also has the "Open by default" section.
    val intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        }.apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    runCatching { context.startActivity(intent) }
}

actual fun isDefaultMusicApp(): Boolean? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context: AppCompatActivity = getKoin().get()
    return runCatching {
        val manager = context.getSystemService(DomainVerificationManager::class.java) ?: return null
        // Note: autoVerify=true is declared in the manifest, but it can never be
        // verified for youtube.com (nobody controls its assetlinks.json), so the
        // real mechanism is the user's manual "Always" choice. This only reports
        // whether link handling is currently allowed for this app.
        manager.getDomainVerificationUserState(context.packageName)?.isLinkHandlingAllowed
    }.getOrNull()
}
