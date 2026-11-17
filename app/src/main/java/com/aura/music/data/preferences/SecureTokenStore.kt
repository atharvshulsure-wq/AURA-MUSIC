package com.aura.music.data.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores OAuth PKCE tokens and optional user-entered Spotify Client ID inside Android Keystore-backed
 * EncryptedSharedPreferences. Never embeds client secrets in the APK or stores plaintext credentials.
 */
class SecureTokenStore(context: Context) {

    private val sharedPrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "aura_encrypted_tokens",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    var spotifyClientId: String?
        get() = sharedPrefs.getString("spotify_client_id", null)
        set(value) = sharedPrefs.edit().putString("spotify_client_id", value).apply()

    var spotifyAccessToken: String?
        get() = sharedPrefs.getString("spotify_access_token", null)
        set(value) = sharedPrefs.edit().putString("spotify_access_token", value).apply()

    var spotifyCodeVerifier: String?
        get() = sharedPrefs.getString("spotify_pkce_verifier", null)
        set(value) = sharedPrefs.edit().putString("spotify_pkce_verifier", value).apply()

    fun clearSpotifyCredentials() {
        sharedPrefs.edit()
            .remove("spotify_access_token")
            .remove("spotify_pkce_verifier")
            .apply()
    }
}
