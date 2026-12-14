package com.example.campussystem.Screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campussystem.Data.DemoPasswordStore
import com.example.campussystem.Data.RegisteredAccountRepository
import com.example.campussystem.ViewModel.AuthUiState
import com.example.campussystem.ViewModel.AuthViewModel
import kotlinx.coroutines.launch

private val PageBackground = Color(0xFFE8EEFA)
private val MainText = Color(0xFF202A3A)
private val MutedText = Color(0xFF687386)
private val ButtonBlue = Color(0xFF314A75)
private val ErrorRed = Color(0xFFB42318)
private val BoxText = Color(0xFF1769AA)

private fun validateFullName(name: String): String? {
    val trimmed = name.trim()

    if (trimmed.isEmpty()) {
        return "Full name is required."
    }

    if (trimmed.any { it.isDigit() }) {
        return "Full name cannot contain numbers."
    }

    val validNameRegex = Regex("^[a-zA-Z\\s'-/@]{2,50}$")

    if (!validNameRegex.matches(trimmed)) {
        return "Full name can only contain letters, spaces, hyphens, apostrophes, / or @."
    }

    return null
}

@Composable
fun AuthScreen(state: AuthUiState, vm: AuthViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by rememberSaveable { mutableStateOf("") }

    var loginEmail by rememberSaveable { mutableStateOf("") }
    var loginPassword by rememberSaveable { mutableStateOf("") }
    var loginPasswordVisible by rememberSaveable { mutableStateOf(false) }

    var registerEmail by rememberSaveable { mutableStateOf("") }
    var registerPassword by rememberSaveable { mutableStateOf("") }
    var registerPasswordVisible by rememberSaveable { mutableStateOf(false) }

    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var emailError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }

    val switchMode = {
        name = ""
        loginEmail = ""
        loginPassword = ""
        loginPasswordVisible = false
        registerEmail = ""
        registerPassword = ""
        registerPasswordVisible = false
        nameError = null
        emailError = null
        passwordError = null
        vm.clearMessage()
        vm.toggleSignUp()
    }

    if (state.isSignUp) {
        RegisterColumn(
            state = state,
            name = name,
            onNameChange = { input ->
                name = input.filter {
                    it.isLetter() || it == ' ' || it == '-' ||
                            it == '\'' || it == '/' || it == '@'
                }
                nameError = null
                vm.clearMessage()
            },
            email = registerEmail,
            onEmailChange = {
                registerEmail = it
                emailError = null
                vm.clearMessage()
            },
            password = registerPassword,
            onPasswordChange = {
                registerPassword = it
                passwordError = null
                vm.clearMessage()
            },
            passwordVisible = registerPasswordVisible,
            onTogglePassword = {
                registerPasswordVisible = !registerPasswordVisible
            },
            nameError = nameError,
            emailError = emailError,
            passwordError = passwordError,
            onRegister = {
                nameError = validateFullName(name)

                val emailPattern =
                    Regex("^[A-Za-z0-9._%+-]+@(student|tutor)\\.tarc\\.edu\\.my$")

                emailError = when {
                    registerEmail.isBlank() ->
                        "Email is required."
                    !emailPattern.matches(registerEmail.trim().lowercase()) ->
                        "Use a student.tarc.edu.my or tutor.tarc.edu.my email."
                    else -> null
                }

                passwordError = when {
                    registerPassword.isBlank() ->
                        "Password is required."
                    registerPassword.length < 6 ->
                        "Password must be at least 6 characters."
                    else -> null
                }

                if (nameError == null && emailError == null && passwordError == null) {
                    vm.register(name, registerEmail, registerPassword)
                }
            },
            onSwitchToLogin = switchMode
        )
    } else {
        LoginColumn(
            state = state,
            email = loginEmail,
            onEmailChange = {
                loginEmail = it
                emailError = null
                vm.clearMessage()
            },
            password = loginPassword,
            onPasswordChange = {
                loginPassword = it
                passwordError = null
                vm.clearMessage()
            },
            passwordVisible = loginPasswordVisible,
            onTogglePassword = {
                loginPasswordVisible = !loginPasswordVisible
            },
            emailError = emailError,
            passwordError = passwordError,
            onSignIn = {
                vm.clearMessage()

                emailError = if (loginEmail.isBlank()) {
                    "College email is required."
                } else null

                passwordError = if (loginPassword.isBlank()) {
                    "Password is required."
                } else null

                if (emailError == null && passwordError == null) {
                    vm.signIn(loginEmail, loginPassword)
                }
            },
            onAdminDemo = {
                scope.launch {
                    val demoEmail = runCatching {
                        RegisteredAccountRepository.demoEmail(true)
                    }.getOrNull() ?: DemoPasswordStore.get(context, "demo_admin_email").orEmpty()
                    loginEmail = demoEmail
                    loginPassword = DemoPasswordStore.get(context, demoEmail)
                        ?: DemoPasswordStore.get(context, "demo_admin_password")
                        ?: DemoPasswordStore.get(context, "admin@admin.tarc.edu.my")
                        ?: "admin1234"
                        ?: ""
                    loginPasswordVisible = false
                    emailError = null
                    passwordError = null
                    vm.clearMessage()
                }
            },
            onUserDemo = {
                scope.launch {
                    val demoEmail = runCatching {
                        RegisteredAccountRepository.demoEmail(false)
                    }.getOrNull() ?: DemoPasswordStore.get(context, "demo_user_email").orEmpty()
                    loginEmail = demoEmail
                    loginPassword = DemoPasswordStore.get(context, demoEmail)
                        ?: DemoPasswordStore.get(context, "demo_user_password")
                                ?: "user123"
                                ?: ""
                    loginPasswordVisible = false
                    emailError = null
                    passwordError = null
                    vm.clearMessage()
                }
            },
            onSwitchToRegister = switchMode
        )
    }
}

