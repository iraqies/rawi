package com.iraqies.rawi.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/**
 * Unpacks the bundled French Vosk model (assets/model-fr.zip) into the app's
 * files directory on first launch. The model is ~42 MB and only unpacked once.
 */
object ModelInstaller {
    private const val ASSET_NAME = "model-fr.zip"
    private const val MARKER = ".ready"

    fun targetDir(context: Context): File = File(context.filesDir, "vosk/fr")

    fun isInstalled(context: Context): Boolean = File(targetDir(context), MARKER).isFile

    suspend fun install(context: Context, onProgress: (Float) -> Unit = {}): File =
        withContext(Dispatchers.IO) {
            val dir = targetDir(context)
            if (isInstalled(context)) return@withContext dir

            if (dir.exists()) dir.deleteRecursively()
            dir.mkdirs()

            val totalEntries = context.assets.open(ASSET_NAME).use { countZipEntries(it) }
            var processed = 0

            context.assets.open(ASSET_NAME).use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        val relative = entry.name.substringAfter('/', missingDelimiterValue = "")
                        if (!entry.isDirectory && relative.isNotEmpty()) {
                            val outFile = File(dir, relative)
                            if (!outFile.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
                                throw SecurityException("Unsafe path in model archive: $relative")
                            }
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { output -> zip.copyTo(output) }
                        }
                        zip.closeEntry()
                        processed++
                        onProgress(processed.toFloat() / totalEntries.coerceAtLeast(1))
                        entry = zip.nextEntry
                    }
                }
            }

            File(dir, MARKER).writeText("ok")
            dir
        }

    private fun countZipEntries(input: java.io.InputStream): Int {
        var count = 0
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                zip.nextEntry ?: break
                count++
                zip.closeEntry()
            }
        }
        return count
    }
}
