package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.animation.core.snap
import androidx.compose.runtime.LaunchedEffect
import com.example.data.local.AiSettingsState
import com.example.data.local.AppPreferencesState
import com.example.data.local.BackupImportMode
import com.example.data.local.BackupImportPreview
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.model.AiProvider
import com.example.data.model.KeyTestState
import com.example.domain.AdaptiveInsight
import com.example.health.HealthConnectStatus
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.springClickable
import com.example.ui.i18n.AppAccentColor
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.ThemeMode
import com.example.ui.i18n.UnitSystem
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.viewmodel.TodayUiState

enum class ProfileSubmenu {
    BODY_GOALS,
    DESIGN,
    HOMESCREEN,
    AI_KEYS,
    HEALTH_REMINDERS,
    BACKUP,
    PRIVACY_PROMISE
}

@Composable
fun ProfileScreen(
    todayState: TodayUiState,
    adaptiveInsight: AdaptiveInsight,
    appPreferences: AppPreferencesState,
    aiSettings: AiSettingsState,
    vaultSummary: VaultKeySummary,
    keyTestState: KeyTestState,
    localProductCount: Int,
    isRefreshingModels: Boolean,
    healthConnectStatus: HealthConnectStatus,
    healthConnectPermissions: Set<String>,
    grantedHealthPermissions: Set<String>,
    healthReadPermissions: Set<String>,
    healthWritePermissions: Set<String>,
    isSyncingHealthConnect: Boolean,
    pendingBackupPreview: BackupImportPreview?,
    backupError: String?,
    initialSubmenu: ProfileSubmenu? = null,
    onConsumedInitialSubmenu: () -> Unit = {},
    listState: LazyListState,
    onSaveProfile: (UserProfileEntity) -> Unit,
    onToggleGoalEnabled: (Boolean) -> Unit,
    onToggleAdaptive: (Boolean) -> Unit,
    onHealthConnectPermissionResult: (Set<String>) -> Unit,
    onRefreshHealthConnect: () -> Unit,
    onDisableHealthConnect: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onUseHealthConnectActive: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectDesignStyle: (AppDesignStyle) -> Unit,
    onSelectAccentColor: (AppAccentColor) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectUnits: (UnitSystem) -> Unit,
    onToggleShowBreakdown: (Boolean) -> Unit,
    onToggleShowSteps: (Boolean) -> Unit,
    onToggleShowQuickActions: (Boolean) -> Unit,
    onToggleShowMacroCoach: (Boolean) -> Unit,
    onToggleShowMicros: (Boolean) -> Unit,
    onToggleFasting: (Boolean) -> Unit,
    onToggleWater: (Boolean) -> Unit,
    onToggleReminders: (Boolean) -> Unit,
    onExportJson: (Uri) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onImportJson: (Uri) -> Unit,
    onConfirmBackupImport: (BackupImportMode) -> Unit,
    onDismissBackupPreview: () -> Unit,
    onClearBackupError: () -> Unit,
    onDeleteAllLocalData: () -> Unit,
    onSelectProvider: (AiProvider) -> Unit,
    onSelectModel: (AiProvider, String) -> Unit,
    onSaveCustomBaseUrl: (String) -> Unit,
    onRefreshModels: (AiProvider) -> Unit,
    onTestKey: (AiProvider) -> Unit,
    onOpenKeySheet: (AiProvider) -> Unit,
    onDeleteKey: (AiProvider) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    var activeSubmenu by remember { mutableStateOf<ProfileSubmenu?>(initialSubmenu) }

    LaunchedEffect(initialSubmenu) {
        if (initialSubmenu != null) {
            activeSubmenu = initialSubmenu
            onConsumedInitialSubmenu()
        }
    }

    BackHandler(enabled = activeSubmenu != null) {
        activeSubmenu = null
    }

    AnimatedContent(
        targetState = activeSubmenu,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                val forward = targetState != null
                val dir = if (forward) 1 else -1
                (slideInHorizontally(
                    initialOffsetX = { (it * 0.22f * dir).toInt() },
                    animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f)
                ) + fadeIn(spring(stiffness = 440f))) togetherWith
                    (slideOutHorizontally(
                        targetOffsetX = { (-it * 0.16f * dir).toInt() },
                        animationSpec = spring(dampingRatio = 0.86f, stiffness = 440f)
                    ) + fadeOut(spring(stiffness = 460f)))
            }
        },
        label = "profileSubmenuTransition"
    ) { submenu ->
        if (submenu == null) {
            ProfileMinimalHub(
                todayState = todayState,
                appPreferences = appPreferences,
                aiSettings = aiSettings,
                vaultSummary = vaultSummary,
                localProductCount = localProductCount,
                listState = listState,
                onOpenSubmenu = { activeSubmenu = it }
            )
        } else {
            ProfileSubmenuHost(
                submenu = submenu,
                todayState = todayState,
                adaptiveInsight = adaptiveInsight,
                appPreferences = appPreferences,
                aiSettings = aiSettings,
                vaultSummary = vaultSummary,
                keyTestState = keyTestState,
                localProductCount = localProductCount,
                isRefreshingModels = isRefreshingModels,
                healthConnectStatus = healthConnectStatus,
                healthConnectPermissions = healthConnectPermissions,
                grantedHealthPermissions = grantedHealthPermissions,
                healthReadPermissions = healthReadPermissions,
                healthWritePermissions = healthWritePermissions,
                isSyncingHealthConnect = isSyncingHealthConnect,
                pendingBackupPreview = pendingBackupPreview,
                backupError = backupError,
                onBack = { activeSubmenu = null },
                onSaveProfile = onSaveProfile,
                onToggleGoalEnabled = onToggleGoalEnabled,
                onToggleAdaptive = onToggleAdaptive,
                onHealthConnectPermissionResult = onHealthConnectPermissionResult,
                onRefreshHealthConnect = onRefreshHealthConnect,
                onDisableHealthConnect = onDisableHealthConnect,
                onSyncHealthConnect = onSyncHealthConnect,
                onUseHealthConnectActive = onUseHealthConnectActive,
                onSelectTheme = onSelectTheme,
                onSelectDesignStyle = onSelectDesignStyle,
                onSelectAccentColor = onSelectAccentColor,
                onSelectLanguage = onSelectLanguage,
                onSelectUnits = onSelectUnits,
                onToggleShowBreakdown = onToggleShowBreakdown,
                onToggleShowSteps = onToggleShowSteps,
                onToggleShowQuickActions = onToggleShowQuickActions,
                onToggleShowMacroCoach = onToggleShowMacroCoach,
                onToggleShowMicros = onToggleShowMicros,
                onToggleFasting = onToggleFasting,
                onToggleWater = onToggleWater,
                onToggleReminders = onToggleReminders,
                onExportJson = onExportJson,
                onExportCsv = onExportCsv,
                onImportJson = onImportJson,
                onConfirmBackupImport = onConfirmBackupImport,
                onDismissBackupPreview = onDismissBackupPreview,
                onClearBackupError = onClearBackupError,
                onDeleteAllLocalData = onDeleteAllLocalData,
                onSelectProvider = onSelectProvider,
                onSelectModel = onSelectModel,
                onSaveCustomBaseUrl = onSaveCustomBaseUrl,
                onRefreshModels = onRefreshModels,
                onTestKey = onTestKey,
                onOpenKeySheet = onOpenKeySheet,
                onDeleteKey = onDeleteKey
            )
        }
    }
}

