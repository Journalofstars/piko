package dev.piko.ui.screens.transfers

import dev.piko.download.DownloadStatus
import dev.piko.shared.i18n.tr
import dev.piko.shared.state.TransferItem
import dev.piko.shared.upload.UploadStatus

/** 展开的批次文件如何筛选与排序。 */
internal enum class ExpandedChildMode(private val labelText: () -> String) {
    ALL({ tr("全部", "All", "すべて", "전체", "全部") }),
    INCOMPLETE_ONLY({ tr("仅未完成", "Incomplete only", "未完了のみ", "미완료만", "僅未完成") }),
    INCOMPLETE_FIRST({ tr("未完成优先", "Incomplete first", "未完了を優先", "미완료 우선", "未完成優先") }),
    ;

    val label: String get() = labelText()
}

private fun TransferItem.childRank(): Int = when (this) {
    is TransferItem.Local -> when (task.status) {
        DownloadStatus.DOWNLOADING -> 0
        DownloadStatus.PENDING -> 1
        DownloadStatus.PAUSED, DownloadStatus.FAILED -> 2
        DownloadStatus.COMPLETED -> 3
    }
    is TransferItem.Upload -> when (task.status) {
        UploadStatus.UPLOADING -> 0
        UploadStatus.QUEUED, UploadStatus.HASHING -> 1
        UploadStatus.PAUSED, UploadStatus.FAILED -> 2
        UploadStatus.COMPLETED -> 3
    }
    else -> 1
}

internal fun List<TransferItem>.arrangeExpandedChildren(mode: ExpandedChildMode): List<TransferItem> = when (mode) {
    ExpandedChildMode.ALL -> this
    ExpandedChildMode.INCOMPLETE_ONLY -> filter { it.childRank() < 3 }
    ExpandedChildMode.INCOMPLETE_FIRST -> sortedBy { it.childRank() }
}

internal fun TransferItem.expandedChildren(mode: ExpandedChildMode): List<TransferItem> = children.arrangeExpandedChildren(mode)

internal fun List<TransferItem>.withBatchChildren(
    expanded: Collection<String>,
    childMode: ExpandedChildMode = ExpandedChildMode.ALL,
): List<TransferItem> = flatMap { item ->
    if (item.key in expanded) listOf(item) + item.expandedChildren(childMode) else listOf(item)
}
