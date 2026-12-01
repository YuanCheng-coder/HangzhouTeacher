package com.hzedu.recruit.data

import android.content.Context
import android.util.Log
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate

data class SyncReport(
    val notices: List<Notice>,
    val errors: List<String>,
    val syncedAt: Long,
)

private data class SourceBatch(
    val notices: List<Notice>,
    val errors: List<String>,
)

class NoticeRepository(context: Context) {
    private val app = context.applicationContext
    private val dao = AppDatabase.get(app).notices()
    private val settings = SettingsStore(app)
    private val writeMutex = Mutex()

    suspend fun load(): List<Notice> = dedupe(dao.all().map { it.toNotice() })

    fun forDigest(notices: List<Notice>): List<Notice> {
        val today = LocalDate.now()
        val cutoff = today.minusDays(60).toString()
        return notices.filter { notice ->
            val published = notice.publishedOn
            val recent = published != null && published >= cutoff
            val stillOpen = NoticeRules.isSigning(notice, today)
            (recent || stillOpen) &&
                notice.employment != Employment.OTHER &&
                (settings.districts.isEmpty() || notice.district in settings.districts) &&
                NoticeRules.matchesSubject(notice.title, settings.subjects)
        }
    }

    suspend fun sync(): SyncReport = withContext(Dispatchers.IO) {
        val fresh = fetchAll()
        val now = System.currentTimeMillis()
        writeMutex.withLock {
            saveFetched(dedupe(fresh.notices), now)
            settings.lastSyncAt = now
            SyncReport(load(), fresh.errors, now)
        }
    }

    /**
     * Summarizes notices that still need a brief, one at a time, on the caller thread.
     * The list refresh must not call this. After each notice is stored, [onSummarized] runs
     * before the next fetch starts. Stops when [active] is false.
     */
    suspend fun summarizePending(active: () -> Boolean, onSummarized: (Notice) -> Unit): String? {
        if (!active()) return null
        currentCoroutineContext().ensureActive()
        val year = LocalDate.now().year.toString()
        val llm = settings.llmConfig()
        val pending = noticesNeedingSummary(dao.all().map { it.toNotice() }, llm.enabled, year)
        if (pending.isEmpty()) return null
        val session = LlmSession(llm)
        for (notice in pending) {
            if (!active()) return null
            currentCoroutineContext().ensureActive()
            val updated = enrichOne(notice, session)
            if (Thread.currentThread().isInterrupted || !active()) return null
            if (!updated.summarized) continue
            val published = writeMutex.withLock {
                if (!active()) return@withLock null
                saveFetched(listOf(updated), System.currentTimeMillis())
                dao.find(updated.url)?.toNotice()
            }
            if (published != null) onSummarized(published)
            if (!active()) return null
        }
        return if (active()) session.message else null
    }

    private suspend fun saveFetched(notices: List<Notice>, now: Long) {
        for (notice in notices) {
            val previous = dao.find(notice.url)
            if (previous == null && dao.insert(notice.toEntity(now, now)) != -1L) continue
            val stored = previous ?: dao.find(notice.url) ?: continue
            val freshSummary = notice.summarized
            dao.update(
                notice.toEntity(stored.firstSeenAt, now).copy(
                    signupText = notice.signupText ?: stored.signupText,
                    excerpt = notice.excerpt ?: stored.excerpt,
                    headcount = when {
                        freshSummary -> notice.headcount ?: stored.headcount
                        stored.headcount != null -> stored.headcount
                        else -> notice.headcount
                    },
                    conditions = if (freshSummary) notice.conditions else notice.conditions ?: stored.conditions,
                    exam = if (freshSummary) notice.exam else notice.exam ?: stored.exam,
                    recruitChannel = if (freshSummary) notice.recruitChannel.name else stored.recruitChannel,
                    summarized = freshSummary || stored.summarized,
                    briefByLlm = if (freshSummary) notice.briefByLlm else stored.briefByLlm,
                    salaryMonthly = when {
                        freshSummary -> notice.salaryMonthly ?: stored.salaryMonthly
                        stored.salaryMonthly != null -> stored.salaryMonthly
                        else -> notice.salaryMonthly
                    },
                    employment = when {
                        notice.employment != Employment.OTHER -> notice.employment.name
                        else -> stored.employment
                    },
                    title = if (notice.title.length > stored.title.length) notice.title else stored.title,
                ),
            )
        }
    }

