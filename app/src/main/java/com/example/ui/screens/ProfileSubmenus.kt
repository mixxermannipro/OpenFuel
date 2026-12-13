package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.animation.core.snap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import com.example.R
import com.example.data.local.AiSettingsState
import com.example.data.local.AppPreferencesState
import com.example.data.local.BackupImportMode
import com.example.data.local.BackupImportPreview
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.model.AiProvider
import com.example.data.model.KeyTestState
import com.example.domain.AdaptiveInsight
import com.example.domain.CalorieCalculator
import com.example.health.HealthConnectStatus
import com.example.ui.components.BirthDateSliderPicker
import com.example.ui.components.HapticEngine
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.ModernRulerSlider
import com.example.ui.components.springClickable
import com.example.ui.i18n.AppAccentColor
import com.example.ui.i18n.AppDesignStyle
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppFormatting
import com.example.ui.i18n.ThemeMode
import com.example.ui.i18n.UnitSystem
import com.example.ui.i18n.tr
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.accentPreviewColor
import com.example.ui.viewmodel.TodayUiState
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun ProfileSubmenuHost(
    submenu: ProfileSubmenu,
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
    onBack: () -> Unit,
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
    onDeleteKey: (AiProvider) -> Unit
) {
    val glass = LocalGlassTokens.current
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val title = when (submenu) {
        ProfileSubmenu.BODY_GOALS -> tr(R.string.body_profile)
        ProfileSubmenu.DESIGN -> tr(R.string.submenu_design_title)
        ProfileSubmenu.HOMESCREEN -> tr(R.string.submenu_homescreen_title)
        ProfileSubmenu.AI_KEYS -> tr(R.string.ai_provider_title)
        ProfileSubmenu.HEALTH_REMINDERS -> tr(R.string.submenu_health_title)
        ProfileSubmenu.BACKUP -> tr(R.string.backup_section)
        ProfileSubmenu.PRIVACY_PROMISE -> tr(R.string.submenu_privacy_title)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = navBottomPadding + 148.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "submenu_topbar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val view = LocalView.current
                    IconButton(
                        onClick = {
                            HapticEngine.tick(view)
                            onBack()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("submenu_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr(R.string.back),
                            tint = glass.textPrimary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item(key = "submenu_body_${submenu.name}") {
                when (submenu) {
                    ProfileSubmenu.BODY_GOALS -> BodyGoalsSubmenu(
                        profile = todayState.profile,
                        adaptiveInsight = adaptiveInsight,
                        isImperial = appPreferences.units == UnitSystem.IMPERIAL,
                        onSaveProfile = onSaveProfile,
                        onToggleGoalEnabled = onToggleGoalEnabled,
                        onToggleAdaptive = onToggleAdaptive
                    )

                    ProfileSubmenu.DESIGN -> DesignAppearanceSubmenu(
                        appPreferences = appPreferences,
                        onSelectTheme = onSelectTheme,
                        onSelectDesignStyle = onSelectDesignStyle,
                        onSelectAccentColor = onSelectAccentColor,
                        onSelectLanguage = onSelectLanguage,
                        onSelectUnits = onSelectUnits
                    )

                    ProfileSubmenu.HOMESCREEN -> HomescreenSettingsSubmenu(
                        appPreferences = appPreferences,
                        onToggleShowBreakdown = onToggleShowBreakdown,
                        onToggleShowSteps = onToggleShowSteps,
                        onToggleShowQuickActions = onToggleShowQuickActions,
                        onToggleShowMacroCoach = onToggleShowMacroCoach,
                        onToggleShowMicros = onToggleShowMicros,
                        onToggleFasting = onToggleFasting,
                        onToggleWater = onToggleWater
                    )

                    ProfileSubmenu.AI_KEYS -> AiKeysSubmenu(
                        aiSettings = aiSettings,
                        vaultSummary = vaultSummary,
                        keyTestState = keyTestState,
                        isRefreshingModels = isRefreshingModels,
                        onSelectProvider = onSelectProvider,
                        onSelectModel = onSelectModel,
                        onSaveCustomBaseUrl = onSaveCustomBaseUrl,
                        onRefreshModels = onRefreshModels,
                        onTestKey = onTestKey,
                        onOpenKeySheet = onOpenKeySheet,
                        onDeleteKey = onDeleteKey
                    )

                    ProfileSubmenu.HEALTH_REMINDERS -> HealthAndRemindersSubmenu(
                        todayState = todayState,
                        appPreferences = appPreferences,
                        healthConnectStatus = healthConnectStatus,
                        healthConnectPermissions = healthConnectPermissions,
                        grantedHealthPermissions = grantedHealthPermissions,
                        healthReadPermissions = healthReadPermissions,
                        healthWritePermissions = healthWritePermissions,
                        isSyncingHealthConnect = isSyncingHealthConnect,
                        onHealthConnectPermissionResult = onHealthConnectPermissionResult,
                        onRefreshHealthConnect = onRefreshHealthConnect,
                        onDisableHealthConnect = onDisableHealthConnect,
                        onSyncHealthConnect = onSyncHealthConnect,
                        onUseHealthConnectActive = onUseHealthConnectActive,
                        onToggleReminders = onToggleReminders
                    )

                    ProfileSubmenu.BACKUP -> BackupSubmenu(
                        pendingBackupPreview = pendingBackupPreview,
                        backupError = backupError,
                        onExportJson = onExportJson,
                        onExportCsv = onExportCsv,
                        onImportJson = onImportJson,
                        onConfirmBackupImport = onConfirmBackupImport,
                        onDismissBackupPreview = onDismissBackupPreview,
                        onClearBackupError = onClearBackupError,
                        onDeleteAllLocalData = onDeleteAllLocalData
                    )

                    ProfileSubmenu.PRIVACY_PROMISE -> PrivacyAndPromiseSubmenu(
                        localProductCount = localProductCount
                    )
                }
            }
        }
    }
}

@Composable
private fun BodyGoalsSubmenu(
    profile: UserProfileEntity,
    adaptiveInsight: AdaptiveInsight,
    isImperial: Boolean,
    onSaveProfile: (UserProfileEntity) -> Unit,
    onToggleGoalEnabled: (Boolean) -> Unit,
    onToggleAdaptive: (Boolean) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val view = LocalView.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val initialDateTriple = remember(profile.birthDate, profile.age) {
        val parts = profile.birthDate?.split("-")
        val y = parts?.getOrNull(0)?.toIntOrNull() ?: (currentYear - profile.resolvedAge())
        val m = parts?.getOrNull(1)?.toIntOrNull() ?: 6
        val d = parts?.getOrNull(2)?.toIntOrNull() ?: 15
        Triple(y.coerceIn(currentYear - 95, currentYear - 13), m.coerceIn(1, 12), d.coerceIn(1, 31))
    }

    var birthYear by remember(profile.birthDate) { mutableIntStateOf(initialDateTriple.first) }
    var birthMonth by remember(profile.birthDate) { mutableIntStateOf(initialDateTriple.second) }
    var birthDay by remember(profile.birthDate) { mutableIntStateOf(initialDateTriple.third) }
    var heightCm by remember(profile.heightCm) { mutableIntStateOf(profile.heightCm.coerceIn(120, 235)) }
    var weightTenthsKg by remember(profile.weightKg) {
        mutableIntStateOf((profile.weightKg * 10.0).roundToInt().coerceIn(350, 2000))
    }
    var sex by remember(profile.sex) { mutableStateOf(profile.sex) }
    var activityFactor by remember(profile.activityFactor) { mutableDoubleStateOf(profile.activityFactor) }

    LaunchedEffect(profile) {
        val parts = profile.birthDate?.split("-")
        if (parts != null && parts.size == 3) {
            birthYear = (parts[0].toIntOrNull() ?: birthYear).coerceIn(currentYear - 95, currentYear - 13)
            birthMonth = (parts[1].toIntOrNull() ?: birthMonth).coerceIn(1, 12)
            birthDay = (parts[2].toIntOrNull() ?: birthDay).coerceIn(1, 31)
        }
        heightCm = profile.heightCm.coerceIn(120, 235)
        weightTenthsKg = (profile.weightKg * 10.0).roundToInt().coerceIn(350, 2000)
        sex = profile.sex
        activityFactor = profile.activityFactor
    }

    val candidateBirthIso = remember(birthYear, birthMonth, birthDay) {
        String.format(Locale.US, "%04d-%02d-%02d", birthYear, birthMonth, birthDay)
    }
    val calculatedAge = remember(candidateBirthIso) {
        UserProfileEntity.calculateAgeFromIso(candidateBirthIso) ?: profile.resolvedAge()
    }
    val weightKg = weightTenthsKg / 10.0

    val draftProfile = profile.copy(
        age = calculatedAge,
        birthDate = candidateBirthIso,
        heightCm = heightCm,
        weightKg = weightKg,
        sex = sex,
        activityFactor = activityFactor
    )
    val previewTargets = CalorieCalculator.calculate(draftProfile, 0, adaptiveInsight.offsetKcal)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_body_card"),
        cornerRadius = 24.dp,
        elevated = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ToggleRow(
                title = tr(R.string.goal_enabled_title),
                subtitle = tr(R.string.goal_enabled_desc),
                checked = profile.goalEnabled,
                testTag = "toggle_goal_enabled",
                onCheckedChange = onToggleGoalEnabled
            )

            HorizontalDivider(color = glass.divider)

            Text(
                text = "${tr(R.string.bmr_label)} ${fmt.formatInt(previewTargets.bmrKcal)} kcal · ${tr(R.string.burn_label)} ${fmt.formatInt(previewTargets.baseConsumptionKcal)} kcal",
                style = MaterialTheme.typography.labelMedium,
                color = glass.mint
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill(tr(R.string.sex_male), sex == "MALE", { sex = "MALE" }, Modifier.weight(1f))
                ChoicePill(tr(R.string.sex_female), sex == "FEMALE", { sex = "FEMALE" }, Modifier.weight(1f))
            }

            // Typing-free modern Birthdate Slider Picker
            BirthDateSliderPicker(
                year = birthYear,
                month = birthMonth,
                day = birthDay,
                onDateChange = { y, m, d ->
                    birthYear = y
                    birthMonth = m
                    birthDay = d
                }
            )

            HorizontalDivider(color = glass.divider)

            // Precision Ruler Sliders for Height & Weight
            if (!isImperial) {
                ModernRulerSlider(
                    label = tr(R.string.height_label_cm),
                    valueIndex = heightCm,
                    minIndex = 120,
                    maxIndex = 230,
                    majorStep = 10,
                    accentColor = glass.mint,
                    accentContainer = glass.mintContainer,
                    formatValue = { "$it cm" },
                    formatMajorTick = { "$it cm" },
                    testTag = "profile_height_slider",
                    onValueIndexChange = { heightCm = it }
                )

                ModernRulerSlider(
                    label = tr(R.string.weight_label_kg),
                    valueIndex = weightTenthsKg,
                    minIndex = 350,
                    maxIndex = 2000,
                    majorStep = 10,
                    stepSpacingDp = 8.dp,
                    accentColor = glass.protein,
                    accentContainer = glass.proteinContainer,
                    formatValue = { "${fmt.formatOneDecimal(it / 10.0)} kg" },
                    formatMajorTick = { "${it / 10} kg" },
                    testTag = "profile_weight_slider",
                    onValueIndexChange = { weightTenthsKg = it }
                )
            } else {
                val heightInches = (heightCm / 2.54).roundToInt().coerceIn(48, 90)
                ModernRulerSlider(
                    label = "${tr(R.string.height_label_ft)} / ${tr(R.string.height_label_in)}",
                    valueIndex = heightInches,
                    minIndex = 48,
                    maxIndex = 90,
                    majorStep = 12,
                    accentColor = glass.mint,
                    accentContainer = glass.mintContainer,
                    formatValue = { "${it / 12}′ ${it % 12}″" },
                    formatMajorTick = { "${it / 12}′" },
                    testTag = "profile_height_slider",
                    onValueIndexChange = { inches ->
                        heightCm = (inches * 2.54).roundToInt().coerceIn(120, 235)
                    }
                )

                val weightHalfLb = ((weightKg * 2.20462) * 2.0).roundToInt().coerceIn(160, 880)
                ModernRulerSlider(
                    label = tr(R.string.weight_label_lb),
                    valueIndex = weightHalfLb,
                    minIndex = 160,
                    maxIndex = 880,
                    majorStep = 10,
                    stepSpacingDp = 8.dp,
                    accentColor = glass.protein,
                    accentContainer = glass.proteinContainer,
                    formatValue = { "${fmt.formatOneDecimal(it / 2.0)} lb" },
                    formatMajorTick = { "${it / 2} lb" },
                    testTag = "profile_weight_slider",
                    onValueIndexChange = { halfLb ->
                        weightTenthsKg = ((halfLb / 2.0) / 2.20462 * 10.0).roundToInt().coerceIn(350, 2000)
                    }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr(R.string.activity_label), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoicePill(tr(R.string.activity_calm), activityFactor <= 1.21, { activityFactor = 1.20 }, Modifier.weight(1f))
                    ChoicePill(tr(R.string.activity_normal), activityFactor in 1.22..1.32, { activityFactor = 1.28 }, Modifier.weight(1f))
                    ChoicePill(tr(R.string.activity_active), activityFactor > 1.32, { activityFactor = 1.38 }, Modifier.weight(1f))
                }
            }

            HorizontalDivider(color = glass.divider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr(R.string.adaptive_target), style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                    Text(
                        text = if (adaptiveInsight.isActive) {
                            val sign = if (adaptiveInsight.offsetKcal > 0) "+" else ""
                            tr(
                                R.string.adaptive_active_fmt,
                                "$sign${fmt.formatInt(adaptiveInsight.offsetKcal)}",
                                fmt.formatInt(adaptiveInsight.estimatedRealTdee ?: previewTargets.baseConsumptionKcal)
                            )
                        } else if (profile.adaptiveEnabled) {
                            tr(R.string.adaptive_learning_fmt, adaptiveInsight.loggedDaysUsed, adaptiveInsight.weightEntriesUsed)
                        } else {
                            tr(R.string.adaptive_target_desc)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (adaptiveInsight.isActive) glass.mint else glass.textSecondary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tr(R.string.adaptive_data_explanation),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textTertiary
                    )
                }
                Switch(
                    checked = profile.adaptiveEnabled,
                    onCheckedChange = {
                        HapticEngine.toggle(view, it)
                        onToggleAdaptive(it)
                    },
                    modifier = Modifier.testTag("toggle_adaptive_goal"),
                    colors = SwitchDefaults.colors(checkedThumbColor = glass.onAccent, checkedTrackColor = glass.mint)
                )
            }

            Button(
                onClick = {
                    HapticEngine.confirm(view)
                    onSaveProfile(draftProfile.copy(goalEnabled = true))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button"),
                shape = RoundedCornerShape(if (isExpressive) 26.dp else 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = glass.mint,
                    contentColor = glass.onAccent
                )
            ) {
                Text(tr(R.string.save_profile), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DesignAppearanceSubmenu(
    appPreferences: AppPreferencesState,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectDesignStyle: (AppDesignStyle) -> Unit,
    onSelectAccentColor: (AppAccentColor) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectUnits: (UnitSystem) -> Unit
) {
    val glass = LocalGlassTokens.current
    val context = LocalContext.current
    val view = LocalView.current
    val dynamicPreviewColor = remember(context, glass.isDark) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (glass.isDark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
        } else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Strictly 2 Flagship Designs: Apple Liquid Glass & Google Material 3 Expressive
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("submenu_design_style_card"),
            cornerRadius = 24.dp,
            elevated = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr(R.string.design_style_title), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                DesignStyleTile(
                    title = tr(R.string.design_liquid_glass),
                    subtitle = tr(R.string.design_liquid_glass_desc),
                    isExpressivePreview = false,
                    selected = appPreferences.designStyle == AppDesignStyle.LIQUID_GLASS,
                    testTag = "design_style_liquid_glass",
                    onClick = {
                        HapticEngine.confirm(view)
                        onSelectDesignStyle(AppDesignStyle.LIQUID_GLASS)
                    }
                )
                DesignStyleTile(
                    title = tr(R.string.design_material_expressive),
                    subtitle = tr(R.string.design_material_expressive_desc),
                    isExpressivePreview = true,
                    selected = appPreferences.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE,
                    testTag = "design_style_m3_expressive",
                    onClick = {
                        HapticEngine.confirm(view)
                        onSelectDesignStyle(AppDesignStyle.MATERIAL_EXPRESSIVE)
                    }
                )
            }
        }

        // Accent Color Swatches + Theme Mode
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr(R.string.accent_color_title), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppAccentColor.entries.forEach { accent ->
                        if (accent == AppAccentColor.DYNAMIC && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                            return@forEach
                        }
                        val swatch = accentPreviewColor(accent, glass.isDark, dynamicPreviewColor)
                        val selected = appPreferences.accentColor == accent
                        val label = when (accent) {
                            AppAccentColor.SAGE -> tr(R.string.accent_sage)
                            AppAccentColor.OCEAN -> tr(R.string.accent_ocean)
                            AppAccentColor.INDIGO -> tr(R.string.accent_indigo)
                            AppAccentColor.TERRACOTTA -> tr(R.string.accent_terracotta)
                            AppAccentColor.BERRY -> tr(R.string.accent_berry)
                            AppAccentColor.AMBER -> tr(R.string.accent_amber)
                            AppAccentColor.DYNAMIC -> tr(R.string.accent_dynamic)
                        }
                        Row(
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .springClickable(RoundedCornerShape(14.dp)) { onSelectAccentColor(accent) }
                                .background(if (selected) swatch.copy(alpha = 0.20f) else glass.subtleFill)
                                .border(
                                    width = if (selected) 1.25.dp else 0.75.dp,
                                    color = if (selected) swatch else glass.border,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .testTag("accent_${accent.code}")
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(swatch),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                }
                            }
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) glass.textPrimary else glass.textSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(color = glass.divider)

                Text(tr(R.string.theme_mode), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoicePill(tr(R.string.theme_system), appPreferences.themeMode == ThemeMode.SYSTEM, { onSelectTheme(ThemeMode.SYSTEM) }, Modifier.weight(1f))
                    ChoicePill(tr(R.string.theme_dark), appPreferences.themeMode == ThemeMode.DARK, { onSelectTheme(ThemeMode.DARK) }, Modifier.weight(1f))
                    ChoicePill(tr(R.string.theme_light), appPreferences.themeMode == ThemeMode.LIGHT, { onSelectTheme(ThemeMode.LIGHT) }, Modifier.weight(1f))
                }
            }
        }

        // Language & Units
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr(R.string.units), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoicePill(tr(R.string.units_metric), appPreferences.units == UnitSystem.METRIC, { onSelectUnits(UnitSystem.METRIC) }, Modifier.weight(1f))
                    ChoicePill(tr(R.string.units_imperial), appPreferences.units == UnitSystem.IMPERIAL, { onSelectUnits(UnitSystem.IMPERIAL) }, Modifier.weight(1f))
                }

                Text(tr(R.string.language), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = appPreferences.language == lang
                        Box(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .springClickable(RoundedCornerShape(12.dp)) { onSelectLanguage(lang) }
                                .background(if (selected) glass.mintContainer else glass.subtleFill)
                                .border(
                                    0.75.dp,
                                    if (selected) glass.mint.copy(alpha = 0.45f) else glass.border,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) glass.mint else glass.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesignStyleTile(
    title: String,
    subtitle: String,
    isExpressivePreview: Boolean,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassTokens.current
    val corner by animateDpAsState(
        targetValue = if (isExpressivePreview && selected) 24.dp else 18.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 440f),
        label = "designTileCorner"
    )
    val shape = RoundedCornerShape(corner)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springClickable(shape, enableHaptic = false, onClick = onClick)
            .background(if (selected) glass.mintContainer else glass.subtleFill)
            .border(
                width = if (selected) 1.15.dp else 0.75.dp,
                color = if (selected) glass.mint.copy(alpha = 0.60f) else glass.border,
                shape = shape
            )
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Mini visual signature preview (Fresnel Glass Pill vs Expressive Tonal Squircle)
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(if (isExpressivePreview) RoundedCornerShape(14.dp) else CircleShape)
                .background(
                    if (isExpressivePreview) glass.mint.copy(alpha = 0.22f)
                    else if (glass.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.78f)
                )
                .then(
                    if (!isExpressivePreview) {
                        Modifier.border(
                            width = 1.1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (glass.isDark) 0.75f else 0.98f),
                                    glass.mint.copy(alpha = 0.45f),
                                    Color.White.copy(alpha = 0.18f)
                                )
                            ),
                            shape = CircleShape
                        )
                    } else {
                        Modifier.border(1.dp, glass.mint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (isExpressivePreview) 16.dp else 14.dp)
                    .clip(if (isExpressivePreview) RoundedCornerShape(6.dp) else CircleShape)
                    .background(glass.mint)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (selected) glass.mint else glass.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = glass.mint, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun HomescreenSettingsSubmenu(
    appPreferences: AppPreferencesState,
    onToggleShowBreakdown: (Boolean) -> Unit,
    onToggleShowSteps: (Boolean) -> Unit,
    onToggleShowQuickActions: (Boolean) -> Unit,
    onToggleShowMacroCoach: (Boolean) -> Unit,
    onToggleShowMicros: (Boolean) -> Unit,
    onToggleFasting: (Boolean) -> Unit,
    onToggleWater: (Boolean) -> Unit
) {
    val glass = LocalGlassTokens.current
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("homescreen_customization_card"),
        cornerRadius = 24.dp,
        elevated = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = tr(R.string.submenu_homescreen_desc),
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )

            HorizontalDivider(color = glass.divider.copy(alpha = 0.5f))

            ToggleRow(
                title = tr(R.string.home_opt_breakdown),
                subtitle = tr(R.string.home_opt_breakdown_desc),
                checked = appPreferences.showBreakdownBar,
                testTag = "toggle_home_breakdown",
                onCheckedChange = onToggleShowBreakdown
            )
            HorizontalDivider(color = glass.divider.copy(alpha = 0.5f))
            ToggleRow(
                title = tr(R.string.home_opt_steps),
                subtitle = tr(R.string.home_opt_steps_desc),
                checked = appPreferences.showStepsStrip,
                testTag = "toggle_home_steps",
                onCheckedChange = onToggleShowSteps
            )
            HorizontalDivider(color = glass.divider.copy(alpha = 0.5f))
            ToggleRow(
                title = tr(R.string.home_opt_quick_actions),
                subtitle = tr(R.string.home_opt_quick_actions_desc),
                checked = appPreferences.showQuickActions,
                testTag = "toggle_home_quick_actions",
                onCheckedChange = onToggleShowQuickActions
            )
            HorizontalDivider(color = glass.divider.copy(alpha = 0.5f))
            ToggleRow(
                title = tr(R.string.what_can_i_eat),
                subtitle = tr(R.string.what_can_i_eat_sub),
                checked = appPreferences.showMacroCoach,
                testTag = "toggle_home_macro_coach",
                onCheckedChange = onToggleShowMacroCoach
            )
            HorizontalDivider(color = glass.divider.copy(alpha = 0.5f))
            ToggleRow(
                title = tr(R.string.micronutrients_title),
                subtitle = tr(R.string.home_opt_micros_desc),
                checked = appPreferences.showMicronutrients,
                testTag = "toggle_home_micros",
                onCheckedChange = onToggleShowMicros
            )
            HorizontalDivider(color = glass.divider.copy(alpha = 0.5f))
            ToggleRow(
                title = tr(R.string.fasting_timer),
                subtitle = tr(R.string.fasting_module_desc),
                checked = appPreferences.fastingEnabled,
                testTag = "toggle_home_fasting",
                onCheckedChange = onToggleFasting
            )
            HorizontalDivider(color = glass.divider.copy(alpha = 0.5f))
            ToggleRow(
                title = tr(R.string.water_tracker),
                subtitle = tr(R.string.water_module_desc),
                checked = appPreferences.waterEnabled,
                testTag = "toggle_home_water",
                onCheckedChange = onToggleWater
            )
        }
    }
}

