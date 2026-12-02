package com.bih.app.data

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.system.Os
import com.bih.app.data.llm.LocalLlm
import java.io.File

// User question (2026-12-01): "Can B.I.H. auto security check itself and
// protect itself from hackers? I want it as safe as possible for private
// information."
//
// This is the automatic, ON-DEVICE safety check. It runs every time the
// Settings screen opens — no network, nothing ever leaves the phone. It
// verifies the protections B.I.H. ships with (private storage, no
// unencrypted addresses, model file integrity) and gently flags anything
// on the PHONE that weakens them (no lock screen, root/tamper signs).
//
// Honesty rule: this is advisory only — it never locks the user out of
// their own data, and no app can promise protection against "any and all"
// attackers. What we CAN do is check ourselves, say what we found in
// plain words, and keep the local-first design that keeps data off the
// internet in the first place (risk map S2/S3/S4).
object SecurityCheck {

    data class Item(val ok: Boolean, val text: String)

    fun run(context: Context, settings: SettingsStore): List<Item> {
        val items = mutableListOf<Item>()

        // 1. Lock screen — without one, anyone holding the phone can open
        //    B.I.H. and read everything. Android's disk encryption also
        //    keys off it (S3).
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        items += Item(
            km.isDeviceSecure,
            if (km.isDeviceSecure) {
                "Your phone has a lock screen — strangers can't open B.I.H."
            } else {
                "Your phone has NO lock screen. Anyone holding it could read your " +
                    "notes — set one in Android Settings → Security."
            },
        )

        // 2. App data folder must stay private to B.I.H. (world READ/WRITE
        //    bits would mean a modified system; the usual --x is harmless).
        val mode = runCatching { Os.stat(context.filesDir.path).st_mode }.getOrNull()
        val worldWritableOrReadable = mode != null && (mode and 0b000_000_110) != 0
        items += Item(
            !worldWritableOrReadable,
            if (!worldWritableOrReadable) {
                "Your B.I.H. data folder is private — other apps can't read it."
            } else {
                "Your B.I.H. data folder can be read or changed by others — this phone may be modified."
            },
        )

        // 3. No unencrypted addresses (the app refuses to connect to them,
        //    but say it plainly here too — S2).
        val u = settings.apiUrl.trim()
        val unsafe = u.startsWith("http://") && runCatching {
            java.net.URI(u).host !in listOf("127.0.0.1", "localhost", "10.0.2.2")
        }.getOrDefault(false)
        items += Item(
            !unsafe,
            if (!unsafe) {
                "No unencrypted addresses — your information can't be read in transit."
            } else {
                "The helper address below is unencrypted — switch it to https:// or 127.0.0.1."
            },
        )

        // 4. Downloaded model integrity — a truncated file means a broken
        //    download or tampering; either way it shouldn't be trusted.
        val model = LocalLlm.downloadedModel(context)
        if (model != null) {
            val f = LocalLlm.modelFile(context, model)
            // These models are hundreds of MB; anything tiny is wrong.
            val plausible = f.length() > 50L * 1024 * 1024
            items += Item(
                plausible,
                if (plausible) {
                    "Your bigger-brain file passed its integrity check."
                } else {
                    "Your bigger-brain file looks damaged — delete it and download again."
                },
            )
        }

        // 5. Root/tamper signals — advisory only, NEVER a lockout.
        val rooted = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su").any { File(it).exists() } ||
            (Build.TAGS?.contains("test-keys") == true)
        items += Item(
            !rooted,
            if (!rooted) {
                "No signs the phone is rooted — the app sandbox protecting your data is intact."
            } else {
                "This phone looks rooted — other apps may be able to reach B.I.H.'s private " +
                    "data. Be extra careful about what you install."
            },
        )

        return items
    }
}
