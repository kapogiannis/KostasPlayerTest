package com.example.kostasplayer

import android.app.Activity
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var playerView: PlayerView
    private lateinit var timeText: TextView

    // frame duration in ms (default to 33ms ~ 30fps)
    private var frameDurationMs: Long = 33L

    private val pickVideo =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data: Intent? = result.data
                val uri: Uri? = data?.data
                if (uri != null) {
                    playUri(uri)
                    determineFrameDuration(uri)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerView = findViewById(R.id.playerView)
        timeText = findViewById(R.id.timeText)

        player = ExoPlayer.Builder(this).build()
        playerView.player = player

        val openBtn: Button = findViewById(R.id.openButton)
        val playPauseBtn: Button = findViewById(R.id.playPauseButton)
        val nextBtn: Button = findViewById(R.id.nextFrameButton)
        val prevBtn: Button = findViewById(R.id.prevFrameButton)

        openBtn.setOnClickListener {
            openFilePicker()
        }

        playPauseBtn.setOnClickListener {
            if (player.isPlaying) player.pause() else player.play()
        }

        nextBtn.setOnClickListener {
            stepFrame(+1)
        }

        prevBtn.setOnClickListener {
            stepFrame(-1)
        }

        // update time display periodically
        lifecycleScope.launch {
            while (true) {
                if (::player.isInitialized && player.playbackState != ExoPlayer.STATE_IDLE) {
                    val pos = player.currentPosition
                    timeText.text = formatTime(pos)
                }
                // small delay to avoid hammering (update ~10 times/sec)
                kotlinx.coroutines.delay(100)
            }
        }
    }

    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
        }
        pickVideo.launch(intent)
    }

    private fun playUri(uri: Uri) {
        val mediaItem = MediaItem.fromUri(uri)
        player.setMediaItem(mediaItem)
        player.prepare()
        player.play()
    }

    private fun stepFrame(direction: Int) {
        // Pause to make frame stepping exact
        player.pause()
        val current = player.currentPosition
        var next = current + direction * frameDurationMs
        if (next < 0) next = 0
        val duration = player.duration
        if (duration != ExoPlayer.TIME_UNSET && next > duration) next = duration
        player.seekTo(next)
    }

    private fun determineFrameDuration(uri: Uri) {
        // Try to extract frame rate using MediaMetadataRetriever on background thread
        lifecycleScope.launch {
            val fps = withContext(Dispatchers.IO) {
                val retriever = MediaMetadataRetriever()
                try {
                    // setDataSource works with content URIs on API 29+ when opened with ContentResolver
                    contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        retriever.setDataSource(pfd.fileDescriptor)
                    }
                    // Try common metadata keys (may return null)
                    val rate1 = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                    val rate2 = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                    val rate3 = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    // Prefer rate1 if numeric
                    val parsed = rate1?.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        parsed
                    } else {
                        // Fallback: if duration and frame count available compute fps (frame count/duration)
                        val frameCount = rate2?.toDoubleOrNull()
                        val durationMs = rate3?.toDoubleOrNull()
                        if (frameCount != null && durationMs != null && durationMs > 0) {
                            frameCount / (durationMs / 1000.0)
                        } else null
                    }
                } catch (e: Exception) {
                    null
                } finally {
                    retriever.release()
                }
            }

            if (fps != null && fps.isFinite() && fps > 1.0) {
                frameDurationMs = (1000.0 / fps).toLong()
            } else {
                // default to 30fps (33ms)
                frameDurationMs = 33L
            }
        }
    }

    private fun formatTime(ms: Long): String {
        val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        val millis = ms % 1000
        return String.format("%02d:%02d.%03d", minutes, seconds, millis)
    }

    override fun onDestroy() {
        super.onDestroy()
        player.release()
    }
}
