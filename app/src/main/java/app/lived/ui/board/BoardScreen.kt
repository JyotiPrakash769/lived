@file:OptIn(ExperimentalMaterial3Api::class)

package app.lived.ui.board

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lived.LivedViewModel
import app.lived.R
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.data.LivedData
import app.lived.data.Notebook
import app.lived.haptics.Haptic
import app.lived.haptics.LocalHaptics
import app.lived.ui.components.PushPin
import app.lived.ui.components.Snapshot
import app.lived.ui.components.TallyMarks
import app.lived.ui.components.Tape
import app.lived.ui.components.corkTexture
import app.lived.ui.components.paper
import app.lived.ui.components.ruledLines
import app.lived.ui.components.springClick
import app.lived.ui.motion.Motion
import app.lived.ui.motion.livedSharedBounds
import app.lived.ui.theme.Fraunces
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.max

@Composable
fun BoardScreen(
    vm: LivedViewModel,
    onOpenNotebook: (notebookId: String, focusItemId: String?) -> Unit,
    onOpenMap: () -> Unit,
) {
    val data by vm.data.collectAsStateWithLifecycle()
    val active = data.activeNotebook
    val activeItems = remember(data) { data.itemsOf(active.id) }
    val others = remember(data) { data.notebooks.filter { it.id != active.id } }
    val recent = remember(data) { data.items.filter { it.lived }.sortedByDescending { it.livedOn }.take(3) }
    val playIntro = remember { !vm.boardIntroPlayed.also { vm.boardIntroPlayed = true } }
    var showNewList by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().corkTexture()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 132.dp),
        ) {
            Row(Modifier.fillMaxWidth().dropIn(0, playIntro), verticalAlignment = Alignment.CenterVertically) {
                Wordmark()
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(44.dp)
                        .springClick(onClickLabel = "Settings") { showSettings = true }
                        .paper(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_settings), "Settings", tint = LivedColors.Forest, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    ActiveNotebookCard(active, activeItems, Modifier.dropIn(1, playIntro)) { onOpenNotebook(active.id, null) }
                    Spacer(Modifier.height(16.dp))
                    others.forEachIndexed { i, nb ->
                        NotebookTab(
                            nb, data.itemsOf(nb.id),
                            rotation = listOf(0.8f, -0.6f, 0.4f, -0.3f)[i % 4],
                            modifier = Modifier.dropIn(2 + i, playIntro).padding(bottom = 6.dp),
                        ) {
                            vm.setActive(nb.id)
                            onOpenNotebook(nb.id, null)
                        }
                    }
                    NewListButton(Modifier.dropIn(2 + others.size, playIntro)) { showNewList = true }
                }
                Column(
                    Modifier.width(116.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CountdownTicket(active, Modifier.dropIn(2, playIntro))
                    WeekendSticky(data, active, Modifier.dropIn(3, playIntro)) { onOpenNotebook(it.notebookId, it.id) }
                    YearStamp(data, Modifier.dropIn(4, playIntro), onOpenMap)
                }
            }
            Spacer(Modifier.height(28.dp))
            RecentlyLived(recent, Modifier.dropIn(6, playIntro)) { onOpenNotebook(it.notebookId, it.id) }
            Spacer(Modifier.height(26.dp))
            QuickAdd(active.title, Modifier.dropIn(7, playIntro)) { vm.quickAdd(it) }
        }
    }

    if (showNewList) {
        NewListDialog(onDismiss = { showNewList = false }) { title, endsOn ->
            showNewList = false
            val id = vm.addNotebook(title, endsOn)
            onOpenNotebook(id, null)
        }
    }
    if (showSettings) {
        SettingsSheet(data.hapticsEnabled, data.themeMode, onSet = vm::setHaptics, onTheme = vm::setThemeMode) { showSettings = false }
    }
}

