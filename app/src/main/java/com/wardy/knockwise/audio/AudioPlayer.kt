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

    /** Returns false if the clip couldn't be played (missing or damaged file). */
    fun play(file: File): Boolean = playSequence(listOf(file))

    /** Plays the files one after another (used by Compare's "Play A then B"). */
    fun playSequence(files: List<File>): Boolean {
        stop()
        val first = files.firstOrNull { it.exists() && it.length() > 0 } ?: return false
        val rest = files.dropWhile { it != first }.drop(1)
        val mp = MediaPlayer()
        try {
            mp.setDataSource(first.absolutePath)
            mp.setOnCompletionListener { if (rest.isEmpty() || !playSequence(rest)) stop() }
            mp.setOnErrorListener { _, _, _ -> stop(); true }
            mp.prepare()
            mp.start()
        } catch (e: Exception) {
            mp.release()
            return if (rest.isNotEmpty()) playSequence(rest) else false
        }
        player = mp
        _playing.value = first
        return true
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        _playing.value = null
    }
}
