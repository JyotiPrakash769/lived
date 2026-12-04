@file:OptIn(ExperimentalLayoutApi::class)

package app.lived.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lived.R
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.data.Scene
import app.lived.data.Starter
import app.lived.haptics.Haptic
import app.lived.haptics.LocalHaptics
import app.lived.ui.components.HeartButton
import app.lived.ui.components.LivedCheckbox
import app.lived.ui.components.LivedStamp
import app.lived.ui.components.PushPin
import app.lived.ui.components.Snapshot
import app.lived.ui.components.Tape
import app.lived.ui.components.corkTexture
import app.lived.ui.components.paper
import app.lived.ui.components.springClick
import app.lived.ui.motion.Motion
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

private const val PAGES = 6

/**
 * "How Lived works": a short hands-on tour. Each page lets you try the real thing (write an
 * idea, tick it and feel the stamp, favourite the memory) on a practice item. On a first run
 * the last page names your first list and can put the idea you wrote on it.
 *
 * [onFinish] gets the list name, its end day and the idea to keep, or nulls when the tour was
 * skipped or replayed from Settings.
 */
@Composable
fun Tour(firstRun: Boolean, onFinish: (listTitle: String?, endsOn: Long?, idea: String?) -> Unit) {
    val pager = rememberPagerState(pageCount = { PAGES })
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    val focus = LocalFocusManager.current

    var idea by rememberSaveable { mutableStateOf("") }
    var ticked by rememberSaveable { mutableStateOf(false) }
    var favourite by rememberSaveable { mutableStateOf(false) }
    var listTitle by rememberSaveable { mutableStateOf(Starter.seasonTitle()) }
    var ends by rememberSaveable { mutableStateOf(Ends.Season) }
    var keepIdea by rememberSaveable { mutableStateOf(true) }
    val shownIdea = idea.trim().ifEmpty { "See the northern lights" }

    // A light tick each time a page settles, and the keyboard goes away between pages.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect {
            focus.clearFocus()
            haptics.perform(Haptic.Tick)
        }
    }

    fun go(page: Int) = scope.launch { pager.animateScrollToPage(page, animationSpec = Motion.gentle()) }
    fun finish() {
        haptics.perform(Haptic.Confirm)
        if (firstRun) {
            val endsOn = when (ends) {
                Ends.Season -> Dates.endOfSeason().toEpochDay()
                Ends.Year -> Dates.endOfYear().toEpochDay()
                Ends.Never -> null
            }
            onFinish(listTitle, endsOn, idea.trim().takeIf { keepIdea && it.isNotEmpty() })
        } else {
            onFinish(null, null, null)
        }
    }

    BackHandler(enabled = pager.currentPage > 0 || !firstRun) {
        if (pager.currentPage > 0) go(pager.currentPage - 1) else onFinish(null, null, null)
    }

    Box(Modifier.fillMaxSize().corkTexture()) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 8.dp).height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageDots(pager)
                Spacer(Modifier.weight(1f))
                val last = pager.currentPage == PAGES - 1
                Text(
                    if (firstRun) "Skip" else "Close",
                    style = LivedType.Button.copy(color = LivedColors.CorkDeep),
                    modifier = Modifier
                        .graphicsLayer { alpha = if (last && firstRun) 0f else 1f }
                        .springClick(enabled = !(last && firstRun), onClickLabel = "Skip the tour") {
                            if (firstRun) go(PAGES - 1) else onFinish(null, null, null)
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
            ) { page ->
                Page(pager, page) {
                    when (page) {
                        0 -> Welcome()
                        1 -> WriteItDown(idea) { idea = it }
                        2 -> TickItOff(shownIdea, ticked) { ticked = it }
                        3 -> KeepTheMemory(shownIdea, favourite, active = pager.settledPage == 3) { favourite = !favourite }
                        4 -> LookBack(shownIdea)
                        else -> if (firstRun) {
                            FirstList(listTitle, { listTitle = it }, ends, { ends = it }, idea.trim(), keepIdea, { keepIdea = it })
                        } else {
                            ThatsIt(active = pager.settledPage == PAGES - 1)
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(pager.currentPage > 0, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        "Back",
                        style = LivedType.Button.copy(color = LivedColors.CorkDeep),
                        modifier = Modifier
                            .springClick(onClickLabel = "Previous step") { go(pager.currentPage - 1) }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                val last = pager.currentPage == PAGES - 1
                Box(
                    Modifier
                        .springClick(haptic = if (last) null else Haptic.Tap, onClickLabel = if (last) "Finish" else "Next step") {
                            if (last) finish() else go(pager.currentPage + 1)
                        }
                        .shadow(6.dp, CircleShape, ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
                        .background(LivedColors.Forest, CircleShape)
                        .padding(horizontal = 28.dp, vertical = 16.dp),
                ) {
                    AnimatedContent(
                        targetState = when {
                            !last -> if (pager.currentPage == 0) "Show me" else "Next"
                            firstRun -> "Start living"
                            else -> "Done"
                        },
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "next",
                    ) { label ->
                        Text(label, style = LivedType.Button.copy(color = LivedColors.Paper))
                    }
                }
            }
        }
    }
}

private enum class Ends(val label: String) { Season("With the season"), Year("With the year"), Never("No end") }

@Composable
private fun PageDots(pager: PagerState) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(PAGES) { i ->
            val selected = pager.currentPage == i
            val width by animateDpAsState(if (selected) 22.dp else 8.dp, Motion.snappy(), label = "dot")
            Box(
                Modifier
                    .size(width, 8.dp)
                    .background(if (selected) LivedColors.CorkDeep else LivedColors.CorkDeep.copy(alpha = 0.6f), CircleShape),
            )
        }
    }
}

/** One page: a heading and a few words on the left of the fold, then the thing to try. */
@Composable
private fun Page(pager: PagerState, page: Int, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .graphicsLayer {
                // A little parallax and fade as pages slide, so it feels like turning cards.
                val o = pager.getOffsetDistanceInPages(page)
                translationX = o * size.width * 0.18f
                alpha = 1f - (abs(o) * 0.7f).coerceAtMost(1f)
            },
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        content()
    }
}

