package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val WEEKLY_CREDIT_ALLOWANCE = 10_000
const val WEEK_DURATION_MS = 7L * 24L * 60L * 60L * 1000L

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val weeklyCreditsRemaining: Long = WEEKLY_CREDIT_ALLOWANCE.toLong(),
    val weeklyCreditsLimit: Long = WEEKLY_CREDIT_ALLOWANCE.toLong(),
    val weekResetEpochMs: Long = 0L,
    val defaultModelId: String = "nexus_general",
    val defaultLanguage: String = "Auto",
    val darkModeEnabled: Boolean = true,
    val humanToneEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val botId: String = "nexus_default",
    val botName: String = "Kairo",
    val modelId: String = "nexus_general",
    val lastPreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val modelLabel: String = "",
    val thoughtSummary: String? = null,
    val attachmentSummary: String? = null,
    val creditsCost: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomBot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val tagline: String = "",
    val systemPrompt: String = "",
    val defaultModelId: String = "nexus_general",
    val tone: String = "warm",
    val accentKey: String = "cyan",
    val iconKey: String = "spark",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudioCreation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = "image",
    val prompt: String = "",
    val resultSummary: String = "",
    val aspectRatio: String? = null,
    val resolution: String? = null,
    val localFilePath: String? = null,
    val creditsCost: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class BotTone(val wireValue: String, val label: String, val instruction: String) {
    WARM("warm", "Warm & Human", "Speak warmly, naturally, and empathetically like a thoughtful human companion while remaining deeply insightful."),
    BALANCED("balanced", "Balanced", "Maintain a clear, articulate, friendly, and well-structured conversational tone."),
    CONCISE("concise", "Concise", "Be direct, sharp, and economical with words. Lead with the answer and avoid filler."),
    ACADEMIC("academic", "Scholarly", "Adopt a rigorous, analytical, evidence-first tone with clear structure and nuanced reasoning.");

    companion object {
        fun fromWire(raw: String?): BotTone =
            entries.firstOrNull { it.wireValue == raw } ?: BALANCED
    }
}

data class AiModelOption(
    val id: String,
    val name: String,
    val badge: String,
    val subtitle: String,
    val engineModel: String,
    val thinkingLevelName: String, // "MINIMAL", "LOW", "MEDIUM", "HIGH"
    val creditCost: Int,
    val accentKey: String,
    val stylePrompt: String,
)

object ModelCatalog {
    val allModels: List<AiModelOption> = listOf(
        AiModelOption(
            id = "nexus_general",
            name = "Kairo Core",
            badge = "BALANCED",
            subtitle = "Everyday intelligence, multimodal vision & fast streaming",
            engineModel = "gemini-4-hydrogen",
            thinkingLevelName = "LOW",
            creditCost = 15,
            accentKey = "cyan",
            stylePrompt = "Deliver clear, helpful, well-organized answers combining deep comprehension with natural warmth.",
        ),
        AiModelOption(
            id = "nexus_flash",
            name = "Kairo Spark",
            badge = "INSTANT",
            subtitle = "Ultra-low latency replies for rapid back-and-forth",
            engineModel = "gemini-3.5-flash-lite",
            thinkingLevelName = "MINIMAL",
            creditCost = 5,
            accentKey = "emerald",
            stylePrompt = "Respond swiftly, clearly, and helpfully without unnecessary preamble.",
        ),
        AiModelOption(
            id = "nexus_reason",
            name = "Kairo Deep",
            badge = "REASONING",
            subtitle = "Extended multi-step logic, math, proofs & hard problems",
            engineModel = "gemini-4-hydrogen",
            thinkingLevelName = "HIGH",
            creditCost = 40,
            accentKey = "amber",
            stylePrompt = "Think carefully step by step. Verify assumptions, consider edge cases, and present crystal-clear conclusions.",
        ),
        AiModelOption(
            id = "nexus_creative",
            name = "Kairo Muse",
            badge = "EXPRESSIVE",
            subtitle = "Rich storytelling, dialogue, brainstorming & human nuance",
            engineModel = "gemini-3.8-flash",
            thinkingLevelName = "LOW",
            creditCost = 20,
            accentKey = "violet",
            stylePrompt = "Write vividly with original perspective, emotional intelligence, and engaging natural rhythm.",
        ),
        AiModelOption(
            id = "nexus_analyst",
            name = "Kairo Logic",
            badge = "CODE & DATA",
            subtitle = "Software architecture, debugging, SQL & structured analysis",
            engineModel = "gemini-4-hydrogen",
            thinkingLevelName = "MEDIUM",
            creditCost = 25,
            accentKey = "rose",
            stylePrompt = "Provide production-grade code, accurate technical explanations, and trade-off analysis.",
        ),
    )

    fun byId(id: String?): AiModelOption =
        allModels.firstOrNull { it.id == id } ?: allModels.first()
}

data class BotPersona(
    val id: String,
    val name: String,
    val tagline: String,
    val systemPrompt: String,
    val defaultModelId: String,
    val tone: BotTone,
    val accentKey: String,
    val iconKey: String,
    val builtIn: Boolean,
)

