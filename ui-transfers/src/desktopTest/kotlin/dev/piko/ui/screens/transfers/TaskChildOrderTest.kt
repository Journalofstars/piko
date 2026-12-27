package dev.piko.ui.screens.transfers

import dev.piko.download.DownloadStatus
import dev.piko.download.DownloadTask
import dev.piko.shared.state.TransferItem
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskChildOrderTest {
    private fun local(id: String, status: DownloadStatus) = TransferItem.Local(
        DownloadTask(id, id, "$id.mp4", id, 100, status = status),
    )

    @Test
    fun incompleteOnlyHidesCompletedChildren() {
        val items = listOf(
            local("completed", DownloadStatus.COMPLETED),
            local("downloading", DownloadStatus.DOWNLOADING),
            local("pending", DownloadStatus.PENDING),
            local("paused", DownloadStatus.PAUSED),
            local("failed", DownloadStatus.FAILED),
        )

        assertEquals(
            listOf("downloading", "pending", "paused", "failed"),
            items.arrangeExpandedChildren(ExpandedChildMode.INCOMPLETE_ONLY).map { (it as TransferItem.Local).task.taskId },
        )
    }

    @Test
    fun incompleteFirstOrdersActiveThenWaitingThenPausedAndCompleted() {
        val items = listOf(
            local("completed-1", DownloadStatus.COMPLETED),
            local("paused", DownloadStatus.PAUSED),
            local("pending-2", DownloadStatus.PENDING),
            local("downloading", DownloadStatus.DOWNLOADING),
            local("completed-2", DownloadStatus.COMPLETED),
            local("pending-1", DownloadStatus.PENDING),
            local("failed", DownloadStatus.FAILED),
        )

        assertEquals(
            listOf("downloading", "pending-2", "pending-1", "paused", "failed", "completed-1", "completed-2"),
            items.arrangeExpandedChildren(ExpandedChildMode.INCOMPLETE_FIRST).map { (it as TransferItem.Local).task.taskId },
        )
    }
}
