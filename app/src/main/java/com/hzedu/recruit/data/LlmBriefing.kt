package com.hzedu.recruit.data

import com.hzedu.recruit.model.RecruitChannel
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class LlmConfig(
    val enabled: Boolean,
    val apiKey: String,
    val model: String,
    val baseUrl: String,
) {
    companion object {
        const val DEFAULT_MODEL = "deepseek-chat"
        const val DEFAULT_BASE_URL = "https://api.deepseek.com/chat/completions"
    }
}

object LlmBriefing {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private const val SYSTEM = """
你从教师招聘公告里提取摘要。只根据给出的原文，不要编造没有写到的数字或条件。
只输出一个 JSON 对象，不要 Markdown：
{"headcount":整数或null,"conditions":"一句话","exam":"笔试或面试或笔试+面试或考核或空字符串","channel":"社招或校招或都有或空字符串"}
headcount 是这次公告的总招聘人数。conditions 只保留学历、教师资格、年龄、工作或教学经验。exam 和 channel 原文没写就用空字符串。
"""

    fun endpoint(baseUrl: String): String {
        val trimmed = baseUrl.trim().ifBlank { LlmConfig.DEFAULT_BASE_URL }.trimEnd('/')
        return if (trimmed.endsWith("/chat/completions")) trimmed else "$trimmed/chat/completions"
    }

    fun parse(content: String): NoticeBrief? {
        val raw = content.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        if (!listOf("headcount", "conditions", "exam", "channel").any { "\"$it\"" in raw }) return null
        val headcount = Regex(""""headcount"\s*:\s*(\d+)""").find(raw)
            ?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..5000 }
        val conditions = jsonString(raw, "conditions")?.trim()?.take(60)?.ifBlank { null }
        val exam = jsonString(raw, "exam")?.trim()?.takeIf { it == "笔试" || it == "面试" || it == "笔试+面试" || it == "考核" }
        val channel = when (jsonString(raw, "channel")?.trim()) {
            "社招" -> RecruitChannel.SOCIAL
            "校招" -> RecruitChannel.CAMPUS
            "都有" -> RecruitChannel.BOTH
            else -> RecruitChannel.UNKNOWN
        }
        return NoticeBrief(headcount, conditions, exam, channel)
    }

    private fun jsonString(raw: String, key: String): String? {
        return Regex(""""$key"\s*:\s*"((?:\\.|[^"\\])*)"""").find(raw)?.groupValues?.get(1)
    }

    fun chatModel(model: String): String {
        val chosen = model.trim()
        return if (chosen.isEmpty() || chosen.equals("deepseek-reasoner", ignoreCase = true)) {
            LlmConfig.DEFAULT_MODEL
        } else {
            chosen
        }
    }

    fun requestBody(model: String, title: String, body: String): JSONObject {
        val user = "标题：${title.take(120)}\n正文：${clip(body)}"
        return JSONObject()
            .put("model", chatModel(model))
            .put("temperature", 0)
            .put("thinking", JSONObject().put("type", "disabled"))
            .put("response_format", JSONObject().put("type", "json_object"))
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", SYSTEM.trim()))
                    .put(JSONObject().put("role", "user").put("content", user)),
            )
    }

    fun complete(config: LlmConfig, title: String, body: String): LlmResult {
        if (!config.enabled || config.apiKey.isBlank()) return LlmResult.Skipped
        val payload = requestBody(config.model, title, body)
        val request = Request.Builder()
            .url(endpoint(config.baseUrl))
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (response.code == 401 || response.code == 403) return LlmResult.Unauthorized
                if (!response.isSuccessful) return LlmResult.Failed
                val content = JSONObject(text)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                val brief = parse(content) ?: return LlmResult.Failed
                LlmResult.Ok(brief)
            }
        } catch (_: Exception) {
            LlmResult.Failed
        }
    }

    private fun clip(text: String): String {
        val start = listOf("招聘计划", "招聘对象", "招聘条件", "一、")
            .map { text.indexOf(it) }
            .filter { it >= 0 }
            .minOrNull() ?: 0
        return text.substring(start).take(3500)
    }
}

class LlmSession(private val config: LlmConfig) {
    var message: String? = null
        private set
    private var blocked = false

    fun summarize(title: String, body: String): NoticeBrief? {
        if (!config.enabled || blocked) return null
        return when (val result = LlmBriefing.complete(config, title, body)) {
            is LlmResult.Ok -> result.brief
            LlmResult.Unauthorized -> {
                blocked = true
                message = "大模型密钥不对，摘要仍按原文规则提取"
                null
            }
            LlmResult.Failed, LlmResult.Skipped -> null
        }
    }
}

sealed class LlmResult {
    data class Ok(val brief: NoticeBrief) : LlmResult()
    data object Unauthorized : LlmResult()
    data object Failed : LlmResult()
    data object Skipped : LlmResult()
}
