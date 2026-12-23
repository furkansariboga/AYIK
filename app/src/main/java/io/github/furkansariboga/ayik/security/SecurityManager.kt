/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/
package io.github.furkansariboga.ayik.security

import android.app.KeyguardManager
import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import javax.crypto.AEADBadTagException

class SecurityManager(private val context: Context) {

    companion object {
        private const val TAG = "SecurityManager"
        private const val PREF_NAME = "ayik_security_prefs"
        private const val FALLBACK_PREF_NAME = "ayik_security_fallback"
        private const val STATUS_PREF_NAME = "ayik_lock_status"
        private const val KEY_LOCK_ENABLED = "lock_enabled"
        private const val KEY_LOCK_TYPE = "lock_type" // "biometric", "pin", "password"
        private const val KEY_CREDENTIAL_HASH = "credential_hash"
        private const val KEY_HIDE_RECENTS = "hide_recents"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_DURATION = "lockout_duration"
        private const val KEY_LOCKOUT_STARTED = "lockout_started"
        private const val KEY_LOCKOUT_BOOT = "lockout_boot"

        const val LOCK_TYPE_BIOMETRIC = "biometric"
        const val LOCK_TYPE_PIN = "pin"
        const val LOCK_TYPE_PASSWORD = "password"
    }

    // Unencrypted copy of "is the lock on", readable when the encrypted file is not.
    private val status = context.getSharedPreferences(STATUS_PREF_NAME, Context.MODE_PRIVATE)

    private val prefs: SharedPreferences = openPrefs()

    /** True from unlocking until the app goes to the background. Never saved. */
    var isSessionUnlocked: Boolean = false

    private fun openPrefs(): SharedPreferences {
        val opened = tryOpen() ?: tryOpen() // a busy keystore often works on the second try
        if (opened != null) {
            // The status can only be ahead of the file after a recovery: keep the app locked.
            if (status.getBoolean(KEY_LOCK_ENABLED, false)) requireLock(opened)
            status.edit().putBoolean(KEY_LOCK_ENABLED, opened.getBoolean(KEY_LOCK_ENABLED, false)).apply()
            return opened
        }
        // Not readable now, so the PIN cannot be checked. Do not crash, and leave the encrypted
        // file alone: the next start tries it again. Until then the device's own screen lock
        // protects the app. A device without a screen lock has nothing to ask for.
        val fallback = context.getSharedPreferences(FALLBACK_PREF_NAME, Context.MODE_PRIVATE)
        fallback.edit().clear().apply()
        if (status.getBoolean(KEY_LOCK_ENABLED, false)) requireLock(fallback)
        return fallback
    }

    private fun requireLock(target: SharedPreferences) {
        if (target.getBoolean(KEY_LOCK_ENABLED, false)) return
        target.edit().putBoolean(KEY_LOCK_ENABLED, true).putString(KEY_LOCK_TYPE, LOCK_TYPE_BIOMETRIC).apply()
    }

    private fun tryOpen(): SharedPreferences? = try {
        createEncryptedPrefs().also { it.getBoolean(KEY_LOCK_ENABLED, false) }
    } catch (e: Exception) {
        Log.w(TAG, "Lock settings are not readable", e)
        if (isDamaged(e)) context.deleteSharedPreferences(PREF_NAME)
        null
    }

    /** True if the stored data can never be decrypted again, for example after a key loss. */
    private fun isDamaged(e: Throwable): Boolean = generateSequence(e) { it.cause }.any {
        it is AEADBadTagException || it is KeyPermanentlyInvalidatedException ||
                it.javaClass.simpleName == "InvalidProtocolBufferException"
    }

    private fun createEncryptedPrefs(): SharedPreferences = EncryptedSharedPreferences.create(
        context,
        PREF_NAME,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    val isLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_LOCK_ENABLED, false)

    val lockType: String
        get() = prefs.getString(KEY_LOCK_TYPE, "") ?: ""

    // Hide-in-recents / block-screenshots preference (2.4).
    var isHideRecentsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HIDE_RECENTS, false)
        set(value) { prefs.edit().putBoolean(KEY_HIDE_RECENTS, value).apply() }

    // --- Failed-attempt throttling (2.2) ---

    private fun bootCount(): Int = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    /** Milliseconds until another attempt is allowed, or 0 if not locked out. */
    fun lockoutRemainingMillis(): Long {
        val duration = prefs.getLong(KEY_LOCKOUT_DURATION, 0L)
        if (duration == 0L) return 0L
        return LockoutPolicy.remaining(
            duration = duration,
            startedAt = prefs.getLong(KEY_LOCKOUT_STARTED, 0L),
            startedBoot = prefs.getInt(KEY_LOCKOUT_BOOT, 0),
            now = SystemClock.elapsedRealtime(),
            currentBoot = bootCount()
        )
    }

    /** Records a failed attempt and, past the threshold, sets an escalating lockout. */
    fun registerFailedAttempt() {
        val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, attempts)
            .putLong(KEY_LOCKOUT_DURATION, LockoutPolicy.durationAfter(attempts))
            .putLong(KEY_LOCKOUT_STARTED, SystemClock.elapsedRealtime())
            .putInt(KEY_LOCKOUT_BOOT, bootCount())
            .apply()
    }

    /** Clears the failure counter after a successful unlock. */
    fun resetFailedAttempts() {
        prefs.edit().remove(KEY_FAILED_ATTEMPTS).remove(KEY_LOCKOUT_DURATION)
            .remove(KEY_LOCKOUT_STARTED).remove(KEY_LOCKOUT_BOOT).apply()
    }

    fun isBiometricAvailable(context: Context): Boolean {
        val biometricManager = BiometricManager.from(context)
        return biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
    }

    /** True if the device itself has a PIN, pattern or password. */
    fun isDeviceSecure(): Boolean =
        (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure

    /** Turns the lock on. With a [credential] this is slow: call it off the main thread. */
    fun enableLock(type: String, credential: String? = null) {
        val hash = credential?.let { CredentialHasher.hash(it) }
        prefs.edit().apply {
            putBoolean(KEY_LOCK_ENABLED, true)
            putString(KEY_LOCK_TYPE, type)
            if (hash != null) putString(KEY_CREDENTIAL_HASH, hash) else remove(KEY_CREDENTIAL_HASH)
            apply()
        }
        status.edit().putBoolean(KEY_LOCK_ENABLED, true).apply()
    }

    fun disableLock() {
        prefs.edit().apply {
            putBoolean(KEY_LOCK_ENABLED, false)
            putString(KEY_LOCK_TYPE, "")
            remove(KEY_CREDENTIAL_HASH)
            apply()
        }
        status.edit().putBoolean(KEY_LOCK_ENABLED, false).apply()
    }

    /** Checks a PIN/password. This is slow: call it off the main thread. */
    fun validateCredential(input: String): Boolean {
        val stored = prefs.getString(KEY_CREDENTIAL_HASH, null) ?: return false
        val valid = CredentialHasher.verify(input, stored)
        if (valid && CredentialHasher.isLegacy(stored)) {
            prefs.edit().putString(KEY_CREDENTIAL_HASH, CredentialHasher.hash(input)).apply()
        }
        return valid
    }
}
