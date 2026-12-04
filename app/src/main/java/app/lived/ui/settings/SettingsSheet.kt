@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package app.lived.ui.settings

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lived.BuildConfigInfo
import app.lived.LivedViewModel
import app.lived.R
import app.lived.system.Updates
import app.lived.haptics.Haptic
import app.lived.haptics.LocalHaptics
import app.lived.system.Reminders
import app.lived.ui.components.springClick
import app.lived.ui.theme.Fraunces
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/** Settings: feel, look, reminders and your data. */
@Composable
fun SettingsSheet(vm: LivedViewModel, onDismiss: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            val ok = vm.exportTo(uri)
            haptics.perform(if (ok) Haptic.Confirm else Haptic.Reject)
            status = if (ok) "Backup saved. Keep it somewhere safe." else "Couldn’t save the backup."
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val ok = vm.importFrom(uri)
            haptics.perform(if (ok) Haptic.Stamp else Haptic.Reject)
            status = if (ok) "Restored. Welcome back." else "That file isn’t a Lived backup."
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setReminders(granted)
        haptics.perform(if (granted) Haptic.Confirm else Haptic.Reject)
        if (!granted) status = "Notifications are off for Lived. You can allow them in system settings."
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LivedColors.Paper,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text("Settings", style = LivedType.Title)

            // Feel
            Section("Feel")
            SwitchRow("Haptics", "Feel stamps, ticks, shuffles and pins", data.hapticsEnabled) {
                vm.setHaptics(it)
                haptics.perform(Haptic.Toggle, force = true)
            }
            AnimatedVisibility(
                visible = data.hapticsEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                HapticsLab(data.hapticStrength, rich = haptics.rich, onStrength = vm::setHapticStrength)
            }

            // Look
            Section("Look")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance", style = LivedType.Body.copy(fontSize = 15.sp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Day", "dark" to "Night").forEach { (mode, label) ->
                        Chip(label, data.themeMode == mode) {
                            if (data.themeMode != mode) {
                                vm.setThemeMode(mode)
                                haptics.perform(Haptic.Toggle)
                            }
                        }
                    }
                }
            }

            // Remember
            Section("Remember")
            SwitchRow(
                "On this day",
                "A note when something you lived happened on this day in an earlier year",
                data.remindersEnabled,
            ) { on ->
                haptics.perform(Haptic.Toggle)
                when {
                    !on -> vm.setReminders(false)
                    Reminders.canNotify(context) -> vm.setReminders(true)
                    else -> notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (data.remindersEnabled) {
                Text(
                    "Preview one now",
                    style = LivedType.Small.copy(color = LivedColors.Forest, fontSize = 13.sp),
                    modifier = Modifier.springClick(haptic = Haptic.Tap, onClickLabel = "Preview an anniversary notification") {
                        val any = data.items.filter { it.lived }.maxByOrNull { it.livedOn ?: 0 }
                        if (any == null || !Reminders.preview(context, any)) {
                            status = "Live something first, then try again."
                        }
                    },
                )
            }

            // Updates
            Section("Updates")
            var updatesOn by remember { mutableStateOf(Updates.enabled(context)) }
            var updateStatus by remember { mutableStateOf<String?>(null) }
            SwitchRow(
                "Check for updates",
                "Lived asks GitHub for a newer version at most twice a day, and offers to install it. Nothing about you is sent.",
                updatesOn,
            ) {
                updatesOn = it
                Updates.setEnabled(context, it)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Action(R.drawable.ic_download, "Check now") {
                    updateStatus = "Checking…"
                    scope.launch {
                        when (vm.checkForUpdatesNow()) {
                            LivedViewModel.CheckResult.Found -> {
                                updateStatus = null
                                onDismiss()
                            }
                            LivedViewModel.CheckResult.UpToDate -> {
                                haptics.perform(Haptic.Confirm)
                                updateStatus = "You have the latest version."
                            }
                            LivedViewModel.CheckResult.Offline -> {
                                haptics.perform(Haptic.Reject)
                                updateStatus = "Couldn't reach GitHub. Try again later."
                            }
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                AnimatedContent(updateStatus, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "updateStatus") { text ->
                    if (text != null) Text(text, style = LivedType.Hand.copy(fontSize = 18.sp, color = LivedColors.Forest))
                }
            }

            // Help
            Section("Help")
            Action(R.drawable.ic_notebook, "How Lived works") {
                vm.replayTour.value = true
                onDismiss()
            }

            // Your data
            Section("Your data")
            Text(
                "Your lists and photos live only on this phone. Android backs them up to your Google account if backup is on. You can also save a backup file yourself.",
                style = LivedType.Small.copy(fontSize = 13.sp, lineHeight = 18.sp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Action(R.drawable.ic_download, "Save backup") {
                    exporter.launch("lived-backup-${LocalDate.now()}.zip")
                }
                Action(R.drawable.ic_upload, "Restore") { confirmRestore = true }
            }
            AnimatedContent(
                targetState = status,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "status",
            ) { text ->
                if (text != null) Text(text, style = LivedType.Hand.copy(fontSize = 19.sp, color = LivedColors.Forest))
            }

            HorizontalDivider(color = LivedColors.Rule)
            Text(
                "Lived · version ${BuildConfigInfo.versionName(context)}",
                style = LivedType.Small.copy(fontFamily = Fraunces, color = LivedColors.Muted),
            )
            Text(
                "System haptic intensity",
                style = LivedType.Small.copy(color = LivedColors.Forest),
                modifier = Modifier.springClick(haptic = Haptic.Tap, onClickLabel = "Open system vibration settings") {
                    runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                },
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false },
            containerColor = LivedColors.Paper,
            title = { Text("Restore a backup?", style = LivedType.Title) },
            text = {
                Text(
                    "Everything in Lived now will be replaced by what's in the backup file. This can't be undone, so save a backup first if you want to keep today's lists.",
                    style = LivedType.Body.copy(fontSize = 15.sp, lineHeight = 21.sp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = false
                    importer.launch(arrayOf("application/zip", "application/octet-stream"))
                }) { Text("Choose file", style = LivedType.Button.copy(color = LivedColors.Danger)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestore = false }) { Text("Cancel", style = LivedType.Button.copy(color = LivedColors.Ink)) }
            },
        )
    }
}

/** Play every haptic the app uses, and scale them all to taste. */
@Composable
private fun HapticsLab(strength: Float, rich: Boolean, onStrength: (Float) -> Unit) {
    val haptics = LocalHaptics.current
    var local by remember(strength) { mutableFloatStateOf(strength) }
    var lastStep by remember { mutableStateOf((strength * 10).roundToInt()) }
    Column(
        Modifier
            .fillMaxWidth()
            .border(1.dp, LivedColors.Rule, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            if (rich) "Your phone plays the full set of rich haptics." else "Your phone uses simpler system haptics, so strength may not change much.",
            style = LivedType.Small.copy(fontSize = 12.sp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Strength", style = LivedType.Body, modifier = Modifier.width(72.dp))
            Slider(
                value = local,
                onValueChange = { v ->
                    local = v
                    val step = (v * 10).roundToInt()
                    if (step != lastStep) {
                        lastStep = step
                        haptics.perform(Haptic.Tick, force = true)
                    }
                },
                onValueChangeFinished = {
                    onStrength(local)
                    haptics.perform(Haptic.Stamp, force = true)
                },
                valueRange = 0.5f..1.5f,
                colors = SliderDefaults.colors(thumbColor = LivedColors.Forest, activeTrackColor = LivedColors.Forest, inactiveTrackColor = LivedColors.Rule),
                modifier = Modifier
                    .weight(1f)
                    .semantics { stateDescription = "${(local * 100).roundToInt()} percent" },
            )
        }
        Text("Tap to feel each one", style = LivedType.Label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                Haptic.Stamp to "Stamp", Haptic.Unstamp to "Unstamp", Haptic.Tap to "Tap",
                Haptic.Toggle to "Toggle", Haptic.Shuffle to "Shuffle", Haptic.Heart to "Heart",
                Haptic.Pin to "Pin", Haptic.Open to "Open", Haptic.Confirm to "Save",
                Haptic.Reject to "Delete", Haptic.Tick to "Tick", Haptic.LongPress to "Hold",
            ).forEach { (kind, label) ->
                Text(
                    label,
                    style = LivedType.Body.copy(color = LivedColors.Forest),
                    modifier = Modifier
                        .springClick(haptic = null, pressedScale = 0.9f, onClickLabel = "Feel $label") { haptics.perform(kind, force = true) }
                        .border(1.dp, LivedColors.Forest.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title.uppercase(), style = LivedType.Label, modifier = Modifier.padding(top = 4.dp))
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = LivedType.Body.copy(fontSize = 15.sp))
            Text(subtitle, style = LivedType.Small)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = LivedColors.Forest, checkedThumbColor = LivedColors.Paper),
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = LivedColors.Forest,
            selectedLabelColor = LivedColors.Paper,
        ),
    )
}

@Composable
private fun Action(icon: Int, text: String, onClick: () -> Unit) {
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
