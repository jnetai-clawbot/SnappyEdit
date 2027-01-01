package com.jnet.snappyedit.core

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ErrorCodes {
    const val APP_START = "SE-APP-0001"
    const val APP_CRASH = "SE-APP-0002"
    const val APP_UPDATE = "SE-APP-0003"

    const val IMG_LOAD = "SE-IMG-1000"
    const val IMG_FILTER = "SE-IMG-1001"
    const val IMG_EXPORT = "SE-IMG-1002"
    const val IMG_OOM = "SE-IMG-1003"

    const val STICKER_LOAD = "SE-STK-1100"

    const val VID_META = "SE-VID-2000"
    const val VID_PLAYBACK = "SE-VID-2001"
    const val VID_EXPORT = "SE-VID-2002"
    const val VID_EXPORT_CANCEL = "SE-VID-2003"
    const val VID_PICK = "SE-VID-2004"

    const val GIF_ENCODE = "SE-GIF-3000"
    const val GIF_LOAD = "SE-GIF-3001"
    const val MP4_SLIDESHOW = "SE-MP4-3100"

    const val PREF_LOAD = "SE-PRF-4000"
    const val PREF_SAVE = "SE-PRF-4001"

    const val UPDATE_CHECK = "SE-UPD-5000"

    const val STORE_SAVE = "SE-IO-6000"

    const val AUDIO_RECORD = "SE-AUD-8000"
    const val AUDIO_LOAD = "SE-AUD-8001"
    const val AUDIO_EXPORT = "SE-AUD-8002"

    const val UI_ACTION = "SE-UI-7000"
}

/**
 * Persistent diagnostics system for Snappy Edit.
 *
 * Every error has a stable code (see [ErrorCodes]), is written to logcat and to a persistent
 * rotating log file under filesDir/diag, and is kept in a ring buffer for the in-app Diagnostics
 * screen. Logs and error codes are intentionally never removed.
 */
object Diag {
    private const val LOG_TAG = "SnappyEdit"
    private const val MAX_FILE_BYTES = 300_000L
    private const val MAX_MEMORY_ENTRIES = 400

    private lateinit var appContext: Context
    private val entries = ArrayDeque<String>()
    private val lock = Any()
    private var crashHandlerInstalled = false

    val version = mutableIntStateOf(0)
    val initialized: Boolean
        get() = ::appContext.isInitialized

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        installCrashHandler()
        info(
            ErrorCodes.APP_START,
            "Diag",
            "Snappy Edit started on ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        )
    }

    private fun installCrashHandler() {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                error(
                    ErrorCodes.APP_CRASH,
                    "CrashHandler",
                    "Unhandled exception on thread '${thread.name}'. App is terminating.",
                    throwable
                )
            } catch (_: Throwable) {
            }
            if (previous != null && previous !is CrashHandler) {
                previous.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    private class CrashHandler(private val previous: Thread.UncaughtExceptionHandler?) :
        Thread.UncaughtExceptionHandler {
        override fun uncaughtException(t: Thread, e: Throwable) {
            try {
                error(ErrorCodes.APP_CRASH, "CrashHandler", "Unhandled exception on '${t.name}'", e)
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(t, e)
        }
    }

    fun logFile(): File {
        val dir = File(appContext.filesDir, "diag")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "snappy-edit.log")
    }

    fun info(code: String, tag: String, message: String) = write("INFO", code, tag, message, null)
    fun warn(code: String, tag: String, message: String, error: Throwable? = null) =
        write("WARN", code, tag, message, error)
    fun error(code: String, tag: String, message: String, error: Throwable? = null) =
        write("ERROR", code, tag, message, error)
    fun debug(code: String, tag: String, message: String) = write("DEBUG", code, tag, message, null)

    private fun write(
        level: String,
        code: String,
        tag: String,
        message: String,
        error: Throwable?
    ) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.append(timestamp).append(' ').append(level).append(" [").append(code).append("] [")
            .append(tag).append("] ").append(message)
        if (error != null) {
            sb.append('\n').append(Log.getStackTraceString(error).trimEnd())
        }
        val line = sb.toString()

        when (level) {
            "ERROR" -> Log.e("$LOG_TAG:$code", "$message (diagnostic code $code)", error)
            "WARN" -> Log.w("$LOG_TAG:$code", "$message (diagnostic code $code)", error)
            "DEBUG" -> Log.d("$LOG_TAG:$code", message)
            else -> Log.i("$LOG_TAG:$code", message)
        }

        synchronized(lock) {
            entries.addLast(line)
            while (entries.size > MAX_MEMORY_ENTRIES) entries.removeFirst()
            version.intValue = version.intValue + 1
            if (::appContext.isInitialized) {
                try {
                    val file = logFile()
                    if (file.exists() && file.length() > MAX_FILE_BYTES) {
                        val backup = File(file.parentFile, "snappy-edit.log.1")
                        if (backup.exists()) backup.delete()
                        file.renameTo(backup)
                    }
                    file.appendText(line + "\n")
                } catch (t: Throwable) {
                    Log.e(LOG_TAG, "Unable to write diagnostic log file", t)
                }
            }
        }
    }

    fun recentLogs(): List<String> = synchronized(lock) { entries.toList() }

    fun clearMemoryLogs() {
        synchronized(lock) {
            entries.clear()
            version.intValue = version.intValue + 1
        }
    }

    fun readLogFile(maxChars: Int = 40_000): String {
        return try {
            if (!::appContext.isInitialized) return ""
            val file = logFile()
            if (!file.exists()) return ""
            val text = file.readText()
            if (text.length > maxChars) text.takeLast(maxChars) else text
        } catch (t: Throwable) {
            "Unable to read diagnostic log file: ${t.message}"
        }
    }

    inline fun <T> guard(code: String, tag: String, fallback: T, block: () -> T): T {
        return try {
            block()
        } catch (t: Throwable) {
            error(code, tag, "Guard caught failure: ${t.message ?: t.javaClass.simpleName}", t)
            fallback
        }
    }
}
