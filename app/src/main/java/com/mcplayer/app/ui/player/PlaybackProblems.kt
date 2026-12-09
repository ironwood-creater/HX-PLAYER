package com.mcplayer.app.ui.player

import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.mcplayer.app.R

/**
 * The kinds of playback errors MC Player explains to people, each with a
 * plain-language message (instead of ExoPlayer's technical error codes).
 */
enum class PlaybackErrorKind(@param:StringRes val messageRes: Int) {
    /** The file was moved or deleted, or the SD card was removed. */
    NotFound(R.string.player_error_not_found),

    /** Android didn't give MC Player permission to read the file. */
    NoPermission(R.string.player_error_no_permission),

    /** The container (MP4, MKV...) is unknown or the file is damaged. */
    UnsupportedFile(R.string.player_error_unsupported_file),

    /** The phone has no decoder that can play this video or sound format. */
    UnsupportedFormat(R.string.player_error_unsupported_format),

    /** The phone's sound system failed (rare; usually fixed by trying again). */
    AudioOutput(R.string.player_error_audio),

    /** Anything else. */
    Other(R.string.player_error_other),
}

/** Sorts ExoPlayer's [PlaybackException.errorCode] values into the kinds above. */
fun playbackErrorKind(errorCode: Int): PlaybackErrorKind = when (errorCode) {
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
    PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
    -> PlaybackErrorKind.NotFound

    PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
    -> PlaybackErrorKind.NoPermission

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    -> PlaybackErrorKind.UnsupportedFile

    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
    -> PlaybackErrorKind.UnsupportedFormat

    PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_INIT_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_WRITE_FAILED,
    -> PlaybackErrorKind.AudioOutput

    else -> PlaybackErrorKind.Other
}

/**
 * A short message shown when a file plays, but only partly: for example the
 * picture works but the sound format isn't supported.
 */
sealed interface PlaybackNotice {
    /** Name of the format that can't be played, e.g. "HEVC" or "DTS". */
    val formatName: String

    /** Sound plays, but this phone can't show the picture. */
    data class NoPicture(override val formatName: String) : PlaybackNotice

    /** The picture plays, but none of the sound tracks can be played. */
    data class NoSound(override val formatName: String) : PlaybackNotice
}

/**
 * Looks at the file's tracks and returns a [PlaybackNotice] if all of its
 * video tracks, or all of its sound tracks, can't be played. Returns null when
 * everything is fine (or the file simply has no video / no sound).
 *
 * A track that is only "bigger than the phone officially supports" (say, 4K
 * on a 1080p phone) counts as playable: the player still tries it, and it
 * usually works.
 */
fun playbackNotice(tracks: Tracks): PlaybackNotice? {
    val video = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
    val audio = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
    fun Tracks.Group.canPlay() = isSupported(/* allowExceedsCapabilities = */ true)
    return when {
        video.isNotEmpty() && video.none { it.canPlay() } ->
            PlaybackNotice.NoPicture(formatName(video.first().getTrackFormat(0).sampleMimeType))
        audio.isNotEmpty() && audio.none { it.canPlay() } ->
            PlaybackNotice.NoSound(formatName(audio.first().getTrackFormat(0).sampleMimeType))
        else -> null
    }
}

/** Turns a MIME type like "video/hevc" into a name people may recognise, like "HEVC". */
@OptIn(UnstableApi::class)
fun formatName(mimeType: String?): String = when (mimeType) {
    null -> "?"
    MimeTypes.VIDEO_H264 -> "H.264"
    MimeTypes.VIDEO_H265 -> "HEVC"
    MimeTypes.VIDEO_AV1 -> "AV1"
    MimeTypes.VIDEO_VP8 -> "VP8"
    MimeTypes.VIDEO_VP9 -> "VP9"
    MimeTypes.VIDEO_MP4V -> "MPEG-4"
    MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
    MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
    MimeTypes.AUDIO_AC3 -> "Dolby Digital (AC3)"
    MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "Dolby Digital Plus (E-AC3)"
    MimeTypes.AUDIO_AC4 -> "Dolby AC-4"
    MimeTypes.AUDIO_TRUEHD -> "Dolby TrueHD"
    MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
    else -> when {
        mimeType.startsWith("audio/vnd.dts") -> "DTS" // DTS:X and other DTS variants
        else -> mimeType.substringAfter('/').removePrefix("x-").uppercase()
    }
}