@Composable
private fun Heading(step: String?, title: String, body: String, titleSize: Int = 30) {
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { rotationZ = -0.6f }
            .paper(RectangleShape)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (step != null) Text(step.uppercase(), style = LivedType.Label)
        Text(title, style = LivedType.Display.copy(fontSize = titleSize.sp, lineHeight = (titleSize + 4).sp), modifier = Modifier.semantics { heading() })
        Text(body, style = LivedType.Body.copy(fontSize = 15.sp, lineHeight = 22.sp, color = LivedColors.Muted))
    }
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = LivedType.HandBold.copy(fontSize = 21.sp, color = LivedColors.CorkDeep), modifier = modifier)
}

private fun sceneFor(idea: String): Scene {
    val t = idea.lowercase()
    return when {
        listOf("light", "star", "aurora", "night").any(t::contains) -> Scene.Aurora
        listOf("surf", "sea", "swim", "beach", "boat", "island").any(t::contains) -> Scene.Sea
        listOf("cook", "bake", "bread", "pasta", "carbonara", "eat").any(t::contains) -> Scene.Kitchen
        listOf("snow", "ski", "sled").any(t::contains) -> Scene.Snow
        listOf("skate", "ice").any(t::contains) -> Scene.Skating
        listOf("market", "city", "town").any(t::contains) -> Scene.Market
        else -> Scene.Sunset
    }
}

private fun practice(title: String, scene: Scene? = sceneFor(title)) =
    Item(id = "tour", notebookId = "tour", title = title, scene = scene)

// ── Pages ───────────────────────────────────────────────────────────────────

@Composable
private fun Welcome() {
    Spacer(Modifier.height(12.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box {
            Text(
                "Lived",
                style = LivedType.Display.copy(fontSize = 52.sp, lineHeight = 56.sp, color = LivedColors.Forest),
                modifier = Modifier
                    .graphicsLayer { rotationZ = -3f }
                    .paper(RectangleShape)
                    .padding(horizontal = 28.dp, vertical = 10.dp),
            )
            Tape(Modifier.align(Alignment.TopCenter).offset(y = (-12).dp), width = 60.dp, rotation = 5f)
        }
    }
    Heading(
        null,
        "Plan it. Live it. Keep it.",
        "Lived is a bucket list that turns into a journal. Here’s how it works, in five quick steps. You can try each one as you go.",
        titleSize = 26,
    )
    Box(Modifier.fillMaxWidth().height(170.dp)) {
        val size = DpSize(104.dp, 96.dp)
        listOf(
            Triple(Scene.Aurora, -8f, 0.dp),
            Triple(Scene.Sea, 3f, 110.dp),
            Triple(Scene.Market, -2f, 220.dp),
        ).forEachIndexed { i, (scene, rot, x) ->
            Box(Modifier.offset(x = x, y = if (i == 1) 18.dp else 4.dp)) {
                Snapshot(practice("", scene), size, caption = null, rotation = rot)
                PushPin(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp))
            }
        }
    }
}

