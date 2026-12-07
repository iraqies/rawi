package com.iraqies.rawi.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Decodes the audio track of any media file (mp4, ts, mkv, mp3, wav, ...) into
 * mono 16 kHz PCM using MediaExtractor + MediaCodec - no third-party media
 * library needed.
 */
class AudioDecoder(private val context: Context) {

    /**
     * @param onProgress receives the media position in milliseconds.
     * @param onPcm receives 16 kHz mono 16-bit PCM chunks.
     */
    suspend fun decode(
        uri: Uri,
        onProgress: suspend (positionMs: Long) -> Unit = {},
        onPcm: suspend (ShortArray) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)

            var trackIndex = -1
            var trackFormat: MediaFormat? = null
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    trackIndex = index
                    trackFormat = format
                    break
                }
            }
            val format = trackFormat
            require(trackIndex >= 0 && format != null) { "This file has no audio track." }

            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var converter: PcmConverter? = null

            while (!outputDone) {
                ensureActive()

                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inIndex >= 0) {
                        val inBuffer = decoder.getInputBuffer(inIndex)!!
                        val sampleSize = extractor.readSampleData(inBuffer, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                when (val outIndex = decoder.dequeueOutputBuffer(info, TIMEOUT_US)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFormat = decoder.outputFormat
                        val pcmEncoding = if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        } else {
                            AudioFormat.ENCODING_PCM_16BIT
                        }
                        converter = PcmConverter(
                            sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                            channels = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
                            isFloat = pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT,
                        )
                    }

                    MediaCodec.INFO_TRY_AGAIN_LATER,
                    MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED,
                    -> Unit

                    else -> if (outIndex >= 0) {
                        val outBuffer = decoder.getOutputBuffer(outIndex)!!
                        val pcmConverter = converter
                        if (info.size > 0 && pcmConverter != null) {
                            outBuffer.position(info.offset)
                            outBuffer.limit(info.offset + info.size)
                            val pcm = pcmConverter.convert(outBuffer)
                            if (pcm.isNotEmpty()) onPcm(pcm)
                            if (info.presentationTimeUs > 0) onProgress(info.presentationTimeUs / 1000)
                        }
                        decoder.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            codec?.release()
            extractor.release()
        }
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
    }
}
