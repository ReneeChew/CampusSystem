package com.example.campussystem.Screen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.DemoPasswordStore
import com.example.campussystem.ViewModel.AuthUiState
import com.example.campussystem.ViewModel.AuthViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

private val ProfileBackground = Color(0xFFE8EEFA)
private val ProfileBlue = Color(0xFF2878BB)
private val ProfileText = Color(0xFF17233A)
private val ProfileMuted = Color(0xFF687386)
private val HoverColor = Color(0xFFEAF1FF)
private val DangerRed = Color(0xFFB42318)
private val CollegeEmailPattern =
    Regex("^[A-Za-z0-9._%+-]+@(student|tutor)\\.tarc\\.edu\\.my$")
private val AdminEmailPattern =
    Regex("^[A-Za-z0-9._%+-]+@admin\\.tarc\\.edu\\.my$")

private fun validateDisplayName(name: String): String? {
    val trimmed = name.trim()

    if (trimmed.isEmpty()) {
        return "Display name is required."
    }

    if (trimmed.any { it.isDigit() }) {
        return "Display name cannot contain numbers."
    }

    val validNameRegex = Regex("^[a-zA-Z\\s'-/@]{2,50}$")

    if (!validNameRegex.matches(trimmed)) {
        return "Display name can only contain letters, spaces, hyphens, apostrophes, / or @."
    }

    return null
}

