package dev.supergooey.materialglass.diet

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * On-device Gemini Nano client via Android AICore & ML Kit GenAI Prompt API.
 * Uses the device NPU (e.g. Pixel 10 Pro) for fast, private, offline coaching.
 */
object NanoClient {
    enum class Availability(val label: String) {
        Available("Cihazda hazır"),
        Downloadable("İndirilebilir"),
        Downloading("İndiriliyor…"),
        Unavailable("Bu cihazda kullanılamıyor"),
    }

    private fun describeError(t: Throwable): String {
        val name = t::class.java.simpleName
        val msg = t.message?.takeIf { it.isNotBlank() }
        val cause = t.cause?.message?.takeIf { it.isNotBlank() }
        return buildString {
            append(name)
            if (msg != null) append(": ").append(msg)
            if (cause != null && cause != msg) append(" (").append(cause).append(")")
        }
    }

    suspend fun status(): Availability = withContext(Dispatchers.IO) {
        var model: GenerativeModel? = null
        try {
            model = Generation.getClient()
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> Availability.Available
                FeatureStatus.DOWNLOADABLE -> Availability.Downloadable
                FeatureStatus.DOWNLOADING -> Availability.Downloading
                else -> Availability.Unavailable
            }
        } catch (_: Throwable) {
            Availability.Unavailable
        } finally {
            runCatching { model?.close() }
        }
    }

    suspend fun statusDetailed(): Pair<Availability, String?> = withContext(Dispatchers.IO) {
        var model: GenerativeModel? = null
        try {
            model = Generation.getClient()
            val avail = when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> Availability.Available
                FeatureStatus.DOWNLOADABLE -> Availability.Downloadable
                FeatureStatus.DOWNLOADING -> Availability.Downloading
                else -> Availability.Unavailable
            }
            avail to null
        } catch (t: Throwable) {
            Availability.Unavailable to describeError(t)
        } finally {
            runCatching { model?.close() }
        }
    }

    suspend fun download(onProgress: (String) -> Unit): Boolean = withContext(Dispatchers.IO) {
        var model: GenerativeModel? = null
        var ok = false
        try {
            model = Generation.getClient()
            model.download().collect { state ->
                when (state) {
                    is DownloadStatus.DownloadStarted -> onProgress("İndirme başlatılıyor…")
                    is DownloadStatus.DownloadProgress -> {
                        val mb = state.totalBytesDownloaded / (1024 * 1024)
                        onProgress("İndiriliyor… $mb MB")
                    }
                    is DownloadStatus.DownloadCompleted -> {
                        ok = true
                        onProgress("Cihazda hazır")
                    }
                    is DownloadStatus.DownloadFailed -> {
                        onProgress("İndirme başarısız: ${describeError(state.e)}")
                    }
                }
            }
        } catch (t: Throwable) {
            onProgress("İndirme başarısız: ${describeError(t)}")
        } finally {
            runCatching { model?.close() }
        }
        ok
    }

    suspend fun chat(context: String, message: String, recentHistory: List<ChatMsg>): String = withContext(Dispatchers.IO) {
        var model: GenerativeModel? = null
        try {
            model = Generation.getClient()
            val st = model.checkStatus()
            if (st != FeatureStatus.AVAILABLE) {
                val hint = when (st) {
                    FeatureStatus.DOWNLOADABLE -> "Gemini Nano indirilebilir — Hedefler → Gemini AI bölümünden İndir'e dokun."
                    FeatureStatus.DOWNLOADING -> "Gemini Nano hâlâ indiriliyor. Birazdan tekrar dene."
                    else -> "Gemini Nano bu cihazda kullanılamıyor (durum $st). Play Store'dan Android AICore güncellemelerini kontrol et."
                }
                throw GeminiException(hint)
            }
            val historyText = recentHistory.takeLast(4).joinToString("\n") {
                (if (it.fromUser) "Kullanıcı: " else "Koç: ") + it.text.take(300)
            }
            val prompt = buildString {
                appendLine(GeminiClient.COACH_PROMPT)
                appendLine()
                appendLine(context)
                if (historyText.isNotBlank()) {
                    appendLine()
                    appendLine("SON SOHBET:")
                    appendLine(historyText)
                }
                appendLine()
                appendLine("KULLANICI SORUSU: $message")
                appendLine("Şimdi kısa ve Türkçe yanıtla:")
            }
            val response = model.generateContent(prompt)
            val text = response.candidates.firstOrNull()?.text?.trim().orEmpty()
            if (text.isBlank()) throw GeminiException("Gemini Nano boş yanıt döndürdü.")
            text
        } catch (e: GeminiException) {
            throw e
        } catch (t: Throwable) {
            throw GeminiException("Gemini Nano hatası (${describeError(t)})")
        } finally {
            runCatching { model?.close() }
        }
    }
}
