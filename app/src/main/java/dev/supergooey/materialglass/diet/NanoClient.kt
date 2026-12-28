package dev.supergooey.materialglass.diet

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * On-device Gemini Nano client via Android AICore & ML Kit GenAI Prompt API.
 * Uses the device NPU (e.g. Pixel 10 Pro) for fast, private, offline coaching.
 */
object NanoClient {
    enum class Availability(val label: String) {
        Available("Ready on-device"),
        Downloadable("Available to download"),
        Downloading("Downloading…"),
        Unavailable("Not available on this device"),
    }

    suspend fun status(): Availability = withContext(Dispatchers.IO) {
        val model = runCatching { Generation.getClient() }.getOrNull() ?: return@withContext Availability.Unavailable
        try {
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> Availability.Available
                FeatureStatus.DOWNLOADABLE -> Availability.Downloadable
                FeatureStatus.DOWNLOADING -> Availability.Downloading
                else -> Availability.Unavailable
            }
        } catch (_: Throwable) {
            Availability.Unavailable
        } finally {
            runCatching { model.close() }
        }
    }

    suspend fun download(onProgress: (String) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val model = runCatching { Generation.getClient() }.getOrNull() ?: return@withContext false
        var ok = false
        try {
            model.download().collect { state ->
                when (state) {
                    is DownloadStatus.DownloadStarted -> onProgress("Starting download…")
                    is DownloadStatus.DownloadProgress -> {
                        val mb = state.totalBytesDownloaded / (1024 * 1024)
                        onProgress("Downloading… $mb MB")
                    }
                    is DownloadStatus.DownloadCompleted -> {
                        ok = true
                        onProgress("Ready on-device")
                    }
                    is DownloadStatus.DownloadFailed -> {
                        onProgress("Download failed: ${state.e.message ?: "unknown error"}")
                    }
                }
            }
        } catch (t: Throwable) {
            onProgress("Download failed: ${t.message ?: "unavailable"}")
        } finally {
            runCatching { model.close() }
        }
        ok
    }

    suspend fun chat(context: String, message: String, recentHistory: List<ChatMsg>): String = withContext(Dispatchers.IO) {
        val model = Generation.getClient()
        try {
            if (model.checkStatus() != FeatureStatus.AVAILABLE) {
                throw GeminiException("Gemini Nano isn't downloaded yet on this device.")
            }
            val historyText = recentHistory.takeLast(4).joinToString("\n") {
                (if (it.fromUser) "User: " else "Coach: ") + it.text.take(300)
            }
            val prompt = buildString {
                appendLine(GeminiClient.COACH_PROMPT)
                appendLine()
                appendLine(context)
                if (historyText.isNotBlank()) {
                    appendLine()
                    appendLine("RECENT CHAT:")
                    appendLine(historyText)
                }
                appendLine()
                appendLine("USER QUESTION: $message")
                appendLine("Answer concisely now:")
            }
            val response = model.generateContent(prompt)
            val text = response.candidates.firstOrNull()?.text?.trim().orEmpty()
            if (text.isBlank()) throw GeminiException("Gemini Nano returned an empty answer.")
            text
        } catch (e: GeminiException) {
            throw e
        } catch (t: Throwable) {
            throw GeminiException("Gemini Nano error: ${t.message ?: "unavailable"}")
        } finally {
            runCatching { model.close() }
        }
    }
}
