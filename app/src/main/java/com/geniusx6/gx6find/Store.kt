// GX6 Find — local storage. The Home Assistant token is encrypted with a
// key held in the Android Keystore; it never leaves this phone except to
// your own Home Assistant server.
// Copyright (c) 2026 GeniusX6 (Adhip Pandey) — free, unlimited.
package com.geniusx6.gx6find

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SavedPerson(val name: String, val link: String)

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("gx6find", Context.MODE_PRIVATE)

    var haUrl: String
        get() = prefs.getString("ha_url", "") ?: ""
        set(v) { prefs.edit().putString("ha_url", v.trim().trimEnd('/')).apply() }

    var haToken: String
        get() {
            val raw = prefs.getString("ha_token_enc", "") ?: ""
            if (raw.isEmpty()) return ""
            return try {
                val parts = raw.split(":")
                val iv = Base64.decode(parts[0], Base64.NO_WRAP)
                val data = Base64.decode(parts[1], Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
                String(cipher.doFinal(data), Charsets.UTF_8)
            } catch (e: Exception) { "" }
        }
        set(v) {
            if (v.isBlank()) {
                prefs.edit().remove("ha_token_enc").apply(); return
            }
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key())
                val enc = cipher.doFinal(v.trim().toByteArray(Charsets.UTF_8))
                val raw = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
                    Base64.encodeToString(enc, Base64.NO_WRAP)
                prefs.edit().putString("ha_token_enc", raw).apply()
            } catch (e: Exception) {
                // Keystore unavailable (very old/broken device): do not fall
                // back to plain text for a token. Leave it unsaved.
            }
        }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry("gx6find_ha", null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                "gx6find_ha",
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    fun people(): List<SavedPerson> {
        val raw = prefs.getString("people", "[]") ?: "[]"
        val out = mutableListOf<SavedPerson>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(SavedPerson(o.optString("name"), o.optString("link")))
            }
        } catch (e: Exception) { }
        return out
    }

    fun addPerson(p: SavedPerson) {
        val list = people().toMutableList()
        list.removeAll { it.name.equals(p.name, ignoreCase = true) }
        list.add(p)
        savePeople(list)
    }

    fun removePerson(name: String) = savePeople(people().filterNot { it.name == name })

    private fun savePeople(list: List<SavedPerson>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("link", it.link)) }
        prefs.edit().putString("people", arr.toString()).apply()
    }

    var showAllBluetooth: Boolean
        get() = prefs.getBoolean("show_all_bt", false)
        set(v) { prefs.edit().putBoolean("show_all_bt", v).apply() }

    // Protect the saved Apple session behind the
    // phone's own lock (fingerprint / face / PIN) by default.
    var appleLockEnabled: Boolean
        get() = prefs.getBoolean("apple_lock", true)
        set(v) { prefs.edit().putBoolean("apple_lock", v).apply() }

    // v1.3 in-app updater: background checks run at most once per
    // 6 hours; a version the user tapped "Later" on is not prompted
    // again in the background (manual check in Settings still shows it).
    var lastUpdateCheckMs: Long
        get() = prefs.getLong("last_update_check_ms", 0L)
        set(v) { prefs.edit().putLong("last_update_check_ms", v).apply() }

    var dismissedUpdateVersion: String
        get() = prefs.getString("dismissed_update_version", "") ?: ""
        set(v) { prefs.edit().putString("dismissed_update_version", v).apply() }

    // v1.5 saved-session bookkeeping. Only the last Apple page URL and
    // when the map last loaded — never a password, never cookie values.
    // commit() (not apply()) so a process kill right after sign-in
    // cannot lose these.
    var lastAppleUrl: String
        get() = prefs.getString("last_apple_url", "") ?: ""
        set(v) { prefs.edit().putString("last_apple_url", v).commit() }

    var lastMapLoadMs: Long
        get() = prefs.getLong("last_map_load_ms", 0L)
        set(v) { prefs.edit().putLong("last_map_load_ms", v).commit() }

    // v1.6 one-time sign-in tip: "Got it"/X dismisses forever,
    // "Show next time" hides for that launch only (in-memory).
    var signInTipDismissed: Boolean
        get() = prefs.getBoolean("signin_tip_dismissed", false)
        set(v) { prefs.edit().putBoolean("signin_tip_dismissed", v).commit() }

    fun clearSessionBookkeeping() {
        prefs.edit().remove("last_apple_url").remove("last_map_load_ms").commit()
    }
}
