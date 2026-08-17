package com.tagcopy.app

/**
 * 支援的 AI 供應商。supportsVision = 是否能讀圖片。
 */
enum class AiProvider(val id: String, val label: String, val supportsVision: Boolean) {
    ANTHROPIC("anthropic", "Claude（Anthropic）", true),
    OPENAI("openai", "GPT-4o（OpenAI）", true),
    GEMINI("gemini", "Gemini（Google）", true),
    GROK("grok", "Grok（xAI）", true),
    DEEPSEEK("deepseek", "DeepSeek（純文字）", false);

    companion object {
        fun fromId(id: String): AiProvider = entries.firstOrNull { it.id == id } ?: ANTHROPIC
    }
}

enum class CaptionStyle(val label: String) {
    SEED("種草推薦"),
    SHORT("短版俐落"),
    QUESTION("提問互動"),
    UNBOXING("開箱實測");

    companion object {
        fun fromLabel(label: String): CaptionStyle =
            entries.firstOrNull { it.label == label } ?: SEED
    }
}

enum class OutputLanguage(val label: String, val promptInstruction: String) {
    ZH_TW(
        "繁體中文",
        "用繁體中文撰寫，語氣自然、口語化，像台灣創作者在跟粉絲說話。"
    ),
    EN(
        "English",
        "Write in natural, conversational English, as if a content creator is talking directly to their followers."
    ),
    TAGALOG(
        "Tagalog（菲律賓風格）",
        "Write in natural Taglish (mix of Tagalog and English) the way Filipino content creators actually talk on social media — casual, warm, relatable tone popular with Filipino audiences. Do not write formal, textbook Tagalog."
    );

    companion object {
        fun fromLabel(label: String): OutputLanguage =
            entries.firstOrNull { it.label == label } ?: ZH_TW
    }
}

data class CaptionResult(
    val title: String,
    val caption: String
)

sealed class GenerateState {
    data object Idle : GenerateState()
    data object Loading : GenerateState()
    data class Success(val results: List<CaptionResult>) : GenerateState()
    data class Error(val message: String) : GenerateState()
}
