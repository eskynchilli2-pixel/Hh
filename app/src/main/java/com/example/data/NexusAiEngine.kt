package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AttachmentKind
import com.example.core.PendingAttachment
import com.example.core.VoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "NexusAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val TTS_PRIMARY_MODEL = "gemini-3.8-flash-tts"
private const val TTS_FALLBACK_MODEL = "gemini-3.8-flash-lite-tts"

data class SynthesizedAudio(
    val bytes: ByteArray,
    val mimeType: String,
    val modelUsed: String,
)

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class NexusAiEngine {

    private fun resolveThinkingLevel(engineModel: String, desired: String): ThinkingLevel {
        val parsed = when (desired) {
            "HIGH" -> ThinkingLevel.HIGH
            "MEDIUM" -> ThinkingLevel.MEDIUM
            "LOW" -> ThinkingLevel.LOW
            "MINIMAL" -> ThinkingLevel.MINIMAL
            else -> ThinkingLevel.LOW
        }
        // Prevent HTTP 400: gemini-4-hydrogen & gemini-3.8-flash reject MINIMAL.
        return if ((engineModel == "gemini-4-hydrogen" || engineModel == "gemini-3.8-flash") &&
            parsed == ThinkingLevel.MINIMAL
        ) {
            ThinkingLevel.LOW
        } else {
            parsed
        }
    }

    private fun createChatModel(
        engineModel: String,
        thinkingLevel: ThinkingLevel,
        systemInstructionText: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = engineModel,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        },
        systemInstruction = content { text(systemInstructionText) },
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun buildSystemPrompt(
        bot: BotPersona,
        modelOption: AiModelOption,
        language: String,
        humanTone: Boolean,
        webFocus: Boolean,
        deepThink: Boolean,
    ): String = buildString {
        appendLine(bot.systemPrompt)
        appendLine(modelOption.stylePrompt)
        appendLine(bot.tone.instruction)
        if (humanTone) {
            appendLine("Sound warm, authentic, and naturally conversational — like a perceptive human partner rather than a stiff template.")
        }
        if (language != "Auto") {
            appendLine("Always respond in $language unless the user explicitly asks you to switch languages.")
        }
        if (webFocus) {
            appendLine("The user enabled Web Focus mode. Carefully fact-check details against your knowledge, state clearly when live real-time browsing is unavailable, avoid fabricating URLs or citations, and give concrete ways to verify time-sensitive facts.")
        }
        if (deepThink) {
            appendLine("Deep Thinking mode is ON: break down complex questions logically, check edge cases carefully, and deliver a razor-sharp, structured answer.")
        }
        appendLine("CRITICAL ANTI-REPETITION RULE: Never repeat words, phrases, or sentences in a loop. Write cleanly once and finish concisely.")
    }

    private fun buildHistoryContents(messages: List<ChatMessage>): List<Content> {
        val recent = messages.filter { it.text.isNotBlank() }.takeLast(24)
        if (recent.isEmpty()) return emptyList()

        // Ensure history starts with a user turn and strictly alternates roles
        val merged = mutableListOf<Pair<String, StringBuilder>>()
        for (msg in recent) {
            val role = if (msg.role == "assistant") "model" else "user"
            val chunk = msg.text.trim().take(5000)
            if (chunk.isEmpty()) continue
            if (merged.isEmpty() && role == "model") continue
            val last = merged.lastOrNull()
            if (last != null && last.first == role) {
                last.second.append("\n\n").append(chunk)
            } else {
                merged.add(role to StringBuilder(chunk))
            }
        }
        return merged.map { (role, textBuilder) ->
            content(role) { text(textBuilder.toString().take(7000)) }
        }
    }

    private fun buildUserContent(
        userText: String,
        attachments: List<PendingAttachment>,
    ): Content = content("user") {
        attachments.forEach { att ->
            when (att.kind) {
                AttachmentKind.IMAGE -> {
                    att.previewBitmap?.let { image(it) }
                }
                AttachmentKind.VIDEO -> {
                    att.previewBitmap?.let { image(it) }
                    val sec = att.durationMs / 1000L
                    text("Attached video: ${att.displayName} (duration ~${sec}s). Analyze the key frame and help with the user's request.")
                }
                AttachmentKind.AUDIO -> {
                    val bytes = att.binaryBytes
                    if (bytes != null) {
                        inlineData(bytes, att.mimeType)
                    } else {
                        text("Attached audio file: ${att.displayName}")
                    }
                }
                AttachmentKind.DOCUMENT -> {
                    val snippet = att.textSnippet
                    if (!snippet.isNullOrBlank()) {
                        text("Attached document (${att.displayName}):\n$snippet")
                    } else if (att.binaryBytes != null) {
                        inlineData(att.binaryBytes, att.mimeType)
                    } else {
                        text("Attached file: ${att.displayName}")
                    }
                }
            }
        }
        val cleanPrompt = userText.trim().ifEmpty {
            when {
                attachments.any { it.kind == AttachmentKind.IMAGE } -> "Describe and analyze this image thoroughly."
                attachments.any { it.kind == AttachmentKind.VIDEO } -> "Analyze this video frame and explain what is happening."
                attachments.any { it.kind == AttachmentKind.AUDIO } -> "Transcribe and summarize this audio clip clearly."
                attachments.isNotEmpty() -> "Summarize and explain the key points from this attached document."
                else -> "Hello"
            }
        }
        text(cleanPrompt)
    }

    /**
     * Streams chat reply with split-timeout fallback and real-time anti-repetition protection.
     */
    suspend fun streamChatReply(
        history: List<ChatMessage>,
        userText: String,
        attachments: List<PendingAttachment>,
        bot: BotPersona,
        modelOption: AiModelOption,
        language: String,
        humanTone: Boolean,
        webFocus: Boolean,
        deepThink: Boolean,
        onPartialText: (String) -> Unit,
    ): String {
        val systemInstructionText = buildSystemPrompt(bot, modelOption, language, humanTone, webFocus, deepThink)
        val effectiveLevel = if (deepThink) {
            ThinkingLevel.HIGH
        } else {
            resolveThinkingLevel(modelOption.engineModel, modelOption.thinkingLevelName)
        }
        val effectiveEngine = if (deepThink) "gemini-4-hydrogen" else modelOption.engineModel
        val primary = createChatModel(effectiveEngine, effectiveLevel, systemInstructionText)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstructionText)
        val formattedHistory = buildHistoryContents(history)
        val userContent = buildUserContent(userText, attachments)

        val fullText = runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = formattedHistory)
            val builder = StringBuilder()
            var repeatStrikes = 0
            var lastChunk = ""
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    // Guard against stuck repetition loops in streaming output
                    val trimmed = delta.trim()
                    if (trimmed.length >= 20 && trimmed == lastChunk) {
                        repeatStrikes++
                        if (repeatStrikes >= 2) return@collect
                    } else {
                        repeatStrikes = 0
                        lastChunk = trimmed
                    }
                    builder.append(delta)
                    onPartialText(collapseRepeatedTail(builder.toString()))
                }
            }
            collapseRepeatedTail(builder.toString()).trim()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("The model returned an empty response. Please try again.")
        }
        return fullText
    }

    /**
     * Generates a real image via Firebase AI Logic (gemini-nano-banana-2.1).
     * Never returns fake placeholder images on error.
     */
    suspend fun generateImage(
        prompt: String,
        aspectRatioLabel: String,
        resolutionLabel: String,
        referenceBitmap: Bitmap? = null,
    ): Bitmap {
        val aspectRatio = when (aspectRatioLabel) {
            "2:3" -> AspectRatio.PORTRAIT_2x3
            "3:2" -> AspectRatio.LANDSCAPE_3x2
            "3:4" -> AspectRatio.PORTRAIT_3x4
            "4:3" -> AspectRatio.LANDSCAPE_4x3
            "9:16" -> AspectRatio.PORTRAIT_9x16
            "16:9" -> AspectRatio.LANDSCAPE_16x9
            "21:9" -> AspectRatio.LANDSCAPE_21x9
            else -> AspectRatio.SQUARE_1x1
        }
        val imageSize = when (resolutionLabel) {
            "4K" -> ImageSize.SIZE_4K
            "2K" -> ImageSize.SIZE_2K
            else -> ImageSize.SIZE_1K
        }

        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(aspectRatio)
                .setImageSize(imageSize)
                .build()
        }

        val model = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = config,
        )

        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            if (referenceBitmap != null) {
                model.generateContent(
                    content {
                        image(referenceBitmap)
                        text(prompt)
                    }
                )
            } else {
                model.generateContent(prompt)
            }
        }

        val imagePart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<ImagePart>()
            ?.firstOrNull()

        return imagePart?.image
            ?: throw IllegalStateException("No image was returned by the model. Try adjusting your prompt.")
    }

    /**
     * Generates structured Video Storyboard / Director's Script (16:9 or 9:16),
     * optionally analyzing a reference image.
     */
    suspend fun generateVideoStoryboard(
        concept: String,
        aspectRatio: String,
        durationLabel: String,
        referenceBitmap: Bitmap? = null,
    ): String {
        val sys = "You are a film director and cinematographer. Output a vivid, production-ready shot-by-shot video storyboard formatted cleanly in Markdown with Timecodes, Camera Movement, Visual Framing ($aspectRatio), Lighting, Audio/SFX Cues, and a ready-to-use Video Generation Prompt."
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)
        val promptContent = content("user") {
            referenceBitmap?.let { image(it) }
            text("Create a $durationLabel cinematic video storyboard in $aspectRatio aspect ratio for this concept: $concept")
        }
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                chunk.text?.let { buf.append(it) }
            }
            buf.toString().trim()
        }.ifBlank { throw IllegalStateException("Storyboard generation returned empty text.") }
    }

    /**
     * Generates a complete song blueprint: mood, BPM, key, chord progression, arrangement, and lyrics.
     */
    suspend fun generateMusicSheet(
        concept: String,
        genre: String,
        mood: String,
    ): String {
        val sys = "You are an award-winning music producer and songwriter. Produce a richly structured song blueprint in Markdown: Title, Genre & Sub-style, Tempo (BPM) & Musical Key, Core Chord Progression, Instrumentation/Mix Notes, Arrangement Timeline, and original Lyrics (Verse, Chorus, Bridge)."
        val primary = createChatModel("gemini-3.8-flash", ThinkingLevel.LOW, sys)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream("Genre: $genre | Mood: $mood\nConcept: $concept").collect { chunk ->
                chunk.text?.let { buf.append(it) }
            }
            buf.toString().trim()
        }.ifBlank { throw IllegalStateException("Music blueprint returned empty text.") }
    }

    /**
     * Transcribes and summarizes an uploaded audio file via Firebase AI Logic multimodal input.
     */
    suspend fun transcribeAudio(attachment: PendingAttachment): String {
        val bytes = attachment.binaryBytes
            ?: throw IllegalArgumentException("Audio clip data could not be loaded.")
        val sys = "You are an accurate audio transcription specialist. Provide (1) a clean verbatim Transcript, (2) a concise 3-bullet Summary, and (3) Action Items or Key Takeaways. Avoid repetition."
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, sys)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)
        val audioContent = content("user") {
            inlineData(bytes, attachment.mimeType)
            text("Transcribe and summarize this audio file (${attachment.displayName}).")
        }
        return runWithFallback(primary, fallback) { model ->
            val buf = StringBuilder()
            model.generateContentStream(audioContent).collect { chunk ->
                chunk.text?.let { buf.append(it) }
            }
            buf.toString().trim()
        }.ifBlank { throw IllegalStateException("Audio transcription returned empty text.") }
    }

    /**
     * Summarizes or refines a live microphone transcript.
     */
    suspend fun summarizeTranscript(rawTranscript: String): String {
        val sys = "Clean up and summarize this spoken transcript into (1) Polished Transcript, (2) Key Points, and (3) Next Steps."
        val primary = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, sys)
        return withTimeout(PRIMARY_TIMEOUT_MS) {
            val buf = StringBuilder()
            primary.generateContentStream(rawTranscript).collect { chunk ->
                chunk.text?.let { buf.append(it) }
            }
            buf.toString().trim()
        }.ifBlank { rawTranscript }
    }

    /**
     * Synthesizes natural expressive studio speech using Gemini 3.8 Flash TTS
     * (with automatic failover to Gemini 3.8 Flash-Lite TTS) and the selected prebuilt voice.
     */
    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeSpeech(
        text: String,
        voice: VoiceProfile,
        languageTag: String? = null,
    ): SynthesizedAudio {
        val voiceObj = Voice(voiceName = voice.geminiVoiceName)
        val config = if (!languageTag.isNullOrBlank()) {
            SpeechConfig(voice = voiceObj, languageCode = languageTag)
        } else {
            SpeechConfig(voice = voiceObj)
        }
        val genConfig = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = config
        }

        val primary = Firebase.ai.generativeModel(
            modelName = TTS_PRIMARY_MODEL,
            generationConfig = genConfig,
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = TTS_FALLBACK_MODEL,
            generationConfig = genConfig,
        )

        var usedModel = TTS_PRIMARY_MODEL
        val response = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                primary.generateContent(text)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "$TTS_PRIMARY_MODEL timed out; falling back to $TTS_FALLBACK_MODEL", e)
            usedModel = TTS_FALLBACK_MODEL
            withTimeout(FALLBACK_TIMEOUT_MS) { fallback.generateContent(text) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "TTS request failed on $TTS_PRIMARY_MODEL for voice=${voice.geminiVoiceName}", e)
                throw e
            }
            Log.w(TAG, "$TTS_PRIMARY_MODEL hit transient error; falling back to $TTS_FALLBACK_MODEL", e)
            usedModel = TTS_FALLBACK_MODEL
            withTimeout(FALLBACK_TIMEOUT_MS) { fallback.generateContent(text) }
        }

        val audioPart = response.candidates.firstOrNull()
            ?.content?.parts?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull { it.mimeType.startsWith("audio/") || it.inlineData.size > 44 }
            ?: throw IllegalStateException("Voice service returned no audio data for ${voice.name}.")

        if (audioPart.inlineData.size <= 44) {
            throw IllegalStateException("Voice service returned empty audio for ${voice.name}.")
        }
        return SynthesizedAudio(
            bytes = audioPart.inlineData,
            mimeType = audioPart.mimeType.ifBlank { "audio/wav" },
            modelUsed = usedModel,
        )
    }

    private fun collapseRepeatedTail(input: String): String {
        if (input.length < 120) return input
        val sentences = input.split(Regex("(?<=[.!?\\n])\\s+"))
        if (sentences.size < 4) return input
        val out = mutableListOf<String>()
        var consecutiveDupes = 0
        var prev = ""
        for (s in sentences) {
            val key = s.trim().lowercase()
            if (key.length >= 25 && key == prev) {
                consecutiveDupes++
                if (consecutiveDupes >= 1) continue
            } else {
                consecutiveDupes = 0
                prev = key
            }
            out.add(s)
        }
        return out.joinToString(" ")
    }
}
