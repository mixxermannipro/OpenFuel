package com.example.ui.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import java.text.DateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class AppLanguage(val code: String, val nativeLabel: String, val speechTag: String) {
    SYSTEM("system", "System", Locale.getDefault().toLanguageTag()),
    DE("de", "Deutsch", "de-DE"),
    EN("en", "English", "en-US"),
    ES("es", "Español", "es-ES"),
    FR("fr", "Français", "fr-FR"),
    IT("it", "Italiano", "it-IT"),
    TR("tr", "Türkçe", "tr-TR");

    fun toLocale(): Locale = when (this) {
        SYSTEM -> Locale.getDefault()
        DE -> Locale.GERMANY
        EN -> Locale.US
        ES -> Locale("es", "ES")
        FR -> Locale.FRANCE
        IT -> Locale.ITALY
        TR -> Locale("tr", "TR")
    }

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class UnitSystem(val code: String) {
    METRIC("metric"),
    IMPERIAL("imperial");

    companion object {
        fun fromCode(code: String?): UnitSystem =
            entries.firstOrNull { it.code == code } ?: METRIC
    }
}

enum class ThemeMode(val code: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromCode(code: String?): ThemeMode =
            entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class AppDesignStyle(val code: String) {
    LIQUID_GLASS("liquid_glass"),
    MATERIAL_EXPRESSIVE("material_expressive");

    companion object {
        fun fromCode(code: String?): AppDesignStyle =
            entries.firstOrNull { it.code == code } ?: LIQUID_GLASS
    }
}

enum class AppAccentColor(val code: String) {
    SAGE("sage"),
    OCEAN("ocean"),
    INDIGO("indigo"),
    TERRACOTTA("terracotta"),
    BERRY("berry"),
    AMBER("amber"),
    DYNAMIC("dynamic");

    companion object {
        fun fromCode(code: String?): AppAccentColor =
            entries.firstOrNull { it.code == code } ?: SAGE
    }
}

@Immutable
class AppFormatting(
    val language: AppLanguage = AppLanguage.SYSTEM,
    val locale: Locale = Locale.getDefault(),
    val units: UnitSystem = UnitSystem.METRIC,
    val localizedContext: Context? = null
) {
    // Cached formatters eliminate allocations during 120Hz LazyColumn scrolling
    private val intFormatter: NumberFormat = NumberFormat.getIntegerInstance(locale)
    private val isoParser: SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    private val shortDateFmt: SimpleDateFormat = SimpleDateFormat("EE, d. MMM", locale)
    private val weekdayFmt: SimpleDateFormat = SimpleDateFormat("EE", locale)
    private val timeShortFmt: SimpleDateFormat = SimpleDateFormat("HH:mm", locale)
    private val birthDisplayFmt: DateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)

    @Synchronized
    fun formatInt(value: Int): String = intFormatter.format(value)

    fun formatOneDecimal(value: Double): String = String.format(locale, "%.1f", value)

    fun formatWeight(weightKg: Double): String = when (units) {
        UnitSystem.METRIC -> "${formatOneDecimal(weightKg)} kg"
        UnitSystem.IMPERIAL -> "${formatOneDecimal(weightKg * 2.20462)} lb"
    }

    fun formatWeightDelta(deltaKg: Double): String {
        val sign = if (deltaKg > 0.0) "+" else ""
        return when (units) {
            UnitSystem.METRIC -> "$sign${formatOneDecimal(deltaKg)} kg"
            UnitSystem.IMPERIAL -> "$sign${formatOneDecimal(deltaKg * 2.20462)} lb"
        }
    }

    fun formatPortion(grams: Double): String = when (units) {
        UnitSystem.METRIC -> "${grams.roundToInt()} g"
        UnitSystem.IMPERIAL -> "${formatOneDecimal(grams / 28.3495)} oz"
    }

    fun formatHeight(heightCm: Int): String = when (units) {
        UnitSystem.METRIC -> "$heightCm cm"
        UnitSystem.IMPERIAL -> {
            val totalInches = (heightCm / 2.54).roundToInt()
            val feet = totalInches / 12
            val inches = totalInches % 12
            "${feet}′${inches}″"
        }
    }

    @Synchronized
    fun formatTimeShort(epochMillis: Long): String = timeShortFmt.format(Date(epochMillis))

    @Synchronized
    fun formatBirthDate(isoDate: String?): String? {
        if (isoDate.isNullOrBlank()) return null
        val parsed = runCatching { isoParser.parse(isoDate) }.getOrNull() ?: return null
        return birthDisplayFmt.format(parsed)
    }

    @Synchronized
    fun formatDate(isoDate: String): String {
        val parsed = runCatching { isoParser.parse(isoDate) }.getOrNull() ?: return isoDate
        return shortDateFmt.format(parsed)
    }

    fun formatDisplayDate(isoDate: String): String = formatDate(isoDate)

    @Synchronized
    fun formatShortDate(
        isoDate: String,
        todayIso: String,
        yesterdayIso: String,
        todayWord: String,
        yesterdayWord: String
    ): String {
        if (isoDate == todayIso) return todayWord
        if (isoDate == yesterdayIso) return yesterdayWord
        val parsed = runCatching { isoParser.parse(isoDate) }.getOrNull() ?: return isoDate
        return shortDateFmt.format(parsed)
    }

    @Synchronized
    fun formatWeekdayShort(isoDate: String): String {
        val parsed = runCatching { isoParser.parse(isoDate) }.getOrNull() ?: return isoDate.takeLast(2)
        return weekdayFmt.format(parsed).take(2)
    }

    fun string(@StringRes id: Int, vararg args: Any): String {
        val ctx = localizedContext ?: return ""
        return if (args.isEmpty()) ctx.getString(id) else String.format(locale, ctx.getString(id), *args)
    }
}

val LocalAppFormatting = staticCompositionLocalOf { AppFormatting() }

fun Context.createLocalizedContext(language: AppLanguage): Context {
    val locale = language.toLocale()
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    return createConfigurationContext(config)
}

fun Context.getLocalizedString(language: AppLanguage, @StringRes id: Int, vararg args: Any): String {
    val locale = language.toLocale()
    val localized = createLocalizedContext(language)
    return if (args.isEmpty()) localized.getString(id) else String.format(locale, localized.getString(id), *args)
}

@Composable
fun ProvideAppLocalization(
    language: AppLanguage,
    units: UnitSystem,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val locale = remember(language) { language.toLocale() }
    val localizedContext = remember(baseContext, locale) {
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        baseContext.createConfigurationContext(config)
    }
    val formatting = remember(language, locale, units, localizedContext) {
        AppFormatting(
            language = language,
            locale = locale,
            units = units,
            localizedContext = localizedContext
        )
    }
    CompositionLocalProvider(LocalAppFormatting provides formatting) {
        content()
    }
}

@Composable
fun tr(@StringRes id: Int): String {
    val ctx = LocalAppFormatting.current.localizedContext ?: LocalContext.current
    return ctx.getString(id)
}

@Composable
fun tr(@StringRes id: Int, vararg args: Any): String {
    val fmt = LocalAppFormatting.current
    val ctx = fmt.localizedContext ?: LocalContext.current
    return String.format(fmt.locale, ctx.getString(id), *args)
}
