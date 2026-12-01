package vn.hcmut.culesverse.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.BuildConfig
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.data.remote.LoginRequest
import vn.hcmut.culesverse.data.remote.RegisterRequest
import vn.hcmut.culesverse.data.remote.SessionResponse
import vn.hcmut.culesverse.ui.LocalNav
import vn.hcmut.culesverse.ui.Routes
import vn.hcmut.culesverse.ui.common.BlueButton
import vn.hcmut.culesverse.ui.common.BorderButton
import vn.hcmut.culesverse.ui.common.FilterPill
import vn.hcmut.culesverse.ui.common.Logo
import vn.hcmut.culesverse.ui.common.Screen
import vn.hcmut.culesverse.ui.common.call
import vn.hcmut.culesverse.ui.common.rememberMessage
import vn.hcmut.culesverse.ui.openTab
import vn.hcmut.culesverse.ui.theme.Blue
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted

/** FR-15: sign in, or create an account and sign in right after. */
class SignInViewModel : ViewModel() {
    var busy by mutableStateOf(false)
        private set

    fun signIn(email: String, password: String, onResult: (error: String?) -> Unit) = authenticate(onResult) {
        call { login(LoginRequest(email.trim(), password)) }
    }

    fun register(name: String, email: String, password: String, onResult: (error: String?) -> Unit) = authenticate(onResult) {
        call { register(RegisterRequest(email.trim(), password, name.trim())) }
            .mapCatching { call { login(LoginRequest(email.trim(), password)) }.getOrThrow() }
    }

    private fun authenticate(onResult: (String?) -> Unit, block: suspend () -> Result<SessionResponse>) {
        busy = true
        viewModelScope.launch {
            block()
                .onSuccess { CulesApp.container.session.save(it); onResult(null) }
                .onFailure { onResult(it.message ?: "Could not sign in") }
            busy = false
        }
    }
}

/** Figma 10: Sign in. Also shown inside the Profile tab for guests (without the back arrow). */
@Composable
fun SignInScreen(showBack: Boolean = true) {
    val nav = LocalNav.current
    Screen("Sign in", onBack = if (showBack) ({ nav.popBackStack() }) else null) {
        SignInForm(onDone = { if (showBack) nav.popBackStack() })
    }
}

@Composable
private fun SignInForm(onDone: () -> Unit, vm: SignInViewModel = viewModel()) {
    val nav = LocalNav.current
    val message = rememberMessage()
    var creating by remember { mutableStateOf(false) }
    val name = rememberTextFieldState()
    val email = rememberTextFieldState()
    val password = rememberTextFieldState()
    var showServer by remember { mutableStateOf(false) }
    val onResult: (String?) -> Unit = { error -> if (error == null) onDone() else message(error) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo(onBlue = false, size = 36.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "Sign in to vote, comment, review venues, and join watch parties.",
            color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))

        if (creating) LabeledField("Display name", name, "How other fans see you")
        LabeledField("Email", email, "name@example.com", KeyboardType.Email)
        LabeledField("Password", password, "Enter your password", isPassword = true)
        Spacer(Modifier.height(16.dp))

        if (creating) {
            BlueButton("Create account", { vm.register(name.text.toString(), email.text.toString(), password.text.toString(), onResult) }, Modifier.fillMaxWidth(), enabled = !vm.busy)
            Spacer(Modifier.height(12.dp))
            BorderButton("I already have an account", { creating = false })
        } else {
            BlueButton("Sign in", { vm.signIn(email.text.toString(), password.text.toString(), onResult) }, Modifier.fillMaxWidth(), enabled = !vm.busy)
            Spacer(Modifier.height(12.dp))
            BorderButton("Create an account", { creating = true })
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Continue as guest",
            color = Blue, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { nav.openTab(Routes.NEWS) }.padding(8.dp),
        )

        // Demo helpers: one-tap sign-in with the seeded accounts (only when demo.password is set).
        if (BuildConfig.DEMO_PASSWORD.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Demo accounts", color = Muted, fontSize = 12.sp)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Fan" to "fan1", "Moderator" to "moderator", "Admin" to "admin").forEach { (label, user) ->
                    FilterPill(label, selected = false) { vm.signIn("$user@culesverse.local", BuildConfig.DEMO_PASSWORD, onResult) }
                }
            }
        }
        Text("Server settings", color = Muted, fontSize = 12.sp, modifier = Modifier.clickable { showServer = true }.padding(12.dp))
    }
    if (showServer) ServerDialog { showServer = false }
}

/** Label above a rounded outlined field, as in the design. Passwords are masked. */
@Composable
private fun LabeledField(
    label: String, state: TextFieldState, placeholder: String,
    keyboard: KeyboardType = KeyboardType.Text, isPassword: Boolean = false,
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(label, fontWeight = FontWeight.Medium, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        val shape = RoundedCornerShape(12.dp)
        val colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = Line)
        val hint = @Composable { Text(placeholder, color = Muted) }
        if (isPassword) {
            OutlinedSecureTextField(state = state, placeholder = hint, shape = shape, colors = colors, modifier = Modifier.fillMaxWidth())
        } else {
            OutlinedTextField(
                state = state,
                placeholder = hint,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                shape = shape,
                colors = colors,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
