package com.hzedu.recruit

import com.hzedu.recruit.data.LlmBriefing
import com.hzedu.recruit.data.LlmConfig
import com.hzedu.recruit.model.RecruitChannel
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class LlmBriefingTest {
    @Test
    fun parsesModelJsonIntoABrief() {
        val brief = LlmBriefing.parse(
            """{"headcount":171,"conditions":"本科及以上，须有教师资格证","exam":"笔试+面试","channel":"都有"}""",
        )
        assertEquals(171, brief?.headcount)
        assertEquals("本科及以上，须有教师资格证", brief?.conditions)
        assertEquals("笔试+面试", brief?.exam)
        assertEquals(RecruitChannel.BOTH, brief?.recruitChannel)
    }

    @Test
    fun ignoresInventedExamLabelsAndBlankConditions() {
        val brief = LlmBriefing.parse("""```json
{"headcount":null,"conditions":"  ","exam":"机考","channel":""}
```""")
        assertNull(brief?.headcount)
        assertNull(brief?.conditions)
        assertNull(brief?.exam)
        assertEquals(RecruitChannel.UNKNOWN, brief?.recruitChannel)
    }

    @Test
    fun requestDisablesThinkingAndKeepsTheFastChatModel() {
        val body = LlmBriefing.requestBody("deepseek-chat", "公告", "招聘计划：若干")
        assertThinkingOff(body, "deepseek-chat")
        assertEquals("json_object", body.getJSONObject("response_format").getString("type"))
        assertFalse(body.has("reasoning_effort"))

        val reasoner = LlmBriefing.requestBody("deepseek-reasoner", "公告", "招聘计划")
        assertThinkingOff(reasoner, "deepseek-chat")

        val saved = LlmBriefing.requestBody("my-saved-model", "公告", "招聘计划")
        assertThinkingOff(saved, "my-saved-model")

        val blank = LlmBriefing.requestBody("  ", "公告", "招聘计划")
        assertThinkingOff(blank, "deepseek-chat")
        assertEquals("system", blank.getJSONArray("messages").getJSONObject(0).getString("role"))
    }

    private fun assertThinkingOff(body: JSONObject, model: String) {
        assertEquals(model, body.getString("model"))
        assertEquals("disabled", body.getJSONObject("thinking").getString("type"))
    }

    @Test
    fun endpointAcceptsEitherHostOrFullPath() {
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            LlmBriefing.endpoint(LlmConfig.DEFAULT_BASE_URL),
        )
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            LlmBriefing.endpoint("https://api.deepseek.com"),
        )
    }
}
