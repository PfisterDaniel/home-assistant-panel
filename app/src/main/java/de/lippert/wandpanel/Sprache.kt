package de.lippert.wandpanel

import android.content.Context
import android.util.Log
import java.util.Locale

/** Texte stehen zweisprachig an Ort und Stelle. Es gilt die Systemsprache, alles ausser Deutsch wird Englisch. */
fun L(de: String, en: String): String = if (Sprache.german) de else en

object Sprache {
    val CHOICES = listOf("Deutsch" to "de-DE", "English" to "en-US")

    val german get() = Locale.getDefault().language == "de"

    /** Fuer Datum und Zahlen. */
    val format: Locale get() = if (german) Locale.GERMANY else Locale.getDefault()

    /** Stellt die Systemsprache um, Android baut danach alle Fenster neu auf. Laeuft nicht im UI-Thread. */
    fun set(context: Context, tag: String) {
        Backlight.run("pm grant ${context.packageName} android.permission.CHANGE_CONFIGURATION; appops set ${context.packageName} WRITE_SETTINGS allow")
        try {
            Class.forName("com.android.internal.app.LocalePicker").getMethod("updateLocale", Locale::class.java).invoke(null, Locale.forLanguageTag(tag))
        } catch (e: ReflectiveOperationException) {
            Log.w("Wandpanel", "Sprache nicht umgestellt", e.cause ?: e)
        }
    }
}
