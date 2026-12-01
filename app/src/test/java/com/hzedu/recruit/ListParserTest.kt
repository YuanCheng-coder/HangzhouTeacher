package com.hzedu.recruit

import com.hzedu.recruit.data.ListParser
import org.junit.Assert.assertEquals
import org.junit.Test

class ListParserTest {
    @Test
    fun readsTitleAndBothDateFormats() {
        val html = """
            <li>
              <a href="/col/col1230541/art/2026/art_abc.html" target="_blank">
                2026年杭州市拱墅区教育局所属部分事业单位工作人员公开招聘公告
                <span>2026-10-19</span>
              </a>
            </li>
            <li>
              <a href="/col/col1657687/art/2026/art_def.html" title="钱塘区公开招聘教师公告" target="_blank">钱塘区公开招聘教师公告</a>
              <span>2026/11/23</span>
            </li>
            <li><a href="/index.html">首页</a></li>
        """.trimIndent()

        val posts = ListParser.parse(html, "https://www.example.gov.cn")
        assertEquals(2, posts.size)
        assertEquals("2026年杭州市拱墅区教育局所属部分事业单位工作人员公开招聘公告", posts[0].title)
        assertEquals("2026-10-19", posts[0].publishedOn)
        assertEquals("https://www.example.gov.cn/col/col1230541/art/2026/art_abc.html", posts[0].url)
        assertEquals("钱塘区公开招聘教师公告", posts[1].title)
        assertEquals("2026-11-23", posts[1].publishedOn)
    }

    @Test
    fun articleTextKeepsParagraphsAndSkipsTheBreadcrumb() {
        val html = """
            <div>当前位置：首页 > 人事信息 > 招聘公告</div>
            <div class="newscontent newscontent_w">
              <p>杭州第一技师学院是杭州市人力资源和社会保障局所属的事业单位。现公开招聘教师2名。</p>
              <p>一、招聘岗位和条件</p>
              <p>报名时间：2026年12月1日至12月5日。</p>
            </div>
            <div id="footer"><p>版权所有 杭州市人力资源和社会保障局</p></div>
        """.trimIndent()

        val text = ListParser.articleText(html)
        assertEquals(
            "杭州第一技师学院是杭州市人力资源和社会保障局所属的事业单位。现公开招聘教师2名。\n\n" +
                "一、招聘岗位和条件\n\n" +
                "报名时间：2026年12月1日至12月5日。",
            text,
        )
    }
}
