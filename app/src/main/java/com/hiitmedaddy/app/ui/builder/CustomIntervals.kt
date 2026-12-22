package com.hiitmedaddy.app.ui.builder

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.hiitmedaddy.app.ui.components.HiitIcons
import com.hiitmedaddy.app.ui.components.Stepper
import com.hiitmedaddy.app.ui.components.TypeTile
import com.hiitmedaddy.app.ui.components.rememberImageBitmap
import com.hiitmedaddy.app.ui.theme.Hiit
import com.hiitmedaddy.app.ui.theme.HiitType
import com.hiitmedaddy.app.ui.theme.PhaseColors
import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.formatStepperDuration
import kotlinx.coroutines.launch

/** Custom intervals screen (section 2.1.2). */
@Composable
fun CustomIntervalsContent(
    state: BuilderState,
    vm: BuilderViewModel,
    showDialog: (BuilderDialog) -> Unit,
    picker: ImagePicker,
    snackbar: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val list = state.intervals
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var draggingKey by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val latestList by rememberUpdatedState(list)

    fun deleteWithUndo(key: Long) {
        val removed = vm.delete(key) ?: return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = "Deleted ${removed.step.name}",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) vm.restore(removed)
        }
    }

    /** While dragging, swap with the neighbour the dragged row's centre has moved over. */
    fun onDrag(key: Long, dy: Float) {
        dragOffset += dy
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.key == key } ?: return
        val center = current.offset + current.size / 2 + dragOffset
        val target = visible.firstOrNull { info ->
            info.key is Long && info.key != key && center.toInt() in info.offset until info.offset + info.size
        } ?: return
        val targetIndex = latestList.indexOfFirst { it.key == target.key }
        if (targetIndex < 0) return
        vm.moveTo(key, targetIndex)
        dragOffset -= (target.offset - current.offset)
    }

    Column(modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
        ) {
            itemsIndexed(list, key = { _, step -> step.key }) { index, step ->
                val dragging = draggingKey == step.key
                val rowModifier = if (dragging) {
                    Modifier
                        .zIndex(1f)
                        .graphicsLayer { translationY = dragOffset }
                        .shadow(8.dp, RoundedCornerShape(12.dp))
                        .background(Hiit.SurfaceRaised, RoundedCornerShape(12.dp))
                } else {
                    Modifier.animateItem()
                }
                SwipeToDelete(
                    key = step.key,
                    onDelete = { deleteWithUndo(step.key) },
                    modifier = rowModifier,
                ) {
                    IntervalRow(
                        number = index + 1,
                        step = step,
                        isFirst = index == 0,
                        isLast = index == list.lastIndex,
                        canDelete = true,
                        onMoveUp = { vm.moveBy(step.key, -1) },
                        onMoveDown = { vm.moveBy(step.key, 1) },
                        dragHandle = Modifier.pointerInput(step.key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    draggingKey = step.key
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    onDrag(step.key, amount.y)
                                },
                                onDragEnd = {
                                    draggingKey = null
                                    dragOffset = 0f
                                },
                                onDragCancel = {
                                    draggingKey = null
                                    dragOffset = 0f
                                },
                            )
                        },
                        onTypeClick = { showDialog(BuilderDialog.TypePicker(step.key)) },
                        onDetailsClick = { showDialog(BuilderDialog.IntervalDetails(step.key)) },
                        onMinus = { vm.stepDuration(step.key, -1) },
                        onPlus = { vm.stepDuration(step.key, 1) },
                        onDurationClick = {
                            showDialog(durationDialog(step.name, step.durationSec, STEP) { vm.setDuration(step.key, it) })
                        },
                        onInsertAfter = { vm.insertAfter(step.key) },
                        onDuplicate = { vm.duplicate(step.key) },
                        onPickImage = { picker.pickFromGallery { path -> vm.setImage(step.key, path) } },
                        onTakePhoto = { picker.takePhoto { path -> vm.setImage(step.key, path) } },
                        onRemoveImage = { vm.setImage(step.key, null) },
                        onMoveToTop = { vm.moveToTop(step.key) },
                        onMoveToBottom = { vm.moveToBottom(step.key) },
                        onDelete = { deleteWithUndo(step.key) },
                    )
                }
            }
            if (list.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "No intervals. Add one with the + button — a workout needs at least one Work interval.",
                        style = HiitType.body(14),
                        color = Hiit.TextMuted,
                        modifier = Modifier.padding(20.dp),
                    )
                }
            }
        }
        BottomBar(
            onDiscard = { showDialog(BuilderDialog.DiscardCustomizations) },
            onScrollTop = { scope.launch { listState.animateScrollToItem(0) } },
            onAdd = {
                vm.addAtEnd()
                scope.launch { listState.animateScrollToItem((list.size).coerceAtLeast(0)) }
            },
        )
    }
}

@Composable
private fun SwipeToDelete(
    key: Long,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState()
    val delete by rememberUpdatedState(onDelete)
    LaunchedEffect(state.currentValue, key) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) delete()
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Hiit.RedDeep)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Icon(HiitIcons.Trash, contentDescription = null, tint = Hiit.Heart, modifier = Modifier.size(22.dp))
            }
        },
    ) {
        Box(Modifier.background(Hiit.Background)) { content() }
    }
}

