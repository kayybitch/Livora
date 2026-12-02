package com.example.presentation.developer

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.components.LiquidGlassSurface
import com.example.config.DeveloperConfig
import com.example.ui.theme.LocalLivoraColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutProjectSheet(
    onDismiss: () -> Unit
) {
    val glass = LocalLivoraColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("about_project_sheet")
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
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = glass.silverAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("About LIVORA Project", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            SheetSectionCard(
                title = "${DeveloperConfig.APP_NAME} · v${DeveloperConfig.APP_VERSION}",
                body = "\"${DeveloperConfig.APP_TAGLINE}\" — Built as a calm, modern, emotion-driven Android music player inspired by fluid Liquid Glass surfaces and studio-grade audio engineering."
            )
            SheetSectionCard(
                title = "Core Architecture",
                body = "Written 100% in Kotlin with Jetpack Compose Material 3, MVVM state management, Room database for playlists and favorites, DataStore preferences, and Android Media3 ExoPlayer with a 250 MB SimpleCache."
            )
            SheetSectionCard(
                title = "Audio & Discovery Design",
                body = "Combines hardware-accelerated 5-band Equalizer, Bass Boost, and 3D Virtualizer DSP with synchronized LRCLIB lyrics, audiophile streaming, and compliant YouTube Music metadata discovery."
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndConditionsSheet(
    onDismiss: () -> Unit
) {
    val glass = LocalLivoraColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("terms_conditions_sheet")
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
                        imageVector = Icons.Rounded.Gavel,
                        contentDescription = null,
                        tint = glass.silverAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Terms & Conditions", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            SheetSectionCard(
                title = "1. Personal & Non-Commercial Use",
                body = "LIVORA is provided free of charge with no login required. You are responsible for ensuring that audio files and streams played through the application respect applicable copyright and licensing terms."
            )
            SheetSectionCard(
                title = "2. Experimental Discovery Metadata",
                body = "Music discovery features rely on third-party metadata endpoints that can be enabled or disabled anytime in Profile Settings. LIVORA never extracts, separates, or downloads background audio from YouTube."
            )
            SheetSectionCard(
                title = "3. Device Audio Effects",
                body = "Equalizer, Bass Boost, and 3D Virtualizer availability depends on your device hardware DSP support. Adjust volume responsibly to protect your hearing."
            )
            SheetSectionCard(
                title = "4. Contact & Updates",
                body = "For support, feedback, or copyright inquiries, contact ${stringResource(R.string.developer_email)}."
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenSourceLicensesSheet(
    onDismiss: () -> Unit
) {
    val glass = LocalLivoraColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("open_source_licenses_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = glass.silverAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Source Licenses", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            Text(
                text = "LIVORA gratefully builds upon these open-source libraries:",
                style = MaterialTheme.typography.bodySmall,
                color = glass.mutedText
            )

            DeveloperConfig.openSourceLicenses.forEach { entry ->
                LiquidGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(entry.library, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${entry.author} · ${entry.license}",
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.mutedText
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubConfigSheet(
    developerEmail: String,
    onDismiss: () -> Unit
) {
    val glass = LocalLivoraColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("github_config_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = glass.silverAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GitHub Repository", style = MaterialTheme.typography.headlineSmall)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }

            SheetSectionCard(
                title = "Not Configured Yet",
                body = "No GitHub repository URL has been configured in DeveloperConfig yet. Set developer_github_url in strings.xml to link your live repository directly from this button."
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:$developerEmail")
                            putExtra(Intent.EXTRA_SUBJECT, "LIVORA GitHub / Collaboration Inquiry")
                        }
                        runCatching { context.startActivity(intent) }
                            .onFailure {
                                Toast.makeText(context, "No email app found.", Toast.LENGTH_SHORT).show()
                            }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Email Developer")
                }

                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(developerEmail))
                        Toast.makeText(context, "Email copied", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy")
                }
            }
        }
    }
}

@Composable
private fun SheetSectionCard(title: String, body: String) {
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
