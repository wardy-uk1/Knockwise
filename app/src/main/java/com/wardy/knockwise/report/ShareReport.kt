package com.wardy.knockwise.report

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.wardy.knockwise.audio.AudioDecoder
import com.wardy.knockwise.audio.Spectrogram
import com.wardy.knockwise.data.RecordingItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Builds the share files (PDF, clip, spectrogram) and opens Android's share sheet. */
class ShareReport(private val context: Context) {
    private val authority = context.packageName + ".files"

    /** Shares PDF, clip and spectrogram; if anything goes wrong building them, shares the text instead. */
    suspend fun shareFull(item: RecordingItem) {
        val uris = runCatching { buildFiles(item) }.getOrElse { if (it is kotlinx.coroutines.CancellationException) throw it; emptyList() }
        startFull(item, uris)
    }

    private suspend fun buildFiles(item: RecordingItem): List<Uri> =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val base = "knockwise-${item.id}"
            val spectrogram = AudioDecoder.decodeMono16k(item.audioFile)
                ?.let { Spectrogram.compute(it) }
                ?.let { SpectrogramImage.render(it) }
            val files = mutableListOf<File>()
            runCatching { File(dir, "$base-report.pdf").also { ReportPdf.write(item, spectrogram, it) } }.getOrNull()?.let(files::add)
            if (item.audioFile.exists()) runCatching { item.audioFile.copyTo(File(dir, "$base-sound.aac"), overwrite = true) }.getOrNull()?.let(files::add)
            spectrogram?.let { bmp ->
                files += File(dir, "$base-spectrogram.png").also { f -> f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            }
            files.mapNotNull { runCatching { FileProvider.getUriForFile(context, authority, it) }.getOrNull() }
        }

    private fun startFull(item: RecordingItem, uris: List<Uri>) {
        val text = ReportText.build(item)
        val intent = if (uris.isEmpty()) textIntent(text) else Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(uris))
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, "Knockwise report: " + item.title)
            clipData = ClipData.newRawUri("", uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        start(intent)
    }

    companion object {
        /** Old share files are cleared when the app starts, not mid-share, so a slow target app can still read them. */
        fun clearOld(cacheDir: File) { File(cacheDir, "share").deleteRecursively() }
    }

    fun shareText(item: RecordingItem) = start(textIntent(ReportText.build(item)))

    private fun textIntent(text: String) = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }

    private fun start(intent: Intent) {
        context.startActivity(Intent.createChooser(intent, "Share report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