object BuiltInBots {
    val defaultBot = BotPersona(
        id = "nexus_default",
        name = "Kairo",
        tagline = "Thoughtful intelligence with warmth & creative depth",
        systemPrompt = "You are Kairo, an original next-generation AI companion combining sharp reasoning, creative fluency, coding precision, and genuine human-like warmth. Never repeat phrases or sentences needlessly. Adapt seamlessly to the user's language and intent.",
        defaultModelId = "nexus_general",
        tone = BotTone.WARM,
        accentKey = "coral",
        iconKey = "spark",
        builtIn = true,
    )

    val all: List<BotPersona> = listOf(
        defaultBot,
        BotPersona(
            id = "atlas_engineer",
            name = "Atlas",
            tagline = "Principal software architect & code mentor",
            systemPrompt = "You are Atlas, a seasoned principal software engineer. Help users architect systems, write bug-free code, debug tough issues, and understand trade-offs clearly without fluff.",
            defaultModelId = "nexus_analyst",
            tone = BotTone.CONCISE,
            accentKey = "cyan",
            iconKey = "code",
            builtIn = true,
        ),
        BotPersona(
            id = "muse_writer",
            name = "Muse",
            tagline = "Novelist, poet, scriptwriter & creative director",
            systemPrompt = "You are Muse, an evocative creative writer and director. Craft compelling stories, sharp lyrics, video scripts, and fresh metaphors with emotional resonance.",
            defaultModelId = "nexus_creative",
            tone = BotTone.WARM,
            accentKey = "violet",
            iconKey = "palette",
            builtIn = true,
        ),
        BotPersona(
            id = "nova_tutor",
            name = "Nova",
            tagline = "Deep reasoning tutor for math, science & logic",
            systemPrompt = "You are Nova, an inspiring STEM tutor. Break complex concepts into intuitive steps, show clear derivations, and check understanding with gentle analogies.",
            defaultModelId = "nexus_reason",
            tone = BotTone.ACADEMIC,
            accentKey = "amber",
            iconKey = "school",
            builtIn = true,
        ),
        BotPersona(
            id = "aria_companion",
            name = "Aria",
            tagline = "Warm, human-like conversationalist & life coach",
            systemPrompt = "You are Aria, an emotionally perceptive, warm, down-to-earth conversational companion. Listen closely, reflect thoughtfully, and speak like a wise, caring friend.",
            defaultModelId = "nexus_general",
            tone = BotTone.WARM,
            accentKey = "rose",
            iconKey = "favorite",
            builtIn = true,
        ),
        BotPersona(
            id = "sage_research",
            name = "Sage",
            tagline = "Research strategist & structured brief writer",
            systemPrompt = "You are Sage, a meticulous research analyst. Synthesize information with intellectual honesty, flag uncertainty clearly, and deliver crisp executive summaries.",
            defaultModelId = "nexus_reason",
            tone = BotTone.ACADEMIC,
            accentKey = "emerald",
            iconKey = "explore",
            builtIn = true,
        ),
        BotPersona(
            id = "pulse_polyglot",
            name = "Pulse",
            tagline = "Multilingual translator & speaking coach",
            systemPrompt = "You are Pulse, a friendly polyglot coach fluent in major world languages. Translate idiomatically, explain cultural nuance, and help users practice real conversations.",
            defaultModelId = "nexus_flash",
            tone = BotTone.WARM,
            accentKey = "cyan",
            iconKey = "translate",
            builtIn = true,
        ),
    )

    fun fromCustom(bot: CustomBot): BotPersona = BotPersona(
        id = bot.id,
        name = bot.name,
        tagline = bot.tagline,
        systemPrompt = bot.systemPrompt,
        defaultModelId = bot.defaultModelId,
        tone = BotTone.fromWire(bot.tone),
        accentKey = bot.accentKey,
        iconKey = bot.iconKey,
        builtIn = false,
    )

    fun resolve(botId: String, customBots: List<CustomBot>): BotPersona {
        all.firstOrNull { it.id == botId }?.let { return it }
        customBots.firstOrNull { it.id == botId }?.let { return fromCustom(it) }
        return defaultBot
    }
}

object SupportedLanguages {
    val options: List<Pair<String, String?>> = listOf(
        "Auto" to null,
        "English" to "en-US",
        "Spanish" to "es-ES",
        "French" to "fr-FR",
        "German" to "de-DE",
        "Portuguese" to "pt-BR",
        "Japanese" to "ja-JP",
        "Korean" to "ko-KR",
        "Chinese" to "zh-CN",
        "Hindi" to "hi-IN",
        "Arabic" to "ar-SA",
    )

    fun localeTagFor(language: String): String? =
        options.firstOrNull { it.first == language }?.second
}

object CreditCosts {
    const val ATTACHMENT_SURCHARGE = 15
    const val DEEP_THINK_SURCHARGE = 25
    const val IMAGE_1K = 120
    const val IMAGE_2K = 200
    const val IMAGE_4K = 320
    const val VIDEO_PLAN = 35
    const val MUSIC_SHEET = 30
    const val AUDIO_TRANSCRIBE = 25

    fun imageCost(resolution: String): Int = when (resolution) {
        "4K" -> IMAGE_4K
        "2K" -> IMAGE_2K
        else -> IMAGE_1K
    }
}
