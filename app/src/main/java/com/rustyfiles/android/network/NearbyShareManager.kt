package com.rustyfiles.android.network

import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.rustyfiles.android.utils.ShareManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

data class NearbyProviderInfo(
    val label: String,
    val packageName: String?,
    val className: String?,
    val isOriginalSystem: Boolean,
    val hasReceiveSurface: Boolean
)

data class NearbyShareCandidate(
    val packageName: String,
    val className: String,
    val label: String
)

data class NearbyLaunchResult(
    val launched: Boolean,
    val usedFallbackChooser: Boolean = false,
    val message: String
)

/**
 * Integrates directly with Android's original Nearby Share / Quick Share system module
 * (Google Play Services Quick Share and Samsung Quick Share) using official intents and
 * FileProvider content URIs. Zero extra dependencies, zero background services, and
 * full Android 11+ package-visibility (<queries>) support.
 */
object NearbyShareManager {
    const val GMS_PACKAGE = "com.google.android.gms"
    const val SAMSUNG_QUICK_SHARE_PACKAGE = "com.samsung.android.app.sharelive"
    const val ACTION_RECEIVE_NEARBY = "com.google.android.gms.RECEIVE_NEARBY"
    const val ACTION_NEARBY_SETTINGS = "com.google.android.gms.settings.NEARBY_SHARING_SETTINGS"
    const val ACTION_QUICK_SHARE_SETTINGS = "android.settings.QUICK_SHARE_SETTINGS"

    private val GMS_RECEIVE_ACTIVITIES = listOf(
        "com.google.android.gms.nearby.sharing.ReceiveSurfaceActivity",
        "com.google.android.gms.nearby.sharing.receive.ReceiveActivityQrCodeAlias"
    )

    private val GMS_SETTINGS_ACTIVITIES = listOf(
        "com.google.android.gms.nearby.sharing.SettingsActivity",
        "com.google.android.gms.nearby.sharing.main.MainActivity"
    )

    private val _lastNotice = MutableStateFlow<String?>(null)
    val lastNotice: StateFlow<String?> = _lastNotice.asStateFlow()

    private val _lastSharedLabel = MutableStateFlow<String?>(null)
    val lastSharedLabel: StateFlow<String?> = _lastSharedLabel.asStateFlow()

    private val _providerInfo = MutableStateFlow<NearbyProviderInfo?>(null)
    val providerInfo: StateFlow<NearbyProviderInfo?> = _providerInfo.asStateFlow()

    fun refreshState(context: Context): NearbyProviderInfo {
        val info = detectNearbyProvider(context)
        _providerInfo.value = info
        return info
    }

    fun clearNotice() {
        _lastNotice.value = null
    }

    /**
     * Pure selector used by both runtime detection and unit tests.
     * Picks the best original Android Nearby Share / Quick Share send activity
     * from PackageManager query results.
     */
    fun pickBestNearbyCandidate(candidates: List<NearbyShareCandidate>): NearbyShareCandidate? {
        fun isExcluded(c: NearbyShareCandidate): Boolean {
            val cls = c.className.lowercase(Locale.US)
            return cls.contains("receive") || cls.contains("settings") || cls.contains("internal")
        }

        // Priority 1: Google Play Services Nearby Share / Quick Share send activity
        val gmsMatch = candidates.firstOrNull { c ->
            c.packageName == GMS_PACKAGE && !isExcluded(c) && run {
                val cls = c.className.lowercase(Locale.US)
                val lbl = c.label.lowercase(Locale.US)
                cls.contains("nearby.sharing") ||
                    cls.contains("quickshare") ||
                    lbl.contains("quick share") ||
                    lbl.contains("nearby share")
            }
        }
        if (gmsMatch != null) return gmsMatch

        // Priority 2: Samsung Quick Share (ShareLive)
        val samsungMatch = candidates.firstOrNull { c ->
            c.packageName == SAMSUNG_QUICK_SHARE_PACKAGE && !isExcluded(c)
        }
        if (samsungMatch != null) return samsungMatch

        // Priority 3: Any system/OEM Quick Share or Nearby Share send target
        return candidates.firstOrNull { c ->
            !isExcluded(c) && run {
                val lbl = c.label.lowercase(Locale.US)
                lbl == "quick share" || lbl == "nearby share"
            }
        }
    }

