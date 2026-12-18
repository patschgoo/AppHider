package com.patschgoo.apphider.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import com.patschgoo.apphider.shizuku.ShizukuManager

/**
 * Apps that must never be hidden, because hiding them can stop the phone
 * from booting, calling, installing apps or showing a home screen.
 */
object ProtectedApps {

    /** Always protected, whatever the phone. Value is the reason shown in the UI. */
    private val core: Map<String, String> = mapOf(
        ShizukuManager.SHIZUKU_PACKAGE to "Shizuku itself",
        "android" to "Android system",
        "com.android.systemui" to "System UI (status bar, navigation)",
        "com.android.settings" to "Settings",
        "com.android.phone" to "Phone service",
        "com.android.server.telecom" to "Call handling",
        "com.android.providers.telephony" to "SMS and mobile network storage",
        "com.android.providers.settings" to "System settings storage",
        "com.android.providers.contacts" to "Contacts storage",
        "com.android.providers.media" to "Media storage",
        "com.android.providers.media.module" to "Media storage",
        "com.google.android.providers.media.module" to "Media storage",
        "com.android.providers.downloads" to "Download manager",
        "com.android.externalstorage" to "File storage access",
        "com.android.documentsui" to "File picker",
        "com.google.android.documentsui" to "File picker",
        "com.android.shell" to "Shell (used by Shizuku)",
        "com.android.packageinstaller" to "App installer",
        "com.google.android.packageinstaller" to "App installer",
        "com.android.permissioncontroller" to "Permission controller",
        "com.google.android.permissioncontroller" to "Permission controller",
        "com.android.networkstack" to "Network stack",
        "com.google.android.networkstack" to "Network stack",
        "com.android.networkstack.tethering" to "Tethering",
        "com.google.android.networkstack.tethering" to "Tethering",
        "com.android.bluetooth" to "Bluetooth",
        "com.android.nfc" to "NFC",
        "com.android.se" to "Secure element (payments, SIM)",
        "com.android.location.fused" to "Location",
        "com.android.keychain" to "Certificates",
        "com.android.inputdevices" to "Input devices",
        "com.android.ims" to "VoLTE and Wi-Fi calling",
        "com.android.ims.rcsservice" to "RCS messaging service",
        "com.android.carrierconfig" to "Carrier settings",
        "com.android.cellbroadcastreceiver" to "Emergency alerts",
        "com.google.android.cellbroadcastreceiver" to "Emergency alerts",
        "com.android.cellbroadcastservice" to "Emergency alerts",
        "com.google.android.cellbroadcastservice" to "Emergency alerts",
        "com.android.ext.services" to "Android core services",
        "com.google.android.ext.services" to "Android core services",
        "com.android.webview" to "WebView (shows web pages inside apps)",
        "com.google.android.webview" to "WebView (shows web pages inside apps)",
        "com.google.android.gms" to "Google Play services",
        "com.google.android.gsf" to "Google services framework",
        "com.android.wifi.resources" to "Wi-Fi",
        "com.google.android.wifi.resources" to "Wi-Fi",
        "com.android.mtp" to "USB file transfer",
    )

    /** Core list plus the apps currently used as home screen, dialer, SMS app and keyboard. */
    fun builtIn(context: Context): Map<String, String> {
        val result = core.toMutableMap()
        result[context.packageName] = "AppHider itself"
        defaultHome(context)?.let { result[it] = "Your home screen" }
        defaultDialer(context)?.let { result[it] = "Your phone app" }
        defaultSms(context)?.let { result[it] = "Your SMS app" }
        defaultKeyboard(context)?.let { result[it] = "Your keyboard" }
        return result
    }

    private fun defaultHome(context: Context): String? = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        context.packageManager
            .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName
            ?.takeIf { it != "android" }
    }.getOrNull()

    private fun defaultDialer(context: Context): String? = runCatching {
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    }.getOrNull()

    private fun defaultSms(context: Context): String? = runCatching {
        Telephony.Sms.getDefaultSmsPackage(context)
    }.getOrNull()

    private fun defaultKeyboard(context: Context): String? = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let { ComponentName.unflattenFromString(it)?.packageName }
    }.getOrNull()
}
