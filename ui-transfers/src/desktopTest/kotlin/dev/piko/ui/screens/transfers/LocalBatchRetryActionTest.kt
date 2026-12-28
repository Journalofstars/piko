package dev.piko.ui.screens.transfers

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import dev.piko.download.DownloadBatch
import dev.piko.download.DownloadStatus
import dev.piko.download.DownloadTask
import dev.piko.shared.state.TransferItem
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocalBatchRetryActionTest {
    @Test
    fun `retry failed files action is available while other files are still downloading`() {
        val batch = DownloadBatch("batch-retry", "Folder")
        val tasks = listOf(
            DownloadTask("a", "a", "Folder/a.bin", "GA", 100, status = DownloadStatus.DOWNLOADING, batch = batch),
            DownloadTask("b", "b", "Folder/b.bin", "GB", 100, status = DownloadStatus.FAILED, batch = batch),
        )
        val item = TransferItem.LocalBatch(batch, tasks, listing = null)
        var retried = false
        var resumed = false
        val intents = LocalBatchIntents(
            onToggleExpand = {},
            onPause = {},
            onResume = { resumed = true },
            onRetryFailed = { retried = true },
            onRetryListing = {},
            onConfirm = {},
            onOpenFolder = {},
            onRevealFolder = {},
            onRemove = {},
        )

        val actions = localBatchActions(item, expanded = false, intents = intents)
        val retry = actions.single { it.icon == Icons.Outlined.Refresh }
        retry.onClick()

        assertTrue(retried)
        assertFalse(resumed)
    }
}
