package com.wardy.knockwise.audio

import android.content.Context
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

interface AudioRecorderApi {
    val level: StateFlow<Float>
    val elapsedMs: StateFlow<Long>
    fun start(out: File)
    /** Stops and returns the recorded duration in ms (0 if the recording failed). */
    fun stop(): Long
    fun cancel()
}

class AudioRecorder(private val context: Context) : AudioRecorderApi {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var recorder: MediaRecorder? = null
    private var poll: Job? = null
    private var startedAt = 0L
    private var out: File? = null

    override val level = MutableStateFlow(0f)
    override val elapsedMs = MutableStateFlow(0L)

    override fun start(out: File) {
        cancel()
        this.out = out
        val r = try {
            open(out, bestSource())
        } catch (e: Exception) {
            // Some phones advertise UNPROCESSED but fail to start with it; fall back to the plain mic.
            open(out, MediaRecorder.AudioSource.MIC)
        }
        recorder = r
        startedAt = SystemClock.elapsedRealtime()
        elapsedMs.value = 0
        poll = scope.launch {
            while (isActive) {
                elapsedMs.value = SystemClock.elapsedRealtime() - startedAt
                level.value = RecordingRules.normaliseLevel(runCatching { r.maxAmplitude }.getOrDefault(0))
                delay(50)
            }
        }
    }

    override fun stop(): Long {
        val r = recorder ?: return 0
        val duration = SystemClock.elapsedRealtime() - startedAt
        poll?.cancel()
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        recorder = null
        level.value = 0f
        return if (ok) duration else 0
    }

    override fun cancel() {
        poll?.cancel()
        recorder?.let { runCatching { it.stop() }; it.release() }
        recorder = null
        level.value = 0f
    }

    /** Builds and starts a recorder; releases it before rethrowing if anything fails. */
    private fun open(out: File, source: Int): MediaRecorder {
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            r.setAudioSource(source)
            r.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioChannels(1)
            r.setAudioSamplingRate(44_100)
            r.setAudioEncodingBitRate(128_000)
            r.setOutputFile(out.absolutePath)
            r.prepare()
            r.start()
            return r
        } catch (e: Exception) {
            r.release()
            throw e
        }
    }

    private fun bestSource(): Int {
        val am = context.getSystemService(AudioManager::class.java)
        val unprocessed = am?.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"
        return if (unprocessed) MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.MIC
    }
}
