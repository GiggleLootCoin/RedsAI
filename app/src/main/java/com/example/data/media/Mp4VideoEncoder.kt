package com.example.data.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import android.view.Surface
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File

private const val TAG = "Mp4VideoEncoder"
private const val CODEC_TIMEOUT_US = 10_000L

/**
 * Hardware/software H.264/AVC MP4 video encoder backed by Android MediaCodec + MediaMuxer.
 * Uses frame-accurate presentation timestamps via YUV420Flexible Image buffers with a
 * Surface input fallback, supporting 480p/720p/1080p, 12-60 fps, unlimited durations,
 * and zero watermarks.
 */
class Mp4VideoEncoder {

    suspend fun encodeFramesToMp4(
        outputFile: File,
        width: Int,
        height: Int,
        fps: Int,
        bitrateBps: Int,
        totalFrames: Int,
        drawFrame: (frameIndex: Int, canvas: Canvas) -> Unit,
        onProgress: (frameIndex: Int, totalFrames: Int) -> Unit,
    ) {
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val alignedWidth = ((width + 15) / 16) * 16
        val alignedHeight = ((height + 15) / 16) * 16
        val safeFps = fps.coerceIn(6, 60)
        val safeTotalFrames = totalFrames.coerceAtLeast(1)

        try {
            encodeWithYuvImage(
                outputFile = outputFile,
                width = alignedWidth,
                height = alignedHeight,
                fps = safeFps,
                bitrateBps = bitrateBps,
                totalFrames = safeTotalFrames,
                drawFrame = drawFrame,
                onProgress = onProgress,
            )
        } catch (yuvFailure: Exception) {
            Log.w(TAG, "YUV420Flexible encode unavailable, falling back to Surface encoder", yuvFailure)
            if (outputFile.exists()) outputFile.delete()
            encodeWithInputSurface(
                outputFile = outputFile,
                width = alignedWidth,
                height = alignedHeight,
                fps = safeFps,
                bitrateBps = bitrateBps,
                totalFrames = safeTotalFrames,
                drawFrame = drawFrame,
                onProgress = onProgress,
            )
        }
    }

    private suspend fun encodeWithYuvImage(
        outputFile: File,
        width: Int,
        height: Int,
        fps: Int,
        bitrateBps: Int,
        totalFrames: Int,
        drawFrame: (frameIndex: Int, canvas: Canvas) -> Unit,
        onProgress: (frameIndex: Int, totalFrames: Int) -> Unit,
    ) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var frameBitmap: Bitmap? = null

        try {
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frameBitmap)
            val argbPixels = IntArray(width * height)
            val bufferInfo = MediaCodec.BufferInfo()

            var inputDone = false
            var outputDone = false
            var frameIndex = 0

            while (!outputDone) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inIndex = encoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inIndex >= 0) {
                        val ptsUs = (frameIndex.toLong() * 1_000_000L) / fps.toLong()
                        if (frameIndex >= totalFrames) {
                            encoder.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            drawFrame(frameIndex, canvas)
                            frameBitmap.getPixels(argbPixels, 0, width, 0, 0, width, height)
                            val image = encoder.getInputImage(inIndex)
                                ?: error("Encoder returned null input Image for YUV420Flexible")
                            try {
                                fillYuvImageFromArgb(image, argbPixels, width, height)
                            } finally {
                                image.close()
                            }
                            val inputCapacity = encoder.getInputBuffer(inIndex)?.capacity()
                                ?: (width * height * 3 / 2)
                            encoder.queueInputBuffer(inIndex, 0, inputCapacity, ptsUs, 0)
                            frameIndex++
                            onProgress(frameIndex, totalFrames)
                        }
                    }
                }

                val outIndex = encoder.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    check(!muxerStarted) { "Output format changed twice" }
                    trackIndex = muxer.addTrack(encoder.outputFormat)
                    muxer.start()
                    muxerStarted = true
                } else if (outIndex >= 0) {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                        ?: error("Encoder outputBuffer $outIndex was null")
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                        bufferInfo.size = 0
                    }
                    if (bufferInfo.size != 0) {
                        check(muxerStarted) { "Muxer hasn't started" }
                        encodedData.position(bufferInfo.offset)
                        encodedData.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }
        } finally {
            try { frameBitmap?.recycle() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    private suspend fun encodeWithInputSurface(
        outputFile: File,
        width: Int,
        height: Int,
        fps: Int,
        bitrateBps: Int,
        totalFrames: Int,
        drawFrame: (frameIndex: Int, canvas: Canvas) -> Unit,
        onProgress: (frameIndex: Int, totalFrames: Int) -> Unit,
    ) {
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        var encoder: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        var frameBitmap: Bitmap? = null

        try {
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val offscreenCanvas = Canvas(frameBitmap)
            val bufferInfo = MediaCodec.BufferInfo()
            var emittedFrames = 0L

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outIndex = encoder.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                    if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) break
                    } else if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        check(!muxerStarted) { "Output format changed twice" }
                        trackIndex = muxer.addTrack(encoder.outputFormat)
                        muxer.start()
                        muxerStarted = true
                    } else if (outIndex >= 0) {
                        val encodedData = encoder.getOutputBuffer(outIndex)
                            ?: error("Encoder outputBuffer $outIndex was null")
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            bufferInfo.size = 0
                        }
                        if (bufferInfo.size != 0) {
                            check(muxerStarted) { "Muxer hasn't started" }
                            bufferInfo.presentationTimeUs = (emittedFrames * 1_000_000L) / fps.toLong()
                            emittedFrames++
                            encodedData.position(bufferInfo.offset)
                            encodedData.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }
            }

            for (frameIndex in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                drainEncoder(endOfStream = false)
                drawFrame(frameIndex, offscreenCanvas)
                val surfaceCanvas = inputSurface.lockCanvas(null)
                try {
                    surfaceCanvas.drawBitmap(frameBitmap, 0f, 0f, null)
                } finally {
                    inputSurface.unlockCanvasAndPost(surfaceCanvas)
                }
                onProgress(frameIndex + 1, totalFrames)
            }
            drainEncoder(endOfStream = true)
        } finally {
            try { frameBitmap?.recycle() } catch (_: Exception) {}
            try { inputSurface?.release() } catch (_: Exception) {}
            try { encoder?.stop() } catch (_: Exception) {}
            try { encoder?.release() } catch (_: Exception) {}
            try { if (muxerStarted) muxer?.stop() } catch (_: Exception) {}
            try { muxer?.release() } catch (_: Exception) {}
        }
    }

    private fun fillYuvImageFromArgb(
        image: Image,
        argb: IntArray,
        width: Int,
        height: Int,
    ) {
        val planes = image.planes
        val yPlane = planes[0]
        val uPlane = planes[1]
        val vPlane = planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride

        for (y in 0 until height) {
            val yRowOffset = y * yRowStride
            val uvRow = y shr 1
            val uRowOffset = uvRow * uRowStride
            val vRowOffset = uvRow * vRowStride

            for (x in 0 until width) {
                val c = argb[y * width + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val luma = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                yBuf.put(yRowOffset + x * yPixStride, luma.toByte())

                if ((y and 1) == 0 && (x and 1) == 0) {
                    val uvCol = x shr 1
                    val uVal = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val vVal = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    uBuf.put(uRowOffset + uvCol * uPixStride, uVal.toByte())
                    vBuf.put(vRowOffset + uvCol * vPixStride, vVal.toByte())
                }
            }
        }
    }
}
