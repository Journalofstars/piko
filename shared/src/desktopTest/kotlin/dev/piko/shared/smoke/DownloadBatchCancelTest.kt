package dev.piko.shared.smoke

import dev.piko.download.DownloadStatus
import dev.piko.shared.data.PikoDriveRepository
import dev.piko.shared.download.DriveDownloadFolderSource
import dev.piko.shared.download.PikoDownloadCoordinator
import dev.piko.shared.download.PikoDownloadStorage
import kotlinx.coroutines.channels.Channel
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadBatchCancelTest {

    private class TrackingStorage(
        private val delegate: PikoDownloadStorage,
    ) : PikoDownloadStorage by delegate {
        val deletedPaths = mutableListOf<String>()
        var pruned = false

        override suspend fun delete(path: String): Boolean {
            deletedPaths += path
            return delegate.delete(path)
        }

        override suspend fun pruneEmptyFolders(folder: String) {
            pruned = true
            delegate.pruneEmptyFolders(folder)
        }
    }

    @Test
    fun `cancelling a folder batch keeps completed files and existing folder contents`() = smoke { scope ->
        val server = FakePikPakServer()
        val folder = server.addFolder("Show")
        server.addFile("ep1.bin", folder.id, content = ByteArray(256) { 1 }, hash = "KEEP-EP1")
        val provider = server.provider()
        val prefs = MemoryPreferences()
        val repo = PikoDriveRepository(provider, prefs)
        val directory = Files.createTempDirectory("piko-cancel-keep").toFile()
        try {
            val folderDir = File(directory, "Show").apply { mkdirs() }
            val userFile = File(folderDir, "user.txt").apply { writeText("keep") }
            val emptyDir = File(folderDir, "Empty").apply { mkdirs() }
            val storage = TrackingStorage(DirectoryStorage(directory))
            val coordinator = PikoDownloadCoordinator(provider, prefs, storage, scope)
            val root = repo.listAllFiles().getOrThrow().single { it.id == folder.id }

            coordinator.enqueueFolders(listOf(root), DriveDownloadFolderSource(repo), maxHeight = 0)
            awaitUntil("文件夹下载完成") {
                coordinator.tasks.value.values.singleOrNull()?.status == DownloadStatus.COMPLETED
            }
            val batchId = coordinator.tasks.value.values.single().batch!!.id
            val downloaded = File(folderDir, "ep1.bin")
            assertTrue(downloaded.isFile)
            assertTrue(userFile.isFile)
            assertTrue(emptyDir.isDirectory)

            coordinator.cancelBatch(batchId)
            awaitUntil("批次任务从任务表移除") {
                coordinator.tasks.value.values.none { it.batch?.id == batchId }
            }

            assertTrue(downloaded.isFile, "本批次已完成下载的文件应保留")
            assertTrue(userFile.isFile, "下载前已存在的文件应保留")
            assertTrue(emptyDir.isDirectory, "下载前已存在的空目录不应被清理")
            assertTrue(storage.deletedPaths.isEmpty(), "取消批次不应删除本地文件")
            assertFalse(storage.pruned, "取消批次不应递归清理目录")
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `cancelling a folder batch removes in-progress task without deleting the folder`() = smoke { scope ->
        val server = FakePikPakServer()
        val folder = server.addFolder("Slow")
        server.addFile("slow.bin", folder.id, content = ByteArray(4096) { 2 }, hash = "SLOW-BIN")
        val gate = Channel<Unit>(Channel.UNLIMITED)
        server.beforeCdnRange = { gate.receive() }
        val provider = server.provider()
        val prefs = MemoryPreferences()
        val repo = PikoDriveRepository(provider, prefs)
        val directory = Files.createTempDirectory("piko-cancel-progress").toFile()
        try {
            val folderDir = File(directory, "Slow").apply { mkdirs() }
            val userFile = File(folderDir, "user.txt").apply { writeText("keep") }
            val storage = TrackingStorage(DirectoryStorage(directory))
            val coordinator = PikoDownloadCoordinator(provider, prefs, storage, scope)
            val root = repo.listAllFiles().getOrThrow().single { it.id == folder.id }

            coordinator.enqueueFolders(listOf(root), DriveDownloadFolderSource(repo), maxHeight = 0)
            awaitUntil("文件开始下载并停在 CDN 前") {
                coordinator.tasks.value.values.singleOrNull()?.status == DownloadStatus.DOWNLOADING
            }
            val batchId = coordinator.tasks.value.values.single().batch!!.id

            coordinator.cancelBatch(batchId)
            awaitUntil("正在下载的任务被取消") {
                coordinator.tasks.value.values.none { it.batch?.id == batchId }
            }

            assertTrue(userFile.isFile, "目录内已有文件应保留")
            assertTrue(folderDir.isDirectory, "下载目录不应被删除")
            assertFalse(File(folderDir, "slow.bin").exists(), "未完成的目标文件不应留下")
            assertTrue(storage.deletedPaths.isEmpty(), "取消批次不应删除目标路径")
            assertFalse(storage.pruned, "取消批次不应清理目录")
        } finally {
            directory.deleteRecursively()
        }
    }
}
