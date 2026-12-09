package com.teacherapp.muallimi.ui

import com.teacherapp.muallimi.domain.ApiError
import com.teacherapp.muallimi.domain.EventOut
import com.teacherapp.muallimi.domain.isoDate

/** Cancel / restore one lecture. A cancelled lecture stays in the calendar (shown disabled). Returns true when something changed. */
suspend fun MuState.cancelLecture(e: EventOut, on: Boolean): Boolean {
    if (on && !confirm("إلغاء الحصة", "سيتم إلغاء \"${Fmt.evTitle(e)}\" الساعة ${Fmt.tm(e.start)}${if (e.repeat == "weekly") " لهذا اليوم فقط" else ""}. تبقى ظاهرة في الجدول كملغاة ولا تُحتسب ضمن عدد حصص الطالب.")) return false
    try { api { cancelOne(tid, e.id, e.occ, on) } } catch (x: ApiError) { toast(x.message ?: "", "warn"); return false }
    toast(if (on) "تم إلغاء الحصة" else "تمت إعادة تفعيل الحصة", "ok"); return true
}

/** The one-tap "whole day" button. */
suspend fun MuState.runDayAction(day: String, a: Fmt.DayAction): Boolean {
    val ok = confirm(if (a.undo) "إعادة تفعيل الحصص" else "إلغاء كل حصص اليوم",
        if (a.undo) "سيتم إعادة تفعيل ${a.n} حصة ملغاة في هذا اليوم." else "سيتم إلغاء ${a.n} حصة لم تنتهِ بعد في هذا اليوم. تبقى ظاهرة في الجدول كملغاة ولا تُحتسب ضمن عدد حصص الطلاب.")
    if (!ok) return false
    try { api { cancelDay(tid, day, a.undo) } } catch (x: ApiError) { toast(x.message ?: "", "warn"); return false }
    toast(if (a.undo) "تمت إعادة التفعيل" else "تم إلغاء الحصص", "ok"); return true
}
