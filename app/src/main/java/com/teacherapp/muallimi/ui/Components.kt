package com.teacherapp.muallimi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ---- UI kit: the web app's CSS classes (.h .c .b .s .i .l .bd .t .ch .seg .m) as composables ---- */

private val noRipple get() = MutableInteractionSource()

@Composable
fun Tap(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    Box(modifier.clickable(enabled = enabled, onClick = onClick)) { content() }
}

/** .h - green page header. With [back] shows "‹ رجوع". */
@Composable
fun MuHeader(title: String, back: (() -> Unit)? = null, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().background(Mu.Pri).padding(horizontal = 16.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        if (back != null) {
            Text("‹ رجوع", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = back).padding(vertical = 2.dp))
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (action != null) action() else Spacer(Modifier.width(1.dp))
        } else {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            action?.invoke()
        }
    }
}

/** .c - white card */
@Composable
fun MuCard(modifier: Modifier = Modifier, bg: Color = Mu.Card, border: Color = Mu.Line, accent: Color? = null, onClick: (() -> Unit)? = null, alpha: Float = 1f, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    var m = modifier.alpha(alpha).background(bg, shape).border(1.dp, border, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    val inner: @Composable () -> Unit = { Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content) }
    if (accent == null) Box(m) { inner() }
    else Row(m.height(IntrinsicSize.Min)) { // right accent bar (border-right: 6px solid ...)
        Box(Modifier.fillMaxHeight().width(6.dp).background(accent, RoundedCornerShape(topStart = 14.dp, bottomStart = 0.dp)))
        Box(Modifier.weight(1f)) { inner() }
    }
}

/** .b - main button */
@Composable
fun BtnPrimary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 48.dp, fontSize: Int = 16) {
    Box(modifier.heightIn(min = height).alpha(if (enabled) 1f else .5f).background(Mu.Pri, RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** .s - outlined button; danger = red */
@Composable
fun BtnSecondary(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, height: Dp = 48.dp, fontSize: Int = 16) {
    val c = if (danger) Mu.Red else Mu.Pri
    Box(modifier.heightIn(min = height).alpha(if (enabled) 1f else .5f).background(Color.White, RoundedCornerShape(12.dp)).border(1.5.dp, c, RoundedCornerShape(12.dp))
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Text(text, color = c, fontSize = fontSize.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** .link - text button */
@Composable
fun LinkBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Int = 14) {
    Text(text, color = Mu.Pri, fontSize = size.sp, fontWeight = FontWeight.SemiBold, modifier = modifier.clickable(onClick = onClick).padding(vertical = 6.dp))
}

/** .l - field label */
@Composable
fun Label(text: String, modifier: Modifier = Modifier) = Text(text, color = Mu.Mut, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = modifier)

/** .t - small muted text */
@Composable
fun Muted(text: String, modifier: Modifier = Modifier, color: Color = Mu.Mut, align: TextAlign? = null, size: Int = 13, maxLines: Int = Int.MAX_VALUE) =
    Text(text, color = color, fontSize = size.sp, modifier = modifier, textAlign = align, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

@Composable
fun ErrText(text: String) { if (text.isNotEmpty()) Text(text, color = Mu.Red, fontSize = 14.sp) }

/** .bd - status badge. kind: g / o / rd / gr */
@Composable
fun Badge(text: String, kind: String) {
    val (bg, fg) = when (kind) { "g" -> Mu.GreenBg to Mu.GreenFg; "o" -> Mu.OrangeBg to Mu.OrangeFg; "rd" -> Mu.RedBg to Mu.RedFg; else -> Mu.GrayBg to Mu.GrayFg }
    Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.background(bg, RoundedCornerShape(99.dp)).padding(horizontal = 10.dp, vertical = 2.dp))
}

/** .i - text input with its label */
@Composable
fun MuField(
    label: String?, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", ltr: Boolean = false,
    password: Boolean = false, keyboard: KeyboardType = KeyboardType.Text, multiline: Boolean = false, enabled: Boolean = true
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) Label(label)
        val style = TextStyle(fontFamily = CairoFamily, fontSize = 16.sp, color = Mu.Ink,
            textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content, textAlign = if (ltr) TextAlign.Right else TextAlign.Start)
        BasicTextField(
            value = value, onValueChange = onChange, enabled = enabled, textStyle = style, cursorBrush = SolidColor(Mu.Pri),
            singleLine = !multiline, minLines = if (multiline) 2 else 1,
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboard),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = if (multiline) 70.dp else 44.dp).background(Color.White, RoundedCornerShape(10.dp))
                    .border(1.5.dp, Mu.Bd, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = if (multiline) 8.dp else 0.dp),
                    contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, color = Color(0xFF8AA09D), fontSize = 16.sp,
                        textAlign = if (ltr) TextAlign.Right else TextAlign.Start, modifier = if (ltr) Modifier.fillMaxWidth() else Modifier)
                    inner()
                }
            }
        )
    }
}

