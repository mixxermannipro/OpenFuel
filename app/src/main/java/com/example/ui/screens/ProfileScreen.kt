package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AiSettingsState
import com.example.data.local.UserProfileEntity
import com.example.data.local.VaultKeySummary
import com.example.data.model.AiProvider
import com.example.domain.CalorieCalculator
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.StaggeredGlassAppear
import com.example.ui.components.springClickable
import com.example.ui.theme.LocalGlassTokens

@Composable
fun ProfileScreen(
    profile: UserProfileEntity,
    aiSettings: AiSettingsState,
    vaultSummary: VaultKeySummary,
    localProductCount: Int,
    isRefreshingModels: Boolean,
    listState: LazyListState,
    onSaveProfile: (UserProfileEntity) -> Unit,
    onSelectProvider: (AiProvider) -> Unit,
    onSelectModel: (AiProvider, String) -> Unit,
    onRefreshModels: (AiProvider) -> Unit,
    onOpenKeySheet: (AiProvider) -> Unit,
    onDeleteKey: (AiProvider) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    val context = LocalContext.current

    var ageText by remember(profile.age) { mutableStateOf(profile.age.toString()) }
    var heightText by remember(profile.heightCm) { mutableStateOf(profile.heightCm.toString()) }
    var weightText by remember(profile.weightKg) { mutableStateOf("%.1f".format(profile.weightKg)) }
    var sex by remember(profile.sex) { mutableStateOf(profile.sex) }
    var activityFactor by remember(profile.activityFactor) { mutableDoubleStateOf(profile.activityFactor) }

    val draftProfile = profile.copy(
        age = ageText.toIntOrNull()?.coerceIn(14, 100) ?: profile.age,
        heightCm = heightText.toIntOrNull()?.coerceIn(120, 230) ?: profile.heightCm,
        weightKg = weightText.replace(",", ".").toDoubleOrNull()?.coerceIn(35.0, 250.0) ?: profile.weightKg,
        sex = sex,
        activityFactor = activityFactor
    )
    val previewTargets = CalorieCalculator.calculate(draftProfile, 0)

    LaunchedEffect(profile) {
        ageText = profile.age.toString()
        heightText = profile.heightCm.toString()
        weightText = "%.1f".format(profile.weightKg)
        sex = profile.sex
        activityFactor = profile.activityFactor
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 128.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "profile_header") {
            Column {
                Text(
                    text = "Profil",
                    style = MaterialTheme.typography.headlineLarge,
                    color = glass.textPrimary
                )
                Text(
                    text = "Bedarf, KI-Anbieter & API-Key-Tresor",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        // Editable Profile Card
        item(key = "profile_body") {
            StaggeredGlassAppear(index = 0) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_body_card"),
                    cornerRadius = 24.dp,
                    elevated = true,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(glass.mintContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = glass.mint,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Körperdaten & Mifflin-St Jeor",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "Grundumsatz ${formatDeInt(previewTargets.bmrKcal)} kcal · Alltag ${formatDeInt(previewTargets.baseConsumptionKcal)} kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.mint
                                )
                            }
                        }

                        // Sex toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChoicePill(
                                label = "Männlich",
                                selected = sex == "MALE",
                                onClick = { sex = "MALE" },
                                modifier = Modifier.weight(1f)
                            )
                            ChoicePill(
                                label = "Weiblich",
                                selected = sex == "FEMALE",
                                onClick = { sex = "FEMALE" },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassNumberField(
                                label = "Alter",
                                value = ageText,
                                onValueChange = { ageText = it.filter { ch -> ch.isDigit() }.take(3) },
                                suffix = "J",
                                modifier = Modifier.weight(1f)
                            )
                            GlassNumberField(
                                label = "Größe",
                                value = heightText,
                                onValueChange = { heightText = it.filter { ch -> ch.isDigit() }.take(3) },
                                suffix = "cm",
                                modifier = Modifier.weight(1f)
                            )
                            GlassNumberField(
                                label = "Gewicht",
                                value = weightText,
                                onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(5) },
                                suffix = "kg",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Alltag ohne Sportuhr-Aktivkalorien",
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ChoicePill(
                                label = "Ruhig",
                                selected = activityFactor <= 1.21,
                                onClick = { activityFactor = 1.20 },
                                modifier = Modifier.weight(1f)
                            )
                            ChoicePill(
                                label = "Normal",
                                selected = activityFactor in 1.22..1.32,
                                onClick = { activityFactor = 1.28 },
                                modifier = Modifier.weight(1f)
                            )
                            ChoicePill(
                                label = "Aktiv",
                                selected = activityFactor > 1.32,
                                onClick = { activityFactor = 1.38 },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Button(
                            onClick = { onSaveProfile(draftProfile) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_profile_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = glass.mint,
                                contentColor = Color(0xFF06160B)
                            )
                        ) {
                            Text("Profil speichern", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // AI Provider & Live Free-Tier Models Card
        item(key = "ai_provider_card") {
            StaggeredGlassAppear(index = 1) {
                val activeProvider = aiSettings.selectedProvider
                val models = aiSettings.modelsFor(activeProvider)
                val selectedModelId = aiSettings.currentModelId()
                val updatedAt = aiSettings.updatedAtFor(activeProvider)

                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_ai_provider_card"),
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(glass.proteinContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = glass.protein,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "KI-Schätzung (Free Tier)",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "Läuft nur auf Antippen · striktes JSON",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                            IconButton(
                                onClick = { onRefreshModels(activeProvider) },
                                enabled = !isRefreshingModels && vaultSummary.hasKey(activeProvider),
                                modifier = Modifier.testTag("refresh_models_button")
                            ) {
                                if (isRefreshingModels) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = glass.protein
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Modelle aktualisieren",
                                        tint = if (vaultSummary.hasKey(activeProvider)) glass.protein else glass.textTertiary
                                    )
                                }
                            }
                        }

                        // Provider selector: Google AI Studio vs Groq
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiProvider.entries.forEach { provider ->
                                val selected = provider == activeProvider
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .springClickable(RoundedCornerShape(16.dp)) { onSelectProvider(provider) }
                                        .background(if (selected) glass.proteinContainer else Color.White.copy(alpha = 0.04f))
                                        .border(
                                            width = if (selected) 1.dp else 0.75.dp,
                                            color = if (selected) glass.protein.copy(alpha = 0.5f) else glass.border,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .testTag("select_provider_${provider.name.lowercase()}")
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) glass.protein else glass.textPrimary,
                                        maxLines = 1
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = if (provider == AiProvider.GOOGLE) "Gemini Flash / Gemma" else "Groq Chat-Modelle",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Live Free-Tier model list
                        val updateLabel = if (updatedAt > 0L) {
                            val hoursAgo = ((System.currentTimeMillis() - updatedAt) / 3_600_000L).coerceAtLeast(0L)
                            if (hoursAgo == 0L) "Live-Liste aktuell (Auto-Update alle 24 h)"
                            else "Stand vor $hoursAgo Std. (Auto-Update alle 24 h)"
                        } else {
                            "Key hinterlegen, um Free-Tier-Modelle live zu laden"
                        }
                        Text(
                            text = updateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = glass.textTertiary
                        )

                        if (models.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.03f))
                                    .border(0.75.dp, glass.border, RoundedCornerShape(14.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Standard: $selectedModelId · Sobald dein ${activeProvider.displayName}-Key im Tresor liegt, werden alle verfügbaren Free-Tier-Modelle automatisch geladen.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                models.take(8).forEach { model ->
                                    val isSel = model.id == selectedModelId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .springClickable(RoundedCornerShape(14.dp)) {
                                                onSelectModel(activeProvider, model.id)
                                            }
                                            .background(if (isSel) glass.mintContainer else Color.White.copy(alpha = 0.03f))
                                            .border(
                                                0.75.dp,
                                                if (isSel) glass.mint.copy(alpha = 0.45f) else glass.border,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = model.displayName,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isSel) glass.mint else glass.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = buildString {
                                                    append(model.id)
                                                    if (model.supportsVision) append(" · Foto & Text") else append(" · Text")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = glass.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isSel) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Ausgewählt",
                                                tint = glass.mint,
                                                modifier = Modifier.size(18.dp)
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

        // API-Key Vault Card
        item(key = "api_key_vault") {
            StaggeredGlassAppear(index = 2) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_api_vault_card"),
                    cornerRadius = 24.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(glass.carbsContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = glass.carbs,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "API-Key-Tresor",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "AES-256 verschlüsselt im Android Keystore · nur letzte 4 Zeichen sichtbar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                        }

                        AiProvider.entries.forEachIndexed { idx, provider ->
                            val masked = vaultSummary.maskedFor(provider)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.03f))
                                    .border(0.75.dp, glass.border, RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = provider.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = glass.textPrimary
                                        )
                                        Text(
                                            text = masked?.let { "Gespeichert · $it" } ?: "Kein Key hinterlegt",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (masked != null) glass.mint else glass.textTertiary
                                        )
                                    }
                                    if (masked != null) {
                                        IconButton(
                                            onClick = { onDeleteKey(provider) },
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Key löschen",
                                                tint = glass.warning,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .springClickable(RoundedCornerShape(12.dp)) {
                                                onOpenKeySheet(provider)
                                            }
                                            .background(glass.mintContainer)
                                            .border(0.75.dp, glass.mint.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                            .testTag("edit_key_${provider.name.lowercase()}")
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Key,
                                            contentDescription = null,
                                            tint = glass.mint,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (masked != null) "Ersetzen" else "Key eintragen",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = glass.mint
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .springClickable(RoundedCornerShape(12.dp)) {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(provider.keyCreateUrl))
                                                    )
                                                }
                                            }
                                            .background(Color.White.copy(alpha = 0.05f))
                                            .border(0.75.dp, glass.border, RoundedCornerShape(12.dp))
                                            .testTag("create_key_link_${provider.name.lowercase()}")
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = glass.textSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Kostenlos holen",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = glass.textSecondary
                                        )
                                    }
                                }
                            }
                            if (idx == 0) {
                                HorizontalDivider(color = glass.divider.copy(alpha = 0.4f), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }
        }

        // Local Privacy & Open Source Info Card
        item(key = "privacy_card") {
            StaggeredGlassAppear(index = 3) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = glass.mint,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "100 % Lokal & Open Source (MIT)",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Kein Account, keine Cloud, keine Werbung, kein Tracking. Alle Tagebuch-, Gewichts- und Profildaten liegen ausschließlich lokal in deiner Room-Datenbank. Enthält $localProductCount kuratierte deutsche Supermarkt- & Bäckerprodukte.",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }
        }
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
    Box(
        modifier = modifier
            .height(44.dp)
            .springClickable(RoundedCornerShape(14.dp), onClick = onClick)
            .background(if (selected) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.04f))
            .border(
                width = 0.75.dp,
                color = if (selected) Color.White.copy(alpha = 0.28f) else glass.border,
                shape = RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) glass.textPrimary else glass.textSecondary
        )
    }
}

@Composable
private fun GlassNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    suffix: String,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassTokens.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        suffix = { Text(suffix, style = MaterialTheme.typography.labelSmall, color = glass.textTertiary) },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelLarge.copy(color = glass.textPrimary),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = glass.mint,
            unfocusedBorderColor = glass.border,
            focusedLabelColor = glass.mint,
            unfocusedLabelColor = glass.textSecondary,
            cursorColor = glass.mint
        )
    )
}