    private suspend fun fetchAll(): SourceBatch = coroutineScope {
        val gate = Semaphore(4)
        val results = SourceCatalog.sources.map { source ->
            async {
                gate.withPermit {
                    try {
                        SourceBatch(readSource(source), emptyList())
                    } catch (error: Exception) {
                        Log.e("HzRecruit", source.name, error)
                        SourceBatch(emptyList(), listOf("${source.name}：${reason(error)}"))
                    }
                }
            }
        }.awaitAll()
        SourceBatch(results.flatMap { it.notices }, results.flatMap { it.errors })
    }

    private fun readSource(source: OfficialSource): List<Notice> {
        val seen = mutableSetOf<String>()
        val posts = mutableListOf<RawPost>()
        for (page in 1..source.pages) {
            val body = RecruitHttp.get(listUrl(source, page), source.columnUrl)
            val json = JSONObject(body)
            if (!json.optBoolean("success", false)) {
                throw IOException(json.optString("message").ifBlank { "栏目没有返回列表" })
            }
            val html = json.optJSONObject("data")?.optString("html").orEmpty()
            val parsed = ListParser.parse(html, source.base)
            if (page == 1 && "/art/" in html && parsed.isEmpty()) {
                throw IOException("栏目有内容，但没有解析出来")
            }
            val fresh = parsed.filter { it.url !in seen }
            if (fresh.isEmpty()) break
            posts += fresh
            seen += fresh.map { it.url }
        }
        return posts.mapNotNull { post ->
            val classified = NoticeRules.classify(post.title, source.mode)
            if (!classified.relevant) return@mapNotNull null
            val brief = NoticeRules.brief(post.title)
            Notice(
                url = post.url,
                title = post.title,
                publishedOn = post.publishedOn,
                sourceId = source.id,
                sourceName = source.name,
                district = source.district,
                employment = classified.employment,
                stage = classified.stage,
                headcount = brief.headcount,
                signupText = null,
                excerpt = null,
                firstSeenAt = System.currentTimeMillis(),
                conditions = brief.conditions,
                exam = brief.exam,
                recruitChannel = brief.recruitChannel,
            )
        }
    }

