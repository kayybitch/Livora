package com.example.presentation.developer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.components.LiquidGlassSurface
import com.example.config.TechStackItem
import com.example.config.TimelineMilestone
import com.example.config.WhyBuiltItem
import com.example.ui.theme.LocalLivoraColors
import kotlinx.coroutines.delay

@Composable
fun SectionEyebrowHeader(
    eyebrow: String,
    title: String
) {
    val glass = LocalLivoraColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = eyebrow.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = glass.silverAccent
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun WhyBuiltCard(item: WhyBuiltItem) {
    val glass = LocalLivoraColors.current
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.glassFillElevated)
                    .border(1.dp, glass.glassBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.number,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = glass.silverAccent
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.mutedText
                )
            }
        }
    }
}

@Composable
fun EngineeringStackGrid(items: List<TechStackItem>) {
    val rows = remember(items) { items.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { tech ->
                    TechStackCard(
                        item = tech,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TechStackCard(
    item: TechStackItem,
    modifier: Modifier = Modifier
) {
    val glass = LocalLivoraColors.current
    val icon = remember(item.name) { iconForTech(item.name) }
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(glass.glassFillElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = glass.silverAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FeaturesGrid(features: List<String>) {
    val rows = remember(features) { features.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { feature ->
                    FeatureGridCard(
                        label = feature,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FeatureGridCard(
    label: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalLivoraColors.current
    val icon = remember(label) { iconForFeature(label) }
    LiquidGlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.silverAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun AnimatedTimelineRow(
    milestone: TimelineMilestone,
    index: Int,
    isLast: Boolean
) {
    val glass = LocalLivoraColors.current
    var visible by remember(milestone.step) { mutableStateOf(false) }

    LaunchedEffect(milestone.step) {
        delay((index * 70L).coerceAtMost(280L))
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(340)) + slideInVertically(tween(340)) { it / 4 }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Vertical Timeline Track
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxHeight()
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(glass.glassFillElevated)
                        .border(1.dp, glass.silverAccent.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = milestone.step,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = glass.silverAccent
                    )
                }
                if (!isLast) {
                    Box(
                        modifier = Modifier
                            .width(1.5.dp)
                            .weight(1f)
                            .padding(vertical = 4.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        glass.silverAccent.copy(alpha = 0.5f),
                                        glass.glassBorder.copy(alpha = 0.2f)
                                    )
                                )
                            )
                    )
                }
            }

            // Milestone Card
            LiquidGlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = if (isLast) 0.dp else 12.dp),
                shape = RoundedCornerShape(18.dp),
                elevated = isLast
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${milestone.step} — ${milestone.title}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = milestone.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.mutedText
                    )
                }
            }
        }
    }
}

private fun iconForTech(name: String): ImageVector = when {
    name.contains("Kotlin", true) -> Icons.Rounded.Code
    name.contains("Compose", true) -> Icons.Rounded.Layers
    name.contains("Material", true) -> Icons.Rounded.Palette
    name.contains("Media3", true) -> Icons.Rounded.PlayCircleOutline
    name.contains("ExoPlayer", true) -> Icons.Rounded.GraphicEq
    name.contains("Room", true) -> Icons.Rounded.Storage
    name.contains("DataStore", true) -> Icons.Rounded.Bookmark
    name.contains("Retrofit", true) -> Icons.Rounded.CloudSync
    name.contains("Coroutines", true) -> Icons.Rounded.Memory
    name.contains("AudioEffect", true) -> Icons.Rounded.Equalizer
    name.contains("Liquid Glass", true) -> Icons.Rounded.AutoAwesome
    else -> Icons.Rounded.Explore
}

private fun iconForFeature(label: String): ImageVector = when {
    label.contains("Offline", true) -> Icons.Rounded.OfflineBolt
    label.contains("MediaSession", true) -> Icons.Rounded.Headphones
    label.contains("Liquid Glass", true) -> Icons.Rounded.AutoAwesome
    label.contains("Equalizer", true) -> Icons.Rounded.Tune
    label.contains("Bass", true) -> Icons.Rounded.Speaker
    label.contains("Virtualizer", true) -> Icons.Rounded.SpatialAudioOff
    label.contains("Playlist", true) -> Icons.Rounded.PlaylistPlay
    label.contains("Favorite", true) -> Icons.Rounded.FavoriteBorder
    label.contains("Lyrics", true) -> Icons.Rounded.Lyrics
    label.contains("Discovery", true) -> Icons.Rounded.LibraryMusic
    label.contains("Artwork", true) -> Icons.Rounded.Album
    else -> Icons.Rounded.Waves
}