@Composable
fun ProfileScreen(state: AuthUiState, vm: AuthViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = state.profile

    var fullName by rememberSaveable(profile?.fullName) {
        mutableStateOf(profile?.fullName.orEmpty())
    }
    var email by rememberSaveable(state.email, state.isAdmin) {
        mutableStateOf(if (state.isAdmin) {
            "${state.email.substringBefore('@')}@admin.tarc.edu.my"
        } else state.email)
    }

    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    var messageDialog by rememberSaveable { mutableStateOf<String?>(null) }
    var messageIsSuccess by rememberSaveable { mutableStateOf(false) }
    var pendingAction by rememberSaveable { mutableStateOf<String?>(null) }
    var previousEmailForSave by rememberSaveable { mutableStateOf<String?>(null) }
    var photoError by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }
    var currentPasswordError by rememberSaveable { mutableStateOf<String?>(null) }
    var newPasswordError by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmPasswordError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordRequestError by rememberSaveable { mutableStateOf<String?>(null) }

    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }

    var currentPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var newPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

    var avatarBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(state.avatarBytes) {
        val bytes = state.avatarBytes
        avatarBitmap = withContext(Dispatchers.IO) {
            if (bytes == null) null
            else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect

        // Keep sign-in and registration messages on their own screens.
        if (message == "Signed in." ||
            message == "Signed in as Demo Admin." ||
            message == "Signed in as Demo User." ||
            message.startsWith("Account created") ||
            message == "Registered successfully.") {
            vm.clearMessage()
            return@LaunchedEffect
        }

        val photoSaved = message == "Profile photo saved."
        messageIsSuccess =
            message == "Profile updated." ||
                    message.startsWith("Name saved.") ||
                    message.startsWith("Profile saved.") ||
                    message == "Password changed successfully."

        if (photoSaved) {
            photoError = null
            pendingAction = null
            vm.clearMessage()
            scope.launch {
                snackbarHostState.showSnackbar(message, duration = SnackbarDuration.Short)
            }
            return@LaunchedEffect
        } else if (messageIsSuccess) {
            messageDialog = message
            if (state.isDemoAccount && message != "Password changed successfully.") {
                val oldEmail = previousEmailForSave
                if (oldEmail != null && !oldEmail.equals(state.email, ignoreCase = true)) {
                    val passwordKey = if (state.isAdmin) "demo_admin_password"
                        else "demo_user_password"
                    val previousPassword = DemoPasswordStore.get(context, oldEmail)
                        ?: DemoPasswordStore.get(context, passwordKey)
                        ?: DemoPasswordStore.get(context, if (state.isAdmin)
                            "admin@admin.tarc.edu.my" else "user@student.tarc.edu.my")
                    if (previousPassword != null) {
                        DemoPasswordStore.save(context, state.email, previousPassword)
                        DemoPasswordStore.save(context, passwordKey, previousPassword)
                        DemoPasswordStore.remove(context, oldEmail)
                    }
                }
                DemoPasswordStore.save(
                    context,
                    if (state.isAdmin) "demo_admin_email" else "demo_user_email",
                    state.email
                )
            }
            photoError = null
            nameError = null
            emailError = null
            passwordRequestError = null
        } else {
            when (pendingAction) {
                "photo" -> photoError = message
                "profile" -> emailError = message
                "password" -> when {
                    "current password" in message.lowercase() -> currentPasswordError = message
                    "weak password" in message.lowercase() ||
                            "new password" in message.lowercase() -> newPasswordError = message
                    else -> passwordRequestError = message
                }
                else -> messageDialog = message
            }
        }
        pendingAction = null
        previousEmailForSave = null

        if (message == "Password changed successfully.") {
            if (state.isDemoAccount) {
                DemoPasswordStore.save(
                    context = context,
                    email = state.email,
                    password = newPassword
                )
                DemoPasswordStore.save(
                    context = context,
                    email = if (state.isAdmin) "demo_admin_password" else "demo_user_password",
                    password = newPassword
                )
            }

            currentPassword = ""
            newPassword = ""
            confirmPassword = ""
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val jpegBytes = withContext(Dispatchers.IO) {
                        uriToJpeg(context, uri)
                    }
                    photoError = null
                    pendingAction = "photo"
                    vm.uploadAvatar(jpegBytes)
                } catch (e: Exception) {
                    photoError = e.message ?: "Could not upload the photo."
                }
            }
        }
    }

    val membershipStatus = when {
        state.isAdmin -> "Admin"
        state.email.endsWith("@tutor.tarc.edu.my", ignoreCase = true) -> "Tutor"
        state.email.endsWith("@student.tarc.edu.my", ignoreCase = true) -> "Student"
        else -> "Member"
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ProfileBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Profile",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = ProfileText
            )
        }

        HoverCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Profile Photo",
                    color = ProfileText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFDCE5FA)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatarBitmap != null) {
                            Image(
                                bitmap = avatarBitmap!!,
                                contentDescription = "Profile photo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text("👤", fontSize = 36.sp)
                        }
                    }

                    Column {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            enabled = !state.isBusy
                        ) {
                            Text(if (state.isBusy) "Uploading..." else "Upload Photo", fontSize = 16.sp)
                        }

                        Text(
                            "JPEG image, up to 5 MB",
                            color = ProfileMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                photoError?.let { InlineError(it) }
            }
        }

        HoverCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Personal Information",
                    color = ProfileText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )

                ProfileField(
                    label = "Display Name",
                    value = fullName,
                    placeholder = "Enter your name",
                    error = nameError,
                    onValueChange = { input ->
                        fullName = input.filter {
                            it.isLetter() || it == ' ' || it == '-' ||
                                    it == '\'' || it == '/' || it == '@'
                        }
                        nameError = null
                    }
                )

                ProfileField(
                    label = "Email",
                    value = if (state.isAdmin) email.substringBefore("@") else email,
                    placeholder = if (state.isAdmin) "Enter email name" else "Enter your college email",
                    keyboardType = KeyboardType.Email,
                    error = emailError,
                    suffixText = if (state.isAdmin) "@admin.tarc.edu.my" else null,
                    onValueChange = {
                        email = if (state.isAdmin) {
                            "${it.substringBefore('@')}@admin.tarc.edu.my"
                        } else it
                        emailError = null
                    }
                )

                Button(
                    onClick = {
                        val nameToSave = fullName.trim()
                        val emailToSave = email.trim().lowercase(Locale.ROOT)
                        nameError = validateDisplayName(nameToSave)
                        emailError = when {
                            emailToSave.isEmpty() ||
                                (state.isAdmin && emailToSave.substringBefore('@').isBlank()) ->
                                "Email is required."
                            else -> null
                        }

                        if (nameError != null || emailError != null) {
                            messageIsSuccess = false
                        } else if (nameToSave == profile?.fullName?.trim() &&
                            emailToSave == state.email.trim().lowercase(Locale.ROOT)
                        ) {
                            messageDialog = "No changes to save."
                            messageIsSuccess = false
                        } else if (state.isAdmin && !AdminEmailPattern.matches(emailToSave)) {
                            emailError = "Use an admin.tarc.edu.my email."
                        } else if (!state.isAdmin && !CollegeEmailPattern.matches(emailToSave)) {
                            emailError = "Use a student.tarc.edu.my or tutor.tarc.edu.my email."
                        } else {
                            previousEmailForSave = state.email
                            pendingAction = "profile"
                            vm.saveProfile(nameToSave, emailToSave)
                        }
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfileBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (state.isBusy) "Saving..." else "Save Changes", fontSize = 16.sp)
                }
            }
        }

        HoverCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Membership",
                    color = ProfileText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                Text("Status: $membershipStatus", color = ProfileText)
                Text(
                    "Member since: ${formatMemberSince(profile?.createdAt.orEmpty())}",
                    color = ProfileMuted
                )
            }
        }

        HoverCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Change Password",
                    color = ProfileText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )

                PasswordField(
                    label = "Current password",
                    value = currentPassword,
                    error = currentPasswordError,
                    visible = currentPasswordVisible,
                    onToggleVisibility = {
                        currentPasswordVisible = !currentPasswordVisible
                    },
                    onValueChange = {
                        currentPassword = it
                        currentPasswordError = null
                        passwordRequestError = null
                        vm.clearMessage()
                    }
                )

                PasswordField(
                    label = "New password",
                    value = newPassword,
                    error = newPasswordError,
                    visible = newPasswordVisible,
                    onToggleVisibility = {
                        newPasswordVisible = !newPasswordVisible
                    },
                    onValueChange = {
                        newPassword = it
                        newPasswordError = null
                        passwordRequestError = null
                        vm.clearMessage()
                    }
                )

                PasswordField(
                    label = "Confirm new password",
                    value = confirmPassword,
                    error = confirmPasswordError,
                    visible = confirmPasswordVisible,
                    onToggleVisibility = {
                        confirmPasswordVisible = !confirmPasswordVisible
                    },
                    onValueChange = {
                        confirmPassword = it
                        confirmPasswordError = null
                        passwordRequestError = null
                        vm.clearMessage()
                    }
                )

                Button(
                    onClick = {
                        currentPasswordError = if (currentPassword.isBlank())
                            "Current password is required." else null
                        newPasswordError = when {
                            newPassword.isBlank() -> "New password is required."
                            newPassword == currentPassword ->
                                "New password must be different from current password."
                            newPassword.length < 6 -> "New password must be at least 6 characters."
                            else -> null
                        }
                        confirmPasswordError = when {
                            confirmPassword.isBlank() -> "Please confirm your new password."
                            newPassword != confirmPassword -> "The new passwords do not match."
                            else -> null
                        }

                        if (currentPasswordError == null &&
                            newPasswordError == null && confirmPasswordError == null
                        ) {
                            pendingAction = "password"
                            passwordRequestError = null
                            vm.changePassword(currentPassword, newPassword)
                        } else {
                            passwordRequestError = null
                        }
                    },
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ProfileBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (state.isBusy) "Updating..." else "Update Password", fontSize = 16.sp)
                }
                passwordRequestError?.let { InlineError(it) }
            }
        }

        HoverCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Account",
                    color = ProfileText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )

                OutlinedButton(
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    enabled = !state.isBusy,
                    border = BorderStroke(1.dp, ProfileBlue),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ProfileBlue)
                ) {
                    Text("Log out", fontSize = 16.sp)
                }

                if (state.isDemoAccount) {
                    Text(
                        "Demo accounts cannot be deleted.",
                        color = ProfileMuted,
                        fontSize = 13.sp
                    )
                } else {
                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        enabled = !state.isBusy,
                        border = BorderStroke(1.dp, DangerRed),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                    ) {
                        Text("Delete account", fontSize = 16.sp)
                    }
                }
            }
        }
    }

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
    ) { data ->
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            color = ProfileText,
            shape = RoundedCornerShape(10.dp),
            shadowElevation = 4.dp
        ) {
            Text(data.visuals.message, color = Color.White, fontSize = 15.sp,
                modifier = Modifier.padding(14.dp))
        }
    }
    }

    messageDialog?.let { message ->
        AlertDialog(
            onDismissRequest = {
                messageDialog = null
                vm.clearMessage()
            },
            title = {
                Text(if (messageIsSuccess) "Success" else "Please check")
            },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        messageDialog = null
                        vm.clearMessage()
                    }
                ) {
                    Text("OK", color = ProfileBlue)
                }
            }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Log out?") },
            text = { Text("Are you sure you want to log out?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        vm.signOut()
                    }
                ) {
                    Text("Log out", color = ProfileBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = ProfileText)
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete account?") },
            text = {
                Text("This permanently deletes your account and profile.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        vm.deleteAccount()
                    }
                ) {
                    Text("Delete", color = DangerRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = ProfileText)
                }
            }
        )
    }
}