    private fun enrichOne(notice: Notice, session: LlmSession): Notice {
        return try {
            val html = RecruitHttp.get(notice.url, null)
            val plain = ListParser.plainText(html)
            val fullerTitle = ListParser.pageTitle(html)
            val truncated = notice.title.contains("…") || notice.title.contains("...")
            val title = if (
                fullerTitle != null &&
                fullerTitle.length > notice.title.length &&
                (truncated || fullerTitle.startsWith(notice.title.take(8)))
            ) {
                fullerTitle
            } else {
                notice.title
            }
            val article = ListParser.articleText(html).ifBlank { lead(plain, title) }
            val source = SourceCatalog.sources.firstOrNull { it.id == notice.sourceId }
            val again = source?.let { NoticeRules.classify(title, it.mode) }
            val employment = when {
                again != null && again.relevant && again.employment != Employment.OTHER -> again.employment
                else -> NoticeRules.refineEmployment(notice.employment, plain)
            }
            val stage = if (again != null && again.relevant) again.stage else notice.stage
            val model = session.summarize(title, plain)
            val rules = NoticeRules.brief("$title $plain")
            val brief = model ?: rules
            notice.copy(
                title = title,
                employment = employment,
                stage = stage,
                headcount = brief.headcount ?: notice.headcount,
                signupText = NoticeRules.signupSnippet(plain),
                excerpt = article.takeIf { it.isNotBlank() }?.let { NoticeBody.limit(it) },
                conditions = brief.conditions,
                exam = brief.exam,
                recruitChannel = brief.recruitChannel,
                summarized = true,
                briefByLlm = model != null,
                salaryMonthly = NoticeRules.salaryMonthly("$title $plain") ?: notice.salaryMonthly,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            notice
        } catch (error: Exception) {
            Log.e("HzRecruit", "brief ${notice.url}", error)
            notice
        }
    }

    private fun lead(plain: String, title: String): String {
        val anchor = title.take(12)
        val start = plain.indexOf(anchor).let { if (it >= 0) it else 0 }
        return plain.substring(start).replace(Regex("\\s+"), " ").trim()
    }

    private fun listUrl(source: OfficialSource, page: Int): String {
        return "${source.base}/api-gateway/jpaas-publish-server/front/page/build/unit".toHttpUrl().newBuilder()
            .addQueryParameter("parseType", "bulidstatic")
            .addQueryParameter("webId", source.webId)
            .addQueryParameter("tplSetId", source.tplSetId)
            .addQueryParameter("pageType", "column")
            .addQueryParameter("tagId", source.tagId)
            .addQueryParameter("editType", "null")
            .addQueryParameter("pageId", source.pageId)
            .addQueryParameter("paramJson", """{"pageNo":$page,"pageSize":20}""")
            .build()
            .toString()
    }

    private fun reason(error: Throwable): String {
        if (error is java.net.SocketTimeoutException) return "超时"
        if (error is java.net.UnknownHostException) return "没有网络"
        val raw = generateSequence(error) { it.cause }
            .mapNotNull { it.message?.takeIf { message -> message.isNotBlank() } }
            .firstOrNull()
        return raw?.take(48) ?: error.javaClass.simpleName
    }
}

internal fun noticesNeedingSummary(
    notices: List<Notice>,
    llmEnabled: Boolean,
    year: String,
): List<Notice> {
    return notices
        .filter { notice ->
            val recent = notice.publishedOn?.startsWith(year) == true ||
                notice.title.contains("…") ||
                notice.title.contains("...")
            if (!recent) return@filter false
            val needBody = !notice.summarized || NoticeBody.storedLooksClipped(notice.excerpt)
            val needLlm = llmEnabled && !notice.briefByLlm
            needBody || needLlm
        }
        .sortedByDescending { it.publishedOn.orEmpty() }
        .take(if (llmEnabled) 12 else 30)
}

private fun dedupe(notices: List<Notice>): List<Notice> {
    val best = LinkedHashMap<String, Notice>()
    for (notice in notices) {
        val key = dedupeKey(notice)
        val previous = best[key]
        best[key] = if (previous == null || score(notice) > score(previous)) notice else previous
    }
    return best.values.sortedWith(
        compareByDescending<Notice> { it.publishedOn.orEmpty() }.thenBy { SourceCatalog.indexOf(it.sourceId) },
    )
}

private fun dedupeKey(notice: Notice): String {
    val compact = notice.title.replace("...", "").replace("…", "").replace(Regex("\\s+"), "")
    val truncated = notice.title.contains("…") || notice.title.contains("...")
    if (truncated || compact.length < 12) return notice.url
    return compact
}

private fun score(notice: Notice): Int {
    var value = notice.title.length
    if (notice.signupText != null) value += 40
    value -= SourceCatalog.indexOf(notice.sourceId)
    return value
}

private fun Notice.toEntity(firstSeenAt: Long, updatedAt: Long) = NoticeEntity(
    url = url,
    title = title,
    publishedOn = publishedOn,
    sourceId = sourceId,
    sourceName = sourceName,
    district = district,
    employment = employment.name,
    stage = stage.name,
    headcount = headcount,
    signupText = signupText,
    excerpt = excerpt,
    firstSeenAt = firstSeenAt,
    updatedAt = updatedAt,
    conditions = conditions,
    exam = exam,
    recruitChannel = recruitChannel.name,
    summarized = summarized,
    briefByLlm = briefByLlm,
    salaryMonthly = salaryMonthly,
)
