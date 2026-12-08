package com.mcplayer.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.mcplayer.app.data.library.SortOrder
import com.mcplayer.app.data.library.groupIntoFolders
import com.mcplayer.app.data.model.MediaItem
import com.mcplayer.app.data.model.MediaType

/**
 * Made-up videos and photos used by the screenshot tests, so screens can be
 * drawn without a phone.
 */
object SampleLibrary {

    private var nextId = 1L

    private fun media(
        type: MediaType,
        folderId: Long,
        folderName: String,
        folderPath: String,
        fileName: String,
        minutes: Double,
        kilobytes: Long,
        width: Int,
        height: Int,
        daysAgo: Int,
    ): MediaItem {
        val id = nextId++
        val kind = if (type == MediaType.Video) "video" else "images"
        return MediaItem(
            id = id,
            type = type,
            uriString = "content://media/external/$kind/media/$id",
            fileName = fileName,
            title = fileName.substringBeforeLast('.'),
            durationMs = (minutes * 60_000).toLong(),
            sizeBytes = kilobytes * 1_000,
            width = width,
            height = height,
            dateModifiedMs = 1_765_000_000_000L - daysAgo * 86_400_000L,
            folderId = folderId,
            folderName = folderName,
            folderPath = folderPath,
            mimeType = if (type == MediaType.Video) "video/*" else "image/*",
        )
    }

    private fun video(folderId: Long, folderName: String, folderPath: String, fileName: String, minutes: Double, megabytes: Long, width: Int, height: Int, daysAgo: Int) =
        media(MediaType.Video, folderId, folderName, folderPath, fileName, minutes, megabytes * 1_000, width, height, daysAgo)

    private fun photo(folderId: Long, folderName: String, folderPath: String, fileName: String, kilobytes: Long, width: Int, height: Int, daysAgo: Int) =
        media(MediaType.Photo, folderId, folderName, folderPath, fileName, 0.0, kilobytes, width, height, daysAgo)

    private const val WHATSAPP = "Android/media/com.whatsapp/WhatsApp/Media"

    val items: List<MediaItem> = listOf(
        video(1, "Movies", "Movies", "The Long Coast (2023).mkv", 128.5, 4_200, 3840, 2160, 3),
        video(1, "Movies", "Movies", "Night Train to Lisbon.mp4", 104.2, 2_100, 1920, 1080, 12),
        video(1, "Movies", "Movies", "Paper Planes Documentary.avi", 52.0, 700, 1280, 720, 40),
        video(1, "Movies", "Movies", "Episode 10 - Finale.mkv", 47.3, 1_300, 1920, 1080, 6),
        video(1, "Movies", "Movies", "Episode 2 - The Bridge.mkv", 44.8, 1_250, 1920, 1080, 8),
        video(2, "Camera", "DCIM/Camera", "VID_20251201_181530.mp4", 1.4, 180, 1080, 1920, 1),
        video(2, "Camera", "DCIM/Camera", "VID_20251124_093002.mp4", 0.6, 75, 3840, 2160, 9),
        video(2, "Camera", "DCIM/Camera", "VID_20251102_200114.mp4", 3.2, 410, 1920, 1080, 31),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251203_102211.jpg", 3_400, 4032, 3024, 1),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251202_174530.jpg", 2_900, 4032, 3024, 2),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251130_081502.jpg", 3_100, 3024, 4032, 4),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251128_193344.jpg", 2_600, 4032, 3024, 6),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251125_120015.jpg", 3_800, 4032, 3024, 8),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251120_165907.jpg", 2_200, 3024, 4032, 13),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251118_071233.jpg", 3_000, 4032, 3024, 15),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251111_142040.jpg", 2_700, 4032, 3024, 22),
        photo(2, "Camera", "DCIM/Camera", "IMG_20251105_210512.jpg", 3_300, 4032, 3024, 28),
        video(3, "WhatsApp Video", "$WHATSAPP/WhatsApp Video", "VID-20251205-WA0003.mp4", 0.5, 9, 848, 480, 2),
        video(3, "WhatsApp Video", "$WHATSAPP/WhatsApp Video", "VID-20251130-WA0011.mp4", 2.1, 22, 640, 360, 7),
        photo(7, "WhatsApp Images", "$WHATSAPP/WhatsApp Images", "IMG-20251206-WA0002.jpg", 180, 1600, 1200, 1),
        photo(7, "WhatsApp Images", "$WHATSAPP/WhatsApp Images", "IMG-20251204-WA0015.jpg", 210, 1200, 1600, 3),
        photo(7, "WhatsApp Images", "$WHATSAPP/WhatsApp Images", "IMG-20251129-WA0007.jpg", 150, 1600, 900, 8),
        video(4, "Telegram Video", "Telegram/Telegram Video", "lecture_week3.mp4", 58.0, 350, 1280, 720, 5),
        video(4, "Telegram Video", "Telegram/Telegram Video", "concert_live.webm", 6.5, 95, 1920, 1080, 15),
        photo(8, "Screenshots", "Pictures/Screenshots", "Screenshot_20251207_093011.png", 640, 1080, 2400, 0),
        photo(8, "Screenshots", "Pictures/Screenshots", "Screenshot_20251201_220145.png", 720, 1080, 2400, 6),
        video(5, "Download", "Download", "trailer.mov", 2.4, 120, 1920, 1080, 20),
        video(5, "Download", "Download", "old_clip.3gp", 1.1, 4, 176, 144, 400),
        photo(5, "Download", "Download", "poster.webp", 420, 1080, 1350, 18),
        video(6, "Screen recordings", "Movies/Screen recordings", "Screen_Recording_20251203.mp4", 0.9, 30, 1080, 2400, 4),
    )

    val videoCount: Int get() = items.count { it.isVideo }
    val photoCount: Int get() = items.count { it.isPhoto }

    fun folders(order: SortOrder = SortOrder()) = items.groupIntoFolders(order)

    /** Brand-ish colour pairs for fake pictures. */
    private val palettes = listOf(
        0xFF3A1C71.toInt() to 0xFFFFAF7B.toInt(),
        0xFF0F2027.toInt() to 0xFF2C9AA0.toInt(),
        0xFF614385.toInt() to 0xFF516395.toInt(),
        0xFF1D2B64.toInt() to 0xFFF8CDDA.toInt(),
        0xFF134E5E.toInt() to 0xFF71B280.toInt(),
        0xFF42275A.toInt() to 0xFF734B6D.toInt(),
        0xFF232526.toInt() to 0xFF414345.toInt(),
        0xFFEE9CA7.toInt() to 0xFFFFDDE1.toInt(),
    )

    /** Draws a simple "landscape" picture (sky + hills + sun) as a stand-in thumbnail or photo. */
    fun fakePicture(id: Long, width: Int = 320, height: Int = 180): Bitmap {
        val (top, bottom) = palettes[(id % palettes.size).toInt()]
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, 0f, height.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        paint.color = 0x66FFFFFF
        canvas.drawCircle(width * (0.2f + (id % 5) * 0.15f), height * 0.35f, minOf(width, height) * 0.13f, paint)
        paint.color = 0x55000000
        val hills = Path().apply {
            moveTo(0f, height * 0.75f)
            quadTo(width * 0.3f, height * (0.45f + (id % 3) * 0.05f), width * 0.6f, height * 0.7f)
            quadTo(width * 0.8f, height * 0.85f, width.toFloat(), height * 0.6f)
            lineTo(width.toFloat(), height.toFloat())
            lineTo(0f, height.toFloat())
            close()
        }
        canvas.drawPath(hills, paint)
        return bitmap
    }
}
