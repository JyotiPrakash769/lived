package app.lived.ui.map

import app.lived.haptics.LocalHaptics
import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.core.content.FileProvider
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.runtime.rememberCoroutineScope
import android.graphics.Bitmap
import android.content.ClipData
import android.content.Intent
import android.graphics.PointF
import android.view.Gravity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lived.LivedViewModel
import app.lived.R
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.haptics.Haptic
import app.lived.ui.components.StatusBarFade
import app.lived.ui.components.ItemPhoto
import app.lived.ui.components.Tape
import app.lived.ui.components.paper
import app.lived.ui.components.springClick
import app.lived.ui.motion.Motion
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class Cluster(val lead: Item, val memberIds: List<String>)

private fun Item.latLng(): LatLng? = place?.let { LatLng(it.lat, it.lng) }

/** Prefer a memory from a while ago ("Remember this?"), otherwise the latest one. */
private fun defaultMemory(pins: List<Item>): Item? {
    val today = Dates.today()
    return pins.filter { today - (it.livedOn ?: today) > 180 }.maxByOrNull { it.livedOn ?: 0 } ?: pins.firstOrNull()
}

@Composable
fun MapScreen(vm: LivedViewModel, initialMemoryId: String? = null, onOpenItem: (Item) -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val pins = remember(data) { data.items.filter { it.lived && it.place != null }.sortedByDescending { it.livedOn } }
    val pinsState = rememberUpdatedState(pins)
    var selectedId by rememberSaveable { mutableStateOf(initialMemoryId?.takeIf { id -> pins.any { it.id == id } } ?: defaultMemory(pins)?.id) }
    val selected = pins.firstOrNull { it.id == selectedId }
    var lastShown by remember { mutableStateOf(selected) }
    if (selected != null) lastShown = selected

    val density = LocalDensity.current
    val clusterRadius = with(density) { 60.dp.toPx() }
    val pinW = with(density) { 70.dp.toPx() }
    val pinH = with(density) { 78.dp.toPx() }
    val statusTop = WindowInsets.statusBars.getTop(density)
    val sheetPad = with(density) { 520.dp.roundToPx() }

    // Pin screen positions are written on every camera frame but only read in the layout
    // phase (Modifier.offset lambda), so panning the map never recomposes the pins.
    val positions = remember { mutableStateMapOf<String, Offset>() }
    var clusters by remember { mutableStateOf<List<Cluster>>(emptyList()) }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }

    fun recompute(map: MapLibreMap) {
        val projection = map.projection
        val groups = mutableListOf<MutableList<Pair<Item, PointF>>>()
        for (item in pinsState.value) {
            val pt = projection.toScreenLocation(item.latLng() ?: continue)
            val group = groups.firstOrNull { hypot(it[0].second.x - pt.x, it[0].second.y - pt.y) < clusterRadius }
            if (group != null) group.add(item to pt) else groups.add(mutableListOf(item to pt))
        }
        groups.forEach { g -> positions[g[0].first.id] = Offset(g[0].second.x, g[0].second.y) }
        val next = groups.map { g -> Cluster(g[0].first, g.map { it.first.id }) }
        if (next != clusters) clusters = next
    }

    fun fitAll(map: MapLibreMap) {
        val points = pinsState.value.mapNotNull { it.latLng() }
        when {
            // Fit everything into the part of the map that isn't under the postcard sheet.
            points.size >= 2 -> map.moveCamera(
                CameraUpdateFactory.newLatLngBounds(
                    LatLngBounds.Builder().includes(points).build(),
                    120, statusTop + pinH.toInt() + 40, 120, sheetPad + 40,
                ),
            )
            points.size == 1 -> map.moveCamera(CameraUpdateFactory.newLatLngZoom(points[0], 5.0))
            else -> map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(48.0, 10.0), 3.0))
        }
    }

    // Day/night: swap the map style in place. Pins are Compose overlays, so they stay put.
    var loadedDark by remember { mutableStateOf(LivedColors.isDark) }
    val isDark = LivedColors.isDark
    LaunchedEffect(isDark, mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        map.uiSettings.setAttributionTintColor(LivedColors.Muted.toArgb())
        if (isDark != loadedDark) {
            loadedDark = isDark
            map.setStyle(Style.Builder().fromUri(styleUri(isDark)))
        }
    }

    val mapView = rememberMapViewWithLifecycle()
    Box(Modifier.fillMaxSize().background(LivedColors.PaperShade)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                mapView.getMapAsync { map ->
                    map.uiSettings.apply {
                        isCompassEnabled = false
                        isRotateGesturesEnabled = false
                        isTiltGesturesEnabled = false
                        isLogoEnabled = false
                        attributionGravity = Gravity.TOP or Gravity.END
                        setAttributionMargins(0, statusTop + 16, 24, 0)
                    }
                    map.addOnCameraMoveListener { recompute(map) }
                    map.addOnCameraIdleListener { recompute(map) }
                    map.uiSettings.setAttributionTintColor(LivedColors.Muted.toArgb())
                    loadedDark = LivedColors.isDark
                    map.setStyle(Style.Builder().fromUri(styleUri(loadedDark))) {
                        mapView.post {
                            fitAll(map)
                            recompute(map)
                        }
                    }
                    mapRef = map
                }
                mapView
            },
        )
        StatusBarFade()

        clusters.forEach { cluster ->
            key(cluster.lead.id) {
                val isSelected = selectedId in cluster.memberIds
                MapPin(
                    cluster = cluster,
                    selected = isSelected,
                    modifier = Modifier
                        .zIndex(if (isSelected) 1f else 0f)
                        .offset {
                            val p = positions[cluster.lead.id] ?: Offset(-10_000f, -10_000f)
                            IntOffset((p.x - pinW / 2f).roundToInt(), (p.y - pinH).roundToInt())
                        },
                ) {
                    val map = mapRef ?: return@MapPin
                    val target = cluster.lead.latLng() ?: return@MapPin
                    selectedId = cluster.lead.id
                    // Glide so the pin lands in the middle of the visible map above the sheet.
                    // A cluster also zooms in so it fans out into its pins.
                    val zoomBy = if (cluster.memberIds.size > 1) 2.5 else 0.0
                    val zoom = (map.cameraPosition.zoom + zoomBy).coerceAtMost(13.0)
                    val scale = Math.pow(2.0, zoom - map.cameraPosition.zoom).toFloat()
                    val h = mapView.height.toFloat()
                    val desiredY = (statusTop + (h - sheetPad)) / 2f
                    val p = map.projection.toScreenLocation(target)
                    val center = map.projection.fromScreenLocation(PointF(p.x, p.y + (h / 2f - desiredY) / scale))
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(center, zoom), if (zoomBy > 0) 650 else 550)
                }
            }
        }

        AnimatedVisibility(
            visible = selected != null,
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(2f),
            enter = slideInVertically(Motion.gentle(IntOffset.VisibilityThreshold)) { it } + fadeIn(),
            exit = slideOutVertically(Motion.gentle(IntOffset.VisibilityThreshold)) { it } + fadeOut(),
        ) {
            lastShown?.let { shown ->
                MemorySheet(
                    item = shown,
                    onClose = { selectedId = null },
                    onOpen = { onOpenItem(shown) },
                )
            }
        }

        if (selected == null && pins.isEmpty()) {
            Text(
                "Lived things with a place show up here.",
                style = LivedType.Hand.copy(fontSize = 22.sp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .paper()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val mapView = remember {
        // TextureView mode so the map fades, slides and scales smoothly with screen transitions.
        MapView(context, MapLibreMapOptions.createFromAttributes(context, null).textureMode(true)).apply { onCreate(null) }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!started) { mapView.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> if (!resumed) { mapView.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> if (resumed) { mapView.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> if (started) { mapView.onStop(); started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
        }
    }
    return mapView
}

@Composable
private fun MapPin(cluster: Cluster, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val lift by animateFloatAsState(if (selected) 1f else 0f, Motion.bouncy(), label = "pin")
    val tilt = remember(cluster.lead.id) { (Math.floorMod(cluster.lead.id.hashCode(), 13) - 6).toFloat() }
    Box(modifier.size(70.dp, 78.dp), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .springClick(haptic = Haptic.Pin, pressedScale = 0.9f, onClickLabel = "Show ${cluster.lead.title}", onClick = onClick)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    val s = 1f + 0.12f * lift
                    scaleX = s
                    scaleY = s
                    translationY = -6.dp.toPx() * lift
                    rotationZ = tilt * (1f - lift)
                },
        ) {
            Column(
                Modifier
                    .paper(RectangleShape, LivedColors.PhotoWhite, 6.dp)
                    .then(if (selected) Modifier.border(2.5.dp, LivedColors.PhotoAccent) else Modifier)
                    .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 1.dp),
            ) {
                ItemPhoto(cluster.lead, Modifier.size(52.dp, 40.dp), shared = false)
                Text(
                    cluster.lead.title,
                    style = LivedType.Hand.copy(fontSize = 13.sp, lineHeight = 15.sp, color = LivedColors.PhotoInk),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(52.dp),
                )
            }
            if (cluster.memberIds.size > 1) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-8).dp)
                        .size(20.dp)
                        .background(LivedColors.Forest, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${cluster.memberIds.size}", style = LivedType.Label.copy(color = LivedColors.Paper, fontSize = 10.sp, letterSpacing = 0.sp))
                }
            }
        }
    }
}