    fun detectNearbyProvider(context: Context): NearbyProviderInfo {
        val pm = context.packageManager
        val probeIntent = Intent(Intent.ACTION_SEND).setType("*/*")
        val resolved = runCatching {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(probeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())

        val candidates = resolved.mapNotNull { ri ->
            val ai = ri.activityInfo ?: return@mapNotNull null
            NearbyShareCandidate(
                packageName = ai.packageName,
                className = ai.name,
                label = ri.loadLabel(pm)?.toString().orEmpty()
            )
        }
        val best = pickBestNearbyCandidate(candidates)
        val canReceive = canOpenReceiveSurface(context)

        if (best != null) {
            val friendly = when {
                best.packageName == SAMSUNG_QUICK_SHARE_PACKAGE -> "Samsung Quick Share"
                best.label.isNotBlank() -> best.label
                else -> "Google Quick Share"
            }
            return NearbyProviderInfo(
                label = friendly,
                packageName = best.packageName,
                className = best.className,
                isOriginalSystem = true,
                hasReceiveSurface = canReceive
            )
        }

        // Some Android 14–16 builds surface Quick Share only through the system Share Sheet
        // while still keeping GMS / ShareLive installed.
        if (isPackageInstalled(pm, GMS_PACKAGE)) {
            return NearbyProviderInfo(
                label = "Android Quick Share (Play Services)",
                packageName = GMS_PACKAGE,
                className = null,
                isOriginalSystem = true,
                hasReceiveSurface = canReceive
            )
        }
        if (isPackageInstalled(pm, SAMSUNG_QUICK_SHARE_PACKAGE)) {
            return NearbyProviderInfo(
                label = "Samsung Quick Share",
                packageName = SAMSUNG_QUICK_SHARE_PACKAGE,
                className = null,
                isOriginalSystem = true,
                hasReceiveSurface = canReceive
            )
        }

        return NearbyProviderInfo(
            label = "Android System Share Sheet",
            packageName = null,
            className = null,
            isOriginalSystem = false,
            hasReceiveSurface = false
        )
    }

    fun isWifiEnabled(context: Context): Boolean? {
        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            wm?.isWifiEnabled
        }.getOrNull()
    }

    fun isBluetoothEnabled(context: Context): Boolean? {
        return runCatching {
            val bm = context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            bm?.adapter?.isEnabled
        }.getOrNull()
    }

    fun canOpenReceiveSurface(context: Context): Boolean {
        val pm = context.packageManager
        if (canResolve(pm, Intent(ACTION_RECEIVE_NEARBY).setType("*/*"))) return true
        if (GMS_RECEIVE_ACTIVITIES.any { cls ->
                canResolve(pm, Intent().setComponent(ComponentName(GMS_PACKAGE, cls)))
            }
        ) return true
        return pm.getLaunchIntentForPackage(SAMSUNG_QUICK_SHARE_PACKAGE) != null
    }

    /**
     * Shares one or more local [File]s using Android's original Nearby Share / Quick Share.
     * Falls back seamlessly to the Android system Share Sheet if direct launch is blocked.
     */
    fun sendFiles(
        context: Context,
        files: List<File>,
        preferDirectNearby: Boolean = true
    ): NearbyLaunchResult {
        val valid = files.filter { it.exists() && it.isFile }
        if (valid.isEmpty()) {
            val msg = "No valid files selected to share"
            _lastNotice.value = msg
            return NearbyLaunchResult(launched = false, message = msg)
        }
        return try {
            val authority = "${context.packageName}.fileprovider"
            val uris = valid.map { FileProvider.getUriForFile(context, authority, it) }
            val mime = ShareManager.resolveCommonMimeType(valid)
            val label = if (valid.size == 1) valid.first().name else "${valid.size} files"
            val result = launchShareIntent(
                context = context,
                uris = uris,
                mimeType = mime,
                displayLabel = label,
                preferDirectNearby = preferDirectNearby
            )
            _lastNotice.value = result.message
            if (result.launched) _lastSharedLabel.value = label
            result
        } catch (e: Exception) {
            val msg = e.message ?: "Unable to prepare files for Nearby Share"
            _lastNotice.value = msg
            NearbyLaunchResult(launched = false, message = msg)
        }
    }

    /**
     * Shares content URIs directly (e.g. from Android's document picker) via Nearby Share / Quick Share.
     */
    fun sendContentUris(
        context: Context,
        uris: List<Uri>,
        preferDirectNearby: Boolean = true
    ): NearbyLaunchResult {
        if (uris.isEmpty()) {
            val msg = "No files selected"
            _lastNotice.value = msg
            return NearbyLaunchResult(launched = false, message = msg)
        }
        val cr = context.contentResolver
        val mimes = uris.mapNotNull { runCatching { cr.getType(it) }.getOrNull() }.toSet()
        val mime = when {
            mimes.size == 1 -> mimes.first()
            mimes.map { it.substringBefore('/') }.toSet().size == 1 -> {
                val top = mimes.first().substringBefore('/')
                if (top in setOf("image", "video", "audio", "text")) "$top/*" else "*/*"
            }
            else -> "*/*"
        }
        val label = if (uris.size == 1) "1 selected file" else "${uris.size} selected files"
        val result = launchShareIntent(
            context = context,
            uris = uris,
            mimeType = mime,
            displayLabel = label,
            preferDirectNearby = preferDirectNearby
        )
        _lastNotice.value = result.message
        if (result.launched) _lastSharedLabel.value = label
        return result
    }

