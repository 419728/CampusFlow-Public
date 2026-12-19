package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R

enum class SupportedSchool(
    val code: String,
    val shortName: String,
    val fullName: String,
    val baseUrl: String,
    @DrawableRes val logoResId: Int,
    val websiteNote: String
) {
    TCFSH(
        code = "193302",
        shortName = "臺中一中",
        fullName = "臺中市立臺中第一高級中等學校",
        baseUrl = "https://tchs.mlife.org.tw",
        logoResId = R.drawable.ic_school_emblem_tcfsh,
        websiteNote = "校務系統主機：tchs.mlife.org.tw · 代碼 193302"
    ),
    TCGS(
        code = "193301",
        shortName = "臺中女中",
        fullName = "臺中市立臺中女子高級中等學校",
        baseUrl = "https://tchs.mlife.org.tw",
        logoResId = R.drawable.ic_school_emblem_tcgs,
        websiteNote = "校務系統主機：tchs.mlife.org.tw · 代碼 193301"
    ),
    TCSSH(
        code = "194303",
        shortName = "臺中二中",
        fullName = "臺中市立臺中第二高級中等學校",
        baseUrl = "https://tchs.mlife.org.tw",
        logoResId = R.drawable.ic_school_emblem_tcssh,
        websiteNote = "校務系統主機：tchs.mlife.org.tw · 代碼 194303"
    ),
    SSSH(
        code = "064328",
        shortName = "新社高中",
        fullName = "臺中市立新社高級中學",
        baseUrl = "https://tchs.mlife.org.tw",
        logoResId = R.drawable.ic_school_emblem_sssh,
        websiteNote = "校務系統主機：tchs.mlife.org.tw · 代碼 064328"
    );

    companion object {
        fun findByCode(code: String): SupportedSchool {
            return entries.find { it.code == code } ?: TCFSH
        }
    }
}
