package com.hiitmedaddy.app.ui.builder

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.RepeatButton
import com.hiitmedaddy.app.ui.components.Stepper
import com.hiitmedaddy.app.ui.components.TypeTile
import com.hiitmedaddy.app.ui.components.rememberImageBitmap
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.ui.theme.PhaseColors
import com.hiitmedaddy.core.model.MAX_SETS
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.Preset
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.formatStepperDuration
import com.hiitmedaddy.core.model.summary
import com.hiitmedaddy.core.model.toIntervals

/** Name (custom intervals only), description and image for one interval. */
@Composable
fun IntervalDetailsDialog(
    title: String,
    name: String?,
    description: String?,
    imagePath: String?,
    picker: ImagePicker,
    onDismiss: () -> Unit,
    onConfirm: (name: String?, description: String?, imagePath: String?) -> Unit,
) {
    var nameText by remember { mutableStateOf(TextFieldValue(name.orEmpty(), TextRange(0, name.orEmpty().length))) }
    var desc by remember { mutableStateOf(description.orEmpty()) }
    var image by remember { mutableStateOf(imagePath) }
    val bitmap = rememberImageBitmap(image)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (name != null) {
                    OutlinedTextField(
                        value = nameText,
                        onValueChange = { if (it.text.length <= 40) nameText = it },
                        label = { Text("Name") },
                        placeholder = { Text("e.g. Burpees") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { if (it.length <= 120) desc = it },
                    label = { Text("Description") },
                    placeholder = { Text("e.g. Land soft, chest up") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().then(if (name == null) Modifier.focusRequester(focus) else Modifier),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Hiit.Control),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bitmap != null) {
                            Image(bitmap, contentDescription = "Interval image", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(HiitIcons.Image, contentDescription = null, tint = Hiit.TextFaint, modifier = Modifier.size(24.dp))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { picker.pickFromGallery { image = it } }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                                Text("Gallery")
                            }
                            OutlinedButton(onClick = { picker.takePhoto { image = it } }, contentPadding = PaddingValues(horizontal = 12.dp)) {
                                Text("Camera")
                            }
                        }
                        if (image != null) {
                            TextButton(onClick = { image = null }) { Text("Remove image", color = Hiit.Red) }
                        }
                    }
                }
                Text("Shown on the phone during this interval.", style = HiitType.body(12), color = Hiit.TextMuted)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(nameText.text.trim().takeIf { name != null }, desc.trim(), image) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TypePickerDialog(current: PhaseType, onDismiss: () -> Unit, onPick: (PhaseType) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Interval type") },
        text = {
            Column {
                PhaseType.entries.forEach { type ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (type == current) Hiit.Control else Hiit.Surface.copy(alpha = 0f))
                            .clickable { onPick(type) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        TypeTile(type)
                        Text(type.label, style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.weight(1f))
                        if (type == current) Icon(HiitIcons.Check, contentDescription = "Selected", tint = Hiit.OrangeLight, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** "Number of sets" for a custom list, plus the rest inserted between repeats. */
@Composable
fun SetsDialog(
    sets: Int,
    restBetweenSetsSec: Int,
    onDismiss: () -> Unit,
    onConfirm: (sets: Int, restBetweenSetsSec: Int) -> Unit,
) {
    var text by remember { mutableStateOf(TextFieldValue(sets.toString(), TextRange(0, sets.toString().length))) }
    var rest by remember { mutableIntStateOf(restBetweenSetsSec) }
    val value = text.text.toIntOrNull()
    val valid = value != null && value in 1..MAX_SETS
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun setValue(n: Int) {
        val s = n.coerceIn(1, MAX_SETS).toString()
        text = TextFieldValue(s, TextRange(s.length))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Number of sets") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RepeatButton("−", "Fewer sets", { setValue((value ?: 1) - 1) })
                    OutlinedTextField(
                        value = text,
                        onValueChange = { if (it.text.length <= 2) text = it },
                        singleLine = true,
                        textStyle = HiitType.display(22).copy(textAlign = TextAlign.Center, color = Hiit.Text),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !valid,
                        modifier = Modifier.weight(1f).focusRequester(focus),
                    )
                    RepeatButton("+", "More sets", { setValue((value ?: 0) + 1) })
                }
                Text("The list is one set; it repeats this many times. Prepare runs once at the start and cool down once at the end.", style = HiitType.body(12), color = Hiit.TextMuted)
                HorizontalDivider(color = Hiit.Divider)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rest between sets", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text)
                        Text("0 = none", style = HiitType.body(12), color = Hiit.TextMuted)
                    }
                    Stepper(
                        value = formatStepperDuration(rest),
                        onMinus = { rest = BuilderViewModel.stepped(rest, -1).coerceAtLeast(0) },
                        onPlus = { rest = BuilderViewModel.clampDuration(BuilderViewModel.stepped(rest, 1), 0) },
                        onValueClick = {},
                        valueDescription = "rest between sets",
                        buttonSize = 36.dp,
                        minusEnabled = rest > 0,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(value!!, rest) }, enabled = valid) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Full interval list with times and colours, plus a timeline bar of the whole workout. */
@Composable
fun PreviewDialog(preset: Preset, onDismiss: () -> Unit) {
    val intervals = remember(preset) { preset.toIntervals() }
    val summary = remember(preset) { preset.summary() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Hiit.Background).statusBarsPadding()) {
            Row(Modifier.padding(start = 4.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(HiitIcons.Close, "Close preview", tint = Hiit.Text) }
                Column(Modifier.weight(1f)) {
                    Text(preset.title.ifBlank { "Untitled" }, style = HiitType.display(20, FontWeight.SemiBold), color = Hiit.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(summary.label(), style = HiitType.body(13), color = Hiit.TextMuted)
                }
            }
            TimelineBar(intervals.map { it.type to it.durationSec }, Modifier.padding(horizontal = 20.dp, vertical = 14.dp).fillMaxWidth().height(18.dp))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PhaseType.entries.filter { t -> intervals.any { it.type == t } }.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(PhaseColors.hero(t)))
                        Text(t.label, style = HiitType.body(11), color = Hiit.TextLight)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            var start = 0
            val starts = intervals.map { s -> start.also { start += s.durationSec } }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                itemsIndexed(intervals, key = { i, _ -> i }) { i, step ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", style = HiitType.body(13, FontWeight.Bold), color = Hiit.TextMuted, modifier = Modifier.width(32.dp))
                        Box(Modifier.size(width = 4.dp, height = 32.dp).clip(RoundedCornerShape(2.dp)).background(PhaseColors.hero(step.type)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(step.name, style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val meta = buildList {
                                add(formatClock(starts[i]))
                                step.cycle?.let { add("Cycle $it") }
                                if (summary.sets > 1 && step.set != null) add("Set ${step.set}")
                                step.description?.let { add(it) }
                            }.joinToString(" · ")
                            Text(meta, style = HiitType.body(12), color = Hiit.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(formatClock(step.durationSec), style = HiitType.display(16, FontWeight.SemiBold), color = PhaseColors.accent(step.type))
                    }
                    HorizontalDivider(color = Hiit.Divider)
                }
            }
        }
    }
}

/** Proportional coloured bar of the whole workout. */
@Composable
fun TimelineBar(segments: List<Pair<PhaseType, Int>>, modifier: Modifier = Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(6.dp))) {
        val total = segments.sumOf { it.second }.toFloat().coerceAtLeast(1f)
        val gap = if (segments.size > 60) 0f else 2.dp.toPx()
        var x = 0f
        segments.forEach { (type, sec) ->
            val w = size.width * sec / total
            drawRoundRect(
                color = PhaseColors.hero(type),
                topLeft = Offset(x, 0f),
                size = Size((w - gap).coerceAtLeast(1f), size.height),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
            x += w
        }
    }
}
