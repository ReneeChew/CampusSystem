package com.example.campussystem.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.campussystem.Data.AuthRepository
import com.example.campussystem.Model.Profile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val userId: String? = null,
    val email: String = "",
    val isAdmin: Boolean = false,
    val isDemoAccount: Boolean = false,
    val isSignUp: Boolean = false,
    val isBusy: Boolean = false,
    val isRestoringSession: Boolean = true,
    val message: String? = null,
    val profile: Profile? = null,
    val avatarBytes: ByteArray? = null
)

class AuthViewModel : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                if (AuthRepository.currentUserId() != null) {
                    loadProfile()
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    message = friendlyError(e)
                )
            } finally {
                _state.value = _state.value.copy(
                    isRestoringSession = false
                )
            }
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun toggleSignUp() {
        _state.value = _state.value.copy(
            isSignUp = !_state.value.isSignUp,
            message = null
        )
    }

    fun signIn(email: String, password: String) = runTask {
        AuthRepository.signIn(email, password)
        loadProfile("Signed in.")
    }

    fun demoLogin(isAdmin: Boolean) = runTask {
        AuthRepository.demoLogin(isAdmin)
        loadProfile(if (isAdmin) "Signed in as Demo Admin." else "Signed in as Demo User.")
    }

    fun register(name: String, email: String, password: String) = runTask(errorContext = "register") {
        AuthRepository.register(name, email, password)

        if (AuthRepository.currentUserId() == null) {
            _state.value = _state.value.copy(
                isSignUp = false,
                message = "Account created. Confirm your email, then sign in."
            )
        } else {
            loadProfile("Registered successfully.")
        }
    }

    fun saveProfile(name: String, email: String) = runTask(errorContext = "save_profile") {
        val userId = AuthRepository.currentUserId()
            ?: error("Please sign in again.")

        val emailChangeRequested =
            AuthRepository.updateProfile(userId, name, email)

        loadProfile(
            if (emailChangeRequested) {
                "Profile saved. Check your email to confirm the email change."
            } else {
                "Profile updated."
            }
        )
    }

    fun uploadAvatar(jpegBytes: ByteArray) = runTask(errorContext = "upload_avatar") {
        val userId = AuthRepository.currentUserId()
            ?: error("Please sign in again.")

        AuthRepository.uploadAvatar(userId, jpegBytes)
        _state.value = _state.value.copy(
            profile = _state.value.profile?.copy(avatarPath = "registered-avatar"),
            avatarBytes = jpegBytes,
            message = "Profile photo saved."
        )
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String
    ) = runTask(errorContext = "change_password") {
        AuthRepository.changePassword(
            currentPassword = currentPassword,
            newPassword = newPassword
        )

        _state.value = _state.value.copy(
            message = "Password changed successfully."
        )
    }

    fun signOut() = runTask {
        AuthRepository.signOut()
        _state.value = AuthUiState(
            isRestoringSession = false,
            message = "Logged out."
        )
    }

    fun deleteAccount() = runTask {
        check(!AuthRepository.isDemoAccount()) {
            "Demo accounts cannot be deleted."
        }

        AuthRepository.deleteOwnAccount()
        _state.value = AuthUiState(
            isRestoringSession = false,
            message = "Account deleted."
        )
    }

    private suspend fun loadProfile(message: String? = null) {
        val userId = AuthRepository.currentUserId()
            ?: error("No signed-in user.")

        val profile = AuthRepository.getProfile(userId)

        val avatarBytes = profile.avatarPath?.let { path ->
            runCatching {
                AuthRepository.downloadAvatar(path)
            }.getOrNull()
        }

        _state.value = AuthUiState(
            userId = userId,
            email = AuthRepository.currentEmail(),
            isAdmin = AuthRepository.isAdmin(),
            isDemoAccount = AuthRepository.isDemoAccount(),
            isRestoringSession = false,
            message = message,
            profile = profile,
            avatarBytes = avatarBytes
        )
    }

    private fun runTask(
        errorContext: String? = null,
        task: suspend () -> Unit
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                isBusy = true,
                message = null
            )

            try {
                task()
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    message = friendlyError(e, errorContext)
                )
            } finally {
                _state.value = _state.value.copy(
                    isBusy = false,
                    isRestoringSession = false
                )
            }
        }
    }

    private fun friendlyError(
        error: Exception,
        context: String? = null
    ): String {
        val details = error.message.orEmpty().lowercase()

        return when {
            "current password is incorrect" in details ->
                error.message.orEmpty()

            "could not verify current password" in details ->
                error.message.orEmpty()

            "new password must be different" in details ->
                error.message.orEmpty()

            "supabase rejected the new password" in details ->
                "Supabase rejected the new password. Check the password rules in Auth settings."

            "supabase could not update the password" in details ->
                error.message.orEmpty()

            context == "register" &&
                    ("user_already_exists" in details ||
                            "already registered" in details ||
                            "already exists" in details) ->
                "An account with this email already exists. Please sign in."

            context == "register" && "signup_disabled" in details ->
                "Registration is disabled in Supabase Auth settings."

            context == "register" && "invalid_email" in details ->
                "Supabase rejected this email address."

            context == "register" && "email_address_invalid" in details ->
                "Supabase rejected this email address. Check the Auth email settings for this project."

            context == "register" && "over_email_send_rate_limit" in details ->
                "Supabase email limit reached. Turn off Confirm email for demo accounts or configure custom SMTP."

            context == "register" && "email_address_not_authorized" in details ->
                "Supabase cannot send to this address with the default email service. Configure custom SMTP or turn off Confirm email."

            "could not connect" in details ||
                    "unable to resolve host" in details ||
                    "failed to connect" in details ||
                    "network" in details ->
                "Could not connect. Check your internet and try again."

            context == "change_password" &&
                    ("invalid_credentials" in details ||
                            "invalid login credentials" in details) ->
                "Current password is incorrect."

            "invalid_credentials" in details ||
                    "invalid login credentials" in details ->
                "The email or password is incorrect."

            "email or password is incorrect" in details ->
                "The email or password is incorrect."

            "too many attempts" in details ->
                error.message.orEmpty()

            "new password must be at least" in details ->
                error.message.orEmpty()

            "weak_password" in details ||
                    "password should" in details ||
                    "password must" in details ->
                "Supabase rejected the new password. Check the password rules in Auth settings."

            "email_not_confirmed" in details ||
                    "email not confirmed" in details ->
                "Please confirm your email before signing in."

            "requested function was not found" in details ->
                "This action is not available yet."

            context == "register" ->
                "Registration failed: ${error.message ?: "Unknown error"}"

            context == "change_password" ->
                "Password change failed: ${error.message ?: "Unknown error"}"

            context == "upload_avatar" ->
                "Photo upload failed: ${error.message ?: "Unknown error"}"

            context == "save_profile" ->
                error.message ?: "Profile update failed."

            else ->
                ""
        }
    }
}
