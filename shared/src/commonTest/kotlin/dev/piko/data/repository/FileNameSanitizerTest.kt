package dev.piko.data.repository

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FileNameSanitizerTest {

    @Test
    fun sanitizeRemovesIllegalCharactersAndNormalizesExtension() {
        val raw = """[Group] Anime: Fate/stay night [Heaven's Feel] ? * "test" <1080p> | OK.mp4"""
        val sanitized = FileNameSanitizer.sanitize(raw, "mp4")
        for (illegal in listOf(':', '/', '\\', '*', '?', '"', '|')) {
            assertFalse(sanitized.contains(illegal), sanitized)
        }
        assertTrue(sanitized.endsWith(".mp4"))
        assertEquals("[SweetSub] Oshi no Ko - 01 [1080p].mkv", FileNameSanitizer.sanitize("[SweetSub] Oshi no Ko - 01 [1080p]", "mkv"))
        assertEquals("[SweetSub] Oshi no Ko - 01 [1080p].mkv", FileNameSanitizer.sanitize("[SweetSub] Oshi no Ko - 01 [1080p].mkv", "mkv"))
        assertEquals("My Video Name.mp4", FileNameSanitizer.sanitize("My Video Name. . ", "mp4"))
        assertEquals("unnamed_video.mp4", FileNameSanitizer.sanitize(":::***///???", "mp4"))
    }

    @Test
    fun windowsDeviceNamesGetPrefixedWithoutAlteringNormalPrefixes() {
        assertEquals("_CON", FileNameSanitizer.sanitize("CON"))
        assertEquals("_NUL.txt", FileNameSanitizer.sanitize("NUL.txt"))
        assertEquals("_con.mkv", FileNameSanitizer.sanitize("con.mkv"))
        assertEquals("_nul.tar.gz", FileNameSanitizer.sanitize("nul.tar.gz"))
        assertEquals("_COM¹.log", FileNameSanitizer.sanitize("COM¹.log"))
        assertEquals("_LPT9.mp4", FileNameSanitizer.sanitize("LPT9", "mp4"))
        assertEquals("_CON.txt", FileNameSanitizer.sanitize("CON .txt"))
        assertEquals("_AUX", FileNameSanitizer.sanitizeFolderName("AUX"))
        assertEquals("_NUL.mp4", FileNameSanitizer.sanitize("NUL", forceExtension = "mp4"))
        assertEquals("_CON", FileNameSanitizer.sanitizeFolderName("CON. . "))
        assertEquals("_PRN.mp4", FileNameSanitizer.sanitize("PRN. ", "mp4"))

        assertEquals("CONSOLE.txt", FileNameSanitizer.sanitize("CONSOLE.txt"))
        assertEquals("COM10.txt", FileNameSanitizer.sanitize("COM10.txt"))
        assertEquals("NULL", FileNameSanitizer.sanitizeFolderName("NULL"))
        assertEquals("con-tent.mkv", FileNameSanitizer.sanitize("con-tent.mkv"))
    }

    @Test
    fun dominantVideoDetectionRequires10xSizeMarginOverExtras() {
        assertTrue(FileNameSanitizer.isVideoFileName("movie.mp4"))
        assertTrue(FileNameSanitizer.isVideoFileName("video.TS"))
        assertFalse(FileNameSanitizer.isVideoFileName("readme.txt"))

        assertEquals(0, FileNameSanitizer.findDominantVideoIndex(listOf("movie.mkv" to 2_000_000_000L, "readme.txt" to 1024L)))
        assertEquals(
            1,
            FileNameSanitizer.findDominantVideoIndex(
                listOf("sample.mkv" to 50_000_000L, "movie.mkv" to 2_000_000_000L, "promo.mp4" to 10_000_000L, "info.txt" to 500L),
            ),
        )
        assertEquals(
            null,
            FileNameSanitizer.findDominantVideoIndex(listOf("Episode_01.mkv" to 500_000_000L, "Episode_02.mkv" to 480_000_000L)),
        )
    }

    @Test
    fun windowsLimitsFollowUtf16CodeUnitsAndPathBudget() {
        val folder = "COSH-299 [4070057] 破裂寸前Iカップ・オン・ステージ！！爆乳大暴走ゼ〇ゼロニコ！元グラドル超弩級おっぱいビッチちゃん半狂乱子宮キュンキュン受精中毒！赤ちゃんのお部屋おち●ぽミルクまみれ孕まSEX！！"
        assertEquals(108, folder.length)
        assertTrue(folder.encodeToByteArray().size > 255)
        assertEquals(folder, FileNameSanitizer.sanitizeFolderName(folder, FileNameLimits.Windows))
        assertTrue('…' in FileNameSanitizer.sanitizeFolderName(folder))

        val file = FileNameSanitizer.sanitize("$folder.mp4", "mp4", limits = FileNameLimits.Windows)
        assertEquals("$folder.mp4", file)
        assertTrue(file.length <= FileNameLimits.Windows.maxFileChars)

        val longFolder = "破".repeat(250)
        val truncated = FileNameSanitizer.sanitizeFolderName(longFolder, FileNameLimits.Windows)
        assertTrue(truncated.length <= 240, "chars=${truncated.length}")
        assertTrue('…' in truncated)

        val limitedFile = FileNameSanitizer.sanitize("abcdefghij.mp4", limits = FileNameLimits.Windows, maxChars = 10)
        assertEquals(10, limitedFile.length)
        assertTrue(limitedFile.endsWith(".mp4"))

        assertEquals(228, FileNameLimits.Windows.relativePathChars("Z:\\COS视频\\COSH #こすっち"))
        assertEquals(228, FileNameLimits.Windows.relativePathChars("Z:\\COS视频\\COSH #こすっち\\"))
        assertEquals(null, FileNameLimits.Default.relativePathChars("Z:\\COS视频\\COSH #こすっち"))
    }
}
