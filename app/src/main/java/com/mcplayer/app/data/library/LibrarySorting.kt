package com.mcplayer.app.data.library

import com.mcplayer.app.data.model.MediaFolder
import com.mcplayer.app.data.model.MediaItem

/*
 * Sorting, grouping, filtering and searching for the media library.
 *
 * Everything here is plain Kotlin (no Android), so it is covered by fast unit
 * tests in app/src/test/.../LibrarySortingTest.kt.
 */

/** What the user can sort by. */
enum class SortField { Name, Date, Size, Length }

/** A sort choice: a field plus a direction. Default: newest first. */
data class SortOrder(
    val field: SortField = SortField.Date,
    val descending: Boolean = true,
)

/** Which kinds of files a folder screen shows. */
enum class MediaFilter { All, Videos, Photos }

/**
 * Compares names the way people expect: "Episode 2" comes before "Episode 10",
 * and upper/lower case don't matter.
 */
object NaturalOrderComparator : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                // Read the whole number on both sides, then compare the numbers.
                val startA = i
                val startB = j
                while (i < a.length && a[i].isDigit()) i++
                while (j < b.length && b[j].isDigit()) j++
                val numA = a.substring(startA, i).trimStart('0')
                val numB = b.substring(startB, j).trimStart('0')
                if (numA.length != numB.length) return numA.length - numB.length
                val cmp = numA.compareTo(numB)
                if (cmp != 0) return cmp
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return cmp
                i++
                j++
            }
        }
        // One name is a prefix of the other: the shorter one comes first.
        return (a.length - i) - (b.length - j)
    }
}

/** Returns the items sorted by [order]. Ties are broken by name so the order is stable. */
fun List<MediaItem>.sortedBy(order: SortOrder): List<MediaItem> {
    val byName = compareBy(NaturalOrderComparator) { item: MediaItem -> item.title }
    val primary: Comparator<MediaItem> = when (order.field) {
        SortField.Name -> byName
        SortField.Date -> compareBy { it.dateModifiedMs }
        SortField.Size -> compareBy { it.sizeBytes }
        SortField.Length -> compareBy { it.durationMs }
    }
    val directed = if (order.descending) primary.reversed() else primary
    return sortedWith(directed.then(byName))
}

/** Returns the folders sorted by [order], using each folder's totals. */
fun List<MediaFolder>.sortedFoldersBy(order: SortOrder): List<MediaFolder> {
    val byName = compareBy(NaturalOrderComparator) { folder: MediaFolder -> folder.name }
    val primary: Comparator<MediaFolder> = when (order.field) {
        SortField.Name -> byName
        SortField.Date -> compareBy { it.latestDateMs }
        SortField.Size -> compareBy { it.totalSizeBytes }
        SortField.Length -> compareBy { it.totalDurationMs }
    }
    val directed = if (order.descending) primary.reversed() else primary
    return sortedWith(directed.then(byName))
}

/** Groups items by the folder they live in. Items inside each folder are sorted by [order]. */
fun List<MediaItem>.groupIntoFolders(order: SortOrder): List<MediaFolder> =
    groupBy { it.folderId }
        .map { (folderId, items) ->
            val first = items.first()
            MediaFolder(
                id = folderId,
                name = first.folderName,
                path = first.folderPath,
                items = items.sortedBy(order),
            )
        }
        .sortedFoldersBy(order)

/** Keeps only the kinds of files chosen in [filter]. */
fun List<MediaItem>.filteredBy(filter: MediaFilter): List<MediaItem> = when (filter) {
    MediaFilter.All -> this
    MediaFilter.Videos -> filter { it.isVideo }
    MediaFilter.Photos -> filter { it.isPhoto }
}

/**
 * Finds items whose file name contains every word of [query], ignoring case.
 * "beach 2024" matches "Beach trip 2024.mp4", and "mkv" finds every MKV file.
 */
fun List<MediaItem>.search(query: String): List<MediaItem> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return filter { item ->
        val name = item.fileName.lowercase()
        words.all { it in name }
    }
}

/**
 * One row of the home screen list: either a folder or an ad slot.
 * Ads are placed after the 3rd folder and then after every 8 more
 * (positions 3, 11, 19...), so they never crowd the screen.
 */
sealed interface LibraryEntry {
    val key: Any

    data class Folder(val folder: MediaFolder) : LibraryEntry {
        override val key: Any get() = folder.id
    }

    data class Ad(val slot: Int) : LibraryEntry {
        override val key: Any get() = "ad-$slot"
    }
}

const val FIRST_AD_AFTER = 3
const val AD_EVERY = 8

/** Mixes ad slots into the folder list (or returns only folders when [withAds] is false). */
fun List<MediaFolder>.withAdSlots(withAds: Boolean): List<LibraryEntry> {
    if (!withAds) return map { LibraryEntry.Folder(it) }
    val entries = ArrayList<LibraryEntry>(size + size / AD_EVERY + 1)
    var slot = 0
    forEachIndexed { index, folder ->
        entries += LibraryEntry.Folder(folder)
        val shown = index + 1
        if (shown >= FIRST_AD_AFTER && (shown - FIRST_AD_AFTER) % AD_EVERY == 0) {
            entries += LibraryEntry.Ad(slot++)
        }
    }
    return entries
}
