package com.dubdev.ahln.video

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.core.view.doOnAttach
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(UnstableApi::class)
class ExoPlayerFrameExtractor(
    private val context: Context,
    private val intervalMs: Long = 100L,
    val playerView: PlayerView
) {
    private var player: ExoPlayer? = null
    private var frameJob: Job? = null
    private var extractorJob: Job? = null

    interface ExoFrameCallback {
        fun onFrameReady(frame: String?)
        fun onError(error: String)
        fun onPlayerReady()
    }

    fun startFrameExtraction(rtspUrl: String, callback: ExoFrameCallback) {
        // Create hidden PlayerView
        Log.d(TAG, "startFrameExtraction: calling")
        // Initialize ExoPlayer
        extractorJob= CoroutineScope(Dispatchers.Main).launch {
            player = ExoPlayer.Builder(context).build().also { exoPlayer ->

                exoPlayer.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) {
                            Log.d(TAG, "ExoPlayer ready")
                            callback.onPlayerReady()
                            startFrameCapture(callback)
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        callback.onError("ExoPlayer error: ${error.message}")
                        stopFrameExtraction()
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        Log.d(TAG, "Video size: ${videoSize.width}x${videoSize.height}")
                    }
                })

                // Set up RTSP media source
                val mediaSource: MediaSource = RtspMediaSource.Factory()
                    .createMediaSource(MediaItem.fromUri(rtspUrl.toUri()))

                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
            playerView.doOnAttach {
                playerView?.player = player
            }
        }

    }

    private fun startFrameCapture(callback: ExoFrameCallback) {
        Log.d(TAG, "startFrameCapture: calling")
        frameJob = CoroutineScope(Dispatchers.Default).launch {
            while (isActive) {
                val bitmap = withContext(Dispatchers.Main) {
                    val textureView = playerView?.videoSurfaceView as? TextureView
                    textureView?.bitmap
                }

                bitmap?.let {
                    val frame = compressAndEncodeFrame(it)
                    callback.onFrameReady(frame)
                }
                delay(intervalMs)
            }
        }
    }

    fun stopFrameExtraction() {
        if (player!=null){
            Log.d(TAG, "stopFrameExtraction: calling")
            extractorJob?.cancel()
            frameJob?.cancel()
            CoroutineScope(Dispatchers.Main).launch {
                player?.stop()
                player?.release()
                player = null
                playerView.player = null
            }
        }
    }

    private fun compressAndEncodeFrame(frame: Bitmap): String? {
        return try {
            val width = frame.width
            val height = frame.height

            // Scale down aggressively to reduce size
//            val scaleFactor = 0.7f
//            val scaledBitmap = frame.scale((width * scaleFactor).toInt(), (height * scaleFactor).toInt())

            // Compress the scaled bitmap to JPEG with low quality
            val quality = 40 // 0-100 (lower = smaller size)
            val finalStream = ByteArrayOutputStream()
            frame.compress(Bitmap.CompressFormat.JPEG, quality, finalStream)
            frame.recycle()

            val finalBytes = finalStream.toByteArray()

            // Log size in KB
//            val sizeInKb = finalBytes.size / 1024.0
//            Log.d("BitmapSize", "Final compressed size: %.2f KB".format(sizeInKb))

            // Encode to Base64
            Base64.encodeToString(finalBytes, Base64.NO_WRAP)

        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }


    companion object {
        private const val TAG = "ExoPlayerFrameExtractor"
    }
}
