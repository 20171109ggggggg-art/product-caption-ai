package com.tagcopy.app

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

private val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(60, TimeUnit.SECONDS)
    .build()

/**
 * 建立共用提示詞。所有供應商都用同一套規則，確保輸出格式一致（純 JSON 陣列）。
 */
fun buildPrompt(productName: String, productInfo: String, style: CaptionStyle, hasImage: Boolean): String {
    val infoLine = if (productInfo.isBlank()) "（未提供，請依商品名稱${if (hasImage) "與圖片" else ""}合理推測）" else productInfo
    return """
        你是台灣蝦皮聯盟行銷創作者的貼文文案助手。請根據以下商品資訊${if (hasImage) "與圖片" else ""}，用繁體中文寫 3 則 Facebook Reels 貼文文案。

        商品名稱：$productName
        商品資訊／賣點：$infoLine
        文案風格：${style.label}

        要求：
        - 每則文案 2-4 行，適合疊在 Reels 影片上，不要太長
        - 語氣自然、口語化，像創作者在跟粉絲說話，不要像廣告文案
        - 可適度使用 1-2 個表情符號，不要過多
        - 每則結尾附 2-4 個精準 hashtag
        - 不要提及「分潤」「聯盟行銷」「賺錢」等詞，純粹是自然的商品推薦口吻
        - 直接輸出 JSON 陣列，不要任何前言、說明或 markdown 標記，格式如下：
        [{"title":"版本一簡短描述","caption":"文案內容"},{"title":"版本二簡短描述","caption":"文案內容"},{"title":"版本三簡短描述","caption":"文案內容"}]
    """.trimIndent()
}

/** 從任意文字中擷取第一個 JSON 陣列並解析成結果清單。 */
fun parseCaptionJson(raw: String): List<CaptionResult> {
    val cleaned = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    val start = cleaned.indexOf('[')
    val end = cleaned.lastIndexOf(']')
    if (start == -1 || end == -1 || end < start) {
        throw IllegalStateException("AI 回應格式不是預期的 JSON 陣列")
    }
    val arr = JSONArray(cleaned.substring(start, end + 1))
    return (0 until arr.length()).map { i ->
        val obj = arr.getJSONObject(i)
        CaptionResult(
            title = obj.optString("title", "版本 ${i + 1}"),
            caption = obj.optString("caption", "")
        )
    }
}

interface AiClient {
    /** imageBase64 為 null 時代表純文字生成（DeepSeek 或使用者未上傳圖片）。 */
    fun generate(apiKey: String, prompt: String, imageBase64: String?): List<CaptionResult>
}

private fun postJson(url: String, headers: Map<String, String>, bodyJson: JSONObject): String {
    val builder = Request.Builder().url(url).post(bodyJson.toString().toRequestBody(JSON_MEDIA))
    headers.forEach { (k, v) -> builder.addHeader(k, v) }
    httpClient.newCall(builder.build()).execute().use { resp ->
        val bodyStr = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) {
            throw IllegalStateException("API 錯誤 (${resp.code})：${bodyStr.take(300)}")
        }
        return bodyStr
    }
}

class AnthropicClient : AiClient {
    override fun generate(apiKey: String, prompt: String, imageBase64: String?): List<CaptionResult> {
        val content = JSONArray()
        if (imageBase64 != null) {
            content.put(JSONObject().apply {
                put("type", "image")
                put("source", JSONObject().apply {
                    put("type", "base64")
                    put("media_type", "image/jpeg")
                    put("data", imageBase64)
                })
            })
        }
        content.put(JSONObject().apply {
            put("type", "text")
            put("text", prompt)
        })

        val body = JSONObject().apply {
            put("model", "claude-sonnet-4-6")
            put("max_tokens", 1000)
            put("messages", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("content", content)
            }))
        }

        val respStr = postJson(
            "https://api.anthropic.com/v1/messages",
            mapOf(
                "x-api-key" to apiKey,
                "anthropic-version" to "2023-06-01",
                "content-type" to "application/json"
            ),
            body
        )
        val resp = JSONObject(respStr)
        val blocks = resp.getJSONArray("content")
        val text = (0 until blocks.length())
            .map { blocks.getJSONObject(it) }
            .firstOrNull { it.optString("type") == "text" }
            ?.optString("text") ?: throw IllegalStateException("Claude 未回傳文字內容")
        return parseCaptionJson(text)
    }
}

