package com.winlator.star.core

import android.content.Context
import android.os.Environment
import androidx.preference.PreferenceManager
import java.io.File

/**
 * Shared preference for the user's custom save-backup directory.
 *
 * When unset (default):
 *  - Per-game auto & manual backups ([CustomSaveVault]) live under `Downloads/Bannerlator/game saves/<GameName>/`.
 *  - Whole-container backups ([GameSaveBackup]) live under `Downloads/Winlator/Backups/GameSaves/`.
 *
 * When set to a custom folder `<dir>`:
 *  - Per-game backups live under `<dir>/<GameName>/`.
 *  - Whole-container backups live under `<dir>/`.
 *
 * Initialized once at app startup ([init]) so no-Context helpers like [CustomSaveVault.perGameDir]
 * always resolve the saved folder immediately.
 */
object SaveBackupLocation {

    const val PREF_KEY = "custom_save_backup_path"

    @Volatile
    private var initialized = false

    @Volatile
    private var cachedPath: String? = null

    fun init(context: Context) {
        val raw = try {
            PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
                .getString(PREF_KEY, null)
        } catch (_: Throwable) {
            null
        }
        cachedPath = normalize(raw)
        initialized = true
    }

    fun getCustomPath(context: Context? = null): String? {
        if (!initialized && context != null) {
            init(context)
        }
        return cachedPath
    }

    fun isCustom(context: Context? = null): Boolean = getCustomPath(context) != null

    fun setCustomPath(context: Context, path: String?) {
        val clean = normalize(path)
        cachedPath = clean
        initialized = true
        val editor = PreferenceManager.getDefaultSharedPreferences(context.applicationContext).edit()
        if (clean == null) {
            editor.remove(PREF_KEY)
        } else {
            editor.putString(PREF_KEY, clean)
        }
        editor.apply()
    }

    fun defaultCustomVaultRoot(): File = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "Bannerlator/game saves",
    )

    fun defaultContainerBackupRoot(): File = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
        "Winlator/Backups/GameSaves",
    )

    fun customVaultRoot(context: Context? = null): File =
        getCustomPath(context)?.let(::File) ?: defaultCustomVaultRoot()

    fun containerBackupRoot(context: Context? = null): File =
        getCustomPath(context)?.let(::File) ?: defaultContainerBackupRoot()

    private fun normalize(path: String?): String? {
        val t = path?.trim()?.trimEnd('/', '\\') ?: return null
        return t.takeIf { it.isNotEmpty() }
    }
}