@Composable
private fun AiKeysSubmenu(
    aiSettings: AiSettingsState,
    vaultSummary: VaultKeySummary,
    keyTestState: KeyTestState,
    isRefreshingModels: Boolean,
    onSelectProvider: (AiProvider) -> Unit,
    onSelectModel: (AiProvider, String) -> Unit,
    onSaveCustomBaseUrl: (String) -> Unit,
    onRefreshModels: (AiProvider) -> Unit,
    onTestKey: (AiProvider) -> Unit,
    onOpenKeySheet: (AiProvider) -> Unit,
    onDeleteKey: (AiProvider) -> Unit
) {
    val glass = LocalGlassTokens.current
    val context = LocalContext.current
    val activeProvider = aiSettings.selectedProvider
    val models = aiSettings.modelsFor(activeProvider)
    val selectedModelId = aiSettings.currentModelId()
    val activeMasked = vaultSummary.maskedFor(activeProvider)
    val hasActiveKey = vaultSummary.hasKey(activeProvider)
    val canQueryProvider = hasActiveKey || !activeProvider.requiresApiKey

    var customUrlInput by remember(aiSettings.customBaseUrl) { mutableStateOf(aiSettings.customBaseUrl) }
    var customModelInput by remember(activeProvider, selectedModelId) { mutableStateOf(selectedModelId) }
    var modelFilter by remember(activeProvider) { mutableStateOf("") }

    val filteredModels = remember(models, modelFilter) {
        val q = modelFilter.trim().lowercase()
        if (q.isBlank()) models
        else models.filter {
            it.id.lowercase().contains(q) || it.displayName.lowercase().contains(q)
        }
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_ai_provider_card"),
        cornerRadius = 24.dp,
        elevated = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr(R.string.ai_setup_subtitle), style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tr(R.string.ai_step_1), style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                Text(tr(R.string.ai_providers_count_hint), style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProvider.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { provider ->
                            val selected = provider == activeProvider
                            val saved = vaultSummary.hasKey(provider)
                            val statusText = when {
                                saved -> tr(R.string.hc_connected)
                                !provider.requiresApiKey -> tr(R.string.ai_provider_optional_key)
                                else -> tr(R.string.ai_no_key_saved)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 68.dp)
                                    .springClickable(RoundedCornerShape(16.dp)) { onSelectProvider(provider) }
                                    .background(if (selected) glass.proteinContainer else glass.subtleFill)
                                    .border(
                                        width = if (selected) 1.1.dp else 0.75.dp,
                                        color = if (selected) glass.protein.copy(alpha = 0.55f) else glass.border,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .testTag("select_provider_${provider.name.lowercase()}")
                                    .padding(horizontal = 11.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = provider.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) glass.protein else glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = provider.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (saved || !provider.requiresApiKey) glass.mint else glass.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            if (activeProvider == AiProvider.CUSTOM) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customUrlInput,
                        onValueChange = { customUrlInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_ai_base_url_input"),
                        label = { Text(tr(R.string.ai_custom_base_url_label)) },
                        placeholder = { Text(tr(R.string.ai_custom_base_url_hint), color = glass.textTertiary) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = glass.protein,
                            unfocusedBorderColor = glass.border
                        )
                    )
                    Button(
                        onClick = { onSaveCustomBaseUrl(customUrlInput.trim()) },
                        enabled = customUrlInput.trim().startsWith("http://") || customUrlInput.trim().startsWith("https://"),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_custom_ai_base_url"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = glass.protein, contentColor = glass.onAccent)
                    ) {
                        Text(tr(R.string.save), style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        text = tr(R.string.ai_key_optional_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }

            Text(tr(R.string.ai_step_2), style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .springClickable(RoundedCornerShape(14.dp)) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activeProvider.keyCreateUrl)))
                        }
                    }
                    .background(glass.subtleFill)
                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                    .testTag("create_key_link_${activeProvider.name.lowercase()}")
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = glass.protein, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr(R.string.ai_open_provider, activeProvider.displayName), style = MaterialTheme.typography.labelLarge, color = glass.protein)
            }

            Text(tr(R.string.ai_step_3), style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(glass.subtleFill)
                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr(R.string.api_vault_title), style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                    Text(
                        text = when {
                            activeMasked != null -> tr(R.string.ai_key_saved_masked, activeMasked.takeLast(4))
                            !activeProvider.requiresApiKey -> tr(R.string.ai_provider_optional_key)
                            else -> tr(R.string.ai_no_key_saved)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeMasked != null || !activeProvider.requiresApiKey) glass.mint else glass.textTertiary
                    )
                }
                if (hasActiveKey) {
                    IconButton(onClick = { onDeleteKey(activeProvider) }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(R.string.ai_delete_key), tint = glass.warning, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .springClickable(RoundedCornerShape(14.dp)) { onOpenKeySheet(activeProvider) }
                        .background(glass.mintContainer)
                        .border(0.75.dp, glass.mint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .testTag("edit_key_${activeProvider.name.lowercase()}"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Key, contentDescription = null, tint = glass.mint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr(R.string.ai_save_key), style = MaterialTheme.typography.labelMedium, color = glass.mint)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .springClickable(RoundedCornerShape(14.dp)) {
                            if (canQueryProvider && keyTestState !is KeyTestState.Testing) onTestKey(activeProvider)
                        }
                        .background(if (canQueryProvider) glass.proteinContainer else glass.subtleFill)
                        .border(0.75.dp, if (canQueryProvider) glass.protein.copy(alpha = 0.35f) else glass.border, RoundedCornerShape(14.dp))
                        .testTag("test_api_key_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (keyTestState is KeyTestState.Testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = glass.protein)
                        Spacer(Modifier.width(6.dp))
                        Text(tr(R.string.ai_testing_key), style = MaterialTheme.typography.labelSmall, color = glass.protein, maxLines = 1)
                    } else {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (canQueryProvider) glass.protein else glass.textTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (activeProvider.requiresApiKey) tr(R.string.ai_test_key) else tr(R.string.ai_test_connection),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canQueryProvider) glass.protein else glass.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when (keyTestState) {
                is KeyTestState.Success -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.mintContainer)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = glass.mint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(R.string.ai_test_ok_fmt, keyTestState.modelCount), style = MaterialTheme.typography.labelMedium, color = glass.mint)
                    }
                }

                is KeyTestState.Failure -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(glass.warningContainer)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = glass.warning, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(R.string.ai_test_fail, tr(keyTestState.errorKind.messageRes)), style = MaterialTheme.typography.bodySmall, color = glass.warning)
                    }
                }

                else -> Unit
            }

            HorizontalDivider(color = glass.divider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr(R.string.ai_model_label), style = MaterialTheme.typography.labelMedium, color = glass.textPrimary)
                    Text(tr(R.string.ai_models_auto_hint), style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)
                }
                IconButton(
                    onClick = { onRefreshModels(activeProvider) },
                    enabled = !isRefreshingModels && canQueryProvider,
                    modifier = Modifier.size(48.dp).testTag("refresh_models_button")
                ) {
                    if (isRefreshingModels) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = glass.protein)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = tr(R.string.ai_refresh_models), tint = if (canQueryProvider) glass.protein else glass.textTertiary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customModelInput,
                    onValueChange = { customModelInput = it },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_model_id_input"),
                    label = { Text(tr(R.string.ai_custom_model_label)) },
                    placeholder = { Text(tr(R.string.ai_custom_model_placeholder), color = glass.textTertiary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.mint,
                        unfocusedBorderColor = glass.border
                    )
                )
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .springClickable(RoundedCornerShape(14.dp)) {
                            val trimmed = customModelInput.trim()
                            if (trimmed.isNotBlank()) onSelectModel(activeProvider, trimmed)
                        }
                        .background(glass.mintContainer)
                        .border(0.75.dp, glass.mint.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .testTag("apply_model_id_button")
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(tr(R.string.ai_apply_model), style = MaterialTheme.typography.labelMedium, color = glass.mint)
                }
            }

            if (models.size > 10) {
                OutlinedTextField(
                    value = modelFilter,
                    onValueChange = { modelFilter = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("filter_models_input"),
                    placeholder = { Text(tr(R.string.ai_model_filter_placeholder), color = glass.textTertiary) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = glass.protein,
                        unfocusedBorderColor = glass.border
                    )
                )
            }

            if (filteredModels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredModels.take(16).forEach { model ->
                        val isSel = model.id == selectedModelId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .springClickable(RoundedCornerShape(14.dp)) {
                                    customModelInput = model.id
                                    onSelectModel(activeProvider, model.id)
                                }
                                .background(if (isSel) glass.mintContainer else glass.subtleFill)
                                .border(0.75.dp, if (isSel) glass.mint.copy(alpha = 0.45f) else glass.border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(model.displayName, style = MaterialTheme.typography.labelLarge, color = if (isSel) glass.mint else glass.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${model.id} · ${if (model.supportsVision) tr(R.string.ai_vision_badge) else tr(R.string.ai_text_only_badge)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSel) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = glass.mint, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthAndRemindersSubmenu(
    todayState: TodayUiState,
    appPreferences: AppPreferencesState,
    healthConnectStatus: HealthConnectStatus,
    healthConnectPermissions: Set<String>,
    grantedHealthPermissions: Set<String>,
    healthReadPermissions: Set<String>,
    healthWritePermissions: Set<String>,
    isSyncingHealthConnect: Boolean,
    onHealthConnectPermissionResult: (Set<String>) -> Unit,
    onRefreshHealthConnect: () -> Unit,
    onDisableHealthConnect: () -> Unit,
    onSyncHealthConnect: () -> Unit,
    onUseHealthConnectActive: () -> Unit,
    onToggleReminders: (Boolean) -> Unit
) {
    val glass = LocalGlassTokens.current
    val fmt = LocalAppFormatting.current
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        onRefreshHealthConnect()
    }

    val launchHealthPermissions: () -> Unit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        rememberHealthConnectPermissionTrigger(
            permissions = healthConnectPermissions,
            onResult = onHealthConnectPermissionResult
        )
    } else {
        {}
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) onToggleReminders(true) }

    val grantedReadCount = healthReadPermissions.count { it in grantedHealthPermissions }
    val grantedWriteCount = healthWritePermissions.count { it in grantedHealthPermissions }
    val permissionsRevoked = appPreferences.healthConnectEnabled &&
        healthConnectStatus == HealthConnectStatus.AVAILABLE &&
        healthConnectPermissions.isNotEmpty() &&
        !grantedHealthPermissions.containsAll(healthConnectPermissions)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth().testTag("profile_health_connect_card"),
            cornerRadius = 24.dp,
            elevated = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tr(R.string.health_connect), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                        Text(
                            text = when (healthConnectStatus) {
                                HealthConnectStatus.AVAILABLE -> if (appPreferences.healthConnectEnabled) tr(R.string.hc_connected) else tr(R.string.hc_disconnected)
                                HealthConnectStatus.UPDATE_REQUIRED -> tr(R.string.hc_update_required)
                                HealthConnectStatus.NOT_SUPPORTED -> tr(R.string.hc_unavailable)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (appPreferences.healthConnectEnabled && !permissionsRevoked) glass.mint else glass.textSecondary
                        )
                    }
                    Switch(
                        checked = appPreferences.healthConnectEnabled,
                        enabled = healthConnectStatus == HealthConnectStatus.AVAILABLE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable) launchHealthPermissions()
                            else onDisableHealthConnect()
                        },
                        modifier = Modifier.testTag("health_connect_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = glass.onAccent, checkedTrackColor = glass.mint)
                    )
                }

                Text(
                    text = "${tr(R.string.health_connect_desc)} ${tr(R.string.hc_manual_priority_note)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )

                if (healthConnectStatus == HealthConnectStatus.AVAILABLE && (healthReadPermissions.isNotEmpty() || healthWritePermissions.isNotEmpty())) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.subtleFill)
                                .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = tr(R.string.hc_read_scope_fmt, grantedReadCount, healthReadPermissions.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (grantedReadCount == healthReadPermissions.size && healthReadPermissions.isNotEmpty()) glass.mint else glass.textSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(glass.subtleFill)
                                .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = tr(R.string.hc_write_scope_fmt, grantedWriteCount, healthWritePermissions.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (grantedWriteCount == healthWritePermissions.size && healthWritePermissions.isNotEmpty()) glass.mint else glass.textSecondary
                            )
                        }
                    }
                }

                if (permissionsRevoked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(glass.warningContainer)
                            .border(0.75.dp, glass.warning.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = glass.warning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(R.string.hc_permission_revoked), style = MaterialTheme.typography.bodySmall, color = glass.warning)
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .springClickable(RoundedCornerShape(12.dp), onClick = launchHealthPermissions)
                                .background(glass.surfaceElevated)
                                .border(0.75.dp, glass.warning.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .testTag("hc_reconnect_button")
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tr(R.string.hc_reconnect), style = MaterialTheme.typography.labelMedium, color = glass.warning)
                        }
                    }
                }

                if (appPreferences.healthConnectEnabled && healthConnectStatus == HealthConnectStatus.AVAILABLE) {
                    val syncStatusText = if (appPreferences.lastHealthConnectSyncAt > 0L) {
                        tr(R.string.hc_last_sync_fmt, fmt.formatTimeShort(appPreferences.lastHealthConnectSyncAt))
                    } else {
                        tr(R.string.hc_never_synced)
                    }
                    Text(syncStatusText, style = MaterialTheme.typography.labelSmall, color = glass.textTertiary)

                    if (todayState.hasActiveCaloriesConflict) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(glass.carbsContainer)
                                .border(0.75.dp, glass.carbs.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = glass.carbs, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr(R.string.hc_conflict_title), style = MaterialTheme.typography.labelLarge, color = glass.carbs)
                            }
                            Text(
                                text = tr(
                                    R.string.hc_conflict_body,
                                    fmt.formatInt(todayState.activity.activeCalories),
                                    fmt.formatInt(todayState.activity.healthConnectActiveCalories)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .springClickable(RoundedCornerShape(12.dp), onClick = onUseHealthConnectActive)
                                    .background(glass.surfaceElevated)
                                    .border(0.75.dp, glass.carbs.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(tr(R.string.breakdown_active_use_hc), style = MaterialTheme.typography.labelMedium, color = glass.carbs)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .springClickable(RoundedCornerShape(14.dp)) { onSyncHealthConnect() }
                            .background(glass.mintContainer)
                            .border(0.75.dp, glass.mint.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSyncingHealthConnect) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = glass.mint)
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = glass.mint, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(tr(R.string.hc_sync_now), style = MaterialTheme.typography.labelLarge, color = glass.mint)
                    }
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            ToggleRow(
                title = tr(R.string.reminders),
                subtitle = tr(R.string.reminders_desc),
                checked = appPreferences.remindersEnabled,
                testTag = "toggle_evening_reminder",
                onCheckedChange = { enable ->
                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                        if (granted) onToggleReminders(true)
                        else notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onToggleReminders(enable)
                    }
                }
            )
        }
    }
}

