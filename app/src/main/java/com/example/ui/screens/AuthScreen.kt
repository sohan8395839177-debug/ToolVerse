package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.firebase.collectAuthDiagnostics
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

@Composable
fun AuthScreen(
    isSigningIn: Boolean,
    errorMessage: String?,
    infoMessage: String? = null,
    isEmailBusy: Boolean = false,
    onSignInClick: () -> Unit,
    onSendPasswordReset: (email: String) -> Unit = {},
    onContinueAsGuest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isBusy = isSigningIn || isEmailBusy
    val toolCount by produceState(initialValue = 250) {
        value = withContext(Dispatchers.Default) { ToolRegistry.allTools.size }
    }

    var showAuthPanel by rememberSaveable { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Log In, 1 = Sign Up
    var fullName by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var localValidationError by rememberSaveable { mutableStateOf<String?>(null) }
    var localNotice by rememberSaveable { mutableStateOf<String?>(null) }

    // Surface auth errors or reset notices inside the auth panel automatically.
    LaunchedEffect(errorMessage, infoMessage) {
        if (!errorMessage.isNullOrBlank() || !infoMessage.isNullOrBlank()) {
            showAuthPanel = true
        }
    }

    BackHandler(enabled = showAuthPanel) {
        if (!isBusy) {
            localValidationError = null
            localNotice = null
            showAuthPanel = false
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.30f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    fun openAuthPanel(tab: Int) {
        if (isBusy) return
        selectedTab = tab
        localValidationError = null
        localNotice = null
        showAuthPanel = true
    }

    fun validateAndSubmitEmailForm() {
        if (isBusy) return
        localNotice = null
        val trimmedEmail = email.trim()
        if (selectedTab == 1 && fullName.trim().length < 2) {
            localValidationError = "Please enter your name (at least 2 characters)."
            return
        }
        if (trimmedEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            localValidationError = "Please enter a valid email address."
            return
        }
        if (password.length < 8) {
            localValidationError = "Password must be at least 8 characters."
            return
        }
        if (selectedTab == 1 && password != confirmPassword) {
            localValidationError = "Passwords do not match."
            return
        }
        localValidationError = null
        localNotice = "This project uses Google Sign-In via Credential Manager for secure cloud sync. " +
            "To enable manual Email/Password sign-in, activate the Email/Password provider in Firebase Console Authentication settings. " +
            "Tap Google Sign-In above or continue offline as Guest."
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        AnimatedContent(
            targetState = showAuthPanel,
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally { it / 5 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 5 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 5 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 5 } + fadeOut())
                }
            },
            label = "auth_page_transition"
        ) { isAuthPanelOpen ->
            if (!isAuthPanelOpen) {
                AuthWelcomeLanding(
                    context = context,
                    toolCount = toolCount,
                    isBusy = isBusy,
                    onLoginClick = { openAuthPanel(tab = 0) },
                    onSignUpClick = { openAuthPanel(tab = 1) }
                )
            } else {
                AuthCredentialsPage(
                    context = context,
                    toolCount = toolCount,
                    selectedTab = selectedTab,
                    fullName = fullName,
                    email = email,
                    password = password,
                    confirmPassword = confirmPassword,
                    passwordVisible = passwordVisible,
                    isSigningIn = isSigningIn,
                    isEmailBusy = isEmailBusy,
                    displayError = localValidationError ?: errorMessage,
                    displayInfo = localNotice ?: infoMessage,
                    onBack = {
                        if (!isBusy) {
                            localValidationError = null
                            localNotice = null
                            showAuthPanel = false
                        }
                    },
                    onSelectTab = { tab ->
                        selectedTab = tab
                        localValidationError = null
                        localNotice = null
                    },
                    onFullNameChange = { fullName = it; localValidationError = null },
                    onEmailChange = { email = it; localValidationError = null },
                    onPasswordChange = { password = it; localValidationError = null },
                    onConfirmPasswordChange = { confirmPassword = it; localValidationError = null },
                    onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                    onGoogleSignInClick = onSignInClick,
                    onForgotPasswordClick = {
                        localValidationError = null
                        localNotice = null
                        onSendPasswordReset(email)
                    },
                    onSubmitEmailForm = ::validateAndSubmitEmailForm,
                    onContinueAsGuest = onContinueAsGuest
                )
            }
        }
    }
}

