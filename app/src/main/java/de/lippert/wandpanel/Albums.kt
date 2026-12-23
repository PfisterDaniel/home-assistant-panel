package de.lippert.wandpanel

import android.app.Activity
import android.app.AlertDialog
import android.text.InputFilter
import android.widget.EditText
import android.widget.FrameLayout
import java.io.File

/** Ein Album besteht aus den Fotos, die seinen Namen tragen. Es verschwindet mit dem letzten Foto. */
object Albums {
    val ALL get() = L("Alle Fotos", "All photos")

    /** Name -> Fotos, nur was auf diesem Rahmen liegt. */
    fun all(prefs: Prefs): Map<String, List<File>> {
        val edits = prefs.albums; val meta = prefs.meta
        val result = sortedMapOf<String, MutableList<File>>(String.CASE_INSENSITIVE_ORDER.thenBy { it })
        for (f in Library.files(prefs)) for (n in prefs.albums(f, edits, meta)) result.getOrPut(n) { mutableListOf() } += f
        return result
    }

    fun check(name: String): String? = when {
        name.isBlank() || name.length > 60 -> L("Bitte 1 bis 60 Zeichen eingeben", "Please enter 1 to 60 characters")
        name.equals(ALL, true) -> L("Dieser Name ist vergeben", "This name is already in use")
        else -> null
    }

    /** Umbenennen, ohne neuen Namen aufloesen. */
    fun rename(prefs: Prefs, old: String, new: String?) {
        for (f in all(prefs)[old].orEmpty()) prefs.setAlbums(f, prefs.albums(f) - old + listOfNotNull(new))
        if (prefs.text("album") == old) prefs.set("album", new ?: "")
    }

    /** Zuordnung eines Fotos aendern. */
    fun assign(a: Activity, prefs: Prefs, f: File, done: () -> Unit): AlertDialog {
        val mine = prefs.albums(f).toMutableSet()
        val names = (all(prefs).keys + mine).toList()
        val b = AlertDialog.Builder(a).setTitle(L("In Alben aufnehmen", "Add to albums"))
        if (names.isEmpty()) b.setMessage(L("Es gibt noch kein Album.", "There is no album yet."))
        else b.setMultiChoiceItems(names.toTypedArray(), BooleanArray(names.size) { names[it] in mine }) { _, i, on -> if (on) mine += names[i] else mine -= names[i] }
            .setPositiveButton("Ok") { _, _ -> prefs.setAlbums(f, mine.toList()); done() }
        return b.setNeutralButton(L("Neues Album", "New album")) { _, _ -> create(a, prefs) { prefs.setAlbums(f, (mine + it).toList()); done() } }
            .setNegativeButton(L("Abbrechen", "Cancel"), null).show()
    }

    private fun create(a: Activity, prefs: Prefs, done: (String) -> Unit) {
        val pad = (20 * a.resources.displayMetrics.density).toInt()
        val edit = EditText(a).apply { setSingleLine(); filters = arrayOf(InputFilter.LengthFilter(60)); contentDescription = L("Name des Albums", "Album name") }
        val d = AlertDialog.Builder(a).setTitle(L("Neues Album", "New album")).setView(FrameLayout(a).apply { setPadding(pad, pad / 2, pad, 0); addView(edit) })
            .setPositiveButton("Ok", null).setNegativeButton(L("Abbrechen", "Cancel"), null).create()
        d.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        d.setOnShowListener {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val n = edit.text.toString().trim()
                val error = check(n)
                if (error != null) edit.error = error else { d.dismiss(); done(n) }
            }
        }
        d.show()
    }
}
