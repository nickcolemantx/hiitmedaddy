package com.hiitmedaddy.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.ui.theme.PhaseColors
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.parseDurationInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Round − / + button. Tap changes once; press and hold repeats, speeding up.
 */
@Composable
fun RepeatButton(
    label: String,
    contentDescription: String,
    onStep: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    enabled: Boolean = true,
) {
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled) Hiit.Control else Hiit.Control.copy(alpha = 0.4f))
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
                onClick { step(); true }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown()
                    step()
                    val repeat = scope.launch {
                        delay(400)
                        var interval = 120L
                        while (true) {
                            step()
                            delay(interval)
                            interval = (interval * 0.88).toLong().coerceAtLeast(35)
                        }
                    }
                    waitForUpOrCancellation()
                    repeat.cancel()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = HiitType.body(if (size >= 40.dp) 22 else 20),
            color = if (enabled) Hiit.Text else Hiit.TextFaint,
        )
    }
}

/** − value + with the value tappable to type it in. */
@Composable
fun Stepper(
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onValueClick: () -> Unit,
    valueDescription: String,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 40.dp,
    valueWidth: Dp = 52.dp,
    valueSize: Int = 20,
    minusEnabled: Boolean = true,
    plusEnabled: Boolean = true,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        RepeatButton("−", "Decrease $valueDescription", onMinus, size = buttonSize, enabled = minusEnabled)
        Text(
            value,
            modifier = Modifier
                .width(valueWidth)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Type $valueDescription", onClick = onValueClick)
                .padding(vertical = 6.dp),
            style = HiitType.display(valueSize, FontWeight.SemiBold),
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        RepeatButton("+", "Increase $valueDescription", onPlus, size = buttonSize, enabled = plusEnabled)
    }
}

@Composable
fun TypeTile(type: PhaseType, modifier: Modifier = Modifier, size: Dp = 40.dp, icon: ImageVector = HiitIcons.forType(type)) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(PhaseColors.tile(type)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = PhaseColors.accent(type), modifier = Modifier.size(20.dp))
    }
}

@Composable
fun NeutralTile(icon: ImageVector, bg: Color, fg: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun StatBlock(value: String, label: String, modifier: Modifier = Modifier, valueColor: Color = Hiit.Text, valueSize: Int = 20) {
    Column(modifier) {
        Text(value, style = HiitType.display(valueSize), color = valueColor, maxLines = 1)
        Text(label, style = HiitType.body(12), color = Hiit.TextMuted, maxLines = 1)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Hiit.Surface),
    ) { content() }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier = modifier,
        style = HiitType.body(13, FontWeight.SemiBold, letterSpacing = 0.8f),
        color = Hiit.TextMuted,
    )
}

@Composable
fun Chip(text: String, modifier: Modifier = Modifier, bg: Color = Hiit.SurfaceRaised, fg: Color = Hiit.TextLight, leading: @Composable (() -> Unit)? = null) {
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        leading?.invoke()
        Text(text, style = HiitType.body(13, FontWeight.Medium), color = fg)
    }
}

@Composable
fun Dot(color: Color, modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun CustomBadge() {
    Text(
        "Custom",
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Hiit.LavenderDeep)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        style = HiitType.body(11, FontWeight.SemiBold),
        color = Hiit.Lavender,
    )
}

/** Duration typed by the user: `90`, `1:30`, `45s`, `2m`. */
@Composable
fun DurationInputDialog(
    title: String,
    initialSec: Int,
    minSec: Int,
    maxSec: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val initial = if (initialSec > 60) "%d:%02d".format(initialSec / 60, initialSec % 60) else initialSec.toString()
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val parsed = parseDurationInput(text.text)
    val valid = parsed != null && parsed in minSec..maxSec
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(parsed) }),
                    supportingText = { Text("Seconds, or m:ss") },
                    isError = text.text.isNotBlank() && !valid,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(parsed!!) }, enabled = valid) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun NumberInputDialog(
    title: String,
    initial: Int,
    range: IntRange,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val start = initial.toString()
    var text by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val parsed = text.text.trim().toIntOrNull()
    val valid = parsed != null && parsed in range
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(parsed) }),
                supportingText = { Text("${range.first}–${range.last}") },
                isError = !valid,
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(parsed!!) }, enabled = valid) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    label: String? = null,
    allowEmpty: Boolean = false,
    singleLine: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, initial.length))) }
    val valid = allowEmpty || text.text.isNotBlank()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.text.length <= 120) text = it },
                singleLine = singleLine,
                label = label?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                keyboardOptions = KeyboardOptions(imeAction = if (singleLine) ImeAction.Done else ImeAction.Default),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(text.text.trim()) }),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text.text.trim()) }, enabled = valid) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (destructive) Hiit.Red else Hiit.OrangeLight)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ColorPickerDialog(
    colors: List<Int>,
    selected: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Workout colour") },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                colors.forEach { c ->
                    val color = Color(c)
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .then(if (c == selected) Modifier.border(3.dp, Hiit.Text, CircleShape) else Modifier)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(color)
                            .clickable(onClickLabel = "Choose colour") { onPick(c) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

/** Loads a (small, already resized) image from app storage off the main thread. */
@Composable
fun rememberImageBitmap(path: String?): ImageBitmap? {
    val state by produceState<ImageBitmap?>(null, path) {
        value = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(File(path).path)?.asImageBitmap() }.getOrNull()
        }
    }
    return state
}

@Composable
fun VerticalSpace(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = HiitType.display(18, FontWeight.SemiBold), color = Hiit.Text)
        Spacer(Modifier.height(6.dp))
        Text(message, style = HiitType.body(14), color = Hiit.TextMuted, textAlign = TextAlign.Center)
    }
}
