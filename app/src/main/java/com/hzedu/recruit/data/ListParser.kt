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
        val withoutScript = Regex("(?is)<script\\b[^>]*>.*?</script>").replace(html, " ")
        val withoutStyle = Regex("(?is)<style\\b[^>]*>.*?</style>").replace(withoutScript, " ")
        return unescape(tags.replace(withoutStyle, " ")).replace(Regex("\\s+"), " ").trim()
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
