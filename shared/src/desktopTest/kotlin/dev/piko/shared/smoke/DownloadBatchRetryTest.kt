package dev.piko.shared.smoke

import dev.piko.download.DownloadBatch
import dev.piko.download.DownloadStatus
import dev.piko.download.DownloadTask
import dev.piko.shared.download.PikoDownloadCoordinator
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class DownloadBatchRetryTest {
    @Test
    fun `retryFailedBatch retries only failed tasks and leaves paused tasks alone`() = smoke { scope ->
        val server = FakePikPakServer()
        val failedBytes = ByteArray(256) { 1 }
        val pausedBytes = ByteArray(128) { 2 }
        val failedNode = server.addFile("failed.bin", content = failedBytes, hash = "RETRY-FAILED")
        val pausedNode = server.addFile("paused.bin", content = pausedBytes, hash = "KEEP-PAUSED")
        val provider = server.provider()
        val prefs = MemoryPreferences()
        val batch = DownloadBatch("batch-retry", "Folder")
        val saved = listOf(
            DownloadTask(
                failedNode.id, failedNode.id, "Folder/failed.bin", failedNode.hash, failedBytes.size.toLong(),
                status = DownloadStatus.FAILED, batch = batch,
            ),
            DownloadTask(
                pausedNode.id, pausedNode.id, "Folder/paused.bin", pausedNode.hash, pausedBytes.size.toLong(),
                status = DownloadStatus.PAUSED, batch = batch,
            ),
        )
        prefs.downloadTasks = Json.encodeToString(ListSerializer(DownloadTask.serializer()), saved)
        val directory = Files.createTempDirectory("piko-retry-failed").toFile()
        try {
            val coordinator = PikoDownloadCoordinator(provider, prefs, DirectoryStorage(directory), scope)
            awaitUntil("失败与暂停任务恢复进任务表") { coordinator.tasks.value.size == 2 }

            coordinator.retryFailedBatch(batch.id)
            awaitUntil("只重试失败文件并完成，暂停文件保持暂停") {
                val tasks = coordinator.tasks.value
                tasks.getValue(failedNode.id).status == DownloadStatus.COMPLETED &&
                    tasks.getValue(pausedNode.id).status == DownloadStatus.PAUSED
            }

            assertContentEquals(failedBytes, directory.resolve("Folder/failed.bin").readBytes())
            assertFalse(directory.resolve("Folder/paused.bin").exists())
        } finally {
            directory.deleteRecursively()
        }
    }
}
