package de.lippert.wandpanel

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.io.File
import java.security.MessageDigest

/** Installiert eine neue Fassung dieser App. Braucht das su des Rahmens. */
object Update {
    fun sha256(f: File): String {
        val d = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { s -> val b = ByteArray(1 shl 16); while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) } }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    /** Blockiert. Liefert eine Fehlermeldung; bei Erfolg beendet Android die App meist schon vorher. */
    @Suppress("DEPRECATION")
    fun install(context: Context, apk: File, sha256: String): String? {
        try {
            if (sha256(apk) != sha256) return L("Update beschädigt", "Update damaged")
            val pm = context.packageManager
            val own = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            val new = pm.getPackageArchiveInfo(apk.path, PackageManager.GET_SIGNATURES)
            if (new == null || new.packageName != own.packageName) return L("Update enthält nicht diese App", "Update does not contain this app")
            if (new.versionCode < own.versionCode) return L("Update ist älter als die installierte Version", "Update is older than the installed version")
            if (new.signatures?.toSet() != own.signatures?.toSet())
                return L("Update ist mit einem anderen Schlüssel signiert. Bitte per Karte installieren.", "Update is signed with a different key. Please install it from a memory card.")
            // Ueber /data/local/tmp, die privaten Dateien der App darf der Installationsdienst nicht lesen
            val tmp = "/data/local/tmp/panel-update.apk"
            val out = Backlight.run("cp ${Backlight.quote(apk.path)} $tmp && chmod 644 $tmp && pm install -r -g $tmp; rm -f $tmp", 120)
            return if (out?.contains("Success") == true) null else L("Installation fehlgeschlagen: ", "Installation failed: ") + (out?.takeLast(150) ?: L("Zeitablauf", "timeout"))
        } finally { apk.delete() }
    }
}

/** Nach einem Update wieder nach vorn, Android oeffnet sonst womoeglich einen anderen Startbildschirm. */
class Updated : BroadcastReceiver() {
    override fun onReceive(context: Context, i: Intent) {
        if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED)
            context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
