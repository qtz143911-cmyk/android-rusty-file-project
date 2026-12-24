package com.rustyfiles.android.toolbox

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.util.Locale

enum class EnhancePreset(
    val id: String,
    val label: String,
    val shortLabel: String,
    val targetShortEdge: Int,
    val crf: Int,
    val audioBitrate: String
) {
    FHD_1080P("1080p", "1080p Full HD", "1080p", 1080, 19, "192k"),
    QHD_2K("2k", "2K (1440p)", "2K", 1440, 18, "224k"),
    UHD_4K("4k", "4K Ultra HD (2160p)", "4K", 2160, 17, "256k");

    companion object {
        fun fromParam(raw: String): EnhancePreset {
            val s = raw.lowercase(Locale.US)
            return when {
                s.contains("4k") || s.contains("2160") -> UHD_4K
                s.contains("2k") || s.contains("1440") -> QHD_2K
                else -> FHD_1080P
            }
        }
    }
}

/**
 * FFmpeg execution wrapper for Toolbox video & audio tools.
 * Uses executeWithArguments so file paths with spaces/Unicode work reliably.
 */
object ToolboxFfmpegEngine {

    /**
     * Pure argument builder for video enhancement (1080p / 2K / 4K).
     * Scales preserving aspect ratio for both landscape and portrait videos,
     * applies high-quality Lanczos resampling, optional clarity sharpening and denoise.
     */
    fun buildEnhanceVideoArgs(
        inputPath: String,
        outputPath: String,
        preset: EnhancePreset,
        sharpen: Boolean = true,
        denoise: Boolean = false
    ): List<String> {
        val edge = preset.targetShortEdge
        // Even dimensions guaranteed; scales shortest side to target (1080/1440/2160) while keeping aspect ratio.
        val scaleFilter = "scale='if(gte(iw,ih),-2,$edge)':'if(gte(iw,ih),$edge,-2)':flags=lanczos"
        val filters = buildList {
            if (denoise) add("hqdn3d=1.5:1.5:6:6")
            add(scaleFilter)
            if (sharpen) add("unsharp=5:5:0.8:5:5:0.0")
        }.joinToString(",")

        return listOf(
            "-y",
            "-i", inputPath,
            "-vf", filters,
            "-c:v", "libx264",
            "-preset", "medium",
            "-crf", preset.crf.toString(),
            "-pix_fmt", "yuv420p",
            "-movflags", "+faststart",
            "-c:a", "aac",
            "-b:a", preset.audioBitrate,
            outputPath
        )
    }

    fun buildCompressVideoArgs(inputPath: String, outputPath: String, crf: Int = 28): List<String> = listOf(
        "-y", "-i", inputPath,
        "-c:v", "libx264", "-preset", "veryfast", "-crf", crf.coerceIn(18, 40).toString(),
        "-pix_fmt", "yuv420p", "-movflags", "+faststart",
        "-c:a", "aac", "-b:a", "128k",
        outputPath
    )

    fun buildConvertVideoArgs(inputPath: String, outputPath: String, format: String): List<String> {
        val ext = format.lowercase(Locale.US).trim().removePrefix(".")
        return when (ext) {
            "webm" -> listOf(
                "-y", "-i", inputPath,
                "-c:v", "libvpx-vp9", "-crf", "32", "-b:v", "0",
                "-c:a", "libopus", "-b:a", "128k",
                outputPath
            )
            else -> listOf(
                "-y", "-i", inputPath,
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                "-pix_fmt", "yuv420p", "-movflags", "+faststart",
                "-c:a", "aac", "-b:a", "160k",
                outputPath
            )
        }
    }

    fun buildVolumeArgs(inputPath: String, outputPath: String, factor: Float, isVideo: Boolean): List<String> {
        val safeFactor = factor.coerceIn(0.1f, 4.0f)
        val args = mutableListOf("-y", "-i", inputPath, "-filter:a", String.format(Locale.US, "volume=%.2f", safeFactor))
        if (isVideo) {
            args.addAll(listOf("-c:v", "copy", "-c:a", "aac", "-b:a", "192k"))
        }
        args.add(outputPath)
        return args
    }

    fun buildDenoiseArgs(inputPath: String, outputPath: String, isVideo: Boolean): List<String> {
        val args = mutableListOf("-y", "-i", inputPath, "-af", "afftdn=nf=-25")
        if (isVideo) {
            args.addAll(listOf("-c:v", "copy", "-c:a", "aac", "-b:a", "192k"))
        }
        args.add(outputPath)
        return args
    }

