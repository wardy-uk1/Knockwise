package com.wardy.knockwise.data

import java.io.File

/** Removes recordings left in the cache by a crash or by Android closing the app mid-recording. */
object TempCleaner {
    fun clean(cacheDir: File): Int =
        cacheDir.listFiles { f -> f.isFile && f.name.startsWith("recording-") && f.name.endsWith(".aac") }
            ?.count { it.delete() } ?: 0
}
