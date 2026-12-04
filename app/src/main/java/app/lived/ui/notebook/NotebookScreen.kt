package app.lived.ui.notebook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lived.LivedViewModel
import app.lived.R
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.data.LivedData
import app.lived.data.Notebook
import app.lived.data.Sections
import app.lived.haptics.Haptic
import app.lived.haptics.LocalHaptics
import app.lived.ui.components.StatusBarFade
import app.lived.ui.components.HeartButton
import app.lived.ui.components.LivedCheckbox
import app.lived.ui.components.LivedStamp
import app.lived.ui.components.Snapshot
import app.lived.ui.components.TallyMarks
import app.lived.ui.components.Tape
import app.lived.ui.components.dottedPaper
import app.lived.ui.components.springClick
import app.lived.ui.motion.Motion
import app.lived.ui.motion.livedSharedBounds
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val RibbonShape = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height)
    lineTo(size.width / 2f, size.height * 0.8f)
    lineTo(0f, size.height)
    close()
}

@Composable
fun NotebookScreen(vm: LivedViewModel, notebookId: String, focusItemId: String?) {
    val data by vm.data.collectAsStateWithLifecycle()
    var currentId by rememberSaveable(notebookId) { mutableStateOf(notebookId) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var editingIsNew by remember { mutableStateOf(false) }
    val notebook = data.notebook(currentId) ?: data.activeNotebook

    Box(
        Modifier
            .fillMaxSize()
            .livedSharedBounds("notebook-${notebook.id}")
            .dottedPaper(),
    ) {
        AnimatedContent(
            targetState = notebook.id,
            transitionSpec = {
                (fadeIn(tween(240, delayMillis = 60)) + slideInVertically(Motion.gentle(IntOffset.VisibilityThreshold)) { it / 14 }) togetherWith
                    fadeOut(tween(120))
            },
            label = "notebook",
        ) { id ->
            NotebookPage(
                vm = vm,
                data = data,
                notebookId = id,
                focusItemId = if (id == notebookId) focusItemId else null,
                onSwitch = { next -> currentId = next; vm.setActive(next) },
                onEdit = { item, isNew -> editing = item; editingIsNew = isNew },
            )
        }
        StatusBarFade()
        Ribbon(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 26.dp))
    }

    editing?.let { item ->
        ItemSheet(vm = vm, initial = item, isNew = editingIsNew, onDismiss = { editing = null })
    }
}

@Composable
private fun Ribbon(modifier: Modifier) {
    val drop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { drop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 200f)) }
    Box(
        modifier
            .width(18.dp)
            .heightIn(min = 72.dp)
            .graphicsLayer { translationY = -size.height * (1f - drop.value) }
            .clip(RibbonShape)
            .background(LivedColors.Forest),
    )
}