@Composable
private fun ProfileMinimalHub(
    todayState: TodayUiState,
    appPreferences: AppPreferencesState,
    aiSettings: AiSettingsState,
    vaultSummary: VaultKeySummary,
    localProductCount: Int,
    listState: LazyListState,
    onOpenSubmenu: (ProfileSubmenu) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val profile = todayState.profile
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val designLabel = when (appPreferences.designStyle) {
        AppDesignStyle.LIQUID_GLASS -> tr(R.string.design_liquid_glass)
        AppDesignStyle.MATERIAL_EXPRESSIVE -> tr(R.string.design_material_expressive)
    }
    val activeHomeModulesCount = listOf(
        appPreferences.showBreakdownBar,
        appPreferences.showQuickActions,
        appPreferences.showMacroCoach,
        appPreferences.showMicronutrients,
        appPreferences.fastingEnabled,
        appPreferences.waterEnabled
    ).count { it }

    val aiStatusText = when {
        vaultSummary.hasKey(aiSettings.selectedProvider) -> "${aiSettings.selectedProvider.displayName} · ${tr(R.string.hc_connected)}"
        !aiSettings.selectedProvider.requiresApiKey -> "${aiSettings.selectedProvider.displayName} · ${tr(R.string.ai_provider_optional_key)}"
        else -> "${aiSettings.selectedProvider.displayName} · ${tr(R.string.ai_no_key_saved)}"
    }

    val healthSubtitle = when {
        todayState.hasActiveCaloriesConflict -> tr(R.string.hc_conflict_title)
        appPreferences.healthConnectEnabled -> tr(R.string.hc_connected)
        else -> tr(R.string.hc_disconnected)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = navBottomPadding + 148.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hub_header") {
                Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                    Text(
                        text = tr(R.string.nav_profile),
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.textPrimary
                    )
                    Text(
                        text = tr(R.string.profile_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }

            // Compact Profile Summary Banner -> taps into Body & Goals submenu
            item(key = "hub_summary") {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_summary_card"),
                    cornerRadius = 24.dp,
                    elevated = true,
                    onClick = { onOpenSubmenu(ProfileSubmenu.BODY_GOALS) },
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(glass.mintContainer)
                                .border(0.75.dp, glass.mint.copy(alpha = 0.35f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = glass.mint,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = tr(R.string.body_profile),
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.textPrimary
                            )
                            Text(
                                text = "${tr(R.string.age_years_short, profile.resolvedAge())} · ${fmt.formatHeight(profile.heightCm)} · ${fmt.formatWeight(profile.weightKg)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (todayState.goalEnabled) {
                                    "${tr(R.string.breakdown_target)}: ${fmt.formatInt(todayState.targets.targetKcal)} ${tr(R.string.kcal_per_day)}"
                                } else {
                                    tr(R.string.goal_not_set)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (todayState.goalEnabled) glass.mint else glass.textSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = glass.textTertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Group 1: Personalization (Design & Homescreen)
            item(key = "group_personalization") {
                SettingsGroupCard(title = tr(R.string.settings_group_personalize)) {
                    SettingsMenuRow(
                        icon = Icons.Rounded.Palette,
                        iconTint = glass.mint,
                        iconBg = glass.mintContainer,
                        title = tr(R.string.submenu_design_title),
                        subtitle = "$designLabel · ${appPreferences.language.nativeLabel}",
                        testTag = "menu_design",
                        onClick = { onOpenSubmenu(ProfileSubmenu.DESIGN) }
                    )
                    HorizontalDivider(color = glass.divider.copy(alpha = 0.55f), modifier = Modifier.padding(start = 56.dp))
                    SettingsMenuRow(
                        icon = Icons.Rounded.Tune,
                        iconTint = glass.carbs,
                        iconBg = glass.carbsContainer,
                        title = tr(R.string.submenu_homescreen_title),
                        subtitle = tr(R.string.submenu_homescreen_count_fmt, activeHomeModulesCount),
                        testTag = "menu_homescreen",
                        onClick = { onOpenSubmenu(ProfileSubmenu.HOMESCREEN) }
                    )
                }
            }

            // Group 2: Smart Features & Integrations
            item(key = "group_integrations") {
                SettingsGroupCard(title = tr(R.string.settings_group_integrations)) {
                    SettingsMenuRow(
                        icon = Icons.Rounded.AutoAwesome,
                        iconTint = glass.protein,
                        iconBg = glass.proteinContainer,
                        title = tr(R.string.ai_provider_title),
                        subtitle = aiStatusText,
                        testTag = "menu_ai_keys",
                        onClick = { onOpenSubmenu(ProfileSubmenu.AI_KEYS) }
                    )
                    HorizontalDivider(color = glass.divider.copy(alpha = 0.55f), modifier = Modifier.padding(start = 56.dp))
                    SettingsMenuRow(
                        icon = Icons.Rounded.FavoriteBorder,
                        iconTint = glass.fat,
                        iconBg = glass.fatContainer,
                        title = tr(R.string.submenu_health_title),
                        subtitle = healthSubtitle,
                        showAlertDot = todayState.hasActiveCaloriesConflict,
                        testTag = "menu_health_reminders",
                        onClick = { onOpenSubmenu(ProfileSubmenu.HEALTH_REMINDERS) }
                    )
                }
            }

            // Group 3: Data, Privacy & Forever-Free Promise
            item(key = "group_data_privacy") {
                SettingsGroupCard(title = tr(R.string.settings_group_data)) {
                    SettingsMenuRow(
                        icon = Icons.Rounded.Storage,
                        iconTint = glass.textPrimary,
                        iconBg = glass.subtleFill,
                        title = tr(R.string.backup_section),
                        subtitle = tr(R.string.submenu_backup_short),
                        testTag = "menu_backup",
                        onClick = { onOpenSubmenu(ProfileSubmenu.BACKUP) }
                    )
                    HorizontalDivider(color = glass.divider.copy(alpha = 0.55f), modifier = Modifier.padding(start = 56.dp))
                    SettingsMenuRow(
                        icon = Icons.Rounded.VerifiedUser,
                        iconTint = glass.mint,
                        iconBg = glass.mintContainer,
                        title = tr(R.string.submenu_privacy_title),
                        subtitle = tr(R.string.local_db_count_fmt, localProductCount),
                        testTag = "menu_privacy_promise",
                        onClick = { onOpenSubmenu(ProfileSubmenu.PRIVACY_PROMISE) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val glass = LocalGlassTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = glass.textSecondary,
            modifier = Modifier.padding(start = 8.dp)
        )
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 6.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    showAlertDot: Boolean = false
) {
    val glass = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(RoundedCornerShape(16.dp), onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showAlertDot) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(glass.carbs)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (showAlertDot) glass.carbs else glass.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = glass.textTertiary,
            modifier = Modifier.size(19.dp)
        )
    }
}