/** First launch: everything drops onto the cork in a quick stagger, like pinning a board. */
private fun Modifier.dropIn(index: Int, play: Boolean): Modifier = composed {
    val p = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (play) {
            delay(80L + index * 55L)
            p.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f))
        }
    }
    val lift = with(LocalDensity.current) { 36.dp.toPx() }
    graphicsLayer {
        val v = p.value
        translationY = -lift * (1f - v)
        alpha = v.coerceIn(0f, 1f)
        val s = 1.06f - 0.06f * v
        scaleX = s
        scaleY = s
    }
}

@Composable
private fun Wordmark() {
    Box {
        Text(
            "Lived",
            style = LivedType.Display.copy(fontSize = 26.sp, color = LivedColors.Forest),
            modifier = Modifier
                .graphicsLayer { rotationZ = -2f }
                .paper(RectangleShape)
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
        )
        Tape(Modifier.align(Alignment.TopCenter).offset(y = (-9).dp), width = 40.dp, rotation = 4f)
    }
}

@Composable
private fun ActiveNotebookCard(nb: Notebook, items: List<Item>, modifier: Modifier, onOpen: () -> Unit) {
    val lived = items.count { it.lived }
    val shape = RoundedCornerShape(4.dp)
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .livedSharedBounds("notebook-${nb.id}", shape)
                .springClick(haptic = Haptic.Open, pressedScale = 0.97f, onClickLabel = "Open ${nb.title}", onClick = onOpen)
                .graphicsLayer { rotationZ = -1.2f }
                .paper(shape)
                .ruledLines()
                .padding(start = 18.dp, end = 18.dp, top = 26.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("CURRENT LIST", style = LivedType.Label)
            Text(nb.title, style = LivedType.Display.copy(fontSize = 28.sp, lineHeight = 30.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TallyMarks(minOf(lived, 15))
                if (lived > 15) Text("+${lived - 15}", style = LivedType.Small)
            }
            Text("$lived of ${items.size} lived", style = LivedType.Body)
            ProgressSquares(lived, items.size)
            Text("Open notebook →", style = LivedType.Body.copy(color = LivedColors.Forest, fontSize = 13.sp), modifier = Modifier.padding(top = 4.dp))
        }
        PushPin(Modifier.align(Alignment.TopCenter).padding(top = 8.dp))
    }
}

@Composable
private fun ProgressSquares(lived: Int, total: Int) {
    if (total == 0) return
    if (total <= 12) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(total) { i ->
                val fill by animateFloatAsState(if (i < lived) 1f else 0f, Motion.bouncy(), label = "sq")
                Box(
                    Modifier
                        .size(13.dp, 10.dp)
                        .border(1.5.dp, LivedColors.Forest, RoundedCornerShape(2.dp))
                        .drawBehind {
                            if (fill > 0f) drawRect(LivedColors.Forest, size = size.copy(width = size.width * fill))
                        },
                )
            }
        }
    } else {
        val frac by animateFloatAsState(lived / total.toFloat(), Motion.gentle(), label = "bar")
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(LivedColors.Forest.copy(alpha = 0.15f))
                .drawBehind { drawRect(LivedColors.Forest, size = size.copy(width = size.width * frac)) },
        )
    }
}