@Composable
private fun BackupSubmenu(
    pendingBackupPreview: BackupImportPreview?,
    backupError: String?,
    onExportJson: (Uri) -> Unit,
    onExportCsv: (Uri) -> Unit,
    onImportJson: (Uri) -> Unit,
    onConfirmBackupImport: (BackupImportMode) -> Unit,
    onDismissBackupPreview: () -> Unit,
    onClearBackupError: () -> Unit,
    onDeleteAllLocalData: () -> Unit
) {
    val glass = LocalGlassTokens.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var selectedImportMode by remember(pendingBackupPreview) { mutableStateOf(BackupImportMode.MERGE) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportJson(uri) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> if (uri != null) onExportCsv(uri) }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportJson(uri) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!backupError.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(glass.warningContainer)
                    .border(0.75.dp, glass.warning.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = glass.warning, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tr(R.string.backup_corrupt_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.warning,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClearBackupError) {
                    Text(tr(R.string.close), color = glass.warning)
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth().testTag("profile_backup_card"),
            cornerRadius = 24.dp,
            elevated = true,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr(R.string.backup_json_section), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text(tr(R.string.backup_json_desc), style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackupActionPill(
                        icon = Icons.Rounded.Upload,
                        label = tr(R.string.export_json),
                        accent = glass.mint,
                        container = glass.mintContainer,
                        onClick = { exportJsonLauncher.launch("openfuel-backup.json") },
                        modifier = Modifier.weight(1f).testTag("export_json_button")
                    )
                    BackupActionPill(
                        icon = Icons.Rounded.Download,
                        label = tr(R.string.import_json),
                        accent = glass.textPrimary,
                        container = glass.subtleFill,
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f).testTag("import_json_button")
                    )
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth().testTag("profile_csv_card"),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr(R.string.backup_csv_section), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text(tr(R.string.backup_csv_desc), style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                BackupActionPill(
                    icon = Icons.Rounded.Upload,
                    label = tr(R.string.export_csv),
                    accent = glass.protein,
                    container = glass.proteinContainer,
                    onClick = { exportCsvLauncher.launch("openfuel-diary.csv") },
                    modifier = Modifier.fillMaxWidth().testTag("export_csv_button")
                )
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth().testTag("profile_delete_local_card"),
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr(R.string.delete_local_data_title), style = MaterialTheme.typography.titleMedium, color = glass.warning)
                Text(tr(R.string.delete_local_data_desc), style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                BackupActionPill(
                    icon = Icons.Rounded.DeleteOutline,
                    label = tr(R.string.delete_local_data_action),
                    accent = glass.warning,
                    container = glass.warningContainer,
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth().testTag("delete_local_data_button")
                )
            }
        }
    }

    if (pendingBackupPreview != null) {
        AlertDialog(
            onDismissRequest = onDismissBackupPreview,
            title = { Text(tr(R.string.backup_preview_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = tr(
                            R.string.backup_preview_summary_fmt,
                            pendingBackupPreview.totalEntries,
                            pendingBackupPreview.newEntries,
                            pendingBackupPreview.duplicateEntries,
                            pendingBackupPreview.totalRecipes,
                            pendingBackupPreview.totalPersonalProducts,
                            pendingBackupPreview.totalWeights
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable(RoundedCornerShape(12.dp)) { selectedImportMode = BackupImportMode.MERGE }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedImportMode == BackupImportMode.MERGE,
                            onClick = { selectedImportMode = BackupImportMode.MERGE }
                        )
                        Column {
                            Text(tr(R.string.backup_mode_merge), style = MaterialTheme.typography.labelLarge)
                            Text(tr(R.string.backup_mode_merge_desc), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .springClickable(RoundedCornerShape(12.dp)) { selectedImportMode = BackupImportMode.REPLACE }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedImportMode == BackupImportMode.REPLACE,
                            onClick = { selectedImportMode = BackupImportMode.REPLACE }
                        )
                        Column {
                            Text(tr(R.string.backup_mode_replace), style = MaterialTheme.typography.labelLarge, color = glass.warning)
                            Text(tr(R.string.backup_mode_replace_desc), style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfirmBackupImport(selectedImportMode) },
                    modifier = Modifier.testTag("confirm_backup_import_button")
                ) {
                    Text(tr(R.string.backup_import_confirm), color = glass.mint)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissBackupPreview) {
                    Text(tr(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(tr(R.string.delete_local_data_title)) },
            text = { Text(tr(R.string.delete_local_data_confirm_body), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllLocalData()
                    },
                    modifier = Modifier.testTag("confirm_delete_local_data_button")
                ) {
                    Text(tr(R.string.delete_local_data_action), color = glass.warning)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(tr(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun PrivacyAndPromiseSubmenu(localProductCount: Int) {
    val glass = LocalGlassTokens.current
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        elevated = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(glass.mintContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = glass.mint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr(R.string.privacy_title), style = MaterialTheme.typography.titleMedium, color = glass.textPrimary)
                Text(tr(R.string.privacy_body), style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                Text(tr(R.string.privacy_barcode_note), style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
                Text(tr(R.string.local_db_count_fmt, localProductCount), style = MaterialTheme.typography.labelSmall, color = glass.mint)
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val glass = LocalGlassTokens.current
    val view = LocalView.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = glass.textSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = {
                HapticEngine.toggle(view, it)
                onCheckedChange(it)
            },
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(checkedThumbColor = glass.onAccent, checkedTrackColor = glass.mint)
        )
    }
}

@Composable
private fun BackupActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    Row(
        modifier = modifier
            .height(48.dp)
            .springClickable(RoundedCornerShape(14.dp), onClick = onClick)
            .background(container)
            .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val isExpressive = glass.designStyle == AppDesignStyle.MATERIAL_EXPRESSIVE
    val corner by animateDpAsState(
        targetValue = if (isExpressive && selected) 22.dp else 14.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 440f),
        label = "choicePillCorner"
    )
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .springClickable(shape, onClick = onClick)
            .background(if (selected) glass.mintContainer else glass.subtleFill)
            .border(
                width = if (selected) 1.dp else 0.75.dp,
                color = if (selected) glass.mint.copy(alpha = 0.50f) else glass.border,
                shape = shape
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.mint else glass.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@Composable
private fun rememberHealthConnectPermissionTrigger(
    permissions: Set<String>,
    onResult: (Set<String>) -> Unit
): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract(),
        onResult = onResult
    )
    return {
        if (permissions.isNotEmpty()) {
            launcher.launch(permissions)
        }
    }
}
