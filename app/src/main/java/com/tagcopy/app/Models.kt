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