@Composable
private fun NotebookTab(nb: Notebook, items: List<Item>, rotation: Float, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(4.dp)
    Row(
        modifier
            .fillMaxWidth()
            .springClick(haptic = Haptic.Open, onClickLabel = "Open ${nb.title}", onClick = onClick)
            .graphicsLayer { rotationZ = rotation }
            .shadow(3.dp, shape, ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
            .background(LivedColors.listColor(nb.colorIndex), shape)
            .height(40.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(nb.title, style = LivedType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("${items.count { it.lived }} of ${items.size}", style = LivedType.Small.copy(color = LivedColors.Ink))
    }
}

@Composable
private fun NewListButton(modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .springClick(onClickLabel = "New list", onClick = onClick)
            .background(LivedColors.Paper.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .drawBehind {
                drawRoundRect(
                    LivedColors.CorkDeep,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()),
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                )
            }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text("+  New list", style = LivedType.Body.copy(fontSize = 13.sp))
    }
}

@Composable
private fun CountdownTicket(nb: Notebook, modifier: Modifier) {
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { rotationZ = 2f }
            .paper(shape)
            .clip(shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val ends = nb.endsOn
        Text(
            if (ends != null) "ENDS ${Dates.short(ends)}" else "NO DEADLINE",
            style = LivedType.Label.copy(color = LivedColors.Paper),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().background(LivedColors.Forest).padding(vertical = 6.dp),
        )
        if (ends != null) {
            val days = max(0L, Dates.daysLeft(ends))
            AnimatedContent(
                targetState = days,
                transitionSpec = {
                    (slideInVertically(Motion.snappy(IntOffset.VisibilityThreshold)) { -it } + fadeIn()) togetherWith
                        (slideOutVertically(Motion.snappy(IntOffset.VisibilityThreshold)) { it } + fadeOut())
                },
                label = "days",
            ) { d ->
                Text("$d", style = LivedType.Display.copy(fontSize = 44.sp, lineHeight = 48.sp, color = LivedColors.Forest), modifier = Modifier.padding(top = 8.dp))
            }
            Text(if (days == 1L) "DAY LEFT" else "DAYS LEFT", style = LivedType.Label, modifier = Modifier.padding(bottom = 8.dp))
        } else {
            Text("Someday", style = LivedType.HandBold.copy(fontSize = 28.sp, color = LivedColors.Forest), modifier = Modifier.padding(vertical = 12.dp))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        LivedColors.Rule, Offset(0f, 0f), Offset(size.width, 0f), 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                    )
                }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(nb.title, style = LivedType.Small.copy(fontSize = 10.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun WeekendSticky(data: LivedData, active: Notebook, modifier: Modifier, onOpenItem: (Item) -> Unit) {
    val candidates = remember(data, active.id) {
        data.itemsOf(active.id).filter { !it.lived }.ifEmpty { data.items.filter { !it.lived } }
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val wiggle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val current = candidates.getOrNull(index % max(1, candidates.size))

    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { rotationZ = -2.5f + wiggle.value }
                .shadow(8.dp, RectangleShape, ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
                .background(LivedColors.Sticky)
                .padding(start = 12.dp, end = 10.dp, top = 14.dp, bottom = 2.dp),
        ) {
            Text("This weekend:", style = LivedType.Hand.copy(fontSize = 18.sp, color = LivedColors.StickyInk))
            AnimatedContent(
                targetState = current,
                contentKey = { it?.id },
                transitionSpec = {
                    (slideInVertically(Motion.snappy(IntOffset.VisibilityThreshold)) { it / 2 } + fadeIn()) togetherWith
                        (slideOutVertically(Motion.snappy(IntOffset.VisibilityThreshold)) { -it / 2 } + fadeOut()) using
                        SizeTransform(clip = false)
                },
                label = "idea",
            ) { item ->
                Text(
                    item?.title ?: "Write one down below",
                    style = LivedType.HandBold.copy(fontSize = 23.sp, lineHeight = 24.sp, color = LivedColors.PhotoInk),
                    modifier = if (item != null) Modifier.springClick(haptic = Haptic.Open, onClickLabel = "Open ${item.title}") { onOpenItem(item) } else Modifier,
                )
            }
            Box(
                Modifier
                    .size(44.dp, 40.dp)
                    .springClick(haptic = Haptic.Shuffle, pressedScale = 0.85f, onClickLabel = "Shuffle suggestion") {
                        if (candidates.size > 1) index++
                        scope.launch {
                            wiggle.snapTo(0f)
                            wiggle.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 320f), initialVelocity = 220f)
                        }
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(painterResource(R.drawable.ic_shuffle), "Shuffle suggestion", tint = LivedColors.StickyInk, modifier = Modifier.size(20.dp))
            }
        }
        PushPin(Modifier.align(Alignment.TopCenter).offset(y = (-5).dp))
    }
}

@Composable
private fun YearStamp(data: LivedData, modifier: Modifier, onOpenMap: () -> Unit) {
    val year = LocalDate.now().year
    val count = remember(data) {
        data.items
            .filter { it.livedOn != null && it.place != null && LocalDate.ofEpochDay(it.livedOn).year == year }
            .mapNotNull { it.place?.name }
            .distinct().size
    }
    Box(
        modifier
            .size(96.dp, 106.dp)
            .springClick(haptic = Haptic.Open, onClickLabel = "Open map", onClick = onOpenMap)
            .graphicsLayer { rotationZ = 4f }
            .shadow(6.dp, RectangleShape, ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
            .background(LivedColors.Paper)
            .drawBehind {
                // Perforated stamp edge.
                val r = 3.dp.toPx()
                val step = 9.dp.toPx()
                var x = step / 2
                while (x < size.width) {
                    drawCircle(LivedColors.Cork, r, Offset(x, 0f)); drawCircle(LivedColors.Cork, r, Offset(x, size.height)); x += step
                }
                var y = step / 2
                while (y < size.height) {
                    drawCircle(LivedColors.Cork, r, Offset(0f, y)); drawCircle(LivedColors.Cork, r, Offset(size.width, y)); y += step
                }
            }
            .padding(9.dp)
            .border(1.5.dp, LivedColors.Forest),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_globe), null, tint = LivedColors.Forest, modifier = Modifier.size(22.dp))
            Text("$year", style = LivedType.Display.copy(fontSize = 24.sp, lineHeight = 26.sp, color = LivedColors.Forest))
            Text(if (count == 1) "1 PLACE" else "$count PLACES", style = LivedType.Label.copy(color = LivedColors.Forest, fontSize = 9.sp))
        }
    }
}

@Composable
private fun RecentlyLived(recent: List<Item>, modifier: Modifier, onOpen: (Item) -> Unit) {
    if (recent.isEmpty()) {
        Text(
            "Tick something off and it gets pinned here.",
            style = LivedType.Hand,
            modifier = modifier.fillMaxWidth().paper().padding(16.dp),
        )
        return
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val photoW = (maxWidth - 20.dp) / 3 - 12.dp
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            recent.forEachIndexed { i, item ->
                val rotation = listOf(-4f, 2f, -1.5f)[i]
                Box(Modifier.offset(y = if (i == 1) 10.dp else 0.dp)) {
                    Snapshot(
                        item,
                        DpSize(photoW, photoW * 0.92f),
                        rotation = rotation,
                        modifier = Modifier.springClick(haptic = Haptic.Open, onClickLabel = "Open ${item.title}") { onOpen(item) },
                    )
                    if (i == 1) {
                        Tape(Modifier.align(Alignment.TopCenter).offset(y = (-8).dp), rotation = -5f)
                    } else {
                        PushPin(Modifier.align(Alignment.TopCenter).offset(y = (-5).dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAdd(listTitle: String, modifier: Modifier, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var added by remember { mutableStateOf<String?>(null) }
    val haptics = LocalHaptics.current
    val focus = LocalFocusManager.current

    fun submit() {
        if (text.isBlank()) return
        onAdd(text)
        haptics.perform(Haptic.Confirm)
        added = text.trim()
        text = ""
        focus.clearFocus()
    }
    LaunchedEffect(added) {
        if (added != null) {
            delay(2200)
            added = null
        }
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { rotationZ = -1f }
                .paper(RectangleShape)
                .drawBehind {
                    drawLine(LivedColors.Mustard, Offset(1.5.dp.toPx(), 0f), Offset(1.5.dp.toPx(), size.height), 3.dp.toPx())
                    val y = size.height - 14.dp.toPx()
                    drawLine(LivedColors.Forest.copy(alpha = 0.18f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                .height(58.dp)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("+", style = LivedType.HandBold.copy(fontSize = 28.sp, color = LivedColors.Forest))
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                textStyle = LivedType.HandBold.copy(fontSize = 24.sp),
                singleLine = true,
                cursorBrush = SolidColor(LivedColors.Forest),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                decorationBox = { inner ->
                    Box {
                        if (text.isEmpty()) Text("write one down…", style = LivedType.Hand.copy(fontSize = 24.sp, color = LivedColors.Muted))
                        inner()
                    }
                },
            )
            AnimatedVisibility(
                visible = text.isNotBlank(),
                enter = scaleIn(Motion.bouncy()) + fadeIn(),
                exit = scaleOut(Motion.snappy()) + fadeOut(),
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .springClick(haptic = null, onClickLabel = "Add to $listTitle") { submit() }
                        .background(LivedColors.Forest, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_plus), "Add", tint = LivedColors.Paper, modifier = Modifier.size(20.dp))
                }
            }
        }
        AnimatedVisibility(
            visible = added != null,
            enter = fadeIn() + expandVertically(Motion.gentle()),
            exit = fadeOut() + shrinkVertically(Motion.gentle()),
        ) {
            Text(
                "Added to $listTitle",
                style = LivedType.Hand.copy(fontSize = 19.sp, color = LivedColors.StickyInk),
                modifier = Modifier
                    .padding(top = 12.dp, start = 8.dp)
                    .graphicsLayer { rotationZ = 1.5f }
                    .paper(RectangleShape, LivedColors.Sticky, 4.dp)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun NewListDialog(onDismiss: () -> Unit, onCreate: (String, Long?) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    val season = remember { Dates.endOfSeason() }
    val yearEnd = remember { Dates.endOfYear() }
    var choice by rememberSaveable { mutableIntStateOf(0) }
    val haptics = LocalHaptics.current
    val options = listOf(
        "End of season · ${Dates.stamp(season.toEpochDay())}" to season.toEpochDay(),
        "End of year · ${Dates.stamp(yearEnd.toEpochDay())}" to yearEnd.toEpochDay(),
        "No end date" to null,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LivedColors.Paper,
        title = { Text("New list", style = LivedType.Title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Name it") },
                    placeholder = { Text("Spring ’27") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("ENDS", style = LivedType.Label, modifier = Modifier.padding(top = 6.dp))
                options.forEachIndexed { i, (label, _) ->
                    FilterChip(
                        selected = choice == i,
                        onClick = { choice = i; haptics.perform(Haptic.Toggle) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LivedColors.Forest,
                            selectedLabelColor = LivedColors.Paper,
                        ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptics.perform(Haptic.Confirm)
                onCreate(title, options[choice].second)
            }) { Text("Create", color = LivedColors.Forest) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = LivedColors.Muted) } },
    )
}

@Composable
private fun SettingsSheet(
    hapticsOn: Boolean,
    themeMode: String,
    onSet: (Boolean) -> Unit,
    onTheme: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHaptics.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = LivedColors.Paper) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Settings", style = LivedType.Title)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Haptics", style = LivedType.Body.copy(fontSize = 15.sp))
                    Text("Feel stamps, ticks, shuffles and pins", style = LivedType.Small)
                }
                Switch(
                    checked = hapticsOn,
                    onCheckedChange = {
                        onSet(it)
                        haptics.perform(Haptic.Toggle)
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = LivedColors.Forest, checkedThumbColor = LivedColors.Paper),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance", style = LivedType.Body.copy(fontSize = 15.sp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Day", "dark" to "Night").forEach { (mode, label) ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = {
                                if (themeMode != mode) {
                                    onTheme(mode)
                                    haptics.perform(Haptic.Toggle)
                                }
                            },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LivedColors.Forest,
                                selectedLabelColor = LivedColors.Paper,
                            ),
                        )
                    }
                }
            }
            Text("Lived · version 0.2.0", style = LivedType.Small.copy(fontFamily = Fraunces, color = LivedColors.Muted))
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Suppress("unused")
private val PreviewDivider = Color.Unspecified
