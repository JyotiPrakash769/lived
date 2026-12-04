@file:OptIn(ExperimentalMaterial3Api::class)

package app.lived.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lived.LivedViewModel
import app.lived.LivedViewModel.Update
import app.lived.haptics.Haptic
import app.lived.haptics.LocalHaptics
import app.lived.system.Updates
import app.lived.ui.components.springClick
import app.lived.ui.motion.Motion
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType

/** "A new Lived is here": what's new, and one tap to download, check and install it. */
@Composable
fun UpdateSheet(vm: LivedViewModel, update: Update) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val release = update.release
    LaunchedEffect(update is Update.Failed) { if (update is Update.Failed) haptics.perform(Haptic.Reject) }

    ModalBottomSheet(
        onDismissRequest = { vm.laterUpdate() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LivedColors.Paper,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("UPDATE", style = LivedType.Label)
            Text("Lived ${release.version} is here", style = LivedType.Title)
            if (release.notes.isNotBlank()) {
                Text(
                    release.notes,
                    style = LivedType.Body.copy(fontSize = 14.sp, lineHeight = 20.sp, color = LivedColors.Muted),
                    modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                )
            }
            AnimatedContent(
                targetState = update,
                contentKey = { it::class },
                transitionSpec = { fadeIn(Motion.gentle()) togetherWith fadeOut(Motion.gentle()) },
                label = "update",
            ) { state ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (state) {
                        is Update.Available -> {
                            Primary("Update now${if (release.size > 0) " · ${"%.0f".format(release.size / 1_048_576f)} MB" else ""}") {
                                haptics.perform(Haptic.Confirm)
                                vm.startUpdate()
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Secondary("Later") { vm.laterUpdate() }
                                Secondary("Skip this version") { vm.skipUpdate() }
                            }
                            Text(
                                "Your lists and photos stay as they are.",
                                style = LivedType.Small.copy(fontSize = 13.sp),
                            )
                        }
                        is Update.Downloading -> {
                            ProgressLine((update as? Update.Downloading)?.progress ?: state.progress)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Downloading… ${(((update as? Update.Downloading)?.progress ?: state.progress) * 100).toInt()}%",
                                    style = LivedType.Body.copy(fontSize = 14.sp),
                                    modifier = Modifier.weight(1f),
                                )
                                Secondary("Cancel") { vm.laterUpdate() }
                            }
                        }
                        is Update.NeedsPermission -> {
                            Text(
                                "Android asks once before Lived can install its own updates. Allow it, then come back here.",
                                style = LivedType.Body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            )
                            Primary("Allow updates") { context.startActivity(Updates.allowInstallsIntent(context)) }
                            Secondary("Later") { vm.laterUpdate() }
                        }
                        is Update.Installing -> {
                            ProgressLine(1f)
                            Text("Checked and ready. Confirm in Android’s prompt to finish.", style = LivedType.Body.copy(fontSize = 14.sp))
                        }
                        is Update.Failed -> {
                            Text(state.message, style = LivedType.Body.copy(fontSize = 14.sp, color = LivedColors.Danger))
                            Primary("Try again") { vm.startUpdate() }
                            Secondary("Later") { vm.laterUpdate() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Primary(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .springClick(haptic = null, onClickLabel = text, onClick = onClick)
            .background(LivedColors.Forest, CircleShape)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = LivedType.Button.copy(color = LivedColors.Paper))
    }
}

@Composable
private fun Secondary(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = LivedType.Button.copy(color = LivedColors.Forest, fontSize = 14.sp),
        modifier = Modifier
            .springClick(onClickLabel = text, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    )
}

/** A thin ink line that fills smoothly as bytes arrive. */
@Composable
private fun ProgressLine(progress: Float) {
    val shown by animateFloatAsState(progress, Motion.gentle(), label = "progress")
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(LivedColors.Rule)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }
            .drawBehind {
                drawRoundRect(
                    LivedColors.Forest,
                    size = size.copy(width = size.width * shown),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                )
            },
    )
}