/** .ch - rounded chip / toggle */
@Composable
fun Chip(text: String, onClick: () -> Unit, selected: Boolean = false, on: Boolean = false, ghost: Boolean = false) {
    val bg = when { selected -> Mu.Pri; ghost -> Color.Transparent; else -> Color.White }
    val fg = when { selected -> Color.White; ghost -> Color.White; on -> Mu.Pri; else -> Mu.Ink }
    val bd = when { selected -> Mu.Pri; ghost -> Color(0xFF9FD3CD); on -> Mu.Pri; else -> Mu.Bd }
    Text(text, color = fg, fontSize = 14.sp, fontWeight = if (on || selected) FontWeight.Bold else FontWeight.SemiBold,
        modifier = Modifier.background(bg, RoundedCornerShape(99.dp)).border(1.5.dp, bd, RoundedCornerShape(99.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp))
}

/** .seg - segmented control. items: label to enabled */
@Composable
fun Segmented(items: List<String>, active: Int, onPick: (Int) -> Unit, disabled: Set<Int> = emptySet()) {
    Row(Modifier.fillMaxWidth().background(Mu.GrayBg, RoundedCornerShape(12.dp)).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { i, t ->
            val dis = i in disabled
            Box(Modifier.weight(1f).heightIn(min = 44.dp).background(if (i == active) Mu.Pri else Color.Transparent, RoundedCornerShape(10.dp)).clickable(enabled = !dis) { onPick(i) }, contentAlignment = Alignment.Center) {
                Text(t, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (dis) Color(0xFF8AA09D) else if (i == active) Color.White else Mu.Ink)
            }
        }
    }
}

/* ---- modal dialogs (.m): a scrim over the whole screen with a card, like the web app ---- */
@Composable
fun ModalScrim(onDismiss: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Mu.Scrim).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss?.invoke() }.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).background(Color.White, RoundedCornerShape(14.dp)).border(1.dp, Mu.Line, RoundedCornerShape(14.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** What is currently shown on top of a screen. Set through MuState.confirm / choice / password (they suspend until answered). */
sealed class Dlg {
    class Confirm(val title: String, val body: String, val done: (Boolean) -> Unit) : Dlg()
    class Password(val title: String, val body: String, val confirm: Boolean, val optional: Boolean, val done: (String?) -> Unit) : Dlg()
    class Input(val title: String, val placeholder: String, val initial: String, val done: (String?) -> Unit) : Dlg()
    /** add / edit a saved meeting link; submit returns "" on success or an error text shown inside the dialog */
    class Link(val title: String, val name0: String, val url0: String, val submit: suspend (String, String) -> String, val done: (Boolean) -> Unit) : Dlg()
    class Choice(val title: String, val body: String, val opts: List<Triple<String, String, Boolean>>, val done: (String?) -> Unit) : Dlg() // label, value, primary?
}

@Composable
fun DialogHost(d: Dlg?) {
    when (d) {
        null -> {}
        is Dlg.Confirm -> ModalScrim {
            Text(d.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Muted(d.body)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BtnPrimary("تأكيد", { d.done(true) }, Modifier.weight(1f)); BtnSecondary("إلغاء", { d.done(false) }, Modifier.weight(1f))
            }
        }
        is Dlg.Password -> {
            var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }; var e by remember { mutableStateOf("") }
            ModalScrim {
                Text(d.title, fontSize = 18.sp, fontWeight = FontWeight.Bold); Muted(d.body)
                MuField(null, p1, { p1 = it }, ltr = true, password = true, placeholder = "كلمة السر")
                if (d.confirm) MuField(null, p2, { p2 = it }, ltr = true, password = true, placeholder = "أعد كتابة كلمة السر")
                ErrText(e)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BtnPrimary("تأكيد", {
                        when {
                            p1.isEmpty() && !d.optional -> e = "أدخل كلمة السر"
                            d.confirm && p1.length < 8 -> e = "كلمة السر 8 أحرف على الأقل"
                            d.confirm && p1 != p2 -> e = "كلمتا السر غير متطابقتين"
                            else -> d.done(p1)
                        }
                    }, Modifier.weight(1f))
                    BtnSecondary("إلغاء", { d.done(null) }, Modifier.weight(1f))
                }
            }
        }
        is Dlg.Link -> {
            var n by remember { mutableStateOf(d.name0) }; var u by remember { mutableStateOf(d.url0) }; var e by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()
            ModalScrim {
                Text(d.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                MuField("اسم الرابط", n, { if (it.length <= 60) n = it }, placeholder = "مثال: رابط الصف الأول")
                MuField("الرابط", u, { u = it }, ltr = true, placeholder = "https://...", keyboard = KeyboardType.Uri)
                ErrText(e)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BtnPrimary("حفظ", { scope.launch { val r = d.submit(n, u); if (r.isEmpty()) d.done(true) else e = r } }, Modifier.weight(1f)); BtnSecondary("إلغاء", { d.done(false) }, Modifier.weight(1f))
                }
            }
        }
        is Dlg.Input -> {
            var v by remember { mutableStateOf(d.initial) }
            ModalScrim {
                Text(d.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                MuField(null, v, { v = it }, placeholder = d.placeholder)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BtnPrimary("تأكيد", { d.done(v) }, Modifier.weight(1f)); BtnSecondary("إلغاء", { d.done(null) }, Modifier.weight(1f))
                }
            }
        }
        is Dlg.Choice -> ModalScrim {
            Text(d.title, fontSize = 18.sp, fontWeight = FontWeight.Bold); Muted(d.body)
            d.opts.forEach { (l, v, primary) -> if (primary) BtnPrimary(l, { d.done(v) }, Modifier.fillMaxWidth()) else BtnSecondary(l, { d.done(v) }, Modifier.fillMaxWidth(), danger = l.contains("هذا")) }
            BtnSecondary("إلغاء", { d.done(null) }, Modifier.fillMaxWidth())
        }
    }
}

