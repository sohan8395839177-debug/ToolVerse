package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.firebase.ToolNotificationRecord
import com.example.firebase.UserProfileRecord
import com.example.registry.ToolAvailability
import com.example.registry.ToolRegistry
import androidx.compose.ui.draw.shadow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.ProfileAvatar
import androidx.compose.ui.res.stringResource
import com.example.R
import com.example.ads.CollapsibleBannerAdSlot
import com.example.ui.theme.TvGradients
import com.example.ui.theme.TvLightActiveBorder
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import com.example.ui.theme.TvWarning

@Composable
fun AccountScreen(
    displayName: String,
    email: String?,
    photoUrl: String?,
    profile: UserProfileRecord?,
    isDarkMode: Boolean,
    favoriteCount: Int,
    reportCount: Int,
    onToggleDarkMode: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBilling: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenLegal: () -> Unit,
    onOpenEditProfile: () -> Unit = {},
    onSubmitFeedback: (String, String) -> Unit,
    onSignOut: () -> Unit,
    isGuestMode: Boolean = false,
    isSigningIn: Boolean = false,
    authError: String? = null,
    onDismissAuthError: () -> Unit = {},
    onSignInClick: () -> Unit = {},
    canRequestAds: Boolean = false,
    isAdFree: Boolean = false,
    isPrivacyOptionsRequired: Boolean = false,
    onOpenPrivacyOptions: () -> Unit = {},
    onWatchRewardedAd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var feedbackText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Account & Settings", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenEditProfile)
                            .testTag("account_avatar_edit_btn")
                    ) {
                        ProfileAvatar(
                            displayName = displayName,
                            photoSource = photoUrl,
                            size = 64.dp,
                            ringWidth = 2.5.dp,
                            initialStyle = MaterialTheme.typography.titleLarge,
                            contentDescription = "Edit profile photo"
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoCamera,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayName.ifBlank { "ToolVerse User" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            when {
                                !email.isNullOrBlank() -> email
                                isGuestMode -> "Local Mode • No login required"
                                else -> "Google Account"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val detailLine = listOfNotNull(
                            profile?.location?.takeIf { it.isNotBlank() },
                            profile?.phone?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (detailLine.isNotBlank()) {
                            Text(
                                text = detailLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val bioText = profile?.bio?.takeIf { it.isNotBlank() }
                        if (bioText != null) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = bioText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(9.dp)) {
                            Text(
                                buildString {
                                    append("${profile?.planTier ?: "FREE"} Plan")
                                    if (isAdFree) append(" • ${stringResource(R.string.ads_ad_free_badge)}")
                                    append(" • $favoriteCount favorites • $reportCount reports")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenEditProfile,
                        modifier = Modifier.testTag("account_edit_profile_icon_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit profile",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Deep midnight purple-blue surface palette", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = isDarkMode, onCheckedChange = { onToggleDarkMode() }, modifier = Modifier.testTag("settings_dark_switch"))
                    }
                    AccountRow(Icons.Outlined.Edit, TvPrimary, "Edit Profile", "Change photo, name, phone, location & bio", onOpenEditProfile)
                    AccountRow(Icons.Outlined.Notifications, TvSecondary, "Notifications", "Alerts & saved report activity", onOpenNotifications)
                    AccountRow(Icons.Outlined.CreditCard, TvSecondary, "Plans & Billing", "Compare Free, Pro & Business tiers", onOpenBilling)
                    AccountRow(Icons.Outlined.AdminPanelSettings, TvSuccess, "Tool Registry Console", "Inspect 250 tools & toggle visibility", onOpenAdmin)
                    AccountRow(Icons.Outlined.Gavel, TvWarning, "Privacy & Disclaimers", "Local processing, IRS & AI notices", onOpenLegal)
                    if (isPrivacyOptionsRequired) {
                        AccountRow(
                            Icons.Outlined.PrivacyTip,
                            TvSecondary,
                            stringResource(R.string.ads_privacy_choices),
                            stringResource(R.string.ads_privacy_subtitle),
                            onOpenPrivacyOptions
                        )
                    }
                    if (!isAdFree && canRequestAds) {
                        AccountRow(
                            Icons.Outlined.VolunteerActivism,
                            TvPrimary,
                            stringResource(R.string.ads_rewarded_cta),
                            "Watch a short optional ad to support free tools",
                            onWatchRewardedAd
                        )
                    }
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Feedback, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Send Product Feedback", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedTextField(
                        value = feedbackText,
                        onValueChange = { feedbackText = it },
                        placeholder = { Text("Request a tool or report an issue...") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    GradientPrimaryButton(
                        text = "Submit Feedback",
                        cornerRadius = 12.dp,
                        onClick = { if (feedbackText.isNotBlank()) { onSubmitFeedback("Feature Request", feedbackText.trim()); feedbackText = "" } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!authError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = authError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                            )
                            IconButton(
                                onClick = onDismissAuthError,
                                modifier = Modifier.testTag("dismiss_auth_error_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                if (isGuestMode) {
                    GradientPrimaryButton(
                        text = if (isSigningIn) "Signing in..." else "Optional: Sync with Google",
                        isLoading = isSigningIn,
                        enabled = !isSigningIn,
                        cornerRadius = 14.dp,
                        onClick = onSignInClick,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("optional_google_signin_btn")
                    )
                } else {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        if (!isAdFree && canRequestAds) {
            item(key = "account_banner_ad") {
                CollapsibleBannerAdSlot(
                    canRequestAds = canRequestAds,
                    isAdFree = isAdFree
                )
            }
        }
    }
}

@Composable
private fun AccountRow(icon: ImageVector, accent: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon3DBadge(
            icon = icon,
            contentDescription = null,
            accentColor = accent,
            size = 38.dp,
            iconSize = 19.dp,
            cornerRadius = 11.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<ToolNotificationRecord>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDelete: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") } },
                actions = {
                    if (notifications.any { !it.readFlag }) {
                        IconButton(onClick = onMarkAllRead) { Icon(Icons.Outlined.DoneAll, contentDescription = "Mark all read") }
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (notifications.isEmpty()) {
                item { EmptyStateCard("You're all caught up", "Saved report alerts and workspace updates appear here.", icon = Icons.Outlined.Notifications) }
            } else {
                items(notifications, key = { it.id }) { n ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (n.readFlag) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().clickable { onMarkRead(n.id) }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (n.readFlag) FontWeight.Normal else FontWeight.Bold)
                                Text(n.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDelete(n.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plans & Billing") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { pad ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Stripe Checkout & webhook billing require a live backend endpoint. No simulated charges or fake upgrades are performed in this app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            item { PlanCard("Free", "\$0 / mo", listOf("All on-device calculators & utilities", "PDF compression & image resizer", "Cloud favorites, notes & reports"), true) }
            item { PlanCard("Pro", "\$12 / mo", listOf("Higher Gemini AI Studio limits", "Batch cloud document pipelines", "Priority server FFmpeg processing"), false) }
            item { PlanCard("Business", "\$39 / mo", listOf("Shared team workspaces & RBAC", "Audit logs & API access", "Dedicated server worker capacity"), false) }
        }
    }
}

@Composable
private fun PlanCard(name: String, price: String, perks: List<String>, active: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) TvLightActiveBorder else MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (active) 3.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(price, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            perks.forEach { perk -> Text("• $perk", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (active) {
                Spacer(Modifier.height(4.dp))
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "Current Plan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(disabledToolIds: Set<String>, onToggleEnabled: (String) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registry Console") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { pad ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                val backendCount = ToolRegistry.allTools.count { it.availability == ToolAvailability.REQUIRES_BACKEND }
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Live Registry Telemetry", style = MaterialTheme.typography.titleSmall)
                        Text("Total: ${ToolRegistry.allTools.size} • Local Ready: ${ToolRegistry.functionalCount} • Gemini AI: ${ToolRegistry.aiPoweredCount} • Server Pending: $backendCount", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Toggles persist on this device across restarts.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(ToolRegistry.allTools.take(40), key = { it.id }) { tool ->
                val enabled = tool.id !in disabledToolIds
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tool.name, style = MaterialTheme.typography.titleSmall)
                            Text("${tool.id} • ${tool.availability.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = enabled, onCheckedChange = { onToggleEnabled(tool.id) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Disclaimers") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { pad ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { LegalCard("Local-First Privacy", "PDF compression, image resizing/filters, QR generation, JSON formatting, passwords, and calculators run locally on your device. Inputs never leave your phone unless you explicitly save a report or invoke Gemini AI.") }
            item { LegalCard("US Tax & Financial Notice", "Tax estimates reference IRS Rev. Proc. 2024-40 (2025 federal brackets & standard deductions) and the 2025 Social Security wage base (\$176,100). State figures use effective estimate rates. Always consult a licensed CPA for filing.") }
            item { LegalCard("Health & Wellness Notice", "BMI, BMR, TDEE, and heart-rate zones are informational calculations only and are not medical advice or diagnosis.") }
            item { LegalCard("AI Studio Data Handling", "Prompts sent in AI Studio or AI tools are routed through Firebase AI Logic with App Check attestation. Avoid submitting SSNs, passwords, or regulated PHI.") }
            item { LegalCard("Server-Side Tools Transparency", "Tools marked 'Server Setup Needed' (FFmpeg video/audio transcoding, multi-PDF server merges, live FX/SEO crawls, and Stripe billing webhooks) clearly disclose their backend requirement rather than faking results.") }
        }
    }
}

@Composable
private fun LegalCard(title: String, body: String) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
