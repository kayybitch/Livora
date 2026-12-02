package com.example.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalLivoraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicySheet(
    onDismiss: () -> Unit
) {
    val glass = LocalLivoraColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("privacy_policy_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = glass.silverAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Privacy & App Terms", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            PolicySection(
                title = "1. No Account & Zero Personal Tracking",
                body = "LIVORA works 100% free without requiring login or sign-up. Your display name, listening tagline, theme choice, audio equalizer presets, playlists, favorites, and history stay strictly on your device inside Room SQLite and DataStore."
            )
            PolicySection(
                title = "2. Streaming & Metadata Requests",
                body = "When you browse trending streams, search music, or load synchronized lyrics, LIVORA connects directly to public APIs (Audius, LRCLIB) or your configured discovery provider. No personal identifiers or device tracking tokens are attached."
            )
            PolicySection(
                title = "3. YouTube Content Compliance",
                body = "YouTube Music discovery results are displayed for metadata exploration and played exclusively through the official foreground YouTube embedded player or official YouTube Music app. Background audio extraction is never performed."
            )
            PolicySection(
                title = "4. Media Cache & Contact",
                body = "Temporary audio stream cache is stored locally up to 250 MB and can be cleared anytime from Profile -> Storage & History. For questions or feedback, contact ${stringResource(R.string.developer_email)}."
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun PolicySection(title: String, body: String) {
    val glass = LocalLivoraColors.current
    LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall, color = glass.mutedText)
        }
    }
}