/* ---- in-app messages: small, centered, floating above the bottom bar, 50% transparent ---- */
class ToastMsg(val id: Long, val text: String, val type: String, val key: String)

@Composable
fun ToastHost(toasts: List<ToastMsg>, bottomPadding: Dp, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(bottom = bottomPadding), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        toasts.forEach { t ->
            val accent = when (t.type) { "warn" -> Color(0xFFF87171); "ok" -> Color(0xFF4ADE80); else -> Mu.Pri }
            Row(Modifier.widthIn(max = 320.dp).height(IntrinsicSize.Min).background(Color(0x80000000), RoundedCornerShape(14.dp))) {
                Box(Modifier.fillMaxHeight().width(3.dp).background(accent))
                Text(t.text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 19.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            }
        }
    }
}

/* ---- pickers ---- */
/** select-like box (the web <select class="i">) */
@Composable
fun <T> MuSelect(label: String?, value: T, options: List<Pair<String, T>>, onPick: (T) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) Label(label)
        Box {
            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).background(Color.White, RoundedCornerShape(10.dp)).border(1.5.dp, Mu.Bd, RoundedCornerShape(10.dp))
                .clickable { open = true }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(options.firstOrNull { it.second == value }?.first ?: "", fontSize = 16.sp, modifier = Modifier.weight(1f)); Text("▾", color = Mu.Mut)
            }
            androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Color.White) {
                options.forEach { (l, v) -> androidx.compose.material3.DropdownMenuItem(text = { Text(l, fontSize = 16.sp) }, onClick = { onPick(v); open = false }) }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String?, value: java.time.LocalDate?, onChange: (java.time.LocalDate?) -> Unit, modifier: Modifier = Modifier, clearable: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) Label(label)
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).background(Color.White, RoundedCornerShape(10.dp)).border(1.5.dp, Mu.Bd, RoundedCornerShape(10.dp))
            .clickable { open = true }.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(value?.let { Fmt.dFull(it) } ?: "—", fontSize = 16.sp, color = if (value == null) Mu.Mut else Mu.Ink, modifier = Modifier.weight(1f))
            if (clearable && value != null) Text("✕", color = Mu.Mut, modifier = Modifier.clickable { onChange(null) }.padding(start = 8.dp))
        }
    }
    if (open) {
        val init = (value ?: java.time.LocalDate.now()).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = init)
        androidx.compose.material3.DatePickerDialog(onDismissRequest = { open = false },
            confirmButton = { LinkBtn("تأكيد", { state.selectedDateMillis?.let { onChange(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()) }; open = false }, Modifier.padding(12.dp), 16) },
            dismissButton = { LinkBtn("إلغاء", { open = false }, Modifier.padding(12.dp), 16) }) { androidx.compose.material3.DatePicker(state) }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String?, value: java.time.LocalTime, onChange: (java.time.LocalTime) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) Label(label)
        Box(Modifier.fillMaxWidth().heightIn(min = 44.dp).background(Color.White, RoundedCornerShape(10.dp)).border(1.5.dp, Mu.Bd, RoundedCornerShape(10.dp))
            .clickable { open = true }.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) { Text(Fmt.tm(value), fontSize = 16.sp) }
    }
    if (open) {
        val state = androidx.compose.material3.rememberTimePickerState(value.hour, value.minute, is24Hour = false)
        androidx.compose.material3.AlertDialog(onDismissRequest = { open = false }, containerColor = Color.White,
            confirmButton = { LinkBtn("تأكيد", { onChange(java.time.LocalTime.of(state.hour, state.minute)); open = false }, Modifier.padding(8.dp), 16) },
            dismissButton = { LinkBtn("إلغاء", { open = false }, Modifier.padding(8.dp), 16) },
            text = { androidx.compose.material3.TimePicker(state) })
    }
}
