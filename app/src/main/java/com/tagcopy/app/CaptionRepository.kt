package com.tagcopy.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CaptionRepository {

    suspend fun generate(
        provider: AiProvider,
        apiKey: String,
        productName: String,
        productInfo: String,
        style: CaptionStyle,
        imageBase64: String?,
        outputLanguage: OutputLanguage
    ): List<CaptionResult> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw IllegalStateException("請先在設定裡填入 ${provider.label} 的 API Key")
        }
        val effectiveImage = if (provider.supportsVision) imageBase64 else null
        val prompt = buildPrompt(productName, productInfo, style, effectiveImage != null, outputLanguage)
        val client = AiClientFactory.create(provider)
        client.generate(apiKey, prompt, effectiveImage)
    }
}