@Composable
private fun NotebookPage(
    vm: LivedViewModel,
    data: LivedData,
    notebookId: String,
    focusItemId: String?,
    onSwitch: (String) -> Unit,
    onEdit: (Item, Boolean) -> Unit,
) {
    val notebook = data.notebook(notebookId) ?: return
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    // Items that were just ticked stay in "Up next" for a beat so you see the stamp land,
    // then glide down into the lived section.
    var settling by remember { mutableStateOf(setOf<String>()) }
    val items = data.itemsOf(notebook.id)
    val upNextSorted = Sections.upNext(items, settling)
    val lived = Sections.lived(items, settling)

    // Drag to reorder Up next. While dragging, the order lives here; it's saved on drop.
    var dragOrder by remember { mutableStateOf<List<String>?>(null) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val upNext = dragOrder?.let { order -> order.mapNotNull { id -> upNextSorted.firstOrNull { it.id == id } } } ?: upNextSorted

    val initialIndex = remember {
        val i = upNext.indexOfFirst { it.id == focusItemId }
        val j = lived.indexOfFirst { it.id == focusItemId }
        val livedStart = 1 + (if (upNext.isNotEmpty()) 1 + upNext.size else 0) + 1
        when {
            focusItemId == null -> 0
            i >= 0 -> 1 + i
            j >= 0 -> livedStart + j - 1
            else -> 0
        }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)

    // LazyColumn normally keeps the first visible row in place by key. When that row is the
    // one moving between sections, the whole list would follow it and jump. Pinning the
    // current scroll position for the next layout keeps the page still while rows glide.
    fun holdScroll() = listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)

    // A second tap right after ticking is almost always a bounce or double tap, not "undo".
    val tickedAt = remember { mutableMapOf<String, Long>() }
    fun toggle(item: Item) {
        val now = android.os.SystemClock.uptimeMillis()
        if (item.lived && now - (tickedAt[item.id] ?: 0L) < 600) return
        if (!item.lived) {
            if (item.id in settling) return
            tickedAt[item.id] = now
            settling = settling + item.id
            vm.setLived(item.id, true) // the stamp animation fires the Stamp haptic as it lands
            scope.launch {
                delay(950)
                holdScroll()
                settling = settling - item.id
            }
        } else {
            haptics.perform(Haptic.Unstamp)
            holdScroll()
            settling = settling - item.id
            vm.setLived(item.id, false)
        }
    }

    val upNextState = rememberUpdatedState(upNext)
    fun dragBy(delta: Float) {
        val id = draggingId ?: return
        dragOffset += delta
        val visible = listState.layoutInfo.visibleItemsInfo
        val current = visible.firstOrNull { it.key == id } ?: return
        val middle = current.offset + dragOffset + current.size / 2f
        val target = visible.firstOrNull { info ->
            info.key != id && upNextState.value.any { it.id == info.key } && middle > info.offset && middle < info.offset + info.size
        } ?: return
        val order = upNextState.value.map { it.id }.toMutableList()
        val from = order.indexOf(id)
        val to = order.indexOf(target.key as String)
        if (from < 0 || to < 0) return
        order.add(to, order.removeAt(from))
        dragOffset += current.offset - target.offset
        dragOrder = order
        haptics.perform(Haptic.Tick)
    }

    fun endDrag() {
        dragOrder?.let(vm::reorder)
        draggingId = null
        dragOffset = 0f
        dragOrder = null
    }

    val placement = spring(dampingRatio = 0.86f, stiffness = 300f, visibilityThreshold = IntOffset.VisibilityThreshold)
    fun Modifier.animated(scope: LazyItemScope, dragging: Boolean = false) = with(scope) {
        this@animated.animateItem(
            fadeInSpec = spring(stiffness = 400f),
            placementSpec = if (dragging) null else placement,
            fadeOutSpec = spring(stiffness = 600f),
        )
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 170.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") { Header(data, notebook, items, onSwitch, onOpenItem = { onEdit(it, false) }) }
            if (upNext.isNotEmpty()) {
                item(key = "label-next") { SectionLabel("UP NEXT", Modifier.animated(this)) }
                items(upNext, key = { it.id }) { item ->
                    val dragging = item.id == draggingId
                    val lift by animateFloatAsState(if (dragging) 1f else 0f, Motion.snappy(), label = "lift")
                    TodoRow(
                        item,
                        onToggle = { toggle(item) },
                        onOpen = { onEdit(item, false) },
                        modifier = Modifier
                            .zIndex(if (dragging) 1f else 0f)
                            .animated(this, dragging)
                            .graphicsLayer {
                                translationY = if (dragging) dragOffset else 0f
                                scaleX = 1f + 0.03f * lift
                                scaleY = 1f + 0.03f * lift
                                shadowElevation = 12.dp.toPx() * lift
                                shape = RoundedCornerShape(6.dp)
                                clip = false
                            }
                            .background(LivedColors.Paper.copy(alpha = lift))
                            .pointerInput(item.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        if (item.lived) return@detectDragGesturesAfterLongPress
                                        haptics.perform(Haptic.LongPress)
                                        dragOrder = upNextState.value.map { it.id }
                                        draggingId = item.id
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, amount ->
                                        if (draggingId != null) {
                                            change.consume()
                                            dragBy(amount.y)
                                        }
                                    },
                                    onDragEnd = { endDrag() },
                                    onDragCancel = { endDrag() },
                                )
                            }
                            .semantics {
                                customActions = listOfNotNull(
                                    CustomAccessibilityAction("Move up") {
                                        val order = upNextState.value.map { it.id }.toMutableList()
                                        val i = order.indexOf(item.id)
                                        if (i > 0) { order.add(i - 1, order.removeAt(i)); vm.reorder(order); true } else false
                                    },
                                    CustomAccessibilityAction("Move down") {
                                        val order = upNextState.value.map { it.id }.toMutableList()
                                        val i = order.indexOf(item.id)
                                        if (i in 0 until order.lastIndex) { order.add(i + 1, order.removeAt(i)); vm.reorder(order); true } else false
                                    },
                                )
                            },
                    )
                }
            }
            if (lived.isNotEmpty()) {
                item(key = "label-lived") { SectionLabel("LIVED", Modifier.animated(this).padding(top = 12.dp)) }
                items(lived, key = { it.id }) { item ->
                    // Layout belongs to the item, not its position, so rows never reshuffle
                    // when something new is ticked. Memories with a story get the big polaroid.
                    val featured = item.note.isNotBlank() || item.favourite || item.photo != null
                    if (featured) {
                        FeatureRow(
                            item, photoLeft = Math.floorMod(item.id.hashCode(), 2) == 0,
                            onToggle = { toggle(item) }, onOpen = { onEdit(item, false) },
                            onFavourite = { vm.toggleFavourite(item.id) },
                            modifier = Modifier.animated(this),
                        )
                    } else {
                        CompactRow(item, onToggle = { toggle(item) }, onOpen = { onEdit(item, false) }, modifier = Modifier.animated(this))
                    }
                }
            }
            if (items.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "A blank page.\nTap + and write the first thing down.",
                        style = LivedType.Hand.copy(fontSize = 24.sp, lineHeight = 28.sp, color = LivedColors.Muted),
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 40.dp),
                    )
                }
            }
        }

        val showFab by remember { derivedStateOf { !listState.canScrollBackward || !listState.lastScrolledForward } }
        val fab by animateFloatAsState(if (showFab) 1f else 0f, Motion.bouncy(), label = "fab")
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 22.dp, bottom = 100.dp)
                .graphicsLayer {
                    scaleX = fab
                    scaleY = fab
                    alpha = fab.coerceIn(0f, 1f)
                }
                .size(56.dp)
                .springClick(haptic = Haptic.Tap, onClickLabel = "Add item") { onEdit(vm.newItem(notebook.id), true) }
                .shadow(10.dp, CircleShape, ambientColor = LivedColors.Forest, spotColor = LivedColors.Forest)
                .background(LivedColors.Forest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_plus), "Add item", tint = LivedColors.Paper, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun Header(
    data: LivedData,
    notebook: Notebook,
    items: List<Item>,
    onSwitch: (String) -> Unit,
    onOpenItem: (Item) -> Unit,
) {
    val haptics = LocalHaptics.current
    var menu by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    val livedCount = items.count { it.lived }
    Column(
        Modifier
            .statusBarsPadding()
            .padding(start = 22.dp, end = 60.dp, top = 22.dp, bottom = 8.dp),
    ) {
        Box {
            Row(
                Modifier.springClick(haptic = Haptic.Toggle, pressedScale = 0.97f, onClickLabel = "Switch list") { menu = true },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(notebook.title, style = LivedType.Display, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Icon(
                    painterResource(R.drawable.ic_chevron_down), null, tint = LivedColors.Muted,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp).size(18.dp),
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = LivedColors.Paper) {
                data.notebooks.forEach { nb ->
                    DropdownMenuItem(
                        text = { Text(nb.title, style = LivedType.CardTitle.copy(fontSize = 16.sp)) },
                        onClick = {
                            menu = false
                            if (nb.id != notebook.id) {
                                haptics.perform(Haptic.Toggle)
                                onSwitch(nb.id)
                            }
                        },
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TallyMarks(minOf(livedCount, 15), Modifier.clearAndSetSemantics {})
            Text("$livedCount of ${items.size} lived", style = LivedType.Small.copy(fontSize = 13.sp))
            notebook.endsOn?.let { ends ->
                val days = Dates.daysLeft(ends)
                Text(
                    if (days >= 0) "$days days left" else "ended ${Dates.short(ends).lowercase()}",
                    style = LivedType.Hand.copy(fontSize = 19.sp, color = LivedColors.Forest),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .offset(x = 44.dp)
                    .size(40.dp)
                    .springClick(haptic = Haptic.Open, onClickLabel = "Search all lists") { searching = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_search), "Search", tint = LivedColors.Muted, modifier = Modifier.size(20.dp))
            }
        }
    }
    if (searching) {
        SearchSheet(data, onDismiss = { searching = false }) { item ->
            searching = false
            if (item.notebookId != notebook.id) onSwitch(item.notebookId)
            onOpenItem(item)
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = LivedType.Label, modifier = modifier.padding(start = 24.dp, top = 14.dp, bottom = 4.dp))
}

@Composable
private fun TodoRow(item: Item, onToggle: () -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    val sub = item.plannedFor?.let { "Planned · ${Dates.weekday(it)}" } ?: item.place?.label ?: "Someday"
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
            .heightIn(min = 60.dp)
            .springClick(pressedScale = 0.98f, onClickLabel = "Edit ${item.title}", onClick = onOpen)
            .drawBehind {
                drawLine(
                    LivedColors.Forest.copy(alpha = 0.14f),
                    Offset(12.dp.toPx(), size.height), Offset(size.width - 12.dp.toPx(), size.height), 1.dp.toPx(),
                )
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LivedCheckbox(item.lived, onToggle, label = item.title)
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(item.title, style = LivedType.Hand)
            Text(sub, style = LivedType.Small)
        }
        if (item.lived && item.livedOn != null) {
            LivedStamp(Dates.stamp(item.livedOn), animateIn = true, small = true, modifier = Modifier.padding(end = 52.dp))
        }
    }
}

@Composable
private fun FeatureRow(
    item: Item,
    photoLeft: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onFavourite: () -> Unit,
    modifier: Modifier,
) {
    val photo: @Composable () -> Unit = {
        Box {
            Snapshot(
                item, DpSize(146.dp, 122.dp), caption = null,
                rotation = if (photoLeft) -3f else 3f,
                modifier = Modifier.springClick(haptic = Haptic.Open, pressedScale = 0.97f, onClickLabel = "Open ${item.title}", onClick = onOpen),
            )
            Tape(
                Modifier
                    .align(if (photoLeft) Alignment.TopStart else Alignment.TopEnd)
                    .offset(x = if (photoLeft) (-12).dp else 12.dp, y = 4.dp),
                width = 48.dp,
                rotation = if (photoLeft) -38f else 38f,
            )
        }
    }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (photoLeft) photo()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row {
                LivedCheckbox(true, onToggle, size = 22.dp, label = item.title, modifier = Modifier.offset(x = (-10).dp, y = (-6).dp))
                Text(
                    item.title,
                    style = LivedType.Hand.copy(fontSize = 24.sp, lineHeight = 25.sp),
                    modifier = Modifier.offset(x = (-12).dp).springClick(pressedScale = 0.98f, onClickLabel = "Edit ${item.title}", onClick = onOpen),
                )
            }
            item.livedOn?.let { LivedStamp(Dates.stamp(it), modifier = Modifier.padding(start = 4.dp)) }
            item.place?.let { Text(it.label, style = LivedType.Small, modifier = Modifier.padding(start = 4.dp, top = 4.dp)) }
            if (item.note.isNotBlank()) {
                Text(item.note, style = LivedType.Note.copy(fontSize = 13.sp, lineHeight = 18.sp), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
            }
            HeartButton(item.favourite, onFavourite, Modifier.offset(x = (-8).dp))
        }
        if (!photoLeft) photo()
    }
}

@Composable
private fun CompactRow(item: Item, onToggle: () -> Unit, onOpen: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .springClick(pressedScale = 0.98f, onClickLabel = "Edit ${item.title}", onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LivedCheckbox(true, onToggle, size = 20.dp, label = item.title)
        Snapshot(
            item, DpSize(62.dp, 42.dp), caption = null,
            rotation = if (item.id.hashCode() % 2 == 0) 2f else -2f,
            modifier = Modifier.padding(end = 12.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(item.title, style = LivedType.Hand.copy(fontSize = 21.sp, lineHeight = 22.sp))
            Text(
                listOfNotNull(item.livedOn?.let(Dates::short), item.place?.name?.uppercase()).joinToString(" · "),
                style = LivedType.Label.copy(color = LivedColors.Forest, letterSpacing = 1.sp),
            )
        }
        if (item.favourite) {
            Icon(
                painterResource(R.drawable.ic_heart_filled), "Favourite", tint = LivedColors.Mustard,
                modifier = Modifier.padding(end = 14.dp).size(16.dp),
            )
        }
    }
}

@Suppress("unused")
private val Unused = RectangleShape
