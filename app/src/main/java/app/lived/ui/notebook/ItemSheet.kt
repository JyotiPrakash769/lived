@file:OptIn(ExperimentalMaterial3Api::class)

package app.lived.ui.notebook

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import android.media.ExifInterface
import androidx.compose.material3.DatePicker
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lived.LivedViewModel
import app.lived.R
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.data.Place
import app.lived.haptics.Haptic
import app.lived.haptics.LocalHaptics
import app.lived.ui.components.ItemPhoto
import app.lived.ui.components.LivedCheckbox
import app.lived.ui.components.Tape
import app.lived.ui.components.paper
import app.lived.ui.components.springClick
import app.lived.ui.motion.Motion
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import kotlinx.coroutines.launch

private const val DAY_MS = 86_400_000L

/** Add or edit one thing: title, lived date, photo, place, a line to remember it by. */
@Composable
fun ItemSheet(vm: LivedViewModel, initial: Item, isNew: Boolean, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current

    var title by remember { mutableStateOf(initial.title) }
    var note by remember { mutableStateOf(initial.note) }
    var livedOn by remember { mutableStateOf(initial.livedOn) }
    var photo by remember { mutableStateOf(initial.photo) }
    var place by remember { mutableStateOf(initial.place) }
    var placeQuery by remember { mutableStateOf(initial.place?.label.orEmpty()) }
    var finding by remember { mutableStateOf(false) }
    var placeMissing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }

    val context = LocalContext.current

    // A photo's GPS tag fills in the place, unless you've already typed one.
    fun placeFromPhoto(path: String) {
        if (place != null || placeQuery.isNotBlank()) return
        scope.launch {
            val latLong = withContext(Dispatchers.IO) {
                runCatching {
                    val out = FloatArray(2)
                    if (ExifInterface(path).getLatLong(out)) doubleArrayOf(out[0].toDouble(), out[1].toDouble()) else null
                }.getOrNull()
            } ?: return@launch
            vm.placeAt(latLong[0], latLong[1])?.let { found ->
                if (place == null && placeQuery.isBlank()) {
                    place = found
                    placeQuery = found.label
                    haptics.perform(Haptic.Pin)
                }
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            vm.importPhoto(uri)?.let {
                photo = it
                haptics.perform(Haptic.Confirm)
                placeFromPhoto(it)
            }
        }
    }

    // The camera writes straight into private storage through our FileProvider.
    var pendingShot by remember { mutableStateOf<java.io.File?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val file = pendingShot
        pendingShot = null
        if (saved && file != null && file.length() > 0) {
            photo = file.absolutePath
            haptics.perform(Haptic.Confirm)
            placeFromPhoto(file.absolutePath)
        } else {
            file?.delete()
        }
    }
    fun takePhoto() {
        val file = vm.newPhotoFile()
        pendingShot = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        runCatching { camera.launch(uri) }.onFailure { pendingShot = null; haptics.perform(Haptic.Reject) }
    }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    fun findPlace(then: (Place?) -> Unit = {}) {
        if (placeQuery.isBlank()) { place = null; then(null); return }
        scope.launch {
            finding = true
            val found = vm.geocode(placeQuery)
            finding = false
            if (found != null) {
                place = found
                placeQuery = found.label
                placeMissing = false
                haptics.perform(Haptic.Pin)
            } else {
                placeMissing = true
                haptics.perform(Haptic.Reject)
            }
            then(found)
        }
    }

    fun save() {
        if (title.isBlank()) { haptics.perform(Haptic.Reject); return }
        fun commit(p: Place?) {
            vm.saveItem(initial.copy(title = title.trim(), note = note.trim(), livedOn = livedOn, photo = photo, place = p))
            haptics.perform(Haptic.Confirm)
            close()
        }
        val needsLookup = place == null && placeQuery.isNotBlank()
        if (needsLookup) findPlace { commit(it) } else commit(if (placeQuery.isBlank()) null else place)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LivedColors.Paper,
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 4.dp).background(LivedColors.Rule, RoundedCornerShape(2.dp)))
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(if (isNew) "NEW" else "EDIT", style = LivedType.Label)
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                textStyle = LivedType.HandBold.copy(fontSize = 30.sp, lineHeight = 32.sp),
                cursorBrush = SolidColor(LivedColors.Forest),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box {
                        if (title.isEmpty()) Text("What do you want to do?", style = LivedType.Hand.copy(fontSize = 30.sp, color = LivedColors.Muted))
                        inner()
                    }
                },
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                LivedCheckbox(
                    checked = livedOn != null,
                    onToggle = {
                        if (livedOn == null) {
                            livedOn = Dates.today(); haptics.perform(Haptic.Stamp)
                        } else {
                            livedOn = null; haptics.perform(Haptic.Unstamp)
                        }
                    },
                    label = "Lived it",
                )
                Text(if (livedOn != null) "Lived it" else "Not yet", style = LivedType.Body.copy(fontSize = 15.sp))
                Spacer(Modifier.weight(1f))
                AnimatedVisibility(livedOn != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        livedOn?.let(Dates::stamp).orEmpty(),
                        style = LivedType.Body.copy(color = LivedColors.Forest),
                        modifier = Modifier
                            .springClick(haptic = Haptic.Tap, onClickLabel = "Change date") { pickDate = true }
                            .border(1.5.dp, LivedColors.Forest, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            val preview = initial.copy(photo = photo)
            AnimatedVisibility(
                visible = photo != null || initial.scene != null,
                enter = fadeIn() + expandVertically(Motion.gentle()),
                exit = fadeOut() + shrinkVertically(Motion.gentle()),
            ) {
                Box(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer { rotationZ = -1.2f }
                            .paper(RectangleShape, LivedColors.PhotoWhite, 6.dp)
                            .padding(8.dp),
                    ) {
                        ItemPhoto(preview, Modifier.fillMaxWidth().height(200.dp), shared = false)
                    }
                    Tape(Modifier.align(Alignment.TopCenter).padding(top = 0.dp), width = 60.dp, rotation = -3f)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetAction(icon = R.drawable.ic_camera, text = "Take a photo") { takePhoto() }
                SheetAction(
                    icon = R.drawable.ic_photo,
                    text = if (photo != null) "Choose another" else "Choose photo",
                ) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .border(1.dp, LivedColors.Rule, RoundedCornerShape(12.dp))
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_pin), null, tint = LivedColors.Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = placeQuery,
                        onValueChange = { placeQuery = it; place = null; placeMissing = false },
                        singleLine = true,
                        textStyle = LivedType.Body.copy(fontSize = 15.sp),
                        cursorBrush = SolidColor(LivedColors.Forest),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, capitalization = KeyboardCapitalization.Words),
                        keyboardActions = KeyboardActions(onSearch = { findPlace() }),
                        modifier = Modifier.weight(1f).padding(vertical = 14.dp),
                        decorationBox = { inner ->
                            Box {
                                if (placeQuery.isEmpty()) Text("Where? A city or a place", style = LivedType.Body.copy(fontSize = 15.sp, color = LivedColors.Muted))
                                inner()
                            }
                        },
                    )
                    Box(
                        Modifier.size(48.dp).springClick(haptic = null, onClickLabel = "Find place") { findPlace() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (finding) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = LivedColors.Forest, strokeWidth = 2.dp)
                        } else {
                            Icon(painterResource(R.drawable.ic_search), "Find place", tint = LivedColors.Forest, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                when {
                    place != null -> Text("Pinned on your map", style = LivedType.Small.copy(color = LivedColors.Forest))
                    placeMissing -> Text("Couldn’t find that place. Try a city name.", style = LivedType.Small)
                }
            }

            BasicTextField(
                value = note,
                onValueChange = { note = it },
                textStyle = LivedType.Note.copy(fontSize = 16.sp, lineHeight = 22.sp),
                cursorBrush = SolidColor(LivedColors.Forest),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .border(1.dp, LivedColors.Rule, RoundedCornerShape(12.dp))
                    .padding(14.dp),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize()) {
                        if (note.isEmpty()) Text("A line to remember it by…", style = LivedType.Note.copy(fontSize = 16.sp, color = LivedColors.Muted))
                        inner()
                    }
                },
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                if (!isNew) {
                    Text(
                        if (confirmDelete) "Tap again to delete" else "Delete",
                        style = LivedType.Body.copy(fontSize = 15.sp, color = LivedColors.Danger),
                        modifier = Modifier
                            .springClick(haptic = null, onClickLabel = "Delete") {
                                if (!confirmDelete) {
                                    confirmDelete = true
                                    haptics.perform(Haptic.LongPress)
                                } else {
                                    haptics.perform(Haptic.Reject)
                                    vm.deleteItem(initial.id)
                                    close()
                                }
                            }
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .height(52.dp)
                        .springClick(haptic = null, onClickLabel = "Save") { save() }
                        .background(if (title.isBlank()) LivedColors.Rule else LivedColors.Forest, CircleShape)
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (isNew) "Add to list" else "Save", style = LivedType.Button.copy(color = LivedColors.Paper))
                }
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (livedOn ?: Dates.today()) * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { livedOn = it / DAY_MS }
                    pickDate = false
                    haptics.perform(Haptic.Toggle)
                }) { Text("Set date", color = LivedColors.Forest) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel", color = LivedColors.Muted) } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun SheetAction(icon: Int, text: String, onClick: () -> Unit) {
    Row(
        Modifier
            .springClick(onClickLabel = text, onClick = onClick)
            .border(1.dp, LivedColors.Forest, CircleShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = LivedColors.Forest, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = LivedType.Body.copy(color = LivedColors.Forest, fontSize = 14.sp))
    }
}

@Suppress("unused")
private val UnusedStyle = TextStyle.Default
