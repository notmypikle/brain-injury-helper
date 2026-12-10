package com.bih.app.data

import android.content.Context
import com.bih.app.data.local.LocalDb

// The profile that autofill, screen-fill, and the Forms tab share.
// The local database is the source of truth so a Play install works with
// no helper. The encrypted cache is only a fallback for phones that saved
// details through the helper before this version, and it is rewritten
// whenever details are saved.
object OnDeviceProfile {

    fun load(context: Context): Map<String, String> {
        val app = context.applicationContext
        val db = LocalDb(app)
        return try {
            val local = db.getProfile()
            if (local.isNotEmpty()) {
                local
            } else {
                val cached = SettingsStore(app).profileCache
                cached.forEach { (key, value) ->
                    if (value.isNotBlank()) db.setProfileField(key, value)
                }
                if (cached.isNotEmpty()) db.getProfile() else cached
            }
        } finally {
            db.close()
        }
    }
}
