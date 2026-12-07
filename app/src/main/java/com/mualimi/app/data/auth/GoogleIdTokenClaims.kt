package com.mualimi.app.data.auth

import com.google.gson.JsonParser
import java.util.Base64

/**
 * Identity claims read from a Google ID token. The app has no server, so the token is only used to learn
 * who signed in on this device; it is never stored or sent anywhere.
 */
data class GoogleIdTokenClaims(val subject: String, val email: String, val name: String, val picture: String?) {
    companion object {
        /** Null when the token is malformed or has no subject. */
        fun parse(idToken: String): GoogleIdTokenClaims? = try {
            val payload = idToken.split('.').getOrNull(1) ?: return null
            val json = JsonParser.parseString(String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8)).asJsonObject
            fun text(key: String) = json.get(key)?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val sub = text("sub")
            if (sub.isBlank()) null else GoogleIdTokenClaims(sub, text("email"), text("name"), text("picture").ifBlank { null })
        } catch (e: Exception) {
            null
        }
    }
}
