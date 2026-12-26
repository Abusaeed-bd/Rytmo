package com.abusaeed.rytmo

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FullBackupDataOutput
import android.os.ParcelFileDescriptor
import com.abusaeed.rytmo.data.Settings

/**
 * Android's own backup to the user's Google account, only when the user has switched it on.
 * The app sends none of this itself; its own use of the internet is the optional weather, food photos and the
 * fetching of the AI coach's model. The model itself is left out of backups.
 */
class RytmoBackupAgent : BackupAgent() {
    override fun onFullBackup(data: FullBackupDataOutput) {
        val settings = Settings(this)
        if (!settings.cloudBackup) return
        super.onFullBackup(data)
        settings.backupOverQuota = false
        settings.lastBackupBefore = settings.lastBackup
        settings.lastBackup = System.currentTimeMillis()
    }

    /** Android measures first and refuses afterwards, so the time just noted is taken back. */
    override fun onQuotaExceeded(backupDataBytes: Long, quotaBytes: Long) {
        val settings = Settings(this)
        settings.backupOverQuota = true
        settings.lastBackup = settings.lastBackupBefore
    }

    // Only the full backup above is used.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit
}
