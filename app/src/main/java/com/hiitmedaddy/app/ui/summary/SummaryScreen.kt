package com.hiitmedaddy.app.ui.summary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hiitmedaddy.app.ui.components.ConfirmDialog
import com.hiitmedaddy.app.ui.detail.DetailUi
import com.hiitmedaddy.app.ui.detail.WorkoutReport
import com.hiitmedaddy.app.ui.detail.buildDetailUi
import com.hiitmedaddy.app.ui.nav.SummaryRoute
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.wear.PhoneWearSync
import com.hiitmedaddy.app.wear.WatchStatus
import com.hiitmedaddy.data.SettingsRepository
import com.hiitmedaddy.data.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SummaryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workouts: WorkoutRepository,
    settings: SettingsRepository,
    wear: PhoneWearSync,
) : ViewModel() {
    val workoutId = savedStateHandle.toRoute<SummaryRoute>().workoutId

    val ui: StateFlow<DetailUi> = combine(workouts.observeDetail(workoutId), settings.settings, ::buildDetailUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUi())

    val watch: StateFlow<WatchStatus> = wear.status

    fun discard(onDone: () -> Unit) {
        viewModelScope.launch {
            workouts.discard(workoutId)
            onDone()
        }
    }
}

/** Shown when a workout finishes: the workout is already stored; Save keeps it, Discard removes it. */
@Composable
fun SummaryScreen(
    onDone: () -> Unit,
    onDetails: (Long) -> Unit,
    vm: SummaryViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val watch by vm.watch.collectAsStateWithLifecycle()
    var confirmDiscard by remember { mutableStateOf(false) }
    BackHandler { onDone() }

    val w = ui.detail?.workout
    Column(Modifier.fillMaxSize().background(Hiit.Background).statusBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp)) {
                Text(
                    if (w?.completed == false) "WORKOUT ENDED" else "WORKOUT COMPLETE",
                    style = HiitType.body(13, FontWeight.Bold, letterSpacing = 1.5f),
                    color = Hiit.OrangeLight,
                )
                Text(w?.presetSnapshot?.title ?: "", style = HiitType.display(28), color = Hiit.Text, modifier = Modifier.padding(top = 4.dp))
                val waiting = watch is WatchStatus.Connected && ui.detail != null && ui.detail!!.hrSamples.isEmpty()
                if (waiting) {
                    Text("Waiting for heart-rate data from your watch…", style = HiitType.body(13), color = Hiit.TextMuted, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (ui.loaded && ui.detail == null) {
                Text("This workout was discarded.", style = HiitType.body(14), color = Hiit.TextMuted, modifier = Modifier.padding(20.dp))
            }
            WorkoutReport(ui)
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Hiit.Outline, RoundedCornerShape(14.dp))
                        .clickable(enabled = w != null) { confirmDiscard = true },
                    contentAlignment = Alignment.Center,
                ) { Text("Discard", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Red) }
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Hiit.Outline, RoundedCornerShape(14.dp))
                        .clickable(enabled = w != null) { onDetails(vm.workoutId) },
                    contentAlignment = Alignment.Center,
                ) { Text("Details", style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text) }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Hiit.Orange)
                    .clickable(onClick = onDone),
                contentAlignment = Alignment.Center,
            ) { Text("Save", style = HiitType.body(16, FontWeight.Bold), color = Hiit.Background) }
        }
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard workout?",
            message = "It won't be saved to your history.",
            confirmLabel = "Discard",
            onDismiss = { confirmDiscard = false },
            onConfirm = {
                confirmDiscard = false
                vm.discard(onDone)
            },
        )
    }
}