@Composable
private fun LoginColumn(
    state: AuthUiState,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePassword: () -> Unit,
    emailError: String?,
    passwordError: String?,
    onSignIn: () -> Unit,
    onAdminDemo: () -> Unit,
    onUserDemo: () -> Unit,
    onSwitchToRegister: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp)
            .padding(top = 80.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Header("Welcome Back", "Sign in to your account")
        Spacer(Modifier.height(36.dp))

        AuthField(
            label = "Email",
            value = email,
            onValueChange = onEmailChange,
            placeholder = "name@student.tarc.edu.my",
            keyboardType = KeyboardType.Email,
            error = emailError
        )

        Spacer(Modifier.height(12.dp))

        AuthField(
            label = "Password",
            value = password,
            onValueChange = onPasswordChange,
            placeholder = "Enter your password",
            keyboardType = KeyboardType.Password,
            isPassword = true,
            passwordVisible = passwordVisible,
            onTogglePassword = onTogglePassword,
            error = passwordError
        )

        Spacer(Modifier.height(20.dp))

        state.message?.takeUnless {
            it == "Logged out." || it == "Account deleted."
        }?.let {
            ErrorText(it)
            Spacer(Modifier.height(2.dp))
        }

        Button(
            onClick = onSignIn,
            enabled = !state.isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ButtonBlue,
                contentColor = Color.White
            )
        ) {
            Text(if (state.isBusy) "Please wait..." else "Sign In", fontSize = 16.sp)
        }

        Spacer(Modifier.height(23.dp))

        Text(
            "QUICK DEMO LOGIN",
            color = MutedText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onAdminDemo,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, BoxText),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = BoxText
                )
            ) {
                Text("Login as Admin", fontSize = 15.sp)
            }

            OutlinedButton(
                onClick = onUserDemo,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, BoxText),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = BoxText
                )
            ) {
                Text("Login as User", fontSize = 15.sp)
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Don't have an account? ", color = MutedText)
            TextButton(onClick = onSwitchToRegister) {
                Text(
                    "Sign up",
                    color = Color(0xFF2878BB),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun RegisterColumn(
    state: AuthUiState,
    name: String,
    onNameChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onTogglePassword: () -> Unit,
    nameError: String?,
    emailError: String?,
    passwordError: String?,
    onRegister: () -> Unit,
    onSwitchToLogin: () -> Unit
) {
    val duplicateEmailMessage = state.message?.takeIf {
        it.startsWith("An account with this email already exists.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp)
            .padding(top = 80.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Header("Create Account", "Register your account")
        Spacer(Modifier.height(36.dp))

        AuthField(
            label = "Full name",
            value = name,
            onValueChange = onNameChange,
            placeholder = "Enter your full name",
            error = nameError
        )

        Spacer(Modifier.height(12.dp))

        AuthField(
            label = "College email",
            value = email,
            onValueChange = onEmailChange,
            placeholder = "name@student.tarc.edu.my",
            keyboardType = KeyboardType.Email,
            error = emailError ?: duplicateEmailMessage
        )

        Spacer(Modifier.height(12.dp))

        AuthField(
            label = "Password",
            value = password,
            onValueChange = onPasswordChange,
            placeholder = "At least 6 characters",
            keyboardType = KeyboardType.Password,
            isPassword = true,
            passwordVisible = passwordVisible,
            onTogglePassword = onTogglePassword,
            error = passwordError
        )

        Spacer(Modifier.height(20.dp))

        state.message?.takeUnless {
            it == duplicateEmailMessage || it == "Logged out." ||
                it == "Account deleted."
        }?.let {
            ErrorText(it)
            Spacer(Modifier.height(2.dp))
        }

        Button(
            onClick = onRegister,
            enabled = !state.isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ButtonBlue,
                contentColor = Color.White
            )
        ) {
            Text(if (state.isBusy) "Please wait..." else "Create Account", fontSize = 16.sp)
        }

        Spacer(Modifier.height(20.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Already have an account? ", color = MutedText)
            TextButton(onClick = onSwitchToLogin) {
                Text(
                    "Sign in",
                    color = Color(0xFF2878BB),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Text(
        text = title,
        color = MainText,
        fontSize = 40.sp,
        fontWeight = FontWeight.Bold
    )
    Spacer(Modifier.height(4.dp))
    Text(text = subtitle, color = MutedText, fontSize = 16.sp)
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePassword: () -> Unit = {},
    error: String? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = Color(0xFF44546A),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))

        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = Color(0xFF718096)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else {
                VisualTransformation.None
            },
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            trailingIcon = if (isPassword) {
                {
                    IconButton(onClick = onTogglePassword) {
                        Icon(
                            imageVector = if (passwordVisible) {
                                Icons.Filled.VisibilityOff
                            } else {
                                Icons.Filled.Visibility
                            },
                            contentDescription = if (passwordVisible) {
                                "Hide password"
                            } else {
                                "Show password"
                            },
                            tint = MutedText
                        )
                    }
                }
            } else null,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color(0xFF182230),
                unfocusedTextColor = Color(0xFF182230),
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = Color(0xFFD3DDEB),
                unfocusedBorderColor = Color(0xFFD3DDEB),
                cursorColor = ButtonBlue
            )
        )

        error?.let { ErrorText(it) }
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(
        text = message,
        color = ErrorRed,
        fontSize = 12.sp,
        modifier = Modifier.fillMaxWidth()
    )
}
