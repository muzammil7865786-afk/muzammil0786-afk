package com.example.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.PendingPasswordPrompt
import com.example.ui.theme.ChromeDarkAccentBlue
import com.example.ui.theme.ChromeLightAccentBlue
import com.example.ui.theme.GoogleBlue
import com.example.ui.theme.GoogleGreen
import com.example.ui.theme.GoogleRed
import com.example.ui.theme.GoogleYellow
import com.example.ui.theme.LocalAuroraPalette

/**
 * Authentic Google Chrome Android top floating "Save password?" message popup.
 * Slides down smoothly below the status bar with compact header, expandable edit fields,
 * Never / No thanks, and Chrome-blue Save button.
 */
@Composable
fun SavePasswordBanner(
    prompt: PendingPasswordPrompt?,
    onSave: (username: String, password: String) -> Unit,
    onNever: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAuroraPalette.current
    val chromeCardBg = if (palette.isDark) Color(0xFF2D2E30) else Color(0xFFFFFFFF)
    val chromePrimaryText = if (palette.isDark) Color(0xFFE8EAED) else Color(0xFF202124)
    val chromeSecondaryText = if (palette.isDark) Color(0xFF9AA0A6) else Color(0xFF5F6368)
    val chromeBorder = if (palette.isDark) Color(0xFF3C4043) else Color(0xFFDADCE0)
    val chromeBlue = if (palette.isDark) ChromeDarkAccentBlue else ChromeLightAccentBlue
    val onChromeBlue = if (palette.isDark) Color(0xFF202124) else Color.White

    AnimatedVisibility(
        visible = prompt != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioLowBouncy)
        ) + fadeIn(),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = spring(stiffness = Spring.StiffnessMedium)
        ) + fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (prompt != null) {
            var username by remember(prompt) { mutableStateOf(prompt.username) }
            var password by remember(prompt) { mutableStateOf(prompt.password) }
            var showPassword by remember(prompt) { mutableStateOf(false) }
            var expanded by remember(prompt) { mutableStateOf(false) }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    color = chromeCardBg,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, chromeBorder),
                    shadowElevation = 14.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .testTag("save_password_popup")
                ) {
                    Column(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp)
                    ) {
                        // Top Chrome-style Password Manager bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Google Password Manager key emblem
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(chromeBlue.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = chromeBlue,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { expanded = !expanded }
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = stringResource(
                                        if (prompt.isUpdate) R.string.pw_update_title else R.string.pw_save_title
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 16.sp
                                    ),
                                    color = chromePrimaryText
                                )
                                Text(
                                    text = buildString {
                                        if (username.isNotBlank()) {
                                            append(username)
                                            append(" • ")
                                        }
                                        append(prompt.host)
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                                    color = chromeSecondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = { expanded = !expanded },
                                modifier = Modifier.testTag("save_password_expand")
                            ) {
                                Icon(
                                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    contentDescription = if (expanded) "Hide details" else "Edit details",
                                    tint = chromeSecondaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("save_password_close")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.btn_close),
                                    tint = chromeSecondaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Compact preview password row when collapsed, editable fields when expanded
                        if (!expanded) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 52.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showPassword) password else "•".repeat(password.length.coerceIn(6, 14)),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        letterSpacing = if (showPassword) 0.sp else 2.sp
                                    ),
                                    color = chromePrimaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { showPassword = !showPassword },
                                    modifier = Modifier.testTag("save_password_toggle_eye")
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = stringResource(
                                            if (showPassword) R.string.cd_hide_password else R.string.cd_show_password
                                        ),
                                        tint = chromeSecondaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(
                                modifier = Modifier.padding(start = 4.dp, end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { username = it },
                                    label = { Text(stringResource(R.string.pw_username_label)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = chromeBlue,
                                        unfocusedBorderColor = chromeBorder,
                                        focusedTextColor = chromePrimaryText,
                                        unfocusedTextColor = chromePrimaryText
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_password_username")
                                )
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = { Text(stringResource(R.string.pw_password_label)) },
                                    singleLine = true,
                                    visualTransformation = if (showPassword) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = stringResource(
                                                    if (showPassword) R.string.cd_hide_password else R.string.cd_show_password
                                                ),
                                                tint = chromeSecondaryText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = chromeBlue,
                                        unfocusedBorderColor = chromeBorder,
                                        focusedTextColor = chromePrimaryText,
                                        unfocusedTextColor = chromePrimaryText
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("save_password_field")
                                )
                            }
                        }

                        // Subtle Google Password Manager colored divider dot row + Chrome actions
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(GoogleBlue, GoogleRed, GoogleYellow, GoogleGreen).forEach { dotColor ->
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Encrypted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chromeSecondaryText
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = onNever,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("save_password_never")
                                ) {
                                    Text(
                                        text = stringResource(R.string.pw_never_button),
                                        color = chromeSecondaryText,
                                        fontSize = 13.sp
                                    )
                                }
                                Button(
                                    onClick = { onSave(username, password) },
                                    enabled = password.isNotBlank(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = chromeBlue,
                                        contentColor = onChromeBlue
                                    ),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("save_password_confirm")
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (prompt.isUpdate) R.string.pw_update_button else R.string.pw_save_button
                                        ),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
