package com.hxplayer.app.data.library

import com.hxplayer.app.data.model.Video
import com.hxplayer.app.data.model.VideoFolder

/*
 * Sorting, grouping and searching for the video library.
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

/** Returns the videos sorted by [order]. Ties are broken by name so the order is stable. */
fun List<Video>.sortedBy(order: SortOrder): List<Video> {
    val byName = compareBy(NaturalOrderComparator) { video: Video -> video.title }
    val primary: Comparator<Video> = when (order.field) {
        SortField.Name -> byName
        SortField.Date -> compareBy { it.dateModifiedMs }
        SortField.Size -> compareBy { it.sizeBytes }
        SortField.Length -> compareBy { it.durationMs }
    }
    val directed = if (order.descending) primary.reversed() else primary
    return sortedWith(directed.then(byName))
}

/** Returns the folders sorted by [order], using each folder's totals. */
fun List<VideoFolder>.sortedFoldersBy(order: SortOrder): List<VideoFolder> {
    val byName = compareBy(NaturalOrderComparator) { folder: VideoFolder -> folder.name }
    val primary: Comparator<VideoFolder> = when (order.field) {
        SortField.Name -> byName
        SortField.Date -> compareBy { it.latestDateMs }
        SortField.Size -> compareBy { it.totalSizeBytes }
        SortField.Length -> compareBy { it.totalDurationMs }
    }
    val directed = if (order.descending) primary.reversed() else primary
    return sortedWith(directed.then(byName))
}

/** Groups videos by the folder they live in. Videos inside each folder are sorted by [order]. */
fun List<Video>.groupIntoFolders(order: SortOrder): List<VideoFolder> =
    groupBy { it.folderId }
        .map { (folderId, videos) ->
            val first = videos.first()
            VideoFolder(
                id = folderId,
                name = first.folderName,
                path = first.folderPath,
                videos = videos.sortedBy(order),
            )
        }
        .sortedFoldersBy(order)

/**
 * Finds videos whose title contains every word of [query], ignoring case.
 * "beach 2024" matches "Beach trip 2024".
 */
fun List<Video>.search(query: String): List<Video> {
    val words = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return filter { video ->
        val name = video.fileName.lowercase()
        words.all { it in name }
    }
}
