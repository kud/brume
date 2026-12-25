package app.beansontoast.brume.ui

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.beansontoast.brume.R
import kotlinx.coroutines.flow.first

/**
 * The app's language, read from and written to the system (per-app locale, Android 13+). Brume
 * stores nothing: the system is the source of truth, and the choice never syncs (ADR 0001).
 * [tag] is "" for the system default, else a language from `res/xml/locales_config.xml`.
 */
class LanguageChoice(val tag: String, val onPick: (String) -> Unit)

/** Each language is named in itself and reads the same in every locale; only "System default" is translated. */
internal val languages = listOf("" to R.string.language_system, "en" to R.string.language_en, "fr" to R.string.language_fr)

@Composable
internal fun languageName(tag: String): String = stringResource(languages.firstOrNull { it.first == tag }?.second ?: R.string.language_system)

@RequiresApi(33)
internal fun currentLanguage(context: Context): String {
    val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
    return if (locales.isEmpty) "" else locales[0].language
}

@RequiresApi(33)
internal fun applyLanguage(context: Context, tag: String) {
    context.getSystemService(LocaleManager::class.java).applicationLocales =
        if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
}
