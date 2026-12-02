package com.example.presentation.developer

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.components.LiquidGlassSurface
import com.example.components.PrivacyPolicySheet
import com.example.config.DeveloperConfig
import com.example.ui.theme.LocalLivoraColors
import com.example.ui.theme.OutfitFontFamily

@Composable
fun DeveloperProfileScreen(
    contentBottomPadding: Dp
) {
    val glass = LocalLivoraColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val profile = remember(context) { DeveloperConfig.resolveProfile(context) }

    var showPrivacyPolicy by remember { mutableStateOf(false) }
    var showTermsSheet by remember { mutableStateOf(false) }
    var showLicensesSheet by remember { mutableStateOf(false) }
    var showAboutProjectSheet by remember { mutableStateOf(false) }
    var showGitHubNoticeSheet by remember { mutableStateOf(false) }

    val sendEmail: (String) -> Unit = { subject ->
        val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${profile.email}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        runCatching { context.startActivity(mailIntent) }
            .onFailure {
                Toast.makeText(context, "No email app found.", Toast.LENGTH_SHORT).show()
            }
    }

    val copyEmail: () -> Unit = {
        clipboard.setText(AnnotatedString(profile.email))
        Toast.makeText(context, "Email copied: ${profile.email}", Toast.LENGTH_SHORT).show()
    }

    val openGitHub: () -> Unit = {
        if (profile.githubUrl.isNotBlank()) {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(profile.githubUrl))
            runCatching { context.startActivity(viewIntent) }
                .onFailure {
                    Toast.makeText(context, "Unable to open browser.", Toast.LENGTH_SHORT).show()
                }
        } else {
            showGitHubNoticeSheet = true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("developer_profile_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = contentBottomPadding + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Screen Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "DEVELOPER & ABOUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.silverAccent
                )
                Text(
                    text = "Developer & About LIVORA",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // 1. DEVELOPER PROFILE HERO CARD
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                elevated = true
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_livora_hero_backdrop_1796187243407),
                        contentDescription = null,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(28.dp)),
                        contentScale = ContentScale.Crop,
                        alpha = if (glass.isDark) 0.28f else 0.12f
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.90f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, glass.silverAccent.copy(alpha = 0.6f), CircleShape)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_developer_avatar_1796190414051),
                                    contentDescription = profile.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = profile.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = profile.role,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.silverAccent
                                )
                                Text(
                                    text = "Project · ${profile.project}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.mutedText
                                )
                            }
                        }

                        HorizontalDivider(color = glass.glassBorder)

                        Text(
                            text = profile.bio,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        LiquidGlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            onClick = { sendEmail("LIVORA Music Player — Email Developer") }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "EMAIL DEVELOPER",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.mutedText
                                    )
                                    Text(
                                        text = profile.email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Email,
                                    contentDescription = "Email Developer",
                                    tint = glass.silverAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { sendEmail("LIVORA Music Player — Contact Developer") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("developer_email_button")
                            ) {
                                Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Contact Developer")
                            }
                            OutlinedButton(
                                onClick = copyEmail,
                                modifier = Modifier.testTag("developer_copy_email_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Email", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Email")
                            }
                        }
                    }
                }
            }
        }

        // 2. THE STORY BEHIND LIVORA
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Editorial Story",
                title = DeveloperConfig.storyBehindLivora.title
            )
        }
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DeveloperConfig.storyBehindLivora.paragraphs.forEachIndexed { index, paragraph ->
                        val isClosing = index == DeveloperConfig.storyBehindLivora.paragraphs.lastIndex
                        Text(
                            text = paragraph,
                            style = if (isClosing) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            color = if (isClosing) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                glass.mutedText
                            },
                            lineHeight = 24.sp
                        )
                    }
                }
            }
        }

        // 3. THE MEANING OF LIVORA ("Why LIVORA?")
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Origin & Meaning",
                title = DeveloperConfig.meaningOfLivora.title
            )
        }
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                elevated = true
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    glass.silverAccent.copy(alpha = if (glass.isDark) 0.14f else 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = DeveloperConfig.SIGNATURE_WORDMARK,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 34.sp,
                                letterSpacing = 4.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = DeveloperConfig.SIGNATURE_CAPTION,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = glass.silverAccent,
                                textAlign = TextAlign.Center
                            )
                        }

                        HorizontalDivider(color = glass.glassBorder)

                        DeveloperConfig.meaningOfLivora.paragraphs.forEachIndexed { index, paragraph ->
                            val isHighlight = index == 1 || index == DeveloperConfig.meaningOfLivora.paragraphs.lastIndex
                            Text(
                                text = paragraph,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isHighlight) FontWeight.Medium else FontWeight.Normal,
                                color = if (isHighlight) MaterialTheme.colorScheme.onSurface else glass.mutedText,
                                lineHeight = 24.sp
                            )
                        }
                    }
                }
            }
        }

        // 4. WHY I BUILT LIVORA
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Philosophy",
                title = "Why I Built This"
            )
        }
        itemsIndexed(
            items = DeveloperConfig.whyIBuiltThis,
            key = { _, item -> "why_${item.number}" }
        ) { _, item ->
            WhyBuiltCard(item = item)
        }

        // 5. ENGINEERING STACK
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Architecture & Craft",
                title = "Engineering Stack"
            )
        }
        item {
            EngineeringStackGrid(items = DeveloperConfig.engineeringStack)
        }

        // 6. LIVORA FEATURES
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Capabilities",
                title = "LIVORA Features"
            )
        }
        item {
            FeaturesGrid(features = DeveloperConfig.livoraFeatures)
        }

        // 7. PROJECT TIMELINE
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Journey",
                title = "Project Timeline"
            )
        }
        itemsIndexed(
            items = DeveloperConfig.projectTimeline,
            key = { _, milestone -> "timeline_${milestone.step}" }
        ) { index, milestone ->
            AnimatedTimelineRow(
                milestone = milestone,
                index = index,
                isLast = index == DeveloperConfig.projectTimeline.lastIndex
            )
        }

        // 8. DEVELOPER CONTACT ("Let's Connect")
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Developer Contact",
                title = "Let's Connect"
            )
        }
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevated = true
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Have an idea, collaboration opportunity, or feedback about LIVORA? Feel free to get in touch.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = glass.mutedText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { sendEmail("LIVORA — Collaboration & Feedback") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connect_email_button")
                        ) {
                            Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Email Developer")
                        }
                        OutlinedButton(
                            onClick = copyEmail,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connect_copy_email_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Email")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = openGitHub,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connect_github_button")
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("GitHub")
                        }
                        OutlinedButton(
                            onClick = { showAboutProjectSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connect_about_project_button")
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("About Project")
                        }
                    }
                }
            }
        }

        // 9. APP INFORMATION
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SectionEyebrowHeader(
                eyebrow = "Build Metadata",
                title = "App Information"
            )
        }
        item {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = glass.silverAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${DeveloperConfig.APP_NAME} · ${DeveloperConfig.APP_TAGLINE}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    HorizontalDivider(color = glass.glassBorder)

                    AppInfoRow("Application", DeveloperConfig.APP_NAME)
                    AppInfoRow("Version", DeveloperConfig.APP_VERSION)
                    AppInfoRow("Developer", profile.name)
                    AppInfoRow("Category", DeveloperConfig.APP_CATEGORY)
                    AppInfoRow("Tagline", DeveloperConfig.APP_TAGLINE)

                    HorizontalDivider(color = glass.glassBorder)

                    OutlinedButton(
                        onClick = { showPrivacyPolicy = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_info_privacy_button")
                    ) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy Policy")
                    }

                    OutlinedButton(
                        onClick = { showTermsSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_info_terms_button")
                    ) {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Terms & Conditions")
                    }
                    OutlinedButton(
                        onClick = { showLicensesSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_info_licenses_button")
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Source Licenses")
                    }
                }
            }
        }
    }

    if (showPrivacyPolicy) {
        PrivacyPolicySheet(onDismiss = { showPrivacyPolicy = false })
    }
    if (showTermsSheet) {
        TermsAndConditionsSheet(onDismiss = { showTermsSheet = false })
    }
    if (showLicensesSheet) {
        OpenSourceLicensesSheet(onDismiss = { showLicensesSheet = false })
    }
    if (showAboutProjectSheet) {
        AboutProjectSheet(onDismiss = { showAboutProjectSheet = false })
    }
    if (showGitHubNoticeSheet) {
        GitHubConfigSheet(
            developerEmail = profile.email,
            onDismiss = { showGitHubNoticeSheet = false }
        )
    }
}

@Composable
private fun AppInfoRow(label: String, value: String) {
    val glass = LocalLivoraColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = glass.mutedText
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}
