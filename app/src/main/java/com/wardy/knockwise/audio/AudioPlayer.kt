package com.wardy.knockwise.audio

import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class AudioPlayer {
    private var player: MediaPlayer? = null
    private val _playing = MutableStateFlow<File?>(null)
    /** The file currently playing, or null. */
    val nowPlaying: StateFlow<File?> = _playing
    val isPlaying: Boolean get() = _playing.value != null

    fun play(file: File) = playSequence(listOf(file))

    /** Plays the files one after another (used by Compare's "Play A then B"). */
    fun playSequence(files: List<File>) {
        stop()
        val first = files.firstOrNull { it.exists() } ?: return
        val rest = files.dropWhile { it != first }.drop(1)
        player = MediaPlayer().apply {
            setDataSource(first.absolutePath)
            setOnCompletionListener {
                if (rest.isNotEmpty()) playSequence(rest) else stop()
            }
            setOnErrorListener { _, _, _ -> stop(); true }
            prepare()
            start()
        }
        _playing.value = first
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        _playing.value = null
    }
}