    fun buildSpeedArgs(inputPath: String, outputPath: String, speed: Float, isVideo: Boolean): List<String> {
        val s = speed.coerceIn(0.5f, 2.0f)
        val atempo = String.format(Locale.US, "atempo=%.2f", s)
        return if (isVideo) {
            val pts = String.format(Locale.US, "setpts=%.4f*PTS", 1.0f / s)
            listOf(
                "-y", "-i", inputPath,
                "-filter:v", pts,
                "-filter:a", atempo,
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "22",
                "-pix_fmt", "yuv420p", "-movflags", "+faststart",
                "-c:a", "aac", "-b:a", "160k",
                outputPath
            )
        } else {
            listOf("-y", "-i", inputPath, "-filter:a", atempo, outputPath)
        }
    }

    fun buildVideoToGifArgs(inputPath: String, outputPath: String): List<String> = listOf(
        "-y", "-i", inputPath,
        "-t", "15",
        "-vf", "fps=12,scale=480:-1:flags=lanczos,split[s0][s1];[s0]palettegen[p];[s1][p]paletteuse",
        "-loop", "0",
        outputPath
    )

    fun buildFitFrameArgs(inputPath: String, outputPath: String, targetW: Int, targetH: Int): List<String> = listOf(
        "-y", "-i", inputPath,
        "-vf", "scale=$targetW:$targetH:force_original_aspect_ratio=decrease,pad=$targetW:$targetH:(ow-iw)/2:(oh-ih)/2:black",
        "-c:v", "libx264", "-preset", "veryfast", "-crf", "22",
        "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "160k",
        outputPath
    )

    fun buildAudioConvertArgs(inputPath: String, outputPath: String, format: String): List<String> {
        val ext = format.lowercase(Locale.US).trim().removePrefix(".")
        return when (ext) {
            "mp3" -> listOf("-y", "-i", inputPath, "-vn", "-c:a", "libmp3lame", "-b:a", "192k", outputPath)
            "m4a", "aac" -> listOf("-y", "-i", inputPath, "-vn", "-c:a", "aac", "-b:a", "192k", outputPath)
            "ogg", "opus" -> listOf("-y", "-i", inputPath, "-vn", "-c:a", "libopus", "-b:a", "128k", outputPath)
            "flac" -> listOf("-y", "-i", inputPath, "-vn", "-c:a", "flac", outputPath)
            else -> listOf("-y", "-i", inputPath, "-vn", outputPath)
        }
    }

