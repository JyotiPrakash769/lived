package app.lived.ui.notebook

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lived.R
import app.lived.data.Dates
import app.lived.data.Item
import app.lived.data.LivedData
import app.lived.data.Sections
import app.lived.haptics.Haptic
import app.lived.ui.components.Snapshot
import app.lived.ui.components.springClick
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType

/** Search every list at once: titles, notes and places. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchSheet(data: LivedData, onDismiss: () -> Unit, onOpen: (Item) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, data) { Sections.search(data, query) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = LivedColors.Paper,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search every list", style = LivedType.Hand.copy(color = LivedColors.Muted)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, tint = LivedColors.Muted, modifier = Modifier.size(20.dp)) },
                textStyle = LivedType.Hand,
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LivedColors.Forest,
                    unfocusedBorderColor = LivedColors.Rule,
                    cursorColor = LivedColors.Forest,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            when {
                query.isBlank() -> Hint("Try a place, a word from a note, or part of a title.")
                results.isEmpty() -> Hint("Nothing yet. Maybe it's one to add?")
                else -> LazyColumn(Modifier.heightIn(max = 480.dp)) {
                    items(results, key = { it.id }) { item ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .springClick(haptic = Haptic.Open, pressedScale = 0.98f, onClickLabel = "Open ${item.title}") { onOpen(item) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Snapshot(item, DpSize(52.dp, 38.dp), caption = null)
                            Column(Modifier.weight(1f)) {
                                Text(item.title, style = LivedType.Hand.copy(fontSize = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(
                                        data.notebook(item.notebookId)?.title,
                                        item.livedOn?.let { "lived ${Dates.short(it).lowercase()}" },
                                        item.place?.name,
                                    ).joinToString(" · "),
                                    style = LivedType.Small,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = 24.dp))
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = LivedType.Note, modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp))
}
