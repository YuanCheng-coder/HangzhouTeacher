package com.hzedu.recruit.model

enum class Employment {
    ESTABLISHMENT,
    CONTRACT,
    OTHER,
}

enum class Stage {
    OPENING,
    PROGRESS,
    PUBLICITY,
    OTHER,
}

enum class SourceMode {
    /** 栏目本身就是教师招聘，保留招聘流程信息。 */
    DEDICATED,

    /** 栏目混有其他招考，只留下教师岗位。 */
    MIXED,
}

enum class RecruitChannel {
    SOCIAL,
    CAMPUS,
    BOTH,
    UNKNOWN,
}

data class Notice(
    val url: String,
    val title: String,
    val publishedOn: String?,
    val sourceId: String,
    val sourceName: String,
    val district: String,
    val employment: Employment,
    val stage: Stage,
    val headcount: Int?,
    val salaryMonthly: Int? = null,
    val signupText: String?,
    val excerpt: String?,
    val firstSeenAt: Long,
    val conditions: String? = null,
    val exam: String? = null,
    val recruitChannel: RecruitChannel = RecruitChannel.UNKNOWN,
    val summarized: Boolean = false,
    val briefByLlm: Boolean = false,
)