    private fun launchShareIntent(
        context: Context,
        uris: List<Uri>,
        mimeType: String,
        displayLabel: String,
        preferDirectNearby: Boolean
    ): NearbyLaunchResult {
        val baseIntent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }.apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            // ClipData ensures Android 11–16 reliably grants URI read access across activities
            clipData = ClipData.newUri(context.contentResolver, displayLabel, uris.first()).also { cd ->
                uris.drop(1).forEach { extra -> cd.addItem(ClipData.Item(extra)) }
            }
        }

        val provider = refreshState(context)

        if (preferDirectNearby && provider.isOriginalSystem) {
            // Attempt 1: Exact resolved Nearby Share / Quick Share component
            if (!provider.packageName.isNullOrBlank() && !provider.className.isNullOrBlank()) {
                val direct = Intent(baseIntent).apply {
                    component = ComponentName(provider.packageName, provider.className)
                }
                if (tryStartActivity(context, direct)) {
                    return NearbyLaunchResult(
                        launched = true,
                        usedFallbackChooser = false,
                        message = "Opened ${provider.label} for $displayLabel"
                    )
                }
            }

            // Attempt 2: Package-scoped intent (lets GMS/ShareLive pick its active activity)
            if (!provider.packageName.isNullOrBlank()) {
                val pkgScoped = Intent(baseIntent).apply {
                    setPackage(provider.packageName)
                }
                if (tryStartActivity(context, pkgScoped)) {
                    return NearbyLaunchResult(
                        launched = true,
                        usedFallbackChooser = false,
                        message = "Opened ${provider.label} for $displayLabel"
                    )
                }
            }
        }

        // Fallback: Native Android System Share Sheet (shows Quick Share / Nearby Share at the top)
        val chooser = Intent.createChooser(baseIntent, "Share via Nearby / Quick Share").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return if (tryStartActivity(context, chooser)) {
            NearbyLaunchResult(
                launched = true,
                usedFallbackChooser = true,
                message = "Opened Android Share Sheet — tap Quick Share / Nearby Share to send $displayLabel"
            )
        } else {
            NearbyLaunchResult(
                launched = false,
                usedFallbackChooser = true,
                message = "Could not open Nearby Share or Share Sheet on this device"
            )
        }
    }

    /**
     * Opens Android's original Quick Share / Nearby Share receive surface when exposed by the OEM.
     */
    fun openReceiveMode(context: Context): NearbyLaunchResult {
        val attempts = buildList {
            add(Intent(ACTION_RECEIVE_NEARBY).setType("*/*"))
            GMS_RECEIVE_ACTIVITIES.forEach { cls ->
                add(Intent().setComponent(ComponentName(GMS_PACKAGE, cls)))
            }
            context.packageManager.getLaunchIntentForPackage(SAMSUNG_QUICK_SHARE_PACKAGE)?.let { add(it) }
        }
        for (intent in attempts) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStartActivity(context, intent)) {
                val msg = "Opened Android Quick Share / Nearby Share Receive"
                _lastNotice.value = msg
                return NearbyLaunchResult(launched = true, message = msg)
            }
        }
        val tip = "Pull down Quick Settings and tap Quick Share (Nearby Share) to make this device visible for receiving."
        _lastNotice.value = tip
        return NearbyLaunchResult(launched = false, message = tip)
    }

    /**
     * Opens Android's native Quick Share / Nearby Share visibility settings.
     */
    fun openNearbySettings(context: Context): NearbyLaunchResult {
        val attempts = buildList {
            add(Intent(ACTION_NEARBY_SETTINGS))
            add(Intent(ACTION_QUICK_SHARE_SETTINGS))
            GMS_SETTINGS_ACTIVITIES.forEach { cls ->
                add(Intent().setComponent(ComponentName(GMS_PACKAGE, cls)))
            }
            context.packageManager.getLaunchIntentForPackage(SAMSUNG_QUICK_SHARE_PACKAGE)?.let { add(it) }
            add(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            add(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in attempts) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (tryStartActivity(context, intent)) {
                val msg = "Opened device sharing settings"
                _lastNotice.value = msg
                return NearbyLaunchResult(launched = true, message = msg)
            }
        }
        val msg = "Open Settings → Google → Devices & sharing → Quick Share"
        _lastNotice.value = msg
        return NearbyLaunchResult(launched = false, message = msg)
    }

    fun openWifiSettings(context: Context) {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Settings.Panel.ACTION_WIFI
        } else {
            Settings.ACTION_WIFI_SETTINGS
        }
        if (!tryStartActivity(context, Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))) {
            tryStartActivity(context, Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openBluetoothSettings(context: Context) {
        tryStartActivity(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun canResolve(pm: PackageManager, intent: Intent): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
        }.getOrDefault(false)
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
            true
        }.getOrDefault(false)
    }
}
