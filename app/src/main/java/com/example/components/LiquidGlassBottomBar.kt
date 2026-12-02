package com.example.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalLivoraColors

data class GlassNavBarItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun LiquidGlassScrollableBottomBar(
    items: List<GlassNavBarItem>,
    modifier: Modifier = Modifier
) {
    val glass = LocalLivoraColors.current
    val listState = rememberLazyListState()
    val selectedIndex = items.indexOfFirst { it.selected }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            runCatching {
                listState.animateScrollToItem(index = selectedIndex)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("liquid_glass_scroll_bottom_bar")
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            elevated = true
        ) {
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(items, key = { _, item -> item.id }) { _, item ->
                    LiquidGlassBarButton(item = item, glass = glass)
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBarButton(
    item: GlassNavBarItem,
    glass: com.example.ui.theme.LivoraGlassColors
) {
    val pillShape = RoundedCornerShape(22.dp)
    val bgColor by animateColorAsState(
        targetValue = if (item.selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = if (glass.isDark) 0.20f else 0.14f)
        } else {
            Color.Transparent
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_nav_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (item.selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            glass.mutedText
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glass_nav_pill_fg"
    )
    val borderStroke = if (item.selected) {
        BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(glass.glassHighlight, glass.glassBorder)
            )
        )
    } else {
        BorderStroke(1.dp, Color.Transparent)
    }

    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(pillShape)
            .clickable(onClick = item.onClick)
            .testTag(item.testTag),
        shape = pillShape,
        color = bgColor,
        border = borderStroke
    ) {
        Row(
            modifier = Modifier
                .background(Color.Transparent)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (item.selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
