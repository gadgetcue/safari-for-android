package com.ios.safari.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ios.safari.ui.theme.SafariTheme
import com.ios.safari.ui.theme.SafariTypography

/** The box for a site that asks for a user name and password before it shows anything. */
@Composable
fun SignInDialog(message: String, onSignIn: (name: String, password: String) -> Unit, onCancel: () -> Unit) {
    val colors = SafariTheme.colors
    var name by remember(message) { mutableStateOf("") }
    var password by remember(message) { mutableStateOf("") }
    IosAlertDialog(
        title = "Sign In",
        message = message,
        confirmText = "Sign In",
        onConfirm = { onSignIn(name, password) },
        onDismiss = onCancel
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false, true).forEach { secret ->
                val value = if (secret) password else name
                BasicTextField(
                    value = value,
                    onValueChange = { if (secret) password = it else name = it },
                    singleLine = true,
                    textStyle = SafariTypography.subheadline.copy(color = colors.label),
                    cursorBrush = SolidColor(colors.accent),
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (secret) KeyboardType.Password else KeyboardType.Email,
                        autoCorrectEnabled = false,
                        imeAction = if (secret) ImeAction.Go else ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onGo = { onSignIn(name, password) }),
                    decorationBox = { inner ->
                        Box {
                            if (value.isEmpty()) Text(if (secret) "Password" else "User Name", style = SafariTypography.subheadline, color = colors.tertiaryLabel)
                            inner()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.cardBackground)
                        .border(0.7.dp, colors.separator, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
        }
    }
}

/** What the box says, with a warning where the password would travel unprotected. */
fun signInMessage(host: String, secure: Boolean): String =
    "$host requires a user name and password." + if (secure) "" else " The connection is not private."
