package de.lippert.wandpanel

/** Zeitfenster in Minuten seit Mitternacht. Ende ist exklusiv, Fenster ueber Mitternacht sind erlaubt. */
object Standby {
    const val ALL_DAYS = 127

    fun active(now: Int, from: Int, to: Int): Boolean = when {
        from == to -> false
        from < to -> now in from until to
        else -> now >= from || now < to
    }

    /** day: 0 = Montag. days: Bit 0 = Montag. Entscheidend ist der Tag, an dem das Fenster beginnt. */
    fun active(day: Int, now: Int, from: Int, to: Int, days: Int): Boolean {
        fun on(d: Int) = days shr ((d + 7) % 7) and 1 == 1
        return when {
            from == to -> false
            from < to -> on(day) && now in from until to
            else -> (on(day) && now >= from) || (on(day - 1) && now < to)
        }
    }

    /** "22:30" -> 1350, ungueltig -> null */
    fun parse(text: String): Int? {
        val m = Regex("""(\d{1,2}):(\d{2})""").matchEntire(text.trim()) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        return if (h < 24 && min < 60) h * 60 + min else null
    }

    fun format(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    fun days(mask: Int): String = when (mask and ALL_DAYS) {
        ALL_DAYS -> L("täglich", "daily")
        31 -> L("Montag bis Freitag", "Monday to Friday")
        96 -> L("am Wochenende", "on weekends")
        0 -> L("nie", "never")
        else -> NAMES.filterIndexed { i, _ -> mask shr i and 1 == 1 }.joinToString(", ")
    }

    val NAMES get() = listOf(L("Mo", "Mon"), L("Di", "Tue"), L("Mi", "Wed"), L("Do", "Thu"), L("Fr", "Fri"), L("Sa", "Sat"), L("So", "Sun"))
}
