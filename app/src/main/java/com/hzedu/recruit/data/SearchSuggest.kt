package com.hzedu.recruit.data

import com.github.promeg.pinyinhelper.Pinyin
import com.hzedu.recruit.model.Notice

data class Suggestion(
    val label: String,
    val reason: String,
)

object SearchSuggest {
    private val schoolName = Regex("([\\u4e00-\\u9fa5]{2,18}(?:幼儿园|小学|中学|高级中学|实验学校|学校|学院|职高|技师学院))")

    fun terms(notices: List<Notice>): List<String> {
        val found = linkedSetOf<String>()
        found += SourceCatalog.districts
        found += NoticeRules.subjects
        found += listOf("编制", "编外", "幼儿园", "小学", "初中", "高中")
        notices.forEach { notice ->
            schoolName.findAll(notice.title).forEach { match ->
                val name = match.value.removePrefix("杭州市")
                if (name.length >= 4 && "教育局" !in name && name !in setOf("实验学校", "小学", "中学", "幼儿园", "学校", "学院")) {
                    found += name
                }
            }
        }
        return found.toList()
    }

    fun suggest(query: String, terms: List<String>, limit: Int = 8): List<Suggestion> {
        val key = normalize(query)
        if (key.isEmpty()) return emptyList()
        return terms.mapNotNull { label ->
            val rank = rank(key, label) ?: return@mapNotNull null
            Suggestion(label, reason(key, label)) to rank
        }.sortedBy { it.second }
            .map { it.first }
            .distinctBy { it.label }
            .take(limit)
    }

    fun matches(query: String, text: String): Boolean {
        val key = normalize(query)
        if (key.isEmpty()) return true
        return rank(key, text) != null
    }

    private fun reason(query: String, label: String): String {
        if (query in label.lowercase()) return "关键字"
        return if (query.all { it in 'a'..'z' }) "拼音" else "谐音"
    }

    private fun rank(query: String, label: String): Int? {
        val text = label.lowercase()
        if (query in text) return if (text.startsWith(query)) 0 else 1
        val queryPy = if (query.all { it in 'a'..'z' }) query else spell(query)
        val labelPy = spell(label)
        if (queryPy.length >= 2 && labelPy.isNotEmpty()) {
            if (labelPy.startsWith(queryPy)) return 2
            if (queryPy in labelPy) return 3
        }
        if (query.all { it in 'a'..'z' } && query.length >= 2) {
            val initials = initials(label)
            if (initials.startsWith(query)) return 4
            if (query in initials) return 5
        }
        return null
    }

    private fun normalize(query: String): String {
        return query.trim().lowercase().replace(" ", "")
    }

    private fun spell(text: String): String {
        val out = StringBuilder()
        for (ch in text) {
            when {
                ch in 'a'..'z' || ch in 'A'..'Z' -> out.append(ch.lowercaseChar())
                ch in '\u4e00'..'\u9fff' -> {
                    val py = Pinyin.toPinyin(ch)
                    if (py.length > 1 || (py.length == 1 && py[0].isLetter())) {
                        out.append(py.lowercase())
                    }
                }
            }
        }
        return out.toString()
    }

    private fun initials(text: String): String {
        val out = StringBuilder()
        for (ch in text) {
            when {
                ch in 'a'..'z' || ch in 'A'..'Z' -> out.append(ch.lowercaseChar())
                ch in '\u4e00'..'\u9fff' -> {
                    val py = Pinyin.toPinyin(ch)
                    if (py.isNotEmpty() && py[0].isLetter()) out.append(py[0].lowercaseChar())
                }
            }
        }
        return out.toString()
    }
}
