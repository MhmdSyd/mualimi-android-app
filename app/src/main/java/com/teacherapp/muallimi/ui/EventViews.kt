package com.teacherapp.muallimi.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teacherapp.muallimi.domain.EventOut

/** a lecture row with its cancel / restore button (home screen "جدول اليوم") */
@Composable
fun LectureRow(e: EventOut, onCancel: () -> Unit, onRestore: () -> Unit) {
    val past = Fmt.isPast(e)
    MuCard(Modifier.fillMaxWidth(), bg = if (e.cancelled) Mu.CancelBg else if (past) Mu.PastBg else Mu.Card, alpha = if (e.cancelled) .75f else 1f) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(Fmt.evTitle(e), fontWeight = if (e.cancelled) FontWeight.SemiBold else FontWeight.Bold, color = if (e.cancelled) Mu.PastDayInk else Mu.Ink,
                textDecoration = if (e.cancelled) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
            Muted(Fmt.tm(e.start))
        }
        Muted(Fmt.evWho(e) + " · ${e.duration} دقيقة" + (if (e.location.isNotEmpty()) " · " + e.location else ""))
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            if (e.cancelled) Badge("ملغاة", "gr") else if (past) Badge("انتهت", "gr") else Spacer(Modifier.width(1.dp))
            if (e.cancelled) BtnSecondary("إعادة تفعيل", onRestore, height = 40.dp) else BtnSecondary("إلغاء الحصة", onCancel, danger = true, height = 40.dp)
        }
    }
}