@Composable
private fun PasswordField(
    label: String,
    value: String,
    error: String? = null,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        isError = error != null,
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (visible) {
                        Icons.Filled.VisibilityOff
                    } else {
                        Icons.Filled.Visibility
                    },
                    contentDescription = if (visible) "Hide password" else "Show password",
                    tint = ProfileMuted
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ProfileText,
            unfocusedTextColor = ProfileText,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = ProfileBlue,
            unfocusedBorderColor = Color(0xFFD3DDEB),
            focusedLabelColor = ProfileBlue,
            cursorColor = ProfileBlue
        )
    )
    error?.let { InlineError(it) }
    }
}

@Composable
private fun HoverCard(content: @Composable () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(interactionSource),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hovered) HoverColor else Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (hovered) 4.dp else 1.dp
        )
    ) {
        content()
    }
}

@Composable
private fun ProfileField(
    label: String,
    value: String,
    placeholder: String,
    error: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    suffixText: String? = null,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            color = ProfileText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = ProfileMuted) },
            suffix = suffixText?.let { fixedSuffix ->
                { Text(fixedSuffix, color = ProfileMuted, fontSize = 14.sp) }
            },
            modifier = Modifier.fillMaxWidth(),
            isError = error != null,
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ProfileText,
                unfocusedTextColor = ProfileText,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = ProfileBlue,
                unfocusedBorderColor = Color(0xFFD3DDEB),
                cursorColor = ProfileBlue
            )
        )
        error?.let { InlineError(it) }
    }
}

@Composable
private fun InlineError(message: String) {
    Text(message, color = DangerRed, fontSize = 12.sp)
}

private fun formatMemberSince(createdAt: String): String {
    if (createdAt.isBlank()) return "—"

    return runCatching {
        Instant.parse(createdAt)
            .atZone(ZoneId.systemDefault())
            .format(
                DateTimeFormatter.ofPattern(
                    "MMMM d, yyyy",
                    Locale.getDefault()
                )
            )
    }.getOrElse {
        createdAt.take(10)
    }
}

internal fun uriToJpeg(context: Context, uri: Uri): ByteArray {
    val original = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it)
    } ?: error("Could not open the selected photo.")

    val maxDimension = maxOf(original.width, original.height)
    val scale = min(1f, 1024f / maxDimension)

    val resized = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            original,
            (original.width * scale).toInt(),
            (original.height * scale).toInt(),
            true
        )
    } else {
        original
    }

    val output = ByteArrayOutputStream()
    resized.compress(Bitmap.CompressFormat.JPEG, 85, output)

    if (resized !== original) resized.recycle()
    original.recycle()

    return output.toByteArray()
}
