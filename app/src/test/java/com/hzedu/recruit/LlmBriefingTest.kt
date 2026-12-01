package com.hzedu.recruit

import com.hzedu.recruit.data.LlmBriefing
import com.hzedu.recruit.data.LlmConfig
import com.hzedu.recruit.model.RecruitChannel
import org.junit.Assert.assertEquals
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
