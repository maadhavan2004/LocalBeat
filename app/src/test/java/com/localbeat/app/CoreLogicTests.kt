package com.localbeat.app

import androidx.compose.ui.graphics.Color
import com.localbeat.app.core.common.StorageStatsHelper
import com.localbeat.app.core.designsystem.LocalBeatTypography
import com.localbeat.app.core.security.SafePathValidator
import com.localbeat.app.data.local.db.LocalBeatDatabase
import com.localbeat.app.domain.lyrics.LrcParser
import com.localbeat.app.domain.model.ScanProgress
import com.localbeat.app.domain.model.ScanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CoreLogicTests {

    @Test
    fun `normal eq preset is strictly flat at 0dB`() {
        val normal = LocalBeatDatabase.DEFAULT_EQ_PRESETS.first { it.name == "Normal" }
        assertEquals("0,0,0,0,0", normal.bandLevelsMb)
        assertEquals(0, normal.bassBoost)
        assertEquals(0, normal.virtualizer)
        assertEquals(0, normal.loudnessMb)
    }

    @Test
    fun `storage stats never exceed total bytes`() {
        val stats = StorageStatsHelper.fromRaw(totalBytes = 120L, availableBytes = 30L)
        assertEquals(90L, stats.usedBytes)
        assertEquals(120L, stats.totalBytes)
        assertTrue(stats.usedBytes <= stats.totalBytes)

        // Edge case: corrupted available > total clamps safely
        val clamped = StorageStatsHelper.fromRaw(totalBytes = 120L, availableBytes = 247L)
        assertEquals(0L, clamped.usedBytes)
        assertEquals(120L, clamped.totalBytes)
        assertTrue(clamped.usedBytes <= clamped.totalBytes)
    }

    @Test
    fun `safe path validator rejects path traversal attacks`() {
        assertFalse(SafePathValidator.isSafeFileName("../../etc/passwd"))
        assertFalse(SafePathValidator.isSafeFileName("..\\secret.lrc"))
        assertFalse(SafePathValidator.isSafeFileName("/absolute/path.lrc"))
        assertTrue(SafePathValidator.isSafeFileName("Interstellar_Stay.lrc"))

        val tempDir = File(System.getProperty("java.io.tmpdir"))
        assertNull(SafePathValidator.resolveSidecarSafely(tempDir, "../../outside.lrc"))
    }

    @Test
    fun `lrc parser parses synced timestamps sorted ascending`() {
        val lrc = """
            [00:12.50]Second line
            [00:05.00]First line
            [01:02.10]Third line
        """.trimIndent()
        val parsed = LrcParser.parse(lrc)
        assertEquals(3, parsed.size)
        assertEquals(5_000L, parsed[0].timestampMs)
        assertEquals("First line", parsed[0].text)
        assertEquals(12_500L, parsed[1].timestampMs)
        assertEquals(62_100L, parsed[2].timestampMs)
    }

    @Test
    fun `typography never hardcodes text color so buttons stay readable`() {
        val styles = listOf(
            LocalBeatTypography.displaySmall,
            LocalBeatTypography.headlineMedium,
            LocalBeatTypography.titleLarge,
            LocalBeatTypography.titleMedium,
            LocalBeatTypography.bodyLarge,
            LocalBeatTypography.bodyMedium,
            LocalBeatTypography.labelLarge,
            LocalBeatTypography.labelMedium,
            LocalBeatTypography.labelSmall
        )
        styles.forEach { style ->
            assertEquals(Color.Unspecified, style.color)
        }
    }

    @Test
    fun `scan progress supports safe error state`() {
        val err = ScanProgress(status = ScanStatus.ERROR, foundCount = 5, skippedCount = 1, errorMessage = "Query failed")
        assertEquals(ScanStatus.ERROR, err.status)
        assertEquals("Query failed", err.errorMessage)
    }
}