@Composable
private fun AuthWelcomeLanding(
    context: Context,
    toolCount: Int,
    isBusy: Boolean,
    onLoginClick: () -> Unit,
    onSignUpClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))

            // Centered Circular Brand Mark
            Surface(
                modifier = Modifier
                    .size(84.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    ),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ToolVerseLogoMark(size = 44.dp)
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.auth_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            // 3D Glassmorphic Hero Banner matching the original landing page
            val heroShape = RoundedCornerShape(24.dp)
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_auth_3d_hero)
            } else {
                null
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .shadow(
                        elevation = 10.dp,
                        shape = heroShape,
                        ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    )
                    .clip(heroShape)
                    .background(TvGradients.Hero)
            ) {
                AsyncImage(
                    model = R.drawable.img_auth_3d_hero,
                    contentDescription = "ToolVerse 3D workspace hero banner",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.45f to Color(0xFF15103B).copy(alpha = 0.24f),
                                1.0f to Color(0xFF15103B).copy(alpha = 0.78f)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.84f)
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$toolCount+ Registered Tools",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "On-device calculators, PDF & image studio, dev utilities & Gemini AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Clean Feature Trust Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AuthFeatureRow(
                        icon = Icons.Outlined.CloudSync,
                        accent = TvSecondary,
                        title = "Synced Workspace",
                        description = "Favorites, notes, tasks, habits & saved reports follow your account."
                    )
                    AuthFeatureRow(
                        icon = Icons.Outlined.AutoAwesome,
                        accent = TvPrimary,
                        title = "Live Gemini AI Studio",
                        description = "Streaming assistant, writing tools & 1K/2K/4K image studio."
                    )
                    AuthFeatureRow(
                        icon = Icons.Outlined.VerifiedUser,
                        accent = TvSuccess,
                        title = "Privacy-First Processing",
                        description = "PDF, image, QR, tax & math tools run locally on your phone."
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Dual Action Bar (Log In & Sign Up) replacing the single CTA at the marked positions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GradientPrimaryButton(
                    text = stringResource(R.string.auth_tab_login),
                    enabled = !isBusy,
                    onClick = onLoginClick,
                    cornerRadius = 14.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("landing_login_button")
                )
                OutlinedButton(
                    onClick = onSignUpClick,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("landing_signup_button")
                ) {
                    Text(
                        text = stringResource(R.string.auth_tab_signup),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.auth_security_note),
                style = MaterialTheme.typography.bodySmall,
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

            if (BuildConfig.DEBUG) {
                Spacer(Modifier.height(16.dp))
                DebugAuthDiagnosticsCard(context = context)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AuthCredentialsPage(
    context: Context,
    toolCount: Int,
    selectedTab: Int,
    fullName: String,
    email: String,
    password: String,
    confirmPassword: String,
    passwordVisible: Boolean,
    isSigningIn: Boolean,
    isEmailBusy: Boolean,
    displayError: String?,
    displayInfo: String?,
    onBack: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onFullNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onSubmitEmailForm: () -> Unit,
    onContinueAsGuest: () -> Unit
) {
    val isBusy = isSigningIn || isEmailBusy

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with Back navigation to welcome page
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("auth_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back to welcome",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.width(4.dp))
                ToolVerseLogoMark(size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedTab == 0) "Log In to ToolVerse" else "Create Account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$toolCount+ smart tools synced across Android & Web",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Unified Login / Sign-Up Card matching the current design
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Single focused Google Sign-In / Sign-Up CTA
                    GradientPrimaryButton(
                        text = when {
                            isSigningIn -> "Connecting to Google..."
                            selectedTab == 0 -> stringResource(R.string.auth_continue_google)
                            else -> stringResource(R.string.auth_signup_google)
                        },
                        isLoading = isSigningIn,
                        enabled = !isBusy,
                        onClick = onGoogleSignInClick,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button")
                    )

                    // Divider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Text(
                            text = "or with email",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    // Animated Email / Password Fields
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "auth_tab_content"
                    ) { tab ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (tab == 1) {
                                OutlinedTextField(
                                    value = fullName,
                                    onValueChange = onFullNameChange,
                                    label = { Text("Full Name") },
                                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                                    enabled = !isBusy,
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_name_input")
                                )
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = onEmailChange,
                                label = { Text("Email address") },
                                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                                enabled = !isBusy,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_email_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = onPasswordChange,
                                label = { Text("Password") },
                                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                enabled = !isBusy,
                                trailingIcon = {
                                    IconButton(
                                        onClick = onTogglePasswordVisible,
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("auth_password_visibility_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_password_input")
                            )

                            if (tab == 1) {
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = onConfirmPasswordChange,
                                    label = { Text("Confirm Password") },
                                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                    enabled = !isBusy,
                                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_confirm_password_input")
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        enabled = !isBusy,
                                        onClick = onForgotPasswordClick,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("auth_forgot_password_btn")
                                    ) {
                                        Text(
                                            text = if (isEmailBusy) "Sending reset link..." else stringResource(R.string.auth_forgot_password),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Error & Info Feedback Banners
                    if (!displayError.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = displayError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }

                    if (!displayInfo.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        ) {
                            Text(
                                text = displayInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }

                    // Manual Email Form Action
                    OutlinedButton(
                        onClick = onSubmitEmailForm,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auth_email_submit_btn")
                    ) {
                        Text(
                            text = when {
                                isEmailBusy -> "Please wait..."
                                selectedTab == 0 -> "Log In with Email"
                                else -> "Create Account with Email"
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = if (isBusy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                        )
                    }

                    // Offline / Local Guest Fallback
                    TextButton(
                        onClick = onContinueAsGuest,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("continue_guest_button")
                    ) {
                        Text(
                            text = stringResource(R.string.auth_continue_guest),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Clean single switch link instead of duplicate tab bar
            TextButton(
                onClick = { onSelectTab(if (selectedTab == 0) 1 else 0) },
                enabled = !isBusy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(if (selectedTab == 0) "switch_to_signup_btn" else "switch_to_login_btn")
            ) {
                Text(
                    text = if (selectedTab == 0) "Don't have an account? Sign Up" else "Already have an account? Log In",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(6.dp))

            if (BuildConfig.DEBUG) {
                DebugAuthDiagnosticsCard(context = context)
                Spacer(Modifier.height(14.dp))
            }

            Text(
                text = stringResource(R.string.auth_security_note),
                style = MaterialTheme.typography.bodySmall,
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
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DebugAuthDiagnosticsCard(context: Context) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var copied by rememberSaveable { mutableStateOf(false) }
    val diagnostics = remember(context) { collectAuthDiagnostics(context) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("debug_auth_diagnostics_toggle"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.BugReport,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Debug Auth Diagnostics",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Collapse diagnostics" else "Expand diagnostics",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (expanded) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = diagnostics.formatReport(),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("ToolVerse Auth Diagnostics", diagnostics.formatReport()))
                            copied = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("debug_auth_copy_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "Copied Report" else "Copy Diagnostics")
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon3DBadge(
            icon = icon,
            contentDescription = null,
            accentColor = accent,
            size = 42.dp,
            iconSize = 21.dp,
            cornerRadius = 12.dp
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
