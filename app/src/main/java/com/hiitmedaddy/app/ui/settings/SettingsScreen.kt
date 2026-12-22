package com.hiitmedaddy.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.NumberInputDialog
import com.hiitmedaddy.app.ui.components.SectionLabel
import com.hiitmedaddy.app.ui.components.Stepper
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.wear.PhoneWearSync
import com.hiitmedaddy.app.wear.WatchStatus
import com.hiitmedaddy.app.workout.CuePlayer
import com.hiitmedaddy.core.model.DistanceUnit
import com.hiitmedaddy.core.model.estimatedMaxHr
import com.hiitmedaddy.data.BellSound
import com.hiitmedaddy.data.PresetRepository
import com.hiitmedaddy.data.Settings
import com.hiitmedaddy.data.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val cuePlayer: CuePlayer,
    private val wear: PhoneWearSync,
    private val presets: PresetRepository,
) : ViewModel() {
    val settings: StateFlow<Settings?> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val watch: StateFlow<WatchStatus> = wear.status

    private fun edit(block: suspend SettingsRepository.() -> Unit) {
        viewModelScope.launch { repo.block() }
    }

    fun setAge(age: Int) = edit { setAge(age) }
    fun setMaxHr(bpm: Int?) = edit { setMaxHrOverride(bpm) }
    fun setSound(sound: BellSound) {
        edit { setSound(sound) }
        cuePlayer.preview(sound, settings.value?.volume ?: 0.9f)
    }
    fun setVolume(v: Float) = edit { setVolume(v) }
    fun previewSound() = settings.value?.let { cuePlayer.preview(it.sound, it.volume) }
    fun setCountdown(on: Boolean) = edit { setCountdownBeeps(on) }
    fun setVoice(on: Boolean) = edit { setVoiceCues(on) }
    fun setVibration(on: Boolean) = edit { setVibration(on) }
    fun setUnits(u: DistanceUnit) = edit { setUnits(u) }
    fun setStride(cm: Int?) = edit { setStrideLengthCm(cm) }

    fun syncWatch() {
        wear.refreshStatus()
        viewModelScope.launch { wear.publishPresets(presets.getAll(), settings.value?.strideLengthCm, settings.value?.units ?: DistanceUnit.KM) }
    }
}

