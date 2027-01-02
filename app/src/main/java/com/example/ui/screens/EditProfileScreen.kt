package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.encodePickedAvatarDataUri
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    initialDisplayName: String,
    initialEmail: String?,
    initialPhotoUrl: String?,
    initialPhone: String,
    initialLocation: String,
    initialBio: String,
    isGuestMode: Boolean,
    onBack: () -> Unit,
    onSave: (
        displayName: String,
        email: String?,
        photoUrl: String?,
        phone: String,
        location: String,
        bio: String,
        onComplete: (Boolean) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by rememberSaveable { mutableStateOf(initialDisplayName) }
    var email by rememberSaveable { mutableStateOf(initialEmail.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(initialPhone) }
    var location by rememberSaveable { mutableStateOf(initialLocation) }
    var bio by rememberSaveable { mutableStateOf(initialBio) }
    // Null means "unchanged", "" means "explicitly removed", data URI means "new custom photo".
    var pendingPhotoOverride by rememberSaveable { mutableStateOf<String?>(null) }
    var isProcessingPhoto by rememberSaveable { mutableStateOf(false) }
    var isSaving by rememberSaveable { mutableStateOf(false) }
    var errorText by rememberSaveable { mutableStateOf<String?>(null) }

    val previewPhoto = when (pendingPhotoOverride) {
        null -> initialPhotoUrl
        "" -> null
        else -> pendingPhotoOverride
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        errorText = null
        isProcessingPhoto = true
        scope.launch {
            val encoded = encodePickedAvatarDataUri(context, uri)
            isProcessingPhoto = false
            if (encoded != null) {
                pendingPhotoOverride = encoded
            } else {
                errorText = "Could not load the selected photo. Please try a different image."
            }
        }
    }

    fun launchPicker() {
        if (isProcessingPhoto || isSaving) return
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun validateAndSave() {
        if (isProcessingPhoto || isSaving) return
        val cleanName = displayName.trim()
        val cleanEmail = email.trim()
        val cleanPhone = phone.trim()

        if (cleanName.length < 2) {
            errorText = "Please enter your full name (at least 2 characters)."
            return
        }
        if (isGuestMode && cleanEmail.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            errorText = "Please enter a valid email address."
            return
        }
        if (cleanPhone.isNotEmpty()) {
            val digitsOnly = cleanPhone.filter { it.isDigit() }
            if (digitsOnly.length < 7 || digitsOnly.length > 15) {
                errorText = "Please enter a valid phone number (7–15 digits)."
                return
            }
        }
        errorText = null
        isSaving = true
        onSave(
            cleanName,
            if (isGuestMode) cleanEmail.ifBlank { null } else initialEmail,
            pendingPhotoOverride,
            cleanPhone,
            location.trim(),
            bio.trim()
        ) { success ->
            isSaving = false
            if (success) onBack()
        }
    }

    BackHandler(enabled = !isSaving && !isProcessingPhoto, onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Profile", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(
                        onClick = { if (!isSaving && !isProcessingPhoto) onBack() },
                        modifier = Modifier.testTag("edit_profile_back_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Avatar Picker Section
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(116.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = !isProcessingPhoto && !isSaving, onClick = ::launchPicker)
                                    .testTag("edit_profile_avatar_tap")
                            ) {
                                ProfileAvatar(
                                    displayName = displayName.ifBlank { initialDisplayName },
                                    photoSource = previewPhoto,
                                    size = 108.dp,
                                    ringWidth = 3.dp,
                                    initialStyle = MaterialTheme.typography.headlineLarge,
                                    contentDescription = "Profile photo preview"
                                )
                                if (isProcessingPhoto) {
                                    Box(
                                        modifier = Modifier
                                            .size(108.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(48.dp)
                                    .shadow(4.dp, CircleShape)
                                    .clip(CircleShape)
                                    .clickable(enabled = !isProcessingPhoto && !isSaving, onClick = ::launchPicker)
                                    .testTag("edit_profile_camera_btn"),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = "Change profile photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = ::launchPicker,
                                enabled = !isProcessingPhoto && !isSaving,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("choose_profile_photo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (previewPhoto != null) "Change Photo" else "Add Photo")
                            }
                            if (previewPhoto != null) {
                                TextButton(
                                    onClick = { pendingPhotoOverride = "" },
                                    enabled = !isProcessingPhoto && !isSaving,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("remove_profile_photo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // Personal Details Form Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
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
                            text = "Personal Details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 60) { displayName = it; errorText = null } },
                            label = { Text("Full Name") },
                            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                            enabled = !isSaving,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_name_input")
                        )

                        OutlinedTextField(
                            value = if (isGuestMode) email else (initialEmail ?: "Google Account"),
                            onValueChange = { if (isGuestMode) { email = it; errorText = null } },
                            label = { Text("Email Address") },
                            leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                            readOnly = !isGuestMode,
                            enabled = !isSaving,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            supportingText = if (!isGuestMode) {
                                { Text("Managed by your signed-in Google account") }
                            } else {
                                null
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_email_input")
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { if (it.length <= 20) { phone = it; errorText = null } },
                            label = { Text("Phone Number (Optional)") },
                            leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                            enabled = !isSaving,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_phone_input")
                        )

                        OutlinedTextField(
                            value = location,
                            onValueChange = { if (it.length <= 80) location = it },
                            label = { Text("City / Location (Optional)") },
                            leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                            enabled = !isSaving,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_location_input")
                        )

                        OutlinedTextField(
                            value = bio,
                            onValueChange = { if (it.length <= 200) bio = it },
                            label = { Text("Bio / About (Optional)") },
                            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null) },
                            enabled = !isSaving,
                            minLines = 3,
                            maxLines = 4,
                            supportingText = { Text("${bio.length}/200") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edit_profile_bio_input")
                        )

                        if (!errorText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        GradientPrimaryButton(
                            text = when {
                                isProcessingPhoto -> "Preparing photo..."
                                isSaving -> "Saving..."
                                else -> "Save Changes"
                            },
                            isLoading = isSaving || isProcessingPhoto,
                            enabled = !isSaving && !isProcessingPhoto,
                            onClick = ::validateAndSave,
                            cornerRadius = 14.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_profile_btn")
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