    fun executeTool(
        tool: ToolboxItem,
        inputFiles: List<File>,
        paramText: String,
        uniqueOut: (String) -> File
    ): ToolRunResult {
        val first = inputFiles.firstOrNull() ?: return ToolRunResult(false, "Select an input file first")
        val stem = first.nameWithoutExtension

        val pair: Pair<File, List<String>> = when (tool.id) {
            "vid_enhance" -> {
                val preset = EnhancePreset.fromParam(paramText)
                val sharpen = !paramText.contains("nosharp")
                val denoise = paramText.contains("denoise")
                val out = uniqueOut("${stem}_${preset.shortLabel}.mp4")
                out to buildEnhanceVideoArgs(first.absolutePath, out.absolutePath, preset, sharpen, denoise)
            }
            "vid_compress" -> {
                val crf = paramText.toIntOrNull()?.coerceIn(18, 40) ?: 28
                val out = uniqueOut("${stem}_compressed.mp4")
                out to buildCompressVideoArgs(first.absolutePath, out.absolutePath, crf)
            }
            "vid_convert" -> {
                val fmt = paramText.trim().lowercase(Locale.US).removePrefix(".")
                    .takeIf { it in setOf("mp4", "mkv", "mov", "webm", "avi") } ?: "mp4"
                val out = uniqueOut("${stem}_converted.$fmt")
                out to buildConvertVideoArgs(first.absolutePath, out.absolutePath, fmt)
            }
            "vid_volume", "aud_volume" -> {
                val isVideo = tool.id.startsWith("vid_")
                val raw = paramText.replace("%", "").trim().toFloatOrNull()
                val factor = if (raw != null && raw > 5f) raw / 100f else (raw ?: 1.5f)
                val ext = if (isVideo) "mp4" else first.extension.ifBlank { "m4a" }
                val out = uniqueOut("${stem}_vol.$ext")
                out to buildVolumeArgs(first.absolutePath, out.absolutePath, factor, isVideo)
            }
            "vid_denoise", "aud_denoise" -> {
                val isVideo = tool.id.startsWith("vid_")
                val ext = if (isVideo) "mp4" else "m4a"
                val out = uniqueOut("${stem}_denoised.$ext")
                out to buildDenoiseArgs(first.absolutePath, out.absolutePath, isVideo)
            }
            "vid_speed", "aud_speed" -> {
                val isVideo = tool.id.startsWith("vid_")
                val speed = paramText.replace("x", "", ignoreCase = true).trim().toFloatOrNull() ?: 1.5f
                val ext = if (isVideo) "mp4" else "m4a"
                val out = uniqueOut("${stem}_speed_${speed}x.$ext")
                out to buildSpeedArgs(first.absolutePath, out.absolutePath, speed, isVideo)
            }
            "vid_resize_rotate" -> {
                val out = uniqueOut("${stem}_1080p_rot.mp4")
                out to buildEnhanceVideoArgs(first.absolutePath, out.absolutePath, EnhancePreset.FHD_1080P, sharpen = false, denoise = false)
            }
            "vid_crop" -> {
                val out = uniqueOut("${stem}_cropped.mp4")
                out to listOf(
                    "-y", "-i", first.absolutePath,
                    "-vf", "crop=iw*0.8:ih*0.8",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "22",
                    "-pix_fmt", "yuv420p", "-c:a", "copy",
                    out.absolutePath
                )
            }
            "vid_fit_frame" -> {
                val (w, h, tag) = when {
                    paramText.contains("9:16") -> Triple(1080, 1920, "9x16")
                    paramText.contains("1:1") -> Triple(1080, 1080, "1x1")
                    else -> Triple(1920, 1080, "16x9")
                }
                val out = uniqueOut("${stem}_$tag.mp4")
                out to buildFitFrameArgs(first.absolutePath, out.absolutePath, w, h)
            }
            "vid_to_gif" -> {
                val out = uniqueOut("${stem}.gif")
                out to buildVideoToGifArgs(first.absolutePath, out.absolutePath)
            }
            "vid_add_music" -> {
                if (inputFiles.size < 2) return ToolRunResult(false, "Select a video file and an audio file")
                val out = uniqueOut("${stem}_music.mp4")
                out to listOf(
                    "-y", "-i", inputFiles[0].absolutePath, "-i", inputFiles[1].absolutePath,
                    "-c:v", "copy", "-c:a", "aac", "-map", "0:v:0", "-map", "1:a:0", "-shortest",
                    out.absolutePath
                )
            }
            "vid_logo" -> {
                if (inputFiles.size < 2) return ToolRunResult(false, "Select a video file and a logo image")
                val out = uniqueOut("${stem}_logo.mp4")
                out to listOf(
                    "-y", "-i", inputFiles[0].absolutePath, "-i", inputFiles[1].absolutePath,
                    "-filter_complex", "overlay=W-w-24:24",
                    "-c:a", "copy", "-c:v", "libx264", "-preset", "veryfast", "-crf", "22",
                    out.absolutePath
                )
            }
            "vid_join", "aud_join" -> {
                if (inputFiles.size < 2) return ToolRunResult(false, "Select at least 2 clips to join")
                val isVideo = tool.id.startsWith("vid_")
                val ext = if (isVideo) "mp4" else "m4a"
                val out = uniqueOut("${stem}_joined.$ext")
                val listFile = File.createTempFile("rf_concat_", ".txt")
                listFile.writeText(inputFiles.joinToString("\n") { "file '${it.absolutePath.replace("'", "'\\''")}'" })
                return runAndCleanup(out, listOf("-y", "-f", "concat", "-safe", "0", "-i", listFile.absolutePath, "-c", "copy", out.absolutePath), first, listFile)
            }
            "aud_convert" -> {
                val fmt = paramText.trim().lowercase(Locale.US).removePrefix(".")
                    .takeIf { it in setOf("mp3", "m4a", "wav", "flac", "ogg") } ?: "mp3"
                val out = uniqueOut("${stem}_converted.$fmt")
                out to buildAudioConvertArgs(first.absolutePath, out.absolutePath, fmt)
            }
            else -> return ToolRunResult(
                false,
                tool.engineNote.ifBlank { "This FFmpeg operation is not configured yet." }
            )
        }

        return runAndCleanup(pair.first, pair.second, first, tempFile = null)
    }

    private fun runAndCleanup(
        out: File,
        args: List<String>,
        original: File,
        tempFile: File?
    ): ToolRunResult {
        return try {
            val session = FFmpegKit.executeWithArguments(args.toTypedArray())
            val rc = session.returnCode
            if (ReturnCode.isSuccess(rc) && out.exists() && out.length() > 0L) {
                val orig = ToolboxEngine.formatBytesReadable(original.length())
                val next = ToolboxEngine.formatBytesReadable(out.length())
                ToolRunResult(
                    success = true,
                    message = "Done: $orig → $next",
                    outputFile = out,
                    textReport = "Original: $orig\nOutput:   $next\nSaved to: Downloads/RustyFiles_Tools/${out.name}"
                )
            } else {
                val tail = session.allLogsAsString?.takeLast(400)?.trim().orEmpty()
                ToolRunResult(
                    success = false,
                    message = "FFmpeg failed (code ${rc?.value ?: -1})",
                    textReport = tail.ifBlank { null }
                )
            }
        } catch (e: Exception) {
            ToolRunResult(false, e.message ?: "FFmpeg execution failed")
        } finally {
            try {
                tempFile?.delete()
            } catch (_: Exception) {
            }
        }
    }
}
