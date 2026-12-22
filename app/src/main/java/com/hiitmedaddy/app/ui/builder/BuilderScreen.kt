package com.hiitmedaddy.app.ui.builder

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hiitmedaddy.app.ui.components.ColorPickerDialog
import com.hiitmedaddy.app.ui.components.ConfirmDialog
import com.hiitmedaddy.app.ui.components.DurationInputDialog
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.NumberInputDialog
import com.hiitmedaddy.app.ui.components.TextInputDialog
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.core.model.AccentPalette
import com.hiitmedaddy.core.model.DURATION_STEP_SEC
import com.hiitmedaddy.core.model.MAX_DURATION_SEC
import kotlinx.coroutines.launch

/** Dialogs the builder can show. Only one at a time. */
sealed interface BuilderDialog {
    data class Duration(val title: String, val current: Int, val min: Int, val onSet: (Int) -> Unit) : BuilderDialog
    data class Count(val title: String, val current: Int, val range: IntRange, val onSet: (Int) -> Unit) : BuilderDialog
    data class StepDetails(val step: SimpleStep) : BuilderDialog
    data class IntervalDetails(val key: Long) : BuilderDialog
    data class TypePicker(val key: Long) : BuilderDialog
    data object Rename : BuilderDialog
    data object Colour : BuilderDialog
    data object Preview : BuilderDialog
    data object Sets : BuilderDialog
    data object DiscardCustomizations : BuilderDialog
    data object DiscardChanges : BuilderDialog
}

/** Lets dialogs ask for an image from the gallery or camera. */
class ImagePicker(
    val pickFromGallery: (onPicked: (String) -> Unit) -> Unit,
    val takePhoto: (onPicked: (String) -> Unit) -> Unit,
)