@Composable
private fun WriteItDown(idea: String, onIdea: (String) -> Unit) {
    val haptics = LocalHaptics.current
    val focus = LocalFocusManager.current
    Heading(
        "Step 1",
        "Write it down",
        "Anything you want to do: big or small, this weekend or someday. Type one in, or pick one below.",
    )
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
            .height(62.dp)
            .padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("+", style = LivedType.HandBold.copy(fontSize = 28.sp, color = LivedColors.Forest))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = idea,
            onValueChange = { onIdea(it.take(80)) },
            modifier = Modifier.weight(1f),
            textStyle = LivedType.HandBold.copy(fontSize = 24.sp),
            singleLine = true,
            cursorBrush = SolidColor(LivedColors.Forest),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (idea.isNotBlank()) haptics.perform(Haptic.Confirm)
                focus.clearFocus()
            }),
            decorationBox = { inner ->
                Box {
                    if (idea.isEmpty()) Text("write one down…", style = LivedType.Hand.copy(fontSize = 24.sp, color = LivedColors.Muted))
                    inner()
                }
            },
        )
    }
    Hint("or pick one:")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("See the northern lights", "Learn to surf", "Bake bread from scratch", "Sleep under the stars", "Ice skate outdoors")
            .forEach { s ->
                val selected = idea.trim() == s
                Text(
                    s,
                    style = LivedType.Body.copy(fontSize = 14.sp, color = if (selected) LivedColors.Paper else LivedColors.Ink),
                    modifier = Modifier
                        .springClick(haptic = Haptic.Toggle, onClickLabel = "Use “$s”") {
                            onIdea(s)
                            focus.clearFocus()
                        }
                        .background(if (selected) LivedColors.Forest else LivedColors.Paper, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
    }
    AnimatedVisibility(idea.isNotBlank(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        Hint("Nice. It goes into Up next. →")
    }
}

@Composable
private fun TickItOff(idea: String, ticked: Boolean, onTicked: (Boolean) -> Unit) {
    val haptics = LocalHaptics.current
    Heading(
        "Step 2",
        "Tick it off",
        "Done it? Tick the box. It gets a dated LIVED stamp and moves down into your memories. Feel the stamp land.",
    )
    Box(
        Modifier
            .fillMaxWidth()
            .paper(RoundedCornerShape(4.dp))
            .padding(start = 8.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LivedCheckbox(
                checked = ticked,
                onToggle = {
                    if (ticked) haptics.perform(Haptic.Unstamp)
                    onTicked(!ticked)
                },
                label = idea,
            )
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f).padding(end = 84.dp)) {
                Text(idea, style = LivedType.Hand.copy(fontSize = 24.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (ticked) "Lived today" else "Up next",
                    style = LivedType.Small.copy(fontSize = 13.sp),
                )
            }
        }
        if (ticked) {
            LivedStamp(Dates.short(Dates.today()), Modifier.align(Alignment.CenterEnd), animateIn = true)
        }
    }
    AnimatedContent(
        targetState = ticked,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "tickHint",
    ) { done ->
        Hint(if (done) "Felt that? Every action in Lived has its own feel. Tap again to untick." else "↑ Tap the box")
    }
}

@Composable
private fun KeepTheMemory(idea: String, favourite: Boolean, active: Boolean, onHeart: () -> Unit) {
    Heading(
        "Step 3",
        "Keep the memory",
        "Open anything you’ve lived to add a photo (take one in Lived or pick one), a place and a note. If the photo knows where it was taken, Lived fills in the place for you.",
    )
    val drop = remember { Animatable(0f) }
    LaunchedEffect(active) { if (active) drop.animateTo(1f, Motion.bouncy()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.graphicsLayer {
                val v = drop.value
                translationY = (1f - v) * -60f
                rotationZ = -4f + (1f - v) * -6f
            },
        ) {
            Snapshot(practice(idea), DpSize(150.dp, 138.dp), caption = idea)
            PushPin(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp))
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MemoryLine(R.drawable.ic_camera, "A photo")
            MemoryLine(R.drawable.ic_pin, "A place")
            MemoryLine(R.drawable.ic_notebook, "A note")
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeartButton(favourite, onHeart)
                Text(
                    if (favourite) "A favourite" else "Tap the heart",
                    style = LivedType.Body.copy(fontSize = 14.sp, color = LivedColors.CorkDeep),
                )
            }
        }
    }
}

