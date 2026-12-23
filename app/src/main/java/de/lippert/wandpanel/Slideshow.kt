package de.lippert.wandpanel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import java.util.concurrent.Executors

/** Diashow mit Bildern und Videos, dazu Uhr, Wetter und Beschreibung. */
class Slideshow(context: Context, private val prefs: Prefs) : FrameLayout(context) {
    private class Slide(context: Context) : FrameLayout(context) {
        val back = ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        val front = ImageView(context)

        init {
            addView(back, LayoutParams(-1, -1))
            addView(front, LayoutParams(-1, -1))
            alpha = 0f
        }
    }

    private class Content(val image: Bitmap, val back: Drawable?, val fill: Boolean, val caption: String, val video: File?, val files: List<File>)
    private class Part(val file: File, val image: Bitmap, val look: Look)

    private val ui = Handler(Looper.getMainLooper())
    private val loader = Executors.newSingleThreadExecutor()
    private val slides = arrayOf(Slide(context), Slide(context))
    private val hint = label(20f).apply { gravity = Gravity.CENTER; setTextColor(Color.LTGRAY) }
    private val time = label(64f)
    private val date = label(20f)
    private val weatherIcon = ImageView(context).apply { setColorFilter(Color.WHITE) }
    private val weatherText = label(28f)
    private val weatherRow = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(weatherIcon, LinearLayout.LayoutParams(dp(40), dp(40)))
        addView(weatherText, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(10) })
    }
    private val caption = label(22f).apply { gravity = Gravity.END; maxLines = 3 }
    private val texture = TextureView(context).apply { visibility = View.GONE }
    private var player: MediaPlayer? = null
    private var current = 0
    private var queue = ArrayDeque<File>()
    private var last: File? = null
    /** Gerade sichtbare Dateien, bei einer Collage von links nach rechts. */
    var shown = emptyList<File>()
        private set
    private var running = false
    private var generation = 0
    private val next = Runnable { load() }
    private val minute = object : Runnable {
        override fun run() { widgets(); ui.postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000) }
    }

    init {
        setBackgroundColor(Color.BLACK)
        slides.forEach { addView(it, LayoutParams(-1, -1)) }
        addView(texture, LayoutParams(-1, -1, Gravity.CENTER))
        val info = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(weatherRow)
            addView(time)
            addView(date)
        }
        addView(info, LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(32), 0, 0, dp(24)) })
        addView(caption, LayoutParams(dp(640), -2, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(32), dp(28)) })
        addView(hint, LayoutParams(-1, -1))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun label(size: Float) = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = size
        setShadowLayer(8f, 0f, 2f, 0xCC000000.toInt())
    }

    fun start() {
        if (running) return
        running = true
        generation++
        minute.run()
        load()
    }

    fun stop() {
        running = false
        generation++
        ui.removeCallbacks(next)
        ui.removeCallbacks(minute)
        endVideo()
    }

    /** Nach geaenderten Einstellungen oder Bildern neu einlesen. */
    fun reload() {
        loader.execute { queue.clear() }
        if (running) { stop(); start() } else widgets()
    }

    fun widgets() {
        val zone = TimeZone.getTimeZone(prefs.zone)
        fun format(f: String) = SimpleDateFormat(f, Sprache.format).apply { timeZone = zone }.format(Date())
        val clock = prefs.flag("clock")
        time.visibility = if (clock) View.VISIBLE else View.GONE
        date.visibility = time.visibility
        time.text = format(if (prefs.flag("h24")) "HH:mm" else "h:mm a")
        date.text = format(L("EEEE, d. MMMM", "EEEE, MMMM d"))
        val w = try { JSONObject(prefs.weather) } catch (e: Exception) { JSONObject() }
        val shown = prefs.flag("weather") && w.has("temperature")
        weatherRow.visibility = if (shown) View.VISIBLE else View.GONE
        if (shown) {
            weatherText.text = Weather.format(w.optDouble("temperature"), w.optString("unit"), prefs.text("unit"))
            val id = resources.getIdentifier("ic_w_" + w.optString("condition").replace('-', '_'), "drawable", context.packageName)
            weatherIcon.setImageResource(if (id != 0) id else R.drawable.ic_w_cloudy)
        }
    }

    private fun load() {
        val gen = generation
        loader.execute {
            var content: Content? = null
            var tries = 0
            try {
                while (content == null && tries++ < 20) {
                    if (queue.isEmpty()) queue = ArrayDeque(sorted())
                    val f = queue.removeFirstOrNull() ?: break
                    if (f == last && queue.isNotEmpty()) { queue.addLast(f); continue }
                    last = f
                    content = try { build(f) } catch (e: Throwable) {
                        Log.w("Wandpanel", "Datei nicht lesbar: ${f.name}", e); null
                    }
                }
            } catch (e: Exception) { Log.w("Wandpanel", "Bilder nicht lesbar", e) }
            ui.post { if (gen == generation) show(content) }
        }
    }

    private fun sorted(): List<File> {
        val files = Library.shown(prefs)
        return if (prefs.text("order") == "random") files.shuffled() else Library.sort(files, prefs, prefs.text("order"), prefs.flag("newest"))
    }

    private fun build(f: File): Content? {
        val video = Library.isVideo(f)
        val metas = prefs.meta
        val views = prefs.views
        val meta = metas.optJSONObject(f.nameWithoutExtension)
        val look = if (video) Look() else prefs.look(f, views, metas)
        var fill = !video && look.fills(prefs.flag("fill"))
        val mix = !video && prefs.flag("collage") && look.fit != "fit"
        var image = (if (video) poster(f) else decode(f, look, fill || mix)) ?: return null
        var mixed = false
        var files = listOf(f)
        if (mix && image.height > image.width) {
            val parts = mutableListOf(Part(f, image, look))
            val i = queue.iterator()
            var looked = 0
            while (i.hasNext() && parts.size < prefs.num("collage_max") && looked++ < 12) {
                val g = i.next()
                if (Library.isVideo(g)) continue
                val l = prefs.look(g, views, metas)
                if (l.fit == "fit" || !Library.portrait(g, l.rotate)) continue
                val b = try { decode(g, l, true) } catch (e: Throwable) { null } ?: continue
                parts += Part(g, b, l)
                i.remove()
            }
            if (parts.size > 1) { image = collage(parts); fill = true; mixed = true; files = parts.map { it.file } }
        }
        val cut = if (fill && !mixed) faces(f, look, image, MAX_W.toFloat() / MAX_H) else look
        if (fill && !mixed && cut != Look()) {
            val (x, y, w, h) = cut.crop(image.width, image.height, MAX_W.toFloat() / MAX_H)
            image = Bitmap.createBitmap(image, x, y, w, h)
        }
        val back = if (fill) null else when (prefs.text("background")) {
            "blur" -> {
                val tiny = Bitmap.createScaledBitmap(image, 24, 15, true)
                BitmapDrawable(resources, Bitmap.createScaledBitmap(tiny, 192, 120, true)).apply { setColorFilter(0x99000000.toInt(), PorterDuff.Mode.SRC_ATOP) }
            }
            "gradient" -> {
                val t = Bitmap.createScaledBitmap(image, 1, 2, true)
                GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(t.getPixel(0, 0), t.getPixel(0, 1)))
            }
            else -> null
        }
        return Content(image, back, fill, if (prefs.flag("caption")) meta?.optString("caption").orEmpty() else "", f.takeIf { video }, files)
    }

    private fun faces(f: File, look: Look, b: Bitmap, ratio: Float) = if (prefs.flag("faces")) Faces.look(context, f, look, b, ratio) else look

    private fun show(c: Content?) {
        endVideo()
        ui.removeCallbacks(next)
        shown = c?.files.orEmpty()
        if (c == null) {
            hint.text = if (prefs.text("album").isNotEmpty()) L("Im Album „${prefs.text("album")}“ sind keine Fotos\n\nTippen öffnet das Dashboard", "There are no photos in the album “${prefs.text("album")}”\n\nTap to open the dashboard")
                else if (prefs.token != null) L("Noch keine Bilder in Home Assistant hochgeladen\n\nTippen öffnet das Dashboard", "No images uploaded in Home Assistant yet\n\nTap to open the dashboard")
                else L("Keine Bilder in\n${prefs.folder}\n\nTippen öffnet das Dashboard", "No images in\n${prefs.folder}\n\nTap to open the dashboard")
            caption.text = ""
            slides.forEach { it.animate().cancel(); it.alpha = 0f }
            ui.postDelayed(next, 15_000)
            return
        }
        hint.text = ""
        caption.text = c.caption
        val old = slides[current]
        current = 1 - current
        val new = slides[current]
        new.back.setImageDrawable(c.back)
        new.front.scaleType = if (c.fill) ImageView.ScaleType.CENTER_CROP else ImageView.ScaleType.FIT_CENTER
        new.front.setImageBitmap(c.image)
        removeView(new)
        addView(new, 1, LayoutParams(-1, -1))
        new.alpha = 0f
        new.animate().alpha(1f).setDuration(1200).withEndAction {
            old.alpha = 0f
            old.front.setImageDrawable(null)
            old.back.setImageDrawable(null)
        }
        val show = prefs.slideSeconds * 1000L
        if (c.video != null && prefs.flag("autoplay")) play(c.video, c.image, show) else ui.postDelayed(next, show)
    }

    private fun play(f: File, poster: Bitmap, show: Long) {
        val scale = minOf(width.toFloat() / poster.width, height.toFloat() / poster.height)
        texture.layoutParams = LayoutParams((poster.width * scale).toInt(), (poster.height * scale).toInt(), Gravity.CENTER)
        val begin = System.currentTimeMillis()
        val mode = prefs.text("video")
        texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(s: SurfaceTexture, w: Int, h: Int) {
                try {
                    player = MediaPlayer().apply {
                        setDataSource(f.path)
                        setSurface(Surface(s))
                        isLooping = mode == "loop"
                        val mute = prefs.flag("automute") && System.currentTimeMillis() - touched > 600_000
                        val v = if (mute) 0f else prefs.num("volume") / 100f
                        setVolume(v, v)
                        setOnPreparedListener { it.start() }
                        // Einmal: bis zum Ende spielen, danach mindestens die Anzeigedauer abwarten
                        setOnCompletionListener {
                            ui.removeCallbacks(next)
                            val rest = if (mode == "next") 0 else show - (System.currentTimeMillis() - begin)
                            ui.postDelayed(next, rest.coerceAtLeast(0))
                        }
                        setOnErrorListener { _, _, _ -> ui.removeCallbacks(next); ui.postDelayed(next, 2000); true }
                        prepareAsync()
                    }
                } catch (e: Exception) {
                    Log.w("Wandpanel", "Video nicht abspielbar: ${f.name}", e)
                    ui.postDelayed(next, 2000)
                }
            }
            override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, w: Int, h: Int) = Unit
            override fun onSurfaceTextureDestroyed(s: SurfaceTexture) = true
            override fun onSurfaceTextureUpdated(s: SurfaceTexture) = Unit
        }
        texture.visibility = View.VISIBLE
        if (mode == "loop") ui.postDelayed(next, show)
    }

    private fun endVideo() {
        player?.let { try { it.release() } catch (e: Exception) { } }
        player = null
        texture.visibility = View.GONE
        texture.surfaceTextureListener = null
        if (texture.parent != null && texture.isAvailable) { // neue Oberflaeche fuer das naechste Video
            removeView(texture)
            addView(texture, 2)
        }
    }

    private fun poster(f: File): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.path)
            r.getFrameAtTime(0)?.let { b ->
                val s = minOf(1f, MAX_W.toFloat() / b.width, MAX_H.toFloat() / b.height)
                Bitmap.createScaledBitmap(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true)
            }
        } finally { r.release() }
    }

    private fun collage(parts: List<Part>): Bitmap {
        val out = Bitmap.createBitmap(MAX_W, MAX_H, Bitmap.Config.RGB_565)
        val c = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val gap = 8
        val w = (MAX_W - gap * (parts.size - 1)) / parts.size
        parts.forEachIndexed { i, p ->
            val b = p.image
            val (x, y, sw, sh) = faces(p.file, p.look, b, w.toFloat() / MAX_H).crop(b.width, b.height, w.toFloat() / MAX_H)
            val left = i * (w + gap)
            c.drawBitmap(b, Rect(x, y, x + sw, y + sh), Rect(left, 0, left + w, MAX_H), paint)
        }
        return out
    }

    /** sharp: fuer einen vergroesserten Ausschnitt entsprechend feiner laden. */
    private fun decode(f: File, look: Look, sharp: Boolean): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        if (o.outWidth <= 0) return null
        val degrees = Library.rotation(f) + look.rotate
        val zoom = if (sharp) look.zoom / 100f else 1f
        val w = if (degrees % 180f == 0f) o.outWidth else o.outHeight
        val h = if (degrees % 180f == 0f) o.outHeight else o.outWidth
        val scale = minOf(1f, maxOf(MAX_W.toFloat() / w, MAX_H.toFloat() / h).coerceAtMost(minOf(2f * MAX_W / w, 2f * MAX_H / h)) * zoom)
        var sample = 1
        while (1f / (sample * 2) >= scale) sample *= 2
        val raw = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val m = Matrix().apply { postScale(scale * sample, scale * sample); postRotate(degrees) }
        val full = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        if (full !== raw) raw.recycle()
        return full
    }

    companion object {
        private const val MAX_W = 1280
        private const val MAX_H = 800

        /** Letzte Beruehrung, fuer die automatische Stummschaltung. */
        @Volatile var touched = System.currentTimeMillis()
    }
}

object Weather {
    fun format(value: Double, from: String, to: String): String {
        val f = from.contains("F")
        val v = when { f && to == "C" -> (value - 32) / 1.8; !f && to == "F" -> value * 1.8 + 32; else -> value }
        return "${Math.round(v)} °$to"
    }
}