@Composable
fun SettingsScreen(vm: SettingsViewModel = hiltViewModel()) {
    val s = vm.settings.collectAsStateWithLifecycle().value ?: return
    val watch by vm.watch.collectAsStateWithLifecycle()
    var editMaxHr by remember { mutableStateOf(false) }
    var editStride by remember { mutableStateOf(false) }
    var editAge by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Hiit.Background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        Text("Profile", style = HiitType.display(28), color = Hiit.Text, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 8.dp))

        Section("Heart rate") {
            SettingRow(HiitIcons.Profile, "Age", "Used to estimate max heart rate") {
                Stepper(
                    value = s.age.toString(),
                    onMinus = { vm.setAge(s.age - 1) },
                    onPlus = { vm.setAge(s.age + 1) },
                    onValueClick = { editAge = true },
                    valueDescription = "age",
                    buttonSize = 36.dp,
                    valueSize = 18,
                )
            }
            Divider()
            SettingRow(
                HiitIcons.Heart,
                "Max heart rate",
                if (s.maxHrOverride == null) "Estimated (220 − age). Tap to set yours" else "Measured · tap to change",
                onClick = { editMaxHr = true },
            ) {
                Text("${s.maxHr} bpm", style = HiitType.display(18), color = Hiit.OrangeLight)
            }
            if (s.maxHrOverride != null) {
                TextButton(onClick = { vm.setMaxHr(null) }, modifier = Modifier.padding(start = 52.dp)) { Text("Use estimate (${estimatedMaxHr(s.age)} bpm)") }
            }
        }

        Section("Sound") {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text("Bell", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.padding(bottom = 8.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    BellSound.entries.forEachIndexed { i, sound ->
                        SegmentedButton(
                            selected = s.sound == sound,
                            onClick = { vm.setSound(sound) },
                            shape = SegmentedButtonDefaults.itemShape(i, BellSound.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = Hiit.OrangeDeep,
                                activeContentColor = Hiit.OrangeLight,
                                inactiveContainerColor = Hiit.Surface,
                                inactiveContentColor = Hiit.TextLight,
                            ),
                        ) { Text(sound.label.substringBefore(" ")) }
                    }
                }
            }
            Divider()
            val volume = remember { SliderState(value = s.volume) }
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(HiitIcons.Volume, contentDescription = null, tint = Hiit.TextLight, modifier = Modifier.size(22.dp))
                Slider(
                    state = volume,
                    onValueChange = { volume.value = it },
                    onValueChangeFinished = {
                        vm.setVolume(volume.value)
                        vm.previewSound()
                    },
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    colors = SliderDefaults.colors(thumbColor = Hiit.Orange, activeTrackColor = Hiit.Orange, inactiveTrackColor = Hiit.Control),
                )
                TextButton(onClick = vm::previewSound) { Text("Test") }
            }
            Divider()
            SwitchRow(HiitIcons.Timer, "Countdown beeps", "Short beeps at 3-2-1", s.countdownBeeps, vm::setCountdown)
            Divider()
            SwitchRow(HiitIcons.Bell, "Voice cues", "Says \"Work\", \"Rest\" or the interval name", s.voiceCues, vm::setVoice)
            Divider()
            SwitchRow(HiitIcons.Watch, "Vibrate phone", "The watch always vibrates", s.vibration, vm::setVibration)
            Text(
                "Bells play through your headphones and lower your music for a moment instead of stopping it.",
                style = HiitType.body(12),
                color = Hiit.TextMuted,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Section("Distance") {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Units", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, modifier = Modifier.weight(1f))
                SingleChoiceSegmentedButtonRow {
                    DistanceUnit.entries.forEachIndexed { i, u ->
                        SegmentedButton(
                            selected = s.units == u,
                            onClick = { vm.setUnits(u) },
                            shape = SegmentedButtonDefaults.itemShape(i, DistanceUnit.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = Hiit.OrangeDeep,
                                activeContentColor = Hiit.OrangeLight,
                                inactiveContainerColor = Hiit.Surface,
                                inactiveContentColor = Hiit.TextLight,
                            ),
                        ) { Text(if (u == DistanceUnit.KM) "km" else "mi") }
                    }
                }
            }
            Divider()
            SettingRow(
                HiitIcons.Footsteps,
                "Stride length",
                if (s.strideLengthCm == null) "Auto (from your watch profile). Tap to calibrate" else "Distance = steps × stride",
                onClick = { editStride = true },
            ) {
                Text(s.strideLengthCm?.let { "$it cm" } ?: "Auto", style = HiitType.display(18), color = Hiit.Text)
            }
            if (s.strideLengthCm != null) {
                TextButton(onClick = { vm.setStride(null) }, modifier = Modifier.padding(start = 52.dp)) { Text("Use automatic estimate") }
            }
        }

        Section("Watch") {
            val (title, sub) = when (val w = watch) {
                is WatchStatus.Connected -> w.name to "Connected · workouts sync automatically"
                is WatchStatus.AppNotInstalled -> w.name to "Install Hiit Me Daddy on the watch from the Play Store"
                WatchStatus.NoWatch -> "No watch" to "Pair a Wear OS watch to see heart rate and steps"
                WatchStatus.Unavailable -> "Not available" to "Wear OS support isn't available on this phone"
            }
            SettingRow(HiitIcons.Watch, title, sub) {
                TextButton(onClick = vm::syncWatch) { Text("Sync") }
            }
        }

        Text(
            "Hiit Me Daddy 1.0",
            style = HiitType.body(12),
            color = Hiit.TextFaint,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        )
    }

    if (editAge) {
        NumberInputDialog("Age", s.age, 10..100, onDismiss = { editAge = false }, onConfirm = { vm.setAge(it); editAge = false })
    }
    if (editMaxHr) {
        NumberInputDialog("Max heart rate (bpm)", s.maxHr, 100..230, onDismiss = { editMaxHr = false }, onConfirm = { vm.setMaxHr(it); editMaxHr = false })
    }
    if (editStride) {
        NumberInputDialog("Stride length (cm)", s.strideLengthCm ?: 75, 30..200, onDismiss = { editStride = false }, onConfirm = { vm.setStride(it); editStride = false })
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    SectionLabel(title, Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp))
    Column(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Hiit.Surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) { content() }
}

@Composable
private fun Divider() = HorizontalDivider(color = Hiit.Divider)

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Hiit.TextLight, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text)
            Text(subtitle, style = HiitType.body(12), color = Hiit.TextMuted)
        }
        trailing()
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(icon, title, subtitle, onClick = { onChange(!checked) }) {
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Hiit.Orange, checkedThumbColor = Hiit.Background),
        )
    }
}
