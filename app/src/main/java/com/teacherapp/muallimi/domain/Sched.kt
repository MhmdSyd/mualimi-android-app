package com.teacherapp.muallimi.domain

/** Text of a student's weekly schedule: "السبت - الثلاثاء . الساعة : 8:30 م" (port of sched.js). */
object Sched {
    private val NAMES = mapOf(6 to "السبت", 0 to "الأحد", 1 to "الاثنين", 2 to "الثلاثاء", 3 to "الأربعاء", 4 to "الخميس", 5 to "الجمعة")
    private val ORDER = listOf(6, 0, 1, 2, 3, 4, 5)   // Saturday first

    /** "20:30" -> "8:30 م", "08:00" -> "8 ص" */
    fun time(t: String): String {
        val (h, m) = t.split(":").map { it.toInt() }; val h12 = if (h % 12 == 0) 12 else h % 12
        return "$h12${if (m != 0) ":" + m.toString().padStart(2, '0') else ""} ${if (h >= 12) "م" else "ص"}"
    }

    private class Seg(val time: String, val group: Boolean, val days: MutableSet<Int> = mutableSetOf())

    /** one segment per time (days sharing a time are merged) */
    fun text(lectures: List<LectureBrief>): String {
        val seg = LinkedHashMap<String, Seg>()
        lectures.forEach { l -> val k = l.time + "|" + (if (l.group) 1 else 0); seg.getOrPut(k) { Seg(l.time, l.group) }.days.addAll(l.days) }
        val list = seg.values.map { s -> s to ORDER.filter { it in s.days } }.filter { it.second.isNotEmpty() }
            .sortedWith(compareBy<Pair<Seg, List<Int>>> { ORDER.indexOf(it.second[0]) }.thenBy { it.first.time })
        val many = list.size > 1
        return list.joinToString(" - ") { (s, days) -> days.joinToString(" - ") { NAMES[it]!! } + (if (many) " : الساعة " else " . الساعة : ") + time(s.time) + (if (s.group) " (جماعية)" else "") }
    }
}