class OpenAiClient : AiClient {
    override fun generate(apiKey: String, prompt: String, imageBase64: String?): List<CaptionResult> {
        val contentArr = JSONArray()
        contentArr.put(JSONObject().apply {
            put("type", "text")
            put("text", prompt)
        })
        if (imageBase64 != null) {
            contentArr.put(JSONObject().apply {
                put("type", "image_url")
                put("image_url", JSONObject().apply {
                    put("url", "data:image/jpeg;base64,$imageBase64")
                })
            })
        }

        val body = JSONObject().apply {
            put("model", "gpt-4o")
            put("max_tokens", 1000)
            put("messages", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("content", contentArr)
            }))
        }

        val respStr = postJson(
            "https://api.openai.com/v1/chat/completions",
            mapOf("Authorization" to "Bearer $apiKey", "content-type" to "application/json"),
            body
        )
        val resp = JSONObject(respStr)
        val text = resp.getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
        return parseCaptionJson(text)
    }
}

class GeminiClient : AiClient {
    override fun generate(apiKey: String, prompt: String, imageBase64: String?): List<CaptionResult> {
        val parts = JSONArray()
        parts.put(JSONObject().apply { put("text", prompt) })
        if (imageBase64 != null) {
            parts.put(JSONObject().apply {
                put("inlineData", JSONObject().apply {
                    put("mimeType", "image/jpeg")
                    put("data", imageBase64)
                })
            })
        }

        val body = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", parts)
            }))
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey"
        val respStr = postJson(url, mapOf("content-type" to "application/json"), body)
        val resp = JSONObject(respStr)
        val text = resp.getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0)
            .getString("text")
        return parseCaptionJson(text)
    }
}

/** xAI Grok 的 API 相容 OpenAI 格式。 */
class GrokClient : AiClient {
    override fun generate(apiKey: String, prompt: String, imageBase64: String?): List<CaptionResult> {
        val contentArr = JSONArray()
        contentArr.put(JSONObject().apply {
            put("type", "text")
            put("text", prompt)
        })
        if (imageBase64 != null) {
            contentArr.put(JSONObject().apply {
                put("type", "image_url")
                put("image_url", JSONObject().apply {
                    put("url", "data:image/jpeg;base64,$imageBase64")
                })
            })
        }

        val body = JSONObject().apply {
            put("model", "grok-4")
            put("max_tokens", 1000)
            put("messages", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("content", contentArr)
            }))
        }

        val respStr = postJson(
            "https://api.x.ai/v1/chat/completions",
            mapOf("Authorization" to "Bearer $apiKey", "content-type" to "application/json"),
            body
        )
        val resp = JSONObject(respStr)
        val text = resp.getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
        return parseCaptionJson(text)
    }
}

/** DeepSeek 目前無讀圖能力，純文字生成，忽略 imageBase64。 */
class DeepSeekClient : AiClient {
    override fun generate(apiKey: String, prompt: String, imageBase64: String?): List<CaptionResult> {
        val body = JSONObject().apply {
            put("model", "deepseek-chat")
            put("max_tokens", 1000)
            put("messages", JSONArray().put(JSONObject().apply {
                put("role", "user")
                put("content", prompt)
            }))
        }

        val respStr = postJson(
            "https://api.deepseek.com/chat/completions",
            mapOf("Authorization" to "Bearer $apiKey", "content-type" to "application/json"),
            body
        )
        val resp = JSONObject(respStr)
        val text = resp.getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
        return parseCaptionJson(text)
    }
}

object AiClientFactory {
    fun create(provider: AiProvider): AiClient = when (provider) {
        AiProvider.ANTHROPIC -> AnthropicClient()
        AiProvider.OPENAI -> OpenAiClient()
        AiProvider.GEMINI -> GeminiClient()
        AiProvider.GROK -> GrokClient()
        AiProvider.DEEPSEEK -> DeepSeekClient()
    }
}
