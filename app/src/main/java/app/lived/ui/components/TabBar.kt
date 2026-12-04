package app.lived.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lived.R
import app.lived.haptics.Haptic
import app.lived.ui.theme.LivedColors
import app.lived.ui.theme.LivedType

private data class TabSpec(val label: String, val icon: Int)

private val Tabs = listOf(
    TabSpec("Board", R.drawable.ic_board),
    TabSpec("Notebook", R.drawable.ic_notebook),
    TabSpec("Map", R.drawable.ic_map),
)

/**
 * Floating paper pill. The green indicator glides between tabs on a slightly springy curve;
 * its position is read in the layout phase only, so the glide never recomposes the bar.
 */
@Composable
fun FloatingTabBar(selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .fillMaxWidth()
            .height(64.dp)
            .paper(CircleShape, elevation = 14.dp)
            .padding(6.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabWidth = maxWidth / Tabs.size
            val x by animateDpAsState(
                targetValue = tabWidth * selected,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = 480f),
                label = "indicator",
            )
            Box(
                Modifier
                    .offset { IntOffset(x.roundToPx(), 0) }
                    .width(tabWidth)
                    .fillMaxHeight()
                    .background(LivedColors.Forest, CircleShape),
            )
            Row(Modifier.fillMaxSize().selectableGroup(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Tabs.forEachIndexed { index, tab ->
                    val isSelected = index == selected
                    val color by animateColorAsState(
                        if (isSelected) LivedColors.Paper else LivedColors.Forest,
                        spring(stiffness = 700f), label = "tabColor",
                    )
                    val iconScale by animateFloatAsState(
                        if (isSelected) 1f else 0.9f,
                        spring(dampingRatio = 0.45f, stiffness = 600f), label = "tabIcon",
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics { this.selected = isSelected }
                            .springClick(role = Role.Tab, haptic = if (isSelected) null else Haptic.Toggle, onClickLabel = tab.label) {
                                onSelect(index)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            painterResource(tab.icon),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                        )
                        Text(tab.label, style = LivedType.Label.copy(color = color, fontSize = 11.sp, letterSpacing = 0.sp))
                    }
                }
            }
        }
    }
}
