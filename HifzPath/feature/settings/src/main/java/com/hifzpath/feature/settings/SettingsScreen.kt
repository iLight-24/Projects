package com.hifzpath.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.ui.components.*
import com.hifzpath.core.ui.theme.*

@Composable
fun SettingsScreen(
    onMenuClick: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PageBackground {
        Column(modifier = Modifier.fillMaxSize()) {
            val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()
            HifzPathTopBar(
                topBarState = topBarState,
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.section_display),
                onMenuClick = onMenuClick,
                onProfileClick = { onNavigate("profile") }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SettingsSection(title = stringResource(R.string.section_recitation)) {
                    SwitchSetting(
                        title = stringResource(R.string.auto_transition_title),
                        subtitle = stringResource(R.string.auto_transition_subtitle),
                        checked = uiState.autoTransition,
                        onCheckedChange = { viewModel.updateAutoTransition(it) }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    SwitchSetting(
                        title = stringResource(R.string.always_on_mic_title),
                        subtitle = stringResource(R.string.always_on_mic_subtitle),
                        checked = uiState.alwaysOnMic,
                        onCheckedChange = { viewModel.updateAlwaysOnMic(it) }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    SwitchSetting(
                        title = stringResource(R.string.reveal_on_interim_title),
                        subtitle = stringResource(R.string.reveal_on_interim_subtitle),
                        checked = uiState.revealOnInterim,
                        onCheckedChange = { viewModel.updateRevealOnInterim(it) }
                    )
                }

                SettingsSection(title = stringResource(R.string.section_display)) {
                    SwitchSetting(
                        title = stringResource(R.string.dark_mode_title),
                        subtitle = stringResource(R.string.dark_mode_subtitle),
                        checked = uiState.darkMode,
                        onCheckedChange = { viewModel.updateDarkMode(it) }
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    LanguageSetting(
                        currentLanguage = uiState.language,
                        onLanguageChange = { viewModel.updateLanguage(it) }
                    )
                }

                SettingsSection(title = stringResource(R.string.section_account)) {
                    if (uiState.isSignedIn && !uiState.isAnonymous) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            if (uiState.userName.isNotEmpty()) {
                                Text(
                                    text = uiState.userName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            Text(
                                text = stringResource(R.string.signed_in_as, uiState.userEmail),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { viewModel.signOut() },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text(stringResource(R.string.sign_out))
                        }
                    } else {
                        Text(
                            text = if (uiState.isSignedIn) stringResource(R.string.signed_in_anonymous)
                                   else stringResource(R.string.not_signed_in),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        val context = androidx.compose.ui.platform.LocalContext.current
                        OutlinedButton(
                            onClick = { viewModel.signInWithGoogle(context) },
                            enabled = !uiState.isLoading,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = stringResource(R.string.connect_with_google),
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (!uiState.isSignedIn) {
                            Spacer(Modifier.height(8.dp))
                            GradientButton(
                                text = stringResource(R.string.sign_in_guest),
                                onClick = { viewModel.signInAnonymously() }
                            )
                        }

                        uiState.errorMessage?.let { msg ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                IslamicPatternDivider()
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        SectionHeader(title = title)
        Spacer(modifier = Modifier.height(8.dp))
        HifzPathCard(modifier = Modifier.fillMaxWidth()) {
            Column { content() }
        }
    }
}

@Composable
private fun SwitchSetting(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        )
    }
}

@Composable
private fun LanguageSetting(
    currentLanguage: String,
    onLanguageChange: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Text(
            stringResource(R.string.language_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
        Text(
            stringResource(R.string.language_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LanguageChip(
                label = stringResource(R.string.language_english),
                isSelected = currentLanguage == "en",
                onClick = { onLanguageChange("en") },
                modifier = Modifier.weight(1f)
            )
            LanguageChip(
                label = stringResource(R.string.language_arabic),
                isSelected = currentLanguage == "ar",
                onClick = { onLanguageChange("ar") },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LanguageChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            else MaterialTheme.colorScheme.surface,
            contentColor = if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
