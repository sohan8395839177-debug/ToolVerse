package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.registry.ToolRegistry
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.Icon3DBadge
import com.example.ui.components.ToolVerseLogoMark
import com.example.ui.theme.TvGradients
import com.example.ui.theme.TvPrimary
import com.example.ui.theme.TvSecondary
import com.example.ui.theme.TvSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    isSigningIn: Boolean,
    errorMessage: String?,
    onSignInClick: () -> Unit,
    onSaveOnboardingPrefs: (nickname: String, goal: WorkspaceGoal, isNewSignUp: Boolean) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val toolCount by produceState(initialValue = 250) {
        value = withContext(Dispatchers.Default) { ToolRegistry.allTools.size }
    }
    var authMode by rememberSaveable { mutableStateOf(AuthMode.SIGN_IN) }
    var nickname by rememberSaveable { mutableStateOf("") }
    var selectedGoalName by rememberSaveable { mutableStateOf(WorkspaceGoal.PRODUCTIVITY.name) }
    val selectedGoal = remember(selectedGoalName) {
        WorkspaceGoal.entries.firstOrNull { it.name == selectedGoalName } ?: WorkspaceGoal.PRODUCTIVITY
    }
    var acceptedTerms by rememberSaveable { mutableStateOf(false) }
    var localValidationError by rememberSaveable { mutableStateOf<String?>(null) }

    var showToolsPreview by remember { mutableStateOf(false) }
    var showLegalSheet by remember { mutableStateOf(false) }
    var showDiagnosticsSheet by remember { mutableStateOf(false) }

    val displayedError = localValidationError ?: errorMessage

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                modifier = Modifier.size(84.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 4.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ToolVerseLogoMark(size = 54.dp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "ToolVerse",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (authMode == AuthMode.SIGN_UP) {
                    "Create your free synced workspace in one tap."
                } else {
                    "Everything You Need. One Smart Space."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))

            // Sign In / Create Account segmented toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    AuthMode.entries.forEach { mode ->
                        val selected = authMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    authMode = mode
                                    localValidationError = null
                                }
                                .testTag("auth_mode_${mode.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // 3D Hero Visual Card
            val heroShape = RoundedCornerShape(24.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(heroShape)
                    .background(TvGradients.Hero)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), heroShape)
            ) {
                AsyncImage(
                    model = R.drawable.img_hero_banner,
                    contentDescription = "ToolVerse 3D workspace banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.55f to TvPrimary.copy(alpha = 0.38f),
                                1.0f to Color(0xFF17152B).copy(alpha = 0.78f)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = "$toolCount+ Registered Tools",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "On-device calculators, PDF & image studio, dev utilities & Gemini AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.90f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Extra Sign-Up Profile & Consent Card
            AnimatedVisibility(
                visible = authMode == AuthMode.SIGN_UP,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Personalize your new account",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = nickname,
                            onValueChange = { nickname = it.take(32) },
                            label = { Text("Display nickname (optional)") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.PersonOutline,
                                    contentDescription = null
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("signup_nickname_input")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "What will you use ToolVerse for?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                WorkspaceGoal.entries.forEach { goal ->
                                    FilterChip(
                                        selected = selectedGoal == goal,
                                        onClick = { selectedGoalName = goal.name },
                                        label = { Text(goal.label) },
                                        modifier = Modifier.testTag("goal_chip_${goal.id}")
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = acceptedTerms,
                                onCheckedChange = {
                                    acceptedTerms = it
                                    if (it) localValidationError = null
                                },
                                modifier = Modifier.testTag("signup_terms_checkbox")
                            )
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "I accept the ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Terms & Privacy Policy",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        textDecoration = TextDecoration.Underline,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { showLegalSheet = true }
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                        .testTag("open_terms_link")
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AuthFeatureRow(
                        icon = Icons.Outlined.CloudSync,
                        accent = TvSecondary,
                        title = "Synced Workspace",
                        subtitle = "Favorites, notes, tasks, habits & saved reports follow your account."
                    )
                    AuthFeatureRow(
                        icon = Icons.Outlined.AutoAwesome,
                        accent = TvPrimary,
                        title = "Live Gemini AI Studio",
                        subtitle = "Streaming assistant, writing tools & 1K/2K/4K image studio."
                    )
                    AuthFeatureRow(
                        icon = Icons.Outlined.VerifiedUser,
                        accent = TvSuccess,
                        title = "Privacy-First Processing",
                        subtitle = "PDF, image, QR, tax & math tools run locally on your phone."
                    )
                }
            }

            if (displayedError != null) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            GradientPrimaryButton(
                text = when {
                    isSigningIn -> "Signing in..."
                    authMode == AuthMode.SIGN_UP -> "Create Account with Google"
                    else -> "Continue with Google"
                },
                isLoading = isSigningIn,
                enabled = !isSigningIn,
                onClick = {
                    if (authMode == AuthMode.SIGN_UP && !acceptedTerms) {
                        localValidationError = "Please accept the Terms & Privacy Policy before creating an account."
                        return@GradientPrimaryButton
                    }
                    localValidationError = null
                    onSaveOnboardingPrefs(nickname.trim(), selectedGoal, authMode == AuthMode.SIGN_UP)
                    onSignInClick()
                },
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("google_sign_in_button")
            )

            Spacer(Modifier.height(8.dp))

            // Secondary pre-signup actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { showToolsPreview = true },
                    modifier = Modifier.testTag("preview_tools_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Apps,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Preview Tools")
                }
                TextButton(
                    onClick = { showDiagnosticsSheet = true },
                    modifier = Modifier.testTag("signin_help_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Sign-In Help")
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = "Secured with Google Sign-In & Firebase App Check.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(TvGradients.Primary)
            )
        }
    }

    if (showToolsPreview) {
        AuthToolsPreviewSheet(
            totalToolCount = toolCount,
            onDismiss = { showToolsPreview = false }
        )
    }
    if (showLegalSheet) {
        AuthLegalSheet(onDismiss = { showLegalSheet = false })
    }
    if (showDiagnosticsSheet) {
        AuthDiagnosticsSheet(onDismiss = { showDiagnosticsSheet = false })
    }
}

@Composable
private fun AuthFeatureRow(icon: ImageVector, accent: Color, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon3DBadge(
            icon = icon,
            contentDescription = null,
            accentColor = accent,
            size = 42.dp,
            iconSize = 20.dp,
            cornerRadius = 13.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
