package com.hiitmedaddy.app.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiitmedaddy.app.ui.components.Chip
import com.hiitmedaddy.app.ui.components.ConfirmDialog
import com.hiitmedaddy.app.ui.components.CustomBadge
import com.hiitmedaddy.app.ui.components.Dot
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.SectionLabel
import com.hiitmedaddy.app.ui.components.StatBlock
import com.hiitmedaddy.app.ui.relativeDay
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.wear.WatchStatus
import com.hiitmedaddy.core.model.formatClock
import com.hiitmedaddy.core.model.formatCount
import com.hiitmedaddy.core.model.formatDistance
import com.hiitmedaddy.core.model.label

@Composable
fun HomeScreen(
    onNewWorkout: () -> Unit,
    onEdit: (Long) -> Unit,
    onStarted: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    vm: HomeViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<PresetItem?>(null) }
    LaunchedEffect(Unit) { vm.refreshWatch() }

    Box(Modifier.fillMaxSize().background(Hiit.Background)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item(key = "header") { Header(onOpenSettings) }
            item(key = "chips") { StatusChips(ui.watch, ui.headphones) }
            ui.active?.let { active ->
                item(key = "active") {
                    ActiveBanner(active.preset.title, onOpenLive)
                }
            }
            ui.last?.let { last ->
                item(key = "last") {
                    LastWorkoutCard(
                        title = last.presetSnapshot.title,
                        date = relativeDay(last.startMs),
                        time = formatClock((last.activeMs / 1000).toInt()),
                        avgHr = last.avgHr?.toString() ?: "–",
                        steps = formatCount(last.steps),
                        distance = formatDistance(last.distanceMeters, ui.units),
                        unit = ui.units.label(),
                        onClick = { onOpenWorkout(last.id) },
                    )
                }
            }
            item(key = "title") {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 10.dp, top = if (ui.last == null) 8.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Your workouts", style = HiitType.display(20, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.weight(1f))
                    Text("${ui.presets.size} saved", style = HiitType.body(13), color = Hiit.TextMuted)
                }
            }
            items(ui.presets, key = { it.preset.id }) { item ->
                PresetCard(
                    item = item,
                    onClick = { onEdit(item.preset.id) },
                    onStart = { vm.start(item.preset.id, onStarted) },
                    startEnabled = ui.active == null,
                    onDuplicate = { vm.duplicate(item.preset.id) },
                    onDelete = { deleting = item },
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 5.dp),
                )
            }
            if (ui.loaded && ui.presets.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No workouts yet. Tap New workout to build one.",
                        style = HiitType.body(14),
                        color = Hiit.TextMuted,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onNewWorkout,
            containerColor = Hiit.Text,
            contentColor = Hiit.Background,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            icon = { Icon(HiitIcons.Plus, contentDescription = null, modifier = Modifier.size(20.dp)) },
            text = { Text("New workout", style = HiitType.body(15, FontWeight.SemiBold)) },
        )
    }

    deleting?.let { item ->
        ConfirmDialog(
            title = "Delete workout?",
            message = "\"${item.preset.title}\" will be removed. Your history is kept.",
            confirmLabel = "Delete",
            onDismiss = { deleting = null },
            onConfirm = {
                vm.delete(item.preset.id)
                deleting = null
            },
        )
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            buildAnnotatedString {
                append("Hiit Me ")
                withStyle(SpanStyle(color = Hiit.Orange)) { append("Up") }
            },
            style = HiitType.display(28, letterSpacing = -0.5f),
            color = Hiit.Text,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.size(44.dp),
            colors = IconButtonDefaults.iconButtonColors(containerColor = Hiit.SurfaceRaised, contentColor = Hiit.Text),
        ) {
            Icon(HiitIcons.Settings, contentDescription = "Settings", modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun StatusChips(watch: WatchStatus, headphones: Boolean) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (watch) {
            is WatchStatus.Connected -> Chip("${watch.name} connected", bg = Hiit.GreenChip, fg = Hiit.GreenPale, leading = { Dot(Hiit.Green, size = 8.dp) })
            is WatchStatus.AppNotInstalled -> Chip("Install on ${watch.name}", leading = { Dot(Hiit.Yellow, size = 8.dp) })
            WatchStatus.NoWatch -> Chip("No watch", leading = { Dot(Hiit.TextFaint, size = 8.dp) })
            WatchStatus.Unavailable -> Chip("Phone only", leading = { Dot(Hiit.TextFaint, size = 8.dp) })
        }
        Chip(
            if (headphones) "Headphones" else "Speaker",
            fg = if (headphones) Hiit.TextLight else Hiit.TextMuted,
            leading = { Icon(HiitIcons.Headphones, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (headphones) Hiit.TextLight else Hiit.TextMuted) },
        )
    }
}

@Composable
private fun ActiveBanner(title: String, onOpen: () -> Unit) {
    Row(
        Modifier
            .padding(start = 20.dp, end = 20.dp, bottom = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Hiit.Orange)
            .combinedClickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("WORKOUT IN PROGRESS", style = HiitType.body(12, FontWeight.Bold, letterSpacing = 1f), color = Hiit.OnOrange)
            Text(title, style = HiitType.display(18), color = Hiit.OnOrange)
        }
        Text("Open", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.OnOrange)
    }
}

@Composable
private fun LastWorkoutCard(
    title: String,
    date: String,
    time: String,
    avgHr: String,
    steps: String,
    distance: String,
    unit: String,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Hiit.Surface)
            .combinedClickable(onClick = onClick, onClickLabel = "Open last workout")
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Last workout", Modifier.weight(1f))
            Text(date, style = HiitType.body(13), color = Hiit.TextMuted)
        }
        Text(title, style = HiitType.display(22, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.padding(top = 8.dp, bottom = 14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBlock(time, "Time", Modifier.weight(1f), valueSize = 18)
            StatBlock(avgHr, "Avg HR", Modifier.weight(1f), valueColor = Hiit.OrangeLight, valueSize = 18)
            StatBlock(steps, "Steps", Modifier.weight(1f), valueSize = 18)
            StatBlock(distance, unit, Modifier.weight(1f), valueSize = 18)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PresetCard(
    item: PresetItem,
    onClick: () -> Unit,
    onStart: () -> Unit,
    startEnabled: Boolean,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Hiit.Surface)
            .combinedClickable(onClick = onClick, onClickLabel = "Edit", onLongClick = { menu = true }, onLongClickLabel = "More options")
            .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(Color(item.preset.accentColor))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    item.preset.title,
                    style = HiitType.body(16, FontWeight.SemiBold),
                    color = Hiit.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.preset.isCustom) CustomBadge()
            }
            Spacer(Modifier.height(3.dp))
            Text(item.meta, style = HiitType.body(13), color = Hiit.TextMuted, maxLines = 1)
        }
        Box {
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; onClick() })
                DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                DropdownMenuItem(text = { Text("Delete", color = Hiit.Red) }, onClick = { menu = false; onDelete() })
            }
        }
        Spacer(Modifier.width(8.dp))
        IconButton(
            onClick = onStart,
            enabled = startEnabled,
            modifier = Modifier.size(48.dp).clip(CircleShape),
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Hiit.Orange,
                contentColor = Hiit.Background,
                disabledContainerColor = Hiit.Control,
                disabledContentColor = Hiit.TextFaint,
            ),
        ) {
            Icon(HiitIcons.Play, contentDescription = "Start ${item.preset.title}", modifier = Modifier.size(20.dp))
        }
    }
}
