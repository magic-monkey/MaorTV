package tv.own.owntv.features.cinema

import java.util.Locale
import tv.own.owntv.core.cinema.CinemaFile

/**
 * What a release name and a file size say about a film's picture and sound, without opening the file:
 * resolution, HDR, codec, audio, frame rate, and the average bitrate derived from size and running time.
 * Everything is optional — a plainly named file simply shows fewer facts.
 */
internal data class FileSpecs(
    val codec: String? = null,
    /** Resolution and HDR together, e.g. "4K HDR"; null when the name gives neither. */
    val video: String? = null,
    val audio: String? = null,
    val bitrate: String? = null,
    val fps: String? = null,
)

internal fun fileSpecs(file: CinemaFile, runtimeMinutes: Int?): FileSpecs {
    val lower = file.name.lowercase()
    val tokens = lower.split(TOKEN_SPLIT).toSet()
    val resolution = when {
        tokens.any { it in RES_4K } -> "4K"
        "1080p" in tokens -> "1080p"
        "720p" in tokens -> "720p"
        else -> null
    }
    val hdr = when {
        tokens.any { it in HDR_DV } -> "DV"
        tokens.any { it in HDR10_PLUS } -> "HDR10+"
        tokens.any { it in HDR_BASIC } -> "HDR"
        else -> null
    }
    val codec = when {
        tokens.any { it in CODEC_HEVC } -> "HEVC"
        tokens.any { it in CODEC_AVC } -> "H.264"
        tokens.any { it in CODEC_AV1 } -> "AV1"
        else -> null
    }
    val audioBase = when {
        "truehd" in tokens -> "TrueHD"
        "atmos" in tokens -> "Atmos"
        "dtshd" in tokens -> "DTS-HD"
        "dts" in tokens -> "DTS"
        tokens.any { it.startsWith("ddp") || it == "eac3" } -> "DDP"
        "ac3" in tokens -> "AC3"
        "aac" in tokens -> "AAC"
        "flac" in tokens -> "FLAC"
        else -> null
    }
    val channels = when {
        lower.contains("7.1") -> "7.1"
        lower.contains("5.1") -> "5.1"
        lower.contains("2.0") -> "2.0"
        else -> null
    }
    val audio = audioBase?.let { base -> channels?.let { "$base $it" } ?: base }
    val bytes = file.sizeBytes ?: 0L
    val bitrate = if (runtimeMinutes != null && runtimeMinutes > 0 && bytes > 0L) {
        val mbps = bytes * 8.0 / (runtimeMinutes * 60.0) / 1_000_000.0
        String.format(Locale.US, BITRATE_FORMAT, mbps)
    } else {
        null
    }
    val fps = FPS.find(lower)?.groupValues?.getOrNull(1)?.let { "$it fps" }
    val video = listOfNotNull(resolution, hdr).takeIf { it.isNotEmpty() }?.joinToString(" ")
    return FileSpecs(codec = codec, video = video, audio = audio, bitrate = bitrate, fps = fps)
}

private val TOKEN_SPLIT = Regex("[^a-z0-9+]+")
private val FPS = Regex("(\\d+(?:\\.\\d+)?)\\s*fps")
private const val BITRATE_FORMAT = "%.1f Mbps"

private val RES_4K = setOf("2160p", "4k", "uhd")
private val HDR_DV = setOf("dv", "dovi", "dolbyvision")
private val HDR10_PLUS = setOf("hdr10+", "hdr10plus")
private val HDR_BASIC = setOf("hdr", "hdr10")
private val CODEC_HEVC = setOf("hevc", "x265", "h265")
private val CODEC_AVC = setOf("avc", "x264", "h264")
private val CODEC_AV1 = setOf("av1")
