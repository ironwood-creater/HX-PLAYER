package com.mcplayer.app.data.library

import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.data.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Checks sorting, grouping, filtering, searching and ad placement.
 * Run with: ./gradlew test   (or right-click this file > Run in Android Studio)
 */
class LibrarySortingTest {

    private fun item(
        id: Long,
        name: String,
        type: MediaType = MediaType.Video,
        folderId: Long = 1,
        folderName: String = "Movies",
        date: Long = 0,
        size: Long = 0,
        duration: Long = 0,
    ) = MediaItem(
        id = id,
        type = type,
        uriString = "content://media/external/${if (type == MediaType.Video) "video" else "images"}/media/$id",
        fileName = name,
        title = name.substringBeforeLast('.'),
        durationMs = if (type == MediaType.Video) duration else 0,
        sizeBytes = size,
        width = 1920,
        height = 1080,
        dateModifiedMs = date,
        folderId = folderId,
        folderName = folderName,
        folderPath = folderName,
        mimeType = if (type == MediaType.Video) "video/mp4" else "image/jpeg",
    )

    private fun photo(id: Long, name: String, folderId: Long = 1, folderName: String = "Movies", date: Long = 0, size: Long = 0) =
        item(id, name, MediaType.Photo, folderId, folderName, date, size)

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
        val items = listOf(item(1, "b.mp4"), item(2, "A.mkv"), item(3, "c.avi"))
        assertEquals(listOf(2L, 1L, 3L), items.sortedBy(SortOrder(SortField.Name, descending = false)).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), items.sortedBy(SortOrder(SortField.Name, descending = true)).map { it.id })
    }

    @Test
    fun sortByDateSizeLength() {
        val items = listOf(
            item(1, "a.mp4", date = 300, size = 10, duration = 5),
            item(2, "b.mp4", date = 100, size = 30, duration = 50),
            item(3, "c.mp4", date = 200, size = 20, duration = 500),
        )
        assertEquals(listOf(1L, 3L, 2L), items.sortedBy(SortOrder(SortField.Date, descending = true)).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), items.sortedBy(SortOrder(SortField.Size, descending = false)).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), items.sortedBy(SortOrder(SortField.Length, descending = true)).map { it.id })
    }

    @Test
    fun equalValues_fallBackToNameOrder() {
        val items = listOf(item(1, "b.mp4", size = 5), item(2, "a.mp4", size = 5))
        assertEquals(listOf(2L, 1L), items.sortedBy(SortOrder(SortField.Size, descending = true)).map { it.id })
    }

    @Test
    fun groupIntoFolders_groupsAndSortsInsideAndBetweenFolders() {
        val items = listOf(
            item(1, "x.mp4", folderId = 10, folderName = "Camera", date = 50, size = 100),
            item(2, "y.mp4", folderId = 20, folderName = "WhatsApp", date = 900, size = 1),
            item(3, "z.mp4", folderId = 10, folderName = "Camera", date = 500, size = 100),
        )
        val folders = items.groupIntoFolders(SortOrder(SortField.Date, descending = true))

        assertEquals(listOf("WhatsApp", "Camera"), folders.map { it.name })
        val camera = folders.last()
        assertEquals(listOf(3L, 1L), camera.videos.map { it.id }) // newest first inside the folder
        assertEquals(200L, camera.totalSizeBytes)
        assertEquals(3L, camera.coverItem?.id)

        val bySize = items.groupIntoFolders(SortOrder(SortField.Size, descending = true))
        assertEquals(listOf("Camera", "WhatsApp"), bySize.map { it.name })
    }

    @Test
    fun folders_holdVideosAndPhotosTogether() {
        val items = listOf(
            item(1, "clip.mp4", folderId = 10, folderName = "Camera", date = 100, duration = 60_000),
            photo(1, "IMG_1.jpg", folderId = 10, folderName = "Camera", date = 900),
            photo(2, "IMG_2.jpg", folderId = 10, folderName = "Camera", date = 50),
            photo(3, "meme.png", folderId = 30, folderName = "Pictures", date = 10),
        )
        val folders = items.groupIntoFolders(SortOrder(SortField.Date, descending = true))
        val camera = folders.first { it.name == "Camera" }

        // A video and a photo with the same MediaStore number are still two different files.
        assertEquals(3, camera.items.size)
        assertEquals(3, camera.items.map { it.key }.toSet().size)
        assertEquals(1, camera.videoCount)
        assertEquals(2, camera.photoCount)
        assertEquals(60_000L, camera.totalDurationMs)
        // The cover prefers a video, even when a photo is newer.
        assertEquals(MediaType.Video, camera.coverItem?.type)

        // A photos-only folder uses its newest photo as the cover.
        val pictures = folders.first { it.name == "Pictures" }
        assertEquals(3L, pictures.coverItem?.id)
        assertEquals(0, pictures.videoCount)
    }

    @Test
    fun filteredBy_keepsTheChosenKind() {
        val items = listOf(item(1, "a.mp4"), photo(2, "b.jpg"), item(3, "c.mkv"))
        assertEquals(items, items.filteredBy(MediaFilter.All))
        assertEquals(listOf(1L, 3L), items.filteredBy(MediaFilter.Videos).map { it.id })
        assertEquals(listOf(2L), items.filteredBy(MediaFilter.Photos).map { it.id })
    }

    @Test
    fun search_matchesAllWordsIgnoringCase() {
        val items = listOf(item(1, "Beach Trip 2024.mp4"), item(2, "beach.mkv"), item(3, "Mountains 2024.mp4"), photo(4, "Beach 2024.jpg"))
        assertEquals(listOf(1L, 4L), items.search("beach 2024").map { it.id }) // finds videos AND photos
        assertEquals(listOf(1L, 2L, 4L), items.search("  BEACH ").map { it.id })
        assertEquals(listOf(2L), items.search("mkv").map { it.id }) // file type works too
        assertEquals(listOf(4L), items.search("jpg").map { it.id })
        assertTrue(items.search("   ").isEmpty())
    }

    @Test
    fun withAdSlots_placesAdsAfterThe3rdFolderThenEvery8() {
        val folders = (1L..20L).map { id -> item(id, "v$id.mp4", folderId = id, folderName = "F$id") }
            .groupIntoFolders(SortOrder(SortField.Name, descending = false))

        val entries = folders.withAdSlots(withAds = true)
        val adPositions = entries.withIndex().filter { it.value is LibraryEntry.Ad }.map { it.index }
        // Ads come after folders 3, 11 and 19 (each earlier ad shifts the later ones by one row).
        assertEquals(listOf(3, 12, 21), adPositions)
        assertEquals(folders.size + 3, entries.size)
        // Every row has its own key (the list needs this to scroll smoothly).
        assertEquals(entries.size, entries.map { it.key }.toSet().size)

        // No ads: just the folders.
        assertEquals(folders.size, folders.withAdSlots(withAds = false).size)
        // Fewer than 3 folders: no ad card at all.
        assertTrue(folders.take(2).withAdSlots(withAds = true).none { it is LibraryEntry.Ad })
    }
}
