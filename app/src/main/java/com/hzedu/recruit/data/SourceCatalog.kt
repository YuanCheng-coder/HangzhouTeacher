package com.hzedu.recruit.data

import com.hzedu.recruit.model.SourceMode

data class OfficialSource(
    val id: String,
    val name: String,
    val district: String,
    val base: String,
    val columnUrl: String,
    val webId: String,
    val tplSetId: String,
    val pageId: String,
    val tagId: String,
    val mode: SourceMode,
    val pages: Int,
)

data class SignupPortal(
    val name: String,
    val url: String,
    val note: String,
)

/**
 * 参数来自各政府站栏目页公开的 jpaas 列表接口。
 * 余杭、临平、富阳、建德的岗位经常只发在报名系统里，见 [portals]。
 */
object SourceCatalog {
    val districts = listOf(
        "市本级",
        "上城区",
        "拱墅区",
        "西湖区",
        "滨江区",
        "萧山区",
        "余杭区",
        "临平区",
        "钱塘区",
        "富阳区",
        "临安区",
        "桐庐县",
        "淳安县",
        "建德市",
    )
    val sources: List<OfficialSource> = listOf(
        OfficialSource(
            id = "city-edu",
            name = "市教育局·教师招聘",
            district = "市本级",
            base = "https://edu.hangzhou.gov.cn",
            columnUrl = "https://edu.hangzhou.gov.cn/col/col1228921906/index.html",
            webId = "3257",
            tplSetId = "19EnHmi9Yzh8Bq7CioZDA",
            pageId = "1228921906",
            tagId = "当前栏目list",
            mode = SourceMode.DEDICATED,
            pages = 1,
        ),
        OfficialSource(
            id = "city-hrss",
            name = "市人社局·招聘公告",
            district = "市本级",
            base = "https://hrss.hangzhou.gov.cn",
            columnUrl = "https://hrss.hangzhou.gov.cn/col/col1229782005/index.html",
            webId = "3163",
            tplSetId = "clJESumZainQpjpBI3Qsd",
            pageId = "1229782005",
            tagId = "分页列表",
            mode = SourceMode.MIXED,
            pages = 2,
        ),
        OfficialSource(
            id = "shangcheng",
            name = "上城区·招聘信息",
            district = "上城区",
            base = "https://www.hzsc.gov.cn",
            columnUrl = "https://www.hzsc.gov.cn/col/col1497142/index.html",
            webId = "2208",
            tplSetId = "OTrLUGcDas9uLu1xV8413",
            pageId = "1497142",
            tagId = "信息列表",
            mode = SourceMode.MIXED,
            pages = 3,
        ),
        OfficialSource(
            id = "gongshu",
            name = "拱墅区·人事人才",
            district = "拱墅区",
            base = "https://www.gongshu.gov.cn",
            columnUrl = "https://www.gongshu.gov.cn/col/col1230541/index.html",
            webId = "2096",
            tplSetId = "twgFdvK8tDtEnAde8Gpsj",
            pageId = "1230541",
            tagId = "AJAX列表分页",
            mode = SourceMode.MIXED,
            pages = 2,
        ),
        OfficialSource(
            id = "xihu",
            name = "西湖区·学校招聘",
            district = "西湖区",
            base = "https://www.hzxh.gov.cn",
            columnUrl = "https://www.hzxh.gov.cn/col/col1228967836/index.html",
            webId = "1838",
            tplSetId = "wBnYzsSjnCAXcEg2xsahR",
            pageId = "1228967836",
            tagId = "右侧列表",
            mode = SourceMode.MIXED,
            pages = 2,
        ),
        OfficialSource(
            id = "binjiang",
            name = "滨江区·教育公告",
            district = "滨江区",
            base = "https://www.hhtz.gov.cn",
            columnUrl = "https://www.hhtz.gov.cn/col/col1229886995/index.html",
            webId = "2945",
            tplSetId = "quSyqDUrFfjv1nGRQhEEH",
            pageId = "1229886995",
            tagId = "阳光政务_分页列表",
            mode = SourceMode.MIXED,
            pages = 2,
        ),
        OfficialSource(
            id = "xiaoshan",
            name = "萧山区·教师招考",
            district = "萧山区",
            base = "https://www.xiaoshan.gov.cn",
            columnUrl = "https://www.xiaoshan.gov.cn/col/col1228964830/index.html",
            webId = "2243",
            tplSetId = "GazmxWZitZXDWHJedYwxo",
            pageId = "1228964830",
            tagId = "当前栏目列表",
            mode = SourceMode.DEDICATED,
            pages = 1,
        ),
        OfficialSource(
            id = "linan",
            name = "临安区·教育信息",
            district = "临安区",
            base = "https://www.linan.gov.cn",
            columnUrl = "https://www.linan.gov.cn/col/col1229261119/index.html",
            webId = "2242",
            tplSetId = "VuAIYKXLw7THdhTjKO2yP",
            pageId = "1229261119",
            tagId = "信息列表",
            mode = SourceMode.MIXED,
            pages = 1,
        ),
        OfficialSource(
            id = "tonglu",
            name = "桐庐县·教师管理",
            district = "桐庐县",
            base = "https://www.tonglu.gov.cn",
            columnUrl = "https://www.tonglu.gov.cn/col/col1229737521/index.html",
            webId = "3024",
            tplSetId = "cdsVf5PoZxdJdViAw6fdi",
            pageId = "1229737521",
            tagId = "列表",
            mode = SourceMode.MIXED,
            pages = 1,
        ),
        OfficialSource(
            id = "qiantang",
            name = "钱塘区·重要公告",
            district = "钱塘区",
            base = "https://www.qiantang.gov.cn",
            columnUrl = "https://www.qiantang.gov.cn/col/col1657687/index.html",
            webId = "3176",
            tplSetId = "0ZBvCXCKwwIstYiI5LRg9",
            pageId = "1657687",
            tagId = "列表页",
            mode = SourceMode.MIXED,
            pages = 2,
        ),
        OfficialSource(
            id = "chunan",
            name = "淳安县·通知公告",
            district = "淳安县",
            base = "https://www.qdh.gov.cn",
            columnUrl = "https://www.qdh.gov.cn/col/col1289604/index.html",
            webId = "2241",
            tplSetId = "amBdbt7RF5hHvSEVeduPl",
            pageId = "1289604",
            tagId = "文章列表",
            mode = SourceMode.MIXED,
            pages = 2,
        ),
    )