@Composable
private fun MemoryLine(icon: Int, text: String) {
    Row(
        Modifier
            .background(LivedColors.Paper, CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = LivedColors.Forest, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = LivedType.Body.copy(fontSize = 14.sp))
    }
}

@Composable
private fun LookBack(idea: String) {
    val haptics = LocalHaptics.current
    val wiggle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Heading(
        "Step 4",
        "Look back",
        "Memories with a place get pinned on your map. Lived can remind you on the day a year later, and the home-screen widget suggests what to do this weekend.",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // The postcard a pin opens on the map.
        Column(
            Modifier
                .weight(1f)
                .graphicsLayer { rotationZ = 1.5f }
                .paper(RectangleShape, LivedColors.PhotoWhite)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Remember this?", style = LivedType.HandBold.copy(fontSize = 20.sp, color = LivedColors.PhotoInk))
            Snapshot(practice(idea), DpSize(118.dp, 84.dp), caption = null)
            Text("A YEAR AGO TODAY", style = LivedType.Label.copy(color = LivedColors.PhotoAccent))
        }
        // The weekend sticky, which you can shuffle.
        Column(
            Modifier
                .width(132.dp)
                .graphicsLayer { rotationZ = -3f + wiggle.value }
                .shadow(8.dp, RectangleShape, ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
                .background(LivedColors.Sticky)
                .springClick(haptic = Haptic.Shuffle, onClickLabel = "Shuffle") {
                    scope.launch {
                        wiggle.snapTo(0f)
                        wiggle.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 320f), initialVelocity = 220f)
                    }
                }
                .padding(12.dp),
        ) {
            Text("This weekend:", style = LivedType.Hand.copy(fontSize = 17.sp, color = LivedColors.StickyInk))
            Text(idea, style = LivedType.HandBold.copy(fontSize = 21.sp, lineHeight = 22.sp, color = LivedColors.PhotoInk), maxLines = 4, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Icon(painterResource(R.drawable.ic_shuffle), null, tint = LivedColors.StickyInk, modifier = Modifier.size(18.dp))
        }
    }
    Hint("Tap the sticky to give it a shake.")
}

@Composable
private fun FirstList(
    title: String, onTitle: (String) -> Unit,
    ends: Ends, onEnds: (Ends) -> Unit,
    idea: String, keepIdea: Boolean, onKeepIdea: (Boolean) -> Unit,
) {
    val focus = LocalFocusManager.current
    Heading(
        "Step 5",
        "Start your first list",
        "A list can be for a season, a year or your whole life. Name your first one. You can make more from the Board any time.",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .paper(RoundedCornerShape(4.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("LIST NAME", style = LivedType.Label)
        BasicTextField(
            value = title,
            onValueChange = { onTitle(it.take(40)) },
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val y = size.height + 4.dp.toPx()
                    drawLine(LivedColors.Forest.copy(alpha = 0.4f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                },
            textStyle = LivedType.Title,
            singleLine = true,
            cursorBrush = SolidColor(LivedColors.Forest),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        Spacer(Modifier.height(2.dp))
        Text("ENDS", style = LivedType.Label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Ends.entries.forEach { e ->
                val selected = e == ends
                val detail = when (e) {
                    Ends.Season -> Dates.short(Dates.endOfSeason().toEpochDay())
                    Ends.Year -> Dates.short(Dates.endOfYear().toEpochDay())
                    Ends.Never -> null
                }
                Text(
                    if (detail != null) "${e.label} · $detail" else e.label,
                    style = LivedType.Body.copy(fontSize = 13.sp, color = if (selected) LivedColors.Paper else LivedColors.Forest),
                    modifier = Modifier
                        .springClick(haptic = Haptic.Toggle, onClickLabel = e.label) { onEnds(e) }
                        .background(if (selected) LivedColors.Forest else LivedColors.Paper, CircleShape)
                        .border(1.dp, LivedColors.Forest, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        if (idea.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LivedCheckbox(keepIdea, { onKeepIdea(!keepIdea) }, label = "Put $idea on it")
                Text("Put “$idea” on it", style = LivedType.Body.copy(fontSize = 14.sp), modifier = Modifier.weight(1f))
            }
        }
    }
    Hint("Your practice stamp stays here. Your list starts fresh.")
}

@Composable
private fun ThatsIt(active: Boolean) {
    Heading(
        null,
        "That’s it",
        "Write things down, tick them off, keep the memories. You can open this tour again from Settings whenever you like.",
    )
    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
        if (active) LivedStamp(Dates.short(LocalDate.now().toEpochDay()), animateIn = true, rotation = -9f)
    }
}
