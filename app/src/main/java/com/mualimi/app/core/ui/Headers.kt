package com.mualimi.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mualimi.app.presentation.theme.AppColors

/** Teal header with "‹ رجوع" at the start (design: sub-screens such as forms and details). */
@Composable
fun BackHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().background(AppColors.Primary).padding(horizontal = 16.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("‹ رجوع", Modifier.clickable(onClick = onBack).padding(vertical = 4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
        Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
        if (action != null) Text(action, Modifier.clickable(onClick = onAction).padding(vertical = 4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
        else Spacer(Modifier.width(48.dp))
    }
}

/** Chip used inside the teal header (selected = white fill, otherwise outlined in white). */
@Composable
fun HeaderChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(99.dp)
    Text(
        text,
        Modifier.clip(shape).background(if (selected) Color.White else Color.Transparent)
            .border(1.5.dp, if (selected) Color.White else Color(0xFF9FD3CD), shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
        color = if (selected) AppColors.Primary else Color.White,
        style = MaterialTheme.typography.labelSmall,
    )
}
