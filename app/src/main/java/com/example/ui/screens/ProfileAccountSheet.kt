package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AccentLime
import com.example.ui.theme.BorderColor
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.RaisedSurface
import com.example.ui.theme.SecondaryText
import com.example.ui.viewmodel.VistaXUiState
import com.example.ui.viewmodel.VistaXViewModel

@Composable
fun ProfileAccountDialog(
    state: VistaXUiState,
    viewModel: VistaXViewModel,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf("nadia@vistax.demo") }
    var password by remember { mutableStateOf("vistax-demo-pass") }
    var showRecovery by remember { mutableStateOf(false) }
    var recoveryCode by remember { mutableStateOf("123456") }
    var newPassword by remember { mutableStateOf("") }
    var recoveryMessage by remember { mutableStateOf<String?>(null) }
    var brandDraft by remember(state.preferences.wordmarkPrefix) {
        mutableStateOf(state.preferences.wordmarkPrefix)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = DarkSurface,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .border(1.dp, BorderColor, RoundedCornerShape(20.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profiles & Settings",
                        style = MaterialTheme.typography.titleLarge,
                        color = PrimaryText,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_profile_dialog")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = PrimaryText)
                    }
                }

                // 1. Profile Switcher
                Text(
                    text = "Switch Profile (Isolated history & My list)",
                    color = SecondaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                state.profiles.forEach { profile ->
                    val selected = profile.id == state.currentProfile.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) RaisedSurface else DarkBackground.copy(alpha = 0.45f))
                            .border(
                                1.dp,
                                if (selected) AccentLime else BorderColor,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { viewModel.selectProfile(profile) }
                            .padding(12.dp)
                            .testTag("select_profile_${profile.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(AccentLime),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profile.name.take(1).uppercase(),
                                color = DarkBackground,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(profile.name, color = PrimaryText, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (profile.isKids) "Kids profile · Filtered catalogue" else "Standard profile · ${profile.preferredGenres.joinToString(", ")}",
                                color = SecondaryText,
                                fontSize = 12.sp
                            )
                        }
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = "Active", tint = AccentLime)
                        }
                    }
                }

                HorizontalDivider(color = BorderColor)

                // 2. Account Auth & Recovery
                Text(
                    text = "Account & Token Storage",
                    color = PrimaryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                if (state.authSession.isSignedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(state.authSession.email, color = PrimaryText, fontSize = 14.sp)
                            Text(
                                "Territory: ${state.authSession.territory} · Keystore AES-GCM token",
                                color = SecondaryText,
                                fontSize = 12.sp
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.signOut() },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Text("Sign out", color = PrimaryText)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentLime,
                            unfocusedBorderColor = BorderColor,
                            focusedTextColor = PrimaryText,
                            unfocusedTextColor = PrimaryText
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentLime,
                            unfocusedBorderColor = BorderColor,
                            focusedTextColor = PrimaryText,
                            unfocusedTextColor = PrimaryText
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.signIn(email, password) },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = DarkBackground),
                            modifier = Modifier.weight(1f).testTag("sign_in_button")
                        ) {
                            Text("Sign in", fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { showRecovery = !showRecovery }) {
                            Text("Recover", color = AccentLime)
                        }
                    }
                    if (showRecovery) {
                        Button(
                            onClick = { viewModel.requestRecovery(email) { recoveryMessage = it } },
                            colors = ButtonDefaults.buttonColors(containerColor = RaisedSurface, contentColor = PrimaryText),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Request Recovery Code")
                        }
                        recoveryMessage?.let {
                            Text(it, color = AccentLime, fontSize = 12.sp)
                        }
                        OutlinedTextField(
                            value = recoveryCode,
                            onValueChange = { recoveryCode = it },
                            label = { Text("Recovery Code") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text("New Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                viewModel.confirmRecovery(email, recoveryCode, newPassword) { res ->
                                    recoveryMessage = res.fold(
                                        onSuccess = { "Password reset confirmed. You can sign in now." },
                                        onFailure = { it.message ?: "Reset failed" }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = DarkBackground),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Confirm Password Reset", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = BorderColor)

                // 3. Subscription Sandbox
                Text(
                    text = "Subscription Sandbox (Test Entitlements)",
                    color = PrimaryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(RaisedSurface)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = AccentLime)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(state.subscription.planName, color = PrimaryText, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (state.subscription.adFree) "Ad-free · Premium episodes unlocked" else "Free tier · Test advert cue shown",
                            color = SecondaryText,
                            fontSize = 12.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.simulateSubscription("plan_free") },
                        modifier = Modifier.weight(1f).testTag("sim_free_plan")
                    ) {
                        Text("Free Tier", color = PrimaryText)
                    }
                    Button(
                        onClick = { viewModel.simulateSubscription("plan_premium") },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = DarkBackground),
                        modifier = Modifier.weight(1f).testTag("sim_premium_plan")
                    ) {
                        Text("Premium Sandbox", fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = BorderColor)

                // 4. Preferences, Connectivity & Branding
                Text("Preferences & Demo Controls", color = PrimaryText, fontWeight = FontWeight.Bold, fontSize = 15.sp)

                PreferenceToggleRow(
                    title = "Personalised recommendations",
                    checked = state.currentProfile.personalizationEnabled,
                    onCheckedChange = { viewModel.setPersonalizationEnabled(it) },
                    testTag = "toggle_personalization"
                )
                PreferenceToggleRow(
                    title = "Captions on by default",
                    checked = state.preferences.captionsDefault,
                    onCheckedChange = { viewModel.setCaptionsDefault(it) },
                    testTag = "toggle_captions_default"
                )
                PreferenceToggleRow(
                    title = "Reduced motion",
                    checked = state.preferences.reducedMotion,
                    onCheckedChange = { viewModel.setReducedMotion(it) },
                    testTag = "toggle_reduced_motion"
                )
                PreferenceToggleRow(
                    title = "Simulate Offline Mode (${state.pendingQueueCount} queued)",
                    checked = state.preferences.simulateOffline,
                    onCheckedChange = { viewModel.setSimulateOffline(it) },
                    testTag = "toggle_offline_sim"
                )

                Text("Schedule Timezone", color = SecondaryText, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Europe/London", "America/New_York", "UTC").forEach { tz ->
                        val active = state.currentProfile.timezoneId == tz
                        OutlinedButton(
                            onClick = { viewModel.setTimezone(tz) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) AccentLime else Color.Transparent,
                                contentColor = if (active) DarkBackground else PrimaryText
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tz.substringAfter('/'), fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = brandDraft,
                        onValueChange = { brandDraft = it },
                        label = { Text("Wordmark prefix") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentLime,
                            unfocusedBorderColor = BorderColor,
                            focusedTextColor = PrimaryText,
                            unfocusedTextColor = PrimaryText
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { viewModel.setWordmarkPrefix(brandDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = RaisedSurface, contentColor = AccentLime)
                    ) {
                        Text("Apply")
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.clearHistory() },
                    modifier = Modifier.fillMaxWidth().testTag("clear_history_button")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = PrimaryText)
                    Spacer(Modifier.width(8.dp))
                    Text("Reset Watch History (${state.currentProfile.name})", color = PrimaryText)
                }
            }
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = PrimaryText, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DarkBackground,
                checkedTrackColor = AccentLime,
                uncheckedThumbColor = SecondaryText,
                uncheckedTrackColor = RaisedSurface
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
