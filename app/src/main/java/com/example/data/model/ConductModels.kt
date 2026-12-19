package com.example.data.model

data class RewardRecord(
    val syear: Int,
    val seme: Int,
    val fact: String,
    val desc: String = "",
    val majorMerit: Int = 0,    // 大功 (reward1)
    val minorMerit: Int = 0,    // 小功 (reward2)
    val commendation: Int = 0,  // 嘉獎 (reward3)
    val majorDemerit: Int = 0,  // 大過 (reward4)
    val minorDemerit: Int = 0,  // 小過 (reward5)
    val warning: Int = 0,       // 警告 (reward6)
    val cancel: String = "",
    val cancelDate: String = ""
) {
    val totalMeritsCount: Int
        get() = commendation + minorMerit * 3 + majorMerit * 9
    val totalDemeritsCount: Int
        get() = warning + minorDemerit * 3 + majorDemerit * 9
    val summaryText: String
        get() {
            val list = mutableListOf<String>()
            if (majorMerit > 0) list.add("大功 $majorMerit")
            if (minorMerit > 0) list.add("小功 $minorMerit")
            if (commendation > 0) list.add("嘉獎 $commendation")
            if (majorDemerit > 0) list.add("大過 $majorDemerit")
            if (minorDemerit > 0) list.add("小過 $minorDemerit")
            if (warning > 0) list.add("警告 $warning")
            return if (list.isEmpty()) "無獎懲紀錄" else list.joinToString("、")
        }
    val isPositive: Boolean
        get() = majorMerit > 0 || minorMerit > 0 || commendation > 0
}

data class AbsenceRecord(
    val syear: Int,
    val seme: Int,
    val date: String,
    val morning: String = "",
    val flagRaising: String = "",
    val lessons: List<String> = emptyList(), // lessons 1..8
    val rest: String = ""
) {
    val nonBlankPeriodsCount: Int
        get() {
            var count = 0
            if (morning.isNotBlank()) count++
            if (flagRaising.isNotBlank()) count++
            if (rest.isNotBlank()) count++
            count += lessons.count { it.isNotBlank() }
            return count
        }
}
