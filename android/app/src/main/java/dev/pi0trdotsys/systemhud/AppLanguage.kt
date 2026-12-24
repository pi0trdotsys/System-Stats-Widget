package dev.pi0trdotsys.systemhud

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * The language of the app, the widget and the notifications: Polish on a Polish phone, English on any other, or the
 * one chosen in the app. From Android 13 on the system keeps the choice, so it is in the phone's settings too; older
 * versions keep it here. The page asks for it through SystemStatsPlugin.
 */
object AppLanguage {
    const val SYSTEM = "system"

    private const val PREFS = "system_hud_language"
    private const val KEY = "choice"

    /** "pl", "en" or [SYSTEM]. */
    fun choice(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val own = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (own.isEmpty) SYSTEM else own[0].language
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: SYSTEM
        }

    fun choose(context: Context, choice: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales =
                if (choice == SYSTEM) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(choice)
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, choice).apply()
        }
    }

    fun polish(context: Context): Boolean = isPolish(choice(context), phoneLanguage(context))

    internal fun isPolish(choice: String, phone: String): Boolean = (if (choice == SYSTEM) phone else choice) == "pl"

    /** Resources in the language of the app. The widget is drawn by the launcher, which knows only the phone's. */
    fun localized(context: Context): Context {
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale(polish(context)))
        return context.createConfigurationContext(config)
    }

    /** For numbers: 31.4 is 31,4 in Polish. */
    fun locale(polish: Boolean): Locale = if (polish) Locale("pl", "PL") else Locale.US

    /** From Android 13 on the system is asked, because the resources of the process already follow the choice. */
    private fun phoneLanguage(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val system = context.getSystemService(LocaleManager::class.java).systemLocales
            return if (system.isEmpty) Locale.getDefault().language else system[0].language
        }
        @Suppress("DEPRECATION")
        return Resources.getSystem().configuration.locale.language
    }
}
