package com.hiitmedaddy.app.ui.builder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.NeutralTile
import com.hiitmedaddy.app.ui.components.SectionLabel
import com.hiitmedaddy.app.ui.components.Stepper
import com.hiitmedaddy.app.ui.components.TypeTile
import com.hiitmedaddy.app.ui.components.rememberImageBitmap
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.core.model.MAX_CYCLES
import com.hiitmedaddy.core.model.MAX_SETS
import com.hiitmedaddy.core.model.PhaseType
import com.hiitmedaddy.core.model.StepTemplate
import com.hiitmedaddy.core.model.formatStepperDuration

/** Simple builder (section 2.1.1): prepare, work, rest, cycles, sets, rest between sets, cool down. */
@Composable
fun SimpleBuilderContent(
    state: BuilderState,
    vm: BuilderViewModel,
    showDialog: (BuilderDialog) -> Unit,
    onSaveAndStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = state.preset
    Column(modifier) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp)) {
                SectionLabel("Title")
                val titleState = rememberTextFieldState(p.title)
                LaunchedEffect(titleState) {
                    snapshotFlow { titleState.text.toString() }.collect { vm.setTitle(it) }
                }
                BasicTextField(
                    state = titleState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = InputTransformation.maxLengthTrim(60),
                    textStyle = HiitType.body(17, FontWeight.SemiBold).copy(color = Hiit.Text),
                    cursorBrush = SolidColor(Hiit.Orange),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Hiit.Surface)
                        .border(1.dp, Hiit.InputBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp),
                    decorator = { inner ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().height(48.dp)) { inner() }
                    },
                )
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
                DurationRow(
                    tile = { TypeTile(PhaseType.PREPARE) },
                    label = "Prepare",
                    hint = "Before first work",
                    sec = p.prepareSec,
                    min = 0,
                    onSet = vm::setPrepare,
                    showDialog = showDialog,
                )
                StepRow(PhaseType.WORK, "Work", p.work, SimpleStep.WORK, STEP, vm::setWork, showDialog)
                StepRow(PhaseType.REST, "Rest", p.rest, SimpleStep.REST, 0, vm::setRest, showDialog)
                CountRow(HiitIcons.Cycles, "Cycles", "Work + rest pairs", p.cycles, 1..MAX_CYCLES, vm::setCycles, showDialog)
                CountRow(HiitIcons.Sets, "Sets", "Repeat all cycles", p.sets, 1..MAX_SETS, vm::setSets, showDialog)
                DurationRow(
                    tile = { TypeTile(PhaseType.REST_BETWEEN_SETS) },
                    label = "Rest between sets",
                    hint = if (p.sets > 1) "Replaces the last rest of each set" else "Used when sets > 1",
                    sec = p.restBetweenSetsSec,
                    min = 0,
                    onSet = vm::setRestBetweenSets,
                    showDialog = showDialog,
                    dimmed = p.sets <= 1,
                )
                DurationRow(
                    tile = { TypeTile(PhaseType.COOL_DOWN) },
                    label = "Cool down",
                    hint = "After last work",
                    sec = p.coolDownSec,
                    min = 0,
                    onSet = vm::setCoolDown,
                    showDialog = showDialog,
                    divider = false,
                )
            }
        }
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Hiit.Outline, RoundedCornerShape(14.dp))
                    .clickable(onClick = vm::customize),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(HiitIcons.Customize, contentDescription = null, tint = Hiit.Text, modifier = Modifier.size(18.dp))
                Text("  Customize intervals", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (state.canSave) Hiit.Orange else Hiit.Control)
                    .clickable(enabled = state.canSave, onClick = onSaveAndStart),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Save & start", style = HiitType.body(16, FontWeight.Bold), color = if (state.canSave) Hiit.Background else Hiit.TextFaint)
            }
        }
    }
}

@Composable
private fun RowShell(
    tile: @Composable () -> Unit,
    label: String,
    hint: String,
    hintColor: androidx.compose.ui.graphics.Color = Hiit.TextMuted,
    onHintClick: (() -> Unit)? = null,
    divider: Boolean = true,
    dimmed: Boolean = false,
    trailing: @Composable () -> Unit,
) {
    Column {
        Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            tile()
            Column(
                Modifier
                    .weight(1f)
                    .then(if (onHintClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Edit details", onClick = onHintClick) else Modifier),
            ) {
                Text(label, style = HiitType.body(15, FontWeight.SemiBold), color = if (dimmed) Hiit.TextMuted else Hiit.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(hint, style = HiitType.body(12), color = hintColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            trailing()
        }
        if (divider) HorizontalDivider(color = Hiit.Divider)
    }
}

@Composable
private fun DurationRow(
    tile: @Composable () -> Unit,
    label: String,
    hint: String,
    sec: Int,
    min: Int,
    onSet: (Int) -> Unit,
    showDialog: (BuilderDialog) -> Unit,
    divider: Boolean = true,
    dimmed: Boolean = false,
    onHintClick: (() -> Unit)? = null,
    hintColor: androidx.compose.ui.graphics.Color = Hiit.TextMuted,
) {
    RowShell(tile, label, hint, hintColor, onHintClick, divider, dimmed) {
        Stepper(
            value = formatStepperDuration(sec),
            onMinus = { onSet(BuilderViewModel.stepped(sec, -1).coerceAtLeast(min)) },
            onPlus = { onSet(BuilderViewModel.stepped(sec, 1)) },
            onValueClick = { showDialog(durationDialog(label, sec, min, onSet)) },
            valueDescription = label,
            minusEnabled = sec > min,
        )
    }
}

@Composable
private fun StepRow(
    type: PhaseType,
    label: String,
    tpl: StepTemplate,
    step: SimpleStep,
    min: Int,
    onSet: (Int) -> Unit,
    showDialog: (BuilderDialog) -> Unit,
) {
    val image = rememberImageBitmap(tpl.imageUri)
    DurationRow(
        tile = {
            if (image != null) {
                androidx.compose.foundation.Image(
                    image,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                TypeTile(type)
            }
        },
        label = label,
        hint = tpl.description ?: "Add description",
        hintColor = if (tpl.description == null) Hiit.TextFaint else Hiit.TextMuted,
        sec = tpl.durationSec,
        min = min,
        onSet = onSet,
        showDialog = showDialog,
        onHintClick = { showDialog(BuilderDialog.StepDetails(step)) },
    )
}

@Composable
private fun CountRow(
    icon: ImageVector,
    label: String,
    hint: String,
    value: Int,
    range: IntRange,
    onSet: (Int) -> Unit,
    showDialog: (BuilderDialog) -> Unit,
) {
    RowShell(tile = { NeutralTile(icon, Hiit.Control, Hiit.TextLight) }, label = label, hint = hint) {
        Stepper(
            value = value.toString(),
            onMinus = { onSet((value - 1).coerceIn(range)) },
            onPlus = { onSet((value + 1).coerceIn(range)) },
            onValueClick = { showDialog(BuilderDialog.Count(label, value, range, onSet)) },
            valueDescription = label,
            minusEnabled = value > range.first,
            plusEnabled = value < range.last,
        )
    }
}
