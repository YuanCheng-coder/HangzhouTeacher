package com.hzedu.recruit.model

fun employmentLabel(employment: Employment): String = when (employment) {
    Employment.ESTABLISHMENT -> "编制"
    Employment.CONTRACT -> "编外"
    Employment.OTHER -> "未注明"
}

fun channelLabel(channel: RecruitChannel): String = when (channel) {
    RecruitChannel.SOCIAL -> "社招"
    RecruitChannel.CAMPUS -> "校招"
    RecruitChannel.BOTH -> "都有"
    RecruitChannel.UNKNOWN -> "未写明"
}

fun stageLabel(stage: Stage): String = when (stage) {
    Stage.OPENING -> "公告"
    Stage.PROGRESS -> "进展"
    Stage.PUBLICITY -> "公示"
    Stage.OTHER -> "其他"
}

fun formatMonthDay(iso: String?): String {
    if (iso.isNullOrBlank() || iso.length < 10) return "日期待定"
    val month = iso.substring(5, 7).toIntOrNull() ?: return iso
    val day = iso.substring(8, 10).toIntOrNull() ?: return iso
    return "${month}月${day}日"
}