@Composable
private fun MemorySheet(item: Item, onClose: () -> Unit, onOpen: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current
    // The postcard is recorded into this layer as it draws, with a paper margin around it,
    // so sharing turns exactly what you see into an image.
    val postcardLayer = rememberGraphicsLayer()
    val margin = with(LocalDensity.current) { 22.dp.toPx() }
    val captureBackground = LivedColors.Cork
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(18.dp, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), ambientColor = LivedColors.Shadow, spotColor = LivedColors.Shadow)
            .background(LivedColors.Paper, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .navigationBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 10.dp, bottom = 96.dp),
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).background(LivedColors.Rule, RoundedCornerShape(2.dp)))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            RoundButton(R.drawable.ic_back, "Close memory", onClose)
            Spacer(Modifier.weight(1f))
            RoundButton(R.drawable.ic_share, "Share memory") {
                val text = buildString {
                    append("Remember this? ").append(item.title)
                    item.place?.let { append(" — ").append(it.label) }
                    item.livedOn?.let { append(", ").append(Dates.stamp(it)) }
                }
                scope.launch {
                    val uri = runCatching {
                        val bitmap = postcardLayer.toImageBitmap().asAndroidBitmap()
                        withContext(Dispatchers.IO) {
                            val dir = File(context.cacheDir, "share").apply { mkdirs() }
                            val file = File(dir, "lived-postcard.png")
                            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                        }
                    }.getOrNull()
                    val send = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, text)
                    if (uri != null) {
                        send.setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        send.clipData = ClipData.newRawUri(null, uri)
                    } else {
                        send.setType("text/plain")
                    }
                    haptics.perform(Haptic.Confirm)
                    context.startActivity(Intent.createChooser(send, "Share this memory"))
                }
            }
        }
        // Swapping memories slides the postcard across like flicking through a stack.
        AnimatedContent(
            targetState = item,
            contentKey = { it.id },
            transitionSpec = {
                (slideInHorizontally(Motion.gentle(IntOffset.VisibilityThreshold)) { it / 3 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(Motion.gentle(IntOffset.VisibilityThreshold)) { -it / 3 } + fadeOut(tween(120))) using
                    SizeTransform(clip = false)
            },
            label = "memory",
        ) { memory ->
            Column {
                Postcard(
                    memory,
                    Modifier
                        .padding(top = 10.dp)
                        .drawWithContent {
                            if (memory.id == item.id) {
                                val w = (size.width + 2 * margin).toInt()
                                val h = (size.height + 2 * margin).toInt()
                                postcardLayer.record(IntSize(w, h)) {
                                    drawRect(captureBackground)
                                    translate(margin, margin) { this@drawWithContent.drawContent() }
                                }
                            }
                            drawContent()
                        },
                )
                Text(memory.title, style = LivedType.Title, modifier = Modifier.padding(top = 14.dp))
                memory.place?.let { place ->
                    Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_pin), null, tint = LivedColors.Muted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(place.label, style = LivedType.Small.copy(fontSize = 13.sp))
                    }
                }
                if (memory.note.isNotBlank()) {
                    Text(memory.note, style = LivedType.Note, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        Box(
            Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .height(52.dp)
                .springClick(haptic = Haptic.Open, pressedScale = 0.97f, onClickLabel = "Open my page", onClick = onOpen)
                .background(LivedColors.Forest, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("Open my page", style = LivedType.Button.copy(color = LivedColors.Paper))
        }
    }
}

@Composable
private fun RoundButton(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .springClick(onClickLabel = label, onClick = onClick)
            .border(1.dp, LivedColors.Rule, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), label, tint = LivedColors.Ink, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Postcard(item: Item, modifier: Modifier) {
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(134.dp)
                .graphicsLayer { rotationZ = -1f }
                .paper(RectangleShape, LivedColors.PhotoWhite, 6.dp),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .drawBehind {
                        drawLine(LivedColors.PhotoRule, Offset(size.width, 12.dp.toPx()), Offset(size.width, size.height - 12.dp.toPx()), 1.dp.toPx())
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .graphicsLayer { rotationZ = -4f }
                        .paper(RectangleShape, LivedColors.PhotoWhite, 4.dp)
                        .padding(5.dp),
                ) {
                    ItemPhoto(item, Modifier.size(124.dp, 92.dp))
                }
            }
            Column(
                Modifier.width(148.dp).fillMaxHeight().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(
                    Modifier
                        .align(Alignment.End)
                        .size(36.dp, 40.dp)
                        .drawBehind {
                            drawRect(
                                LivedColors.Muted,
                                style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_globe), null, tint = LivedColors.PhotoAccent, modifier = Modifier.size(20.dp))
                }
                listOf("Remember this?", "You were here", item.livedOn?.let(Dates::stamp).orEmpty()).forEach { line ->
                    Text(
                        line,
                        style = LivedType.Hand.copy(fontSize = 17.sp, lineHeight = 19.sp, color = LivedColors.PhotoInk),
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawLine(LivedColors.PhotoRule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                            },
                    )
                }
            }
        }
        Tape(Modifier.align(Alignment.TopStart).offset(x = (-12).dp, y = 8.dp), width = 46.dp, rotation = -40f)
        Tape(Modifier.align(Alignment.BottomEnd).offset(x = 12.dp, y = (-10).dp), width = 46.dp, rotation = -40f)
    }
}

private fun styleUri(dark: Boolean) = if (dark) "asset://map_style_dark.json" else "asset://map_style.json"
