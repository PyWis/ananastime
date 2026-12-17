package it.ananas.timer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.telecom.TelecomManager

/**
 * App che non si possono mai bloccare: Telefono, Impostazioni e schermata Home
 * (oltre ad Ananas stessa). Il risultato resta in memoria per un minuto,
 * perché il servizio lo controlla ogni secondo.
 */
object Protected {
    private const val CACHE_MS = 60_000L
    private var cache: Set<String> = emptySet()
    private var cachedAt = 0L

    private val KNOWN = setOf(
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.samsung.android.incallui",
    )

    @Synchronized
    fun packages(c: Context): Set<String> {
        val t = SystemClock.elapsedRealtime()
        if (cache.isNotEmpty() && t - cachedAt < CACHE_MS) return cache
        val out = HashSet(KNOWN)
        out += c.packageName
        try {
            c.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let { out += it }
        } catch (_: Exception) {
        }
        val pm = c.packageManager
        val intents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
            Intent(Settings.ACTION_SETTINGS),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
        )
        for (i in intents) {
            try {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(i, 0).forEach { out += it.activityInfo.packageName }
            } catch (_: Exception) {
            }
        }
        cache = out
        cachedAt = t
        return out
    }
}
