package com.hxplayer.app.data.library

import com.hxplayer.app.data.model.Video
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks sorting, grouping and searching.
 * Run with: ./gradlew test   (or right-click this file > Run in Android Studio)
 */
class LibrarySortingTest {

    private fun video(
        id: Long,
        name: String,
        folderId: Long = 1,
        folderName: String = "Movies",
        date: Long = 0,
        size: Long = 0,
        duration: Long = 0,
    ) = Video(
        id = id,
        uriString = "content://media/external/video/media/$id",
        fileName = name,
        title = name.substringBeforeLast('.'),
        durationMs = duration,
        sizeBytes = size,
        width = 1920,
        height = 1080,
        dateModifiedMs = date,
        folderId = folderId,
        folderName = folderName,
        folderPath = folderName,
        mimeType = "video/mp4",
    )

    @Test
    fun naturalOrder_putsNumbersInHumanOrder() {
        val names = listOf("Episode 10", "episode 2", "Episode 1", "Episode 02b", "Bonus")
        val sorted = names.sortedWith(NaturalOrderComparator)
        assertEquals(listOf("Bonus", "Episode 1", "episode 2", "Episode 02b", "Episode 10"), sorted)
    }

    @Test
    fun naturalOrder_handlesHugeNumbersWithoutCrashing() {
        val a = "clip 99999999999999999999999"
        val b = "clip 100000000000000000000000"
        assertTrue(NaturalOrderComparator.compare(a, b) < 0)
    }

    @Test
    fun sortByName_ascendingAndDescending() {
        val videos = listOf(video(1, "b.mp4"), video(2, "A.mkv"), video(3, "c.avi"))
        assertEquals(listOf(2L, 1L, 3L), videos.sortedBy(SortOrder(SortField.Name, descending = false)).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), videos.sortedBy(SortOrder(SortField.Name, descending = true)).map { it.id })
    }

    @Test
    fun sortByDateSizeLength() {
        val videos = listOf(
            video(1, "a.mp4", date = 300, size = 10, duration = 5),
            video(2, "b.mp4", date = 100, size = 30, duration = 50),
            video(3, "c.mp4", date = 200, size = 20, duration = 500),
        )
        assertEquals(listOf(1L, 3L, 2L), videos.sortedBy(SortOrder(SortField.Date, descending = true)).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), videos.sortedBy(SortOrder(SortField.Size, descending = false)).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), videos.sortedBy(SortOrder(SortField.Length, descending = true)).map { it.id })
    }

    @Test
    fun equalValues_fallBackToNameOrder() {
        val videos = listOf(video(1, "b.mp4", size = 5), video(2, "a.mp4", size = 5))
        assertEquals(listOf(2L, 1L), videos.sortedBy(SortOrder(SortField.Size, descending = true)).map { it.id })
    }

    @Test
    fun groupIntoFolders_groupsAndSortsInsideAndBetweenFolders() {
        val videos = listOf(
            video(1, "x.mp4", folderId = 10, folderName = "Camera", date = 50, size = 100),
            video(2, "y.mp4", folderId = 20, folderName = "WhatsApp", date = 900, size = 1),
            video(3, "z.mp4", folderId = 10, folderName = "Camera", date = 500, size = 100),
        )
        val folders = videos.groupIntoFolders(SortOrder(SortField.Date, descending = true))

        assertEquals(listOf("WhatsApp", "Camera"), folders.map { it.name })
        val camera = folders.last()
        assertEquals(listOf(3L, 1L), camera.videos.map { it.id }) // newest first inside the folder
        assertEquals(200L, camera.totalSizeBytes)
        assertEquals(3L, camera.coverVideo?.id)

        val bySize = videos.groupIntoFolders(SortOrder(SortField.Size, descending = true))
        assertEquals(listOf("Camera", "WhatsApp"), bySize.map { it.name })
    }

    @Test
    fun search_matchesAllWordsIgnoringCase() {
        val videos = listOf(video(1, "Beach Trip 2024.mp4"), video(2, "beach.mkv"), video(3, "Mountains 2024.mp4"))
        assertEquals(listOf(1L), videos.search("beach 2024").map { it.id })
        assertEquals(listOf(1L, 2L), videos.search("  BEACH ").map { it.id })
        assertEquals(listOf(2L), videos.search("mkv").map { it.id }) // file type works too
        assertTrue(videos.search("   ").isEmpty())
    }
}
