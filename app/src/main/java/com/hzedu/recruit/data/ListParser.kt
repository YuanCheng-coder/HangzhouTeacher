package com.hzedu.recruit.data

data class RawPost(
    val title: String,
    val url: String,
    val publishedOn: String?,
)

/** 解析浙江政务云栏目接口返回的列表 HTML。 */
object ListParser {
    private val listItem = Regex("(?is)<li\\b[^>]*>(.*?)</li>")
    private val anchor = Regex("(?is)<a\\b([^>]*)>(.*?)</a>")
    private val hrefAttr = Regex("(?i)href\\s*=\\s*\"([^\"]+)\"")
    private val titleAttr = Regex("(?i)title\\s*=\\s*\"([^\"]*)\"")
    private val datePattern = Regex("(20\\d{2})[./-](\\d{1,2})[./-](\\d{1,2})")
    private val tags = Regex("(?is)<[^>]+>")
    private val navTitles = setOf("首页", "上页", "下页", "尾页", "刷新", "页码")
    private val paragraph = Regex("(?is)<p\\b[^>]*>(.*?)</p>")
    private val articleStarts = listOf(
        Regex("""(?is)<div\b[^>]*class\s*=\s*["'][^"']*newscontent[^"']*["'][^>]*>"""),
        Regex("""(?is)<div\b[^>]*class\s*=\s*["'][^"']*gsgg-text[^"']*["'][^>]*>"""),
        Regex("""(?is)<div\b[^>]*id\s*=\s*["']zoom["'][^>]*>"""),
        Regex("""(?is)<div\b[^>]*class\s*=\s*["'][^"']*bt_content[^"']*["'][^>]*>"""),
        Regex("""(?is)<div\b[^>]*class\s*=\s*["'][^"']*TRS_Editor[^"']*["'][^>]*>"""),
    )
    private val articleEnd = Regex(
        """(?is)<(?:div|footer)\b[^>]*(?:id\s*=\s*["']footer["']|class\s*=\s*["'][^"']*footer[^"']*["'])[^>]*>""",
    )
    private val chromeLines = setOf("打印", "关闭", "分享", "扫一扫", "打印本页", "关闭窗口")

    fun parse(html: String, siteBase: String): List<RawPost> {
        val blocks = listItem.findAll(html).map { it.groupValues[1] }.toList().ifEmpty { listOf(html) }
        val posts = LinkedHashMap<String, RawPost>()
        for (block in blocks) {
            val link = anchor.findAll(block).firstOrNull { candidate ->
                hrefAttr.find(candidate.groupValues[1])?.groupValues?.get(1)?.contains("/art/") == true
            } ?: continue
            val attrs = link.groupValues[1]
            val href = hrefAttr.find(attrs)?.groupValues?.get(1)?.let(::unescape) ?: continue
            val url = resolve(siteBase, href) ?: continue
            val attributeTitle = titleAttr.find(attrs)?.groupValues?.get(1)?.let(::unescape).orEmpty().trim()
            val textTitle = unescape(tags.replace(link.groupValues[2], " "))
                .replace(Regex("\\s+"), " ")
                .trim()
            val title = when {
                attributeTitle.length >= textTitle.length && attributeTitle.isNotBlank() -> attributeTitle
                textTitle.isNotBlank() -> textTitle
                else -> continue
            }.removePrefix("·").trim().let(::stripTrailingDate)
            if (title.length < 8 || title in navTitles) continue
            val published = datePattern.find(block)?.let { normalizeDate(it.groupValues[1], it.groupValues[2], it.groupValues[3]) }
            if (url !in posts) posts[url] = RawPost(title, url, published)
        }
        return posts.values.toList()
    }

    fun plainText(html: String): String {
        val stripped = stripEmbedded(html)
        return unescape(tags.replace(stripped, " ")).replace(Regex("\\s+"), " ").trim()
    }

    /**
     * 公告正文。从栏目正文容器里取段落，避开「当前位置」和页脚。
     * 认不出容器时返回空字符串，调用方再退回整页纯文本。
     */
    fun articleText(html: String): String {
        val stripped = stripEmbedded(html)
        val start = articleStarts.firstNotNullOfOrNull { it.find(stripped) } ?: return ""
        val rest = stripped.substring(start.range.last + 1)
        val endAt = articleEnd.find(rest)?.range?.first ?: rest.length
        val region = rest.substring(0, endAt)
        val paragraphs = paragraph.findAll(region)
            .map { paragraphPlain(it.groupValues[1]) }
            .filter { it.isNotEmpty() && !isChrome(it) }
            .toList()
        return paragraphs.joinToString("\n\n")
    }

    private fun stripEmbedded(html: String): String {
        val withoutScript = Regex("(?is)<script\\b[^>]*>.*?</script>").replace(html, " ")
        return Regex("(?is)<style\\b[^>]*>.*?</style>").replace(withoutScript, " ")
    }

    private fun paragraphPlain(raw: String): String {
        val withBreaks = raw.replace(Regex("(?is)<br\\s*/?>"), " ")
        return unescape(tags.replace(withBreaks, " "))
            .replace('\u00a0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun isChrome(text: String): Boolean {
        val compact = text.replace(" ", "")
        if (compact.isEmpty()) return true
        if (compact.startsWith("当前位置")) return true
        if (compact.startsWith("首页>") || compact.startsWith("首页»")) return true
        if (compact in chromeLines) return true
        if ("版权所有" in compact || "ICP备" in compact) return true
        return compact.startsWith("上一篇") || compact.startsWith("下一篇")
    }

    fun pageTitle(html: String): String? {
        val raw = Regex("(?is)<title>(.*?)</title>").find(html)?.groupValues?.get(1) ?: return null
        val title = unescape(raw)
            .substringBefore("--")
            .substringBefore("—")
            .substringBefore("_")
            .trim()
        return title.takeIf { it.length >= 8 }
    }

    private fun stripTrailingDate(title: String): String {
        return title.replace(Regex("\\s*20\\d{2}[./-]\\d{1,2}[./-]\\d{1,2}\\s*$"), "").trim()
    }

    private fun normalizeDate(year: String, month: String, day: String): String? {
        val y = year.toIntOrNull() ?: return null
        val m = month.toIntOrNull() ?: return null
        val d = day.toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return "%04d-%02d-%02d".format(y, m, d)
    }

    private fun resolve(siteBase: String, href: String): String? {
        val value = href.trim()
        if (value.isEmpty() || value.startsWith("#") || value.startsWith("javascript")) return null
        val absolute = when {
            value.startsWith("https://") || value.startsWith("http://") -> value
            value.startsWith("//") -> "https:$value"
            value.startsWith("/") -> siteBase.trimEnd('/') + value
            else -> return null
        }
        return if (absolute.startsWith("http://")) "https://" + absolute.removePrefix("http://") else absolute
    }

    private fun unescape(value: String): String {
        return value
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
