package com.hzedu.recruit.data

/**
 * 详情页正文的折叠预览。列表卡片仍用短摘要，这里只决定详情要不要收起。
 * 旧数据把正文硬切成 220 字且没有换行，[storedLooksClipped] 用来认出那种残句。
 */
object NoticeBody {
    const val PREVIEW_CHARS = 180
    const val PREVIEW_LINES = 6
    const val STORED_LIMIT = 12_000

    private const val LOOKBACK = 48
    private const val STRONG = "。！？；\n"
    private const val WEAK = "，、：,;）》」』〕】"
    private val sentenceEnd = setOf('。', '！', '？', '；', '…', '：', '》')

    fun shouldCollapse(text: String): Boolean {
        val body = normalize(text)
        if (body.isEmpty()) return false
        if (countable(body) > PREVIEW_CHARS) return true
        return nonBlankLines(body) > PREVIEW_LINES
    }

    fun preview(text: String): String {
        val body = normalize(text)
        if (!shouldCollapse(body)) return body
        val rough = minOf(indexAfterCountable(body, PREVIEW_CHARS), indexAfterLines(body, PREVIEW_LINES))
            .coerceIn(0, body.length)
        if (rough <= 0) return body
        val cut = cleanBreak(body, rough).takeIf { it > 0 } ?: rough
        return body.substring(0, cut).trimEnd()
    }

    fun paragraphs(text: String): List<String> {
        val body = normalize(text)
        if (body.isEmpty()) return emptyList()
        return body.split(Regex("\\n\\s*\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun limit(text: String, maxChars: Int = STORED_LIMIT): String {
        val body = normalize(text)
        if (maxChars <= 0 || countable(body) <= maxChars) return body
        val rough = indexAfterCountable(body, maxChars).coerceIn(0, body.length)
        if (rough <= 0) return body
        val cut = cleanBreak(body, rough).takeIf { it > 0 } ?: rough
        return body.substring(0, cut).trimEnd()
    }

    /** 同步时曾把整页纯文本收成一行再 take(220)，句末经常停在半句。 */
    fun storedLooksClipped(excerpt: String?): Boolean {
        if (excerpt.isNullOrBlank() || excerpt.contains('\n')) return false
        val raw = excerpt.trim()
        if (raw.length != 220) return false
        return raw.last() !in sentenceEnd
    }

    private fun normalize(text: String): String = text.replace("\r\n", "\n").trim()

    private fun countable(text: String): Int = text.count { !it.isWhitespace() }

    private fun nonBlankLines(text: String): Int = text.lineSequence().count { it.isNotBlank() }

    private fun indexAfterCountable(text: String, limit: Int): Int {
        var count = 0
        for (index in text.indices) {
            if (!text[index].isWhitespace()) {
                count++
                if (count >= limit) return index + 1
            }
        }
        return text.length
    }

    private fun indexAfterLines(text: String, maxLines: Int): Int {
        var count = 0
        var lineStart = 0
        for (index in text.indices) {
            if (text[index] != '\n') continue
            if (text.substring(lineStart, index).isNotBlank()) {
                count++
                if (count == maxLines) return index
            }
            lineStart = index + 1
        }
        return text.length
    }

    private fun cleanBreak(text: String, rough: Int): Int {
        if (rough >= text.length) return text.length
        if (rough > 0 && text[rough - 1] == '\n') return rough
        if (text[rough] == '\n') return rough
        val lineStart = text.lastIndexOf('\n', rough - 1).let { if (it < 0) 0 else it + 1 }
        val start = maxOf(lineStart, rough - LOOKBACK)
        val slice = text.substring(start, rough)
        val strong = slice.lastIndexOfAny(STRONG.toCharArray())
        if (strong >= 0) return start + strong + 1
        val weak = slice.lastIndexOfAny(WEAK.toCharArray())
        if (weak >= 0) return start + weak + 1
        var index = rough
        while (
            index > start &&
            index < text.length &&
            isTokenChar(text[index - 1]) &&
            isTokenChar(text[index])
        ) {
            index--
        }
        return if (index == start) rough else index
    }

    private fun isTokenChar(char: Char): Boolean {
        return char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' || char == '@' || char == '_' || char == '-' || char == '.'
    }
}