@Suppress("ModifierParameter") // dragHandle goes on the reorder handle, not the row
@Composable
private fun IntervalRow(
    number: Int,
    step: IntervalStep,
    isFirst: Boolean,
    isLast: Boolean,
    canDelete: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    dragHandle: Modifier,
    onTypeClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onDurationClick: () -> Unit,
    onInsertAfter: () -> Unit,
    onDuplicate: () -> Unit,
    onPickImage: () -> Unit,
    onTakePhoto: () -> Unit,
    onRemoveImage: () -> Unit,
    onMoveToTop: () -> Unit,
    onMoveToBottom: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val image = rememberImageBitmap(step.imageUri)
    Column(
        Modifier.semantics(mergeDescendants = false) {
            customActions = listOfNotNull(
                if (!isFirst) CustomAccessibilityAction("Move up") { onMoveUp(); true } else null,
                if (!isLast) CustomAccessibilityAction("Move down") { onMoveDown(); true } else null,
                if (canDelete) CustomAccessibilityAction("Delete") { onDelete(); true } else null,
            )
        },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // ▲ number ▼ — tap to move one place, hold and drag to reorder
            Column(
                dragHandle.width(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    HiitIcons.ChevronUp,
                    contentDescription = "Move up",
                    tint = if (isFirst) Hiit.Border else Hiit.TextFaint,
                    modifier = Modifier.size(18.dp).clip(CircleShape).clickable(enabled = !isFirst, onClick = onMoveUp),
                )
                Text(
                    "$number",
                    style = HiitType.body(13, FontWeight.Bold),
                    color = Hiit.TextSoft,
                    textAlign = TextAlign.Center,
                )
                Icon(
                    HiitIcons.ChevronDown,
                    contentDescription = "Move down",
                    tint = if (isLast) Hiit.Border else Hiit.TextFaint,
                    modifier = Modifier.size(18.dp).clip(CircleShape).clickable(enabled = !isLast, onClick = onMoveDown),
                )
            }
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClickLabel = "Change interval type", onClick = onTypeClick),
            ) {
                if (image != null) {
                    Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp))
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(PhaseColors.tile(step.type))
                            .border(1.dp, PhaseColors.accent(step.type), CircleShape),
                    )
                } else {
                    TypeTile(step.type, size = 44.dp)
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Rename or add description", onClick = onDetailsClick)
                    .padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
            ) {
                Text(step.name, style = HiitType.body(15, FontWeight.SemiBold), color = Hiit.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    step.description ?: "Add description",
                    style = HiitType.body(12),
                    color = if (step.description == null) Hiit.TextFaint else Hiit.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Stepper(
                value = formatStepperDuration(step.durationSec, withSuffix = false),
                onMinus = onMinus,
                onPlus = onPlus,
                onValueClick = onDurationClick,
                valueDescription = "${step.name} duration",
                buttonSize = 34.dp,
                valueWidth = 44.dp,
                valueSize = 17,
                minusEnabled = step.durationSec > STEP,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    HiitIcons.Plus,
                    contentDescription = "Insert interval after",
                    tint = Hiit.TextFaint,
                    modifier = Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onInsertAfter).padding(6.dp),
                )
                Box {
                    Icon(
                        HiitIcons.More,
                        contentDescription = "More options",
                        tint = Hiit.TextFaint,
                        modifier = Modifier.size(28.dp).clip(CircleShape).combinedClickable(onClick = { menu = true }).padding(4.dp),
                    )
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                        DropdownMenuItem(text = { Text(if (step.imageUri == null) "Add image" else "Change image") }, onClick = { menu = false; onPickImage() })
                        DropdownMenuItem(text = { Text("Take photo") }, onClick = { menu = false; onTakePhoto() })
                        if (step.imageUri != null) {
                            DropdownMenuItem(text = { Text("Remove image") }, onClick = { menu = false; onRemoveImage() })
                        }
                        DropdownMenuItem(text = { Text("Move to top") }, enabled = !isFirst, onClick = { menu = false; onMoveToTop() })
                        DropdownMenuItem(text = { Text("Move to bottom") }, enabled = !isLast, onClick = { menu = false; onMoveToBottom() })
                        DropdownMenuItem(text = { Text("Delete", color = Hiit.Red) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
        }
        HorizontalDivider(color = Hiit.Divider)
    }
}

@Composable
private fun BottomBar(onDiscard: () -> Unit, onScrollTop: () -> Unit, onAdd: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Hiit.Background),
    ) {
        HorizontalDivider(color = Hiit.Border)
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Hiit.Outline, RoundedCornerShape(12.dp))
                    .clickable(onClick = onDiscard),
                contentAlignment = Alignment.Center,
            ) {
                Text("Discard customizations", style = HiitType.body(14, FontWeight.SemiBold), color = Hiit.Text)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(Hiit.Control).clickable(onClickLabel = "Scroll to top", onClick = onScrollTop),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(HiitIcons.ScrollTop, contentDescription = "Scroll to top", tint = Hiit.Text, modifier = Modifier.size(18.dp))
                }
                Text(
                    "Tap icon to change type · Hold arrows to reorder · Swipe to delete",
                    style = HiitType.body(11),
                    color = Hiit.TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(Hiit.Orange).clickable(onClickLabel = "Add interval", onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(HiitIcons.Plus, contentDescription = "Add interval", tint = Hiit.Background, modifier = Modifier.size(24.dp))
                }
            }
        }
        Spacer(Modifier.height(0.dp))
    }
}