    val portals: List<SignupPortal> = listOf(
        SignupPortal("杭州市教师招聘报名", "https://jszp.hzedu.gov.cn/", "市教育局所属事业单位"),
        SignupPortal("萧山区教师报考", "https://xsjy.pta.zj.cn:8009", "萧山教育局"),
        SignupPortal("余杭区教师招考", "https://jszk-jyj.hzyuhang.cn:49355/", "余杭教育局"),
        SignupPortal("临平区教师招考", "https://jszk.hzlpjy.cn/", "临平教育局"),
        SignupPortal("滨江区编外报名", "https://jy.hhtz.gov.cn:18081/social-recruitment/", "滨江教育系统"),
        SignupPortal("钱塘区教师招聘", "http://qtqjyjzp.ehrel.com/apply/index.action", "钱塘教育局"),
        SignupPortal("富阳区教师报名", "https://zp.fyjy.gov.cn", "富阳教育局"),
        SignupPortal("临安区教师报名", "https://lajy.pta.zj.cn:8082", "临安教育局"),
        SignupPortal("建德市人事报名", "https://jd.pta.zj.cn:8003", "建德人事考试"),
        SignupPortal("拱墅区教师招聘", "https://gs.pta.zj.cn:8111", "拱墅教育局"),
    )

    fun indexOf(sourceId: String): Int = sources.indexOfFirst { it.id == sourceId }.let { if (it < 0) 99 else it }

    fun portalFor(district: String): SignupPortal? {
        val key = when (district) {
            "市本级" -> "杭州"
            else -> district.removeSuffix("区").removeSuffix("县").removeSuffix("市")
        }
        if (key.isBlank()) return null
        return portals.firstOrNull { key in it.name }
    }
}