@Composable
fun BuilderScreen(
    onClose: () -> Unit,
    onStarted: () -> Unit,
    vm: BuilderViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<BuilderDialog?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Image pickers -------------------------------------------------------------------------------
    var pendingImage by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    fun imported(uri: Uri?) {
        val target = pendingImage ?: return
        if (uri == null) return
        scope.launch {
            val path = vm.importImage(uri)
            if (path != null) target(path) else snackbar.showSnackbar("Couldn't load that image")
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { imported(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) imported(cameraUri) }
    val picker = remember {
        ImagePicker(
            pickFromGallery = { cb ->
                pendingImage = cb
                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            takePhoto = { cb ->
                pendingImage = cb
                val uri = vm.newCameraUri()
                cameraUri = uri
                runCatching { camera.launch(uri) }.onFailure { scope.launch { snackbar.showSnackbar("No camera app available") } }
            },
        )
    }

    fun close() = if (state.dirty) dialog = BuilderDialog.DiscardChanges else onClose()
    fun save() = scope.launch { if (vm.save() != null) onClose() }

    BackHandler(enabled = dialog == null) { close() }

    Box(Modifier.fillMaxSize().background(Hiit.Background)) {
        Column(Modifier.fillMaxSize()) {
            BuilderHeader(
                state = state,
                onClose = ::close,
                onPreview = { dialog = BuilderDialog.Preview },
                onColour = { dialog = BuilderDialog.Colour },
                onSave = { save() },
                onSets = { dialog = BuilderDialog.Sets },
                onRename = { dialog = BuilderDialog.Rename },
            )
            if (!state.loaded) return@Column
            if (state.isCustom) {
                CustomIntervalsContent(
                    state = state,
                    vm = vm,
                    showDialog = { dialog = it },
                    picker = picker,
                    snackbar = snackbar,
                    modifier = Modifier.weight(1f),
                )
            } else {
                SimpleBuilderContent(
                    state = state,
                    vm = vm,
                    showDialog = { dialog = it },
                    onSaveAndStart = { vm.saveAndStart(onStarted) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
    }

    when (val d = dialog) {
        null -> Unit
        is BuilderDialog.Duration -> DurationInputDialog(
            title = d.title,
            initialSec = d.current,
            minSec = d.min,
            maxSec = MAX_DURATION_SEC,
            onDismiss = { dialog = null },
            onConfirm = { d.onSet(it); dialog = null },
        )
        is BuilderDialog.Count -> NumberInputDialog(
            title = d.title,
            initial = d.current,
            range = d.range,
            onDismiss = { dialog = null },
            onConfirm = { d.onSet(it); dialog = null },
        )
        is BuilderDialog.StepDetails -> {
            val tpl = if (d.step == SimpleStep.WORK) state.preset.work else state.preset.rest
            IntervalDetailsDialog(
                title = if (d.step == SimpleStep.WORK) "Work" else "Rest",
                name = null,
                description = tpl.description,
                imagePath = tpl.imageUri,
                picker = picker,
                onDismiss = { dialog = null },
                onConfirm = { _, desc, image ->
                    vm.setStepDetails(d.step, desc, image)
                    dialog = null
                },
            )
        }
        is BuilderDialog.IntervalDetails -> {
            val step = state.intervals.firstOrNull { it.key == d.key }
            if (step == null) dialog = null else IntervalDetailsDialog(
                title = "Edit interval",
                name = step.name,
                description = step.description,
                imagePath = step.imageUri,
                picker = picker,
                onDismiss = { dialog = null },
                onConfirm = { name, desc, image ->
                    vm.setDetails(d.key, name ?: step.name, desc, image)
                    dialog = null
                },
            )
        }
        is BuilderDialog.TypePicker -> {
            val step = state.intervals.firstOrNull { it.key == d.key }
            if (step == null) dialog = null else TypePickerDialog(
                current = step.type,
                onDismiss = { dialog = null },
                onPick = { vm.changeType(d.key, it); dialog = null },
            )
        }
        BuilderDialog.Rename -> TextInputDialog(
            title = "Workout title",
            initial = state.preset.title,
            onDismiss = { dialog = null },
            onConfirm = { vm.setTitle(it); dialog = null },
        )
        BuilderDialog.Colour -> ColorPickerDialog(
            colors = AccentPalette,
            selected = state.preset.accentColor,
            onDismiss = { dialog = null },
            onPick = { vm.setColor(it); dialog = null },
        )
        BuilderDialog.Preview -> PreviewDialog(state.preset, onDismiss = { dialog = null })
        BuilderDialog.Sets -> SetsDialog(
            sets = state.preset.customSets,
            restBetweenSetsSec = state.preset.customRestBetweenSetsSec,
            onDismiss = { dialog = null },
            onConfirm = { sets, rest -> vm.setCustomSets(sets, rest); dialog = null },
        )
        BuilderDialog.DiscardCustomizations -> ConfirmDialog(
            title = "Discard customizations?",
            message = "All per-interval changes are lost and the simple builder comes back.",
            confirmLabel = "Discard",
            onDismiss = { dialog = null },
            onConfirm = { vm.discardCustomizations(); dialog = null },
        )
        BuilderDialog.DiscardChanges -> ConfirmDialog(
            title = "Discard changes?",
            message = "Your edits to this workout haven't been saved.",
            confirmLabel = "Discard",
            onDismiss = { dialog = null },
            onConfirm = { dialog = null; onClose() },
        )
    }
}

@Composable
private fun BuilderHeader(
    state: BuilderState,
    onClose: () -> Unit,
    onPreview: () -> Unit,
    onColour: () -> Unit,
    onSave: () -> Unit,
    onSets: () -> Unit,
    onRename: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Hiit.Bar).statusBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(HiitIcons.Close, "Close", tint = Hiit.Text, modifier = Modifier.size(22.dp)) }
            Text(
                if (state.isNew) "Add workout" else "Edit workout",
                style = HiitType.display(if (state.isCustom) 19 else 20, FontWeight.SemiBold),
                color = Hiit.Text,
                modifier = Modifier.weight(1f).padding(start = 2.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.isCustom) {
                IconButton(onClick = onSets) {
                    Text(
                        "×${state.preset.customSets}",
                        modifier = Modifier
                            .border(2.dp, Hiit.Text, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp),
                        style = HiitType.body(13, FontWeight.Bold),
                        color = Hiit.Text,
                    )
                }
                IconButton(onClick = onRename) {
                    Text("T", style = HiitType.display(20), color = Hiit.Text)
                }
            }
            IconButton(onClick = onPreview) { Icon(HiitIcons.Eye, "Preview", tint = Hiit.Text, modifier = Modifier.size(22.dp)) }
            IconButton(onClick = onColour) {
                val c = Color(state.preset.accentColor)
                Box(
                    Modifier
                        .size(20.dp)
                        .border(2.dp, c, CircleShape)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(c),
                )
            }
            IconButton(onClick = onSave, enabled = state.canSave) {
                Icon(HiitIcons.Check, "Save", tint = if (state.canSave) Hiit.OrangeLight else Hiit.TextFaint, modifier = Modifier.size(24.dp))
            }
        }
        val summary = buildString {
            append(state.summary.label())
            if (state.isCustom) append(" • ").append(state.preset.title.ifBlank { "Untitled" })
        }
        Text(
            summary,
            style = HiitType.body(if (state.isCustom) 14 else 15, FontWeight.SemiBold),
            color = Hiit.TextSoft,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 14.dp),
        )
        HorizontalDivider(color = Hiit.Border)
    }
}

internal fun durationDialog(title: String, current: Int, min: Int = 0, onSet: (Int) -> Unit) =
    BuilderDialog.Duration(title, current, min, onSet)

internal const val STEP = DURATION_STEP_SEC
