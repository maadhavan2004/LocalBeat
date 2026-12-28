package com.localbeat.app.core.common

import android.os.Environment
import android.os.StatFs
import com.localbeat.app.domain.model.StorageStats

/**
 * Pure helper computing safe device storage figures (guaranteed usedBytes <= totalBytes).
 */
object StorageStatsHelper {

    fun fromRaw(totalBytes: Long, availableBytes: Long): StorageStats {
        val safeTotal = totalBytes.coerceAtLeast(0L)
        val safeAvail = availableBytes.coerceIn(0L, safeTotal)
        val safeUsed = (safeTotal - safeAvail).coerceIn(0L, safeTotal)
        return StorageStats(usedBytes = safeUsed, totalBytes = safeTotal)
    }

    fun readDeviceStorage(): StorageStats {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            fromRaw(totalBytes = stat.totalBytes, availableBytes = stat.availableBytes)
        } catch (_: Throwable) {
            StorageStats(usedBytes = 0L, totalBytes = 0L)
        }
    }
}
