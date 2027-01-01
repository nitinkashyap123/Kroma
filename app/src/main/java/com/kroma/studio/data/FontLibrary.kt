package com.kroma.studio.data

import android.content.Context
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

enum class FontCategory(val label: String) {
    ALL("All"),
    SANS("Sans"),
    DISPLAY("Display"),
    SERIF("Serif"),
    SCRIPT("Script"),
    HAND("Hand"),
    MONO("Mono")
}

data class KromaFont(
    val id: String,
    val name: String,
    val category: FontCategory,
    val fallbackFamily: String,
    val fallbackStyle: Int = Typeface.NORMAL,
    val letterSpacingBias: Float = 0f,
    val scaleXBias: Float = 1f,
    val googleQuery: String? = name
)

/**
 * 115+ Fonts library combining instant offline Android system typefaces with
 * Google Fonts downloadable caching via FontsContractCompat (works offline after first load,
 * zero APK bloat, falls back gracefully to crisp matching local style when offline).
 */
object FontLibrary {

    val ALL_FONTS: List<KromaFont> = listOf(
        // === SANS (24) ===
        KromaFont("sys_default", "Roboto", FontCategory.SANS, "sans-serif", Typeface.NORMAL, 0f, 1f, "Roboto"),
        KromaFont("roboto_bold", "Roboto Bold", FontCategory.SANS, "sans-serif", Typeface.BOLD, 0f, 1f, "Roboto:700"),
        KromaFont("roboto_cond", "Roboto Condensed", FontCategory.SANS, "sans-serif-condensed", Typeface.BOLD, -0.02f, 0.88f, "Roboto Condensed"),
        KromaFont("roboto_light", "Roboto Light", FontCategory.SANS, "sans-serif-light", Typeface.NORMAL, 0.03f, 1f, "Roboto:300"),
        KromaFont("poppins", "Poppins", FontCategory.SANS, "sans-serif-medium", Typeface.NORMAL, 0.01f, 1f, "Poppins"),
        KromaFont("montserrat", "Montserrat", FontCategory.SANS, "sans-serif-medium", Typeface.BOLD, 0.04f, 1f, "Montserrat"),
        KromaFont("open_sans", "Open Sans", FontCategory.SANS, "sans-serif", Typeface.NORMAL, 0f, 1f, "Open Sans"),
        KromaFont("lato", "Lato", FontCategory.SANS, "sans-serif", Typeface.NORMAL, 0.01f, 1f, "Lato"),
        KromaFont("inter", "Inter", FontCategory.SANS, "sans-serif-medium", Typeface.NORMAL, -0.01f, 1f, "Inter"),
        KromaFont("nunito", "Nunito", FontCategory.SANS, "sans-serif", Typeface.BOLD, 0.02f, 1.02f, "Nunito"),
        KromaFont("quicksand", "Quicksand", FontCategory.SANS, "sans-serif-light", Typeface.BOLD, 0.04f, 1f, "Quicksand"),
        KromaFont("raleway", "Raleway", FontCategory.SANS, "sans-serif-light", Typeface.NORMAL, 0.06f, 1f, "Raleway"),
        KromaFont("work_sans", "Work Sans", FontCategory.SANS, "sans-serif", Typeface.NORMAL, 0f, 1f, "Work Sans"),
        KromaFont("dm_sans", "DM Sans", FontCategory.SANS, "sans-serif-medium", Typeface.NORMAL, 0f, 1f, "DM Sans"),
        KromaFont("jakarta", "Plus Jakarta Sans", FontCategory.SANS, "sans-serif-medium", Typeface.BOLD, -0.01f, 1f, "Plus Jakarta Sans"),
        KromaFont("manrope", "Manrope", FontCategory.SANS, "sans-serif", Typeface.BOLD, 0.01f, 1f, "Manrope"),
        KromaFont("sora", "Sora", FontCategory.SANS, "sans-serif-medium", Typeface.BOLD, 0.03f, 1.04f, "Sora"),
        KromaFont("outfit", "Outfit", FontCategory.SANS, "sans-serif-medium", Typeface.NORMAL, 0.01f, 1f, "Outfit"),
        KromaFont("urbanist", "Urbanist", FontCategory.SANS, "sans-serif-light", Typeface.BOLD, 0.02f, 1f, "Urbanist"),
        KromaFont("lexend", "Lexend", FontCategory.SANS, "sans-serif", Typeface.NORMAL, 0.03f, 1.02f, "Lexend"),
        KromaFont("rubik", "Rubik", FontCategory.SANS, "sans-serif-medium", Typeface.NORMAL, 0.01f, 1f, "Rubik"),
        KromaFont("karla", "Karla", FontCategory.SANS, "sans-serif", Typeface.NORMAL, 0f, 0.98f, "Karla"),
        KromaFont("mulish", "Mulish", FontCategory.SANS, "sans-serif-light", Typeface.NORMAL, 0.02f, 1f, "Mulish"),
        KromaFont("josefin", "Josefin Sans", FontCategory.SANS, "sans-serif-thin", Typeface.BOLD, 0.08f, 1f, "Josefin Sans"),
        KromaFont("barlow", "Barlow", FontCategory.SANS, "sans-serif-condensed", Typeface.NORMAL, 0f, 0.95f, "Barlow"),
        KromaFont("kanit", "Kanit", FontCategory.SANS, "sans-serif-black", Typeface.NORMAL, 0.01f, 1.02f, "Kanit"),
        KromaFont("figtree", "Figtree", FontCategory.SANS, "sans-serif-medium", Typeface.NORMAL, 0f, 1f, "Figtree"),

        // === DISPLAY / POSTER (28) ===
        KromaFont("bebas", "Bebas Neue", FontCategory.DISPLAY, "sans-serif-condensed", Typeface.BOLD, 0.06f, 0.85f, "Bebas Neue"),
        KromaFont("anton", "Anton", FontCategory.DISPLAY, "sans-serif-black", Typeface.BOLD, 0.02f, 0.88f, "Anton"),
        KromaFont("oswald", "Oswald", FontCategory.DISPLAY, "sans-serif-condensed", Typeface.BOLD, 0.03f, 0.84f, "Oswald"),
        KromaFont("archivo_black", "Archivo Black", FontCategory.DISPLAY, "sans-serif-black", Typeface.BOLD, 0.01f, 1.06f, "Archivo Black"),
        KromaFont("bangers", "Bangers", FontCategory.DISPLAY, "sans-serif-condensed", Typeface.BOLD_ITALIC, 0.05f, 0.92f, "Bangers"),
        KromaFont("alfa_slab", "Alfa Slab One", FontCategory.DISPLAY, "serif", Typeface.BOLD, 0.02f, 1.08f, "Alfa Slab One"),
        KromaFont("bungee", "Bungee", FontCategory.DISPLAY, "sans-serif-black", Typeface.BOLD, 0.06f, 1.05f, "Bungee"),
        KromaFont("monoton", "Monoton", FontCategory.DISPLAY, "sans-serif-smallcaps", Typeface.NORMAL, 0.1f, 1.1f, "Monoton"),
        KromaFont("orbitron", "Orbitron", FontCategory.DISPLAY, "sans-serif-medium", Typeface.BOLD, 0.1f, 1.12f, "Orbitron"),
        KromaFont("audiowide", "Audiowide", FontCategory.DISPLAY, "sans-serif-medium", Typeface.BOLD, 0.07f, 1.1f, "Audiowide"),
        KromaFont("chakra", "Chakra Petch", FontCategory.DISPLAY, "sans-serif-condensed", Typeface.BOLD, 0.04f, 1f, "Chakra Petch"),
        KromaFont("syne", "Syne", FontCategory.DISPLAY, "sans-serif-black", Typeface.BOLD, 0.02f, 1.14f, "Syne"),
        KromaFont("space_grotesk", "Space Grotesk", FontCategory.DISPLAY, "sans-serif-medium", Typeface.BOLD, 0f, 1.04f, "Space Grotesk"),
        KromaFont("unbounded", "Unbounded", FontCategory.DISPLAY, "sans-serif-black", Typeface.BOLD, 0.04f, 1.16f, "Unbounded"),
        KromaFont("syncopate", "Syncopate", FontCategory.DISPLAY, "sans-serif-smallcaps", Typeface.BOLD, 0.14f, 1.2f, "Syncopate"),
        KromaFont("michroma", "Michroma", FontCategory.DISPLAY, "sans-serif", Typeface.BOLD, 0.1f, 1.18f, "Michroma"),
        KromaFont("russo", "Russo One", FontCategory.DISPLAY, "sans-serif-black", Typeface.BOLD, 0.03f, 1.05f, "Russo One"),
        KromaFont("black_ops", "Black Ops One", FontCategory.DISPLAY, "sans-serif-black", Typeface.BOLD, 0.05f, 1.04f, "Black Ops One"),
        KromaFont("staatliches", "Staatliches", FontCategory.DISPLAY, "sans-serif-condensed", Typeface.BOLD, 0.05f, 0.86f, "Staatliches"),
        KromaFont("fjalla", "Fjalla One", FontCategory.DISPLAY, "sans-serif-condensed", Typeface.BOLD, 0.02f, 0.88f, "Fjalla One"),
        KromaFont("teko", "Teko", FontCategory.DISPLAY, "sans-serif-condensed-light", Typeface.BOLD, 0.04f, 0.82f, "Teko"),
        KromaFont("luckiest", "Luckiest Guy", FontCategory.DISPLAY, "casual", Typeface.BOLD, 0.03f, 1.02f, "Luckiest Guy"),
        KromaFont("fredoka", "Fredoka", FontCategory.DISPLAY, "sans-serif-medium", Typeface.BOLD, 0.03f, 1.04f, "Fredoka"),
        KromaFont("righteous", "Righteous", FontCategory.DISPLAY, "sans-serif-black", Typeface.NORMAL, 0.04f, 1.05f, "Righteous"),
        KromaFont("comfortaa", "Comfortaa", FontCategory.DISPLAY, "sans-serif-light", Typeface.BOLD, 0.05f, 1.04f, "Comfortaa"),
        KromaFont("abril", "Abril Fatface", FontCategory.DISPLAY, "serif", Typeface.BOLD, 0.01f, 1.05f, "Abril Fatface"),
        KromaFont("shrikhand", "Shrikhand", FontCategory.DISPLAY, "serif", Typeface.BOLD_ITALIC, 0.02f, 1.04f, "Shrikhand"),
        KromaFont("press_start", "Press Start 2P", FontCategory.DISPLAY, "monospace", Typeface.BOLD, 0.04f, 0.9f, "Press Start 2P"),

        // === SERIF (20) ===
        KromaFont("serif_default", "Classic Serif", FontCategory.SERIF, "serif", Typeface.NORMAL, 0f, 1f, "Noto Serif"),
        KromaFont("playfair", "Playfair Display", FontCategory.SERIF, "serif", Typeface.BOLD, 0.01f, 1f, "Playfair Display"),
        KromaFont("playfair_it", "Playfair Italic", FontCategory.SERIF, "serif", Typeface.ITALIC, 0.01f, 1f, "Playfair Display:ital"),
        KromaFont("merriweather", "Merriweather", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.01f, 1.02f, "Merriweather"),
        KromaFont("lora", "Lora", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.01f, 1f, "Lora"),
        KromaFont("cinzel", "Cinzel", FontCategory.SERIF, "serif", Typeface.BOLD, 0.1f, 1.02f, "Cinzel"),
        KromaFont("cormorant", "Cormorant Garamond", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.03f, 0.98f, "Cormorant Garamond"),
        KromaFont("eb_garamond", "EB Garamond", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.01f, 0.98f, "EB Garamond"),
        KromaFont("libre_bask", "Libre Baskerville", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.01f, 1.02f, "Libre Baskerville"),
        KromaFont("bodoni", "Bodoni Moda", FontCategory.SERIF, "serif", Typeface.BOLD, 0.03f, 0.98f, "Bodoni Moda"),
        KromaFont("fraunces", "Fraunces", FontCategory.SERIF, "serif", Typeface.BOLD, 0f, 1.03f, "Fraunces"),
        KromaFont("spectral", "Spectral", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.01f, 1f, "Spectral"),
        KromaFont("crimson", "Crimson Pro", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.01f, 0.97f, "Crimson Pro"),
        KromaFont("pt_serif", "PT Serif", FontCategory.SERIF, "serif", Typeface.NORMAL, 0f, 1f, "PT Serif"),
        KromaFont("arvo", "Arvo", FontCategory.SERIF, "serif", Typeface.BOLD, 0.02f, 1.04f, "Arvo"),
        KromaFont("bitter", "Bitter", FontCategory.SERIF, "serif", Typeface.BOLD, 0.01f, 1f, "Bitter"),
        KromaFont("zilla", "Zilla Slab", FontCategory.SERIF, "serif", Typeface.NORMAL, 0.03f, 1.02f, "Zilla Slab"),
        KromaFont("roboto_slab", "Roboto Slab", FontCategory.SERIF, "serif", Typeface.BOLD, 0.01f, 1f, "Roboto Slab"),
        KromaFont("dm_serif", "DM Serif Display", FontCategory.SERIF, "serif", Typeface.BOLD, 0.01f, 1f, "DM Serif Display"),
        KromaFont("yeseva", "Yeseva One", FontCategory.SERIF, "serif", Typeface.BOLD, 0.02f, 1.04f, "Yeseva One"),

        // === SCRIPT / CALLIGRAPHY (17) ===
        KromaFont("pacifico", "Pacifico", FontCategory.SCRIPT, "cursive", Typeface.BOLD, 0.02f, 1f, "Pacifico"),
        KromaFont("lobster", "Lobster", FontCategory.SCRIPT, "cursive", Typeface.BOLD_ITALIC, 0.02f, 0.96f, "Lobster"),
        KromaFont("dancing", "Dancing Script", FontCategory.SCRIPT, "cursive", Typeface.NORMAL, 0.02f, 1f, "Dancing Script"),
        KromaFont("great_vibes", "Great Vibes", FontCategory.SCRIPT, "cursive", Typeface.ITALIC, 0.03f, 1.05f, "Great Vibes"),
        KromaFont("satisfy", "Satisfy", FontCategory.SCRIPT, "cursive", Typeface.ITALIC, 0.02f, 1f, "Satisfy"),
        KromaFont("kaushan", "Kaushan Script", FontCategory.SCRIPT, "cursive", Typeface.BOLD_ITALIC, 0.01f, 1f, "Kaushan Script"),
        KromaFont("sacramento", "Sacramento", FontCategory.SCRIPT, "cursive", Typeface.NORMAL, 0.03f, 1.02f, "Sacramento"),
        KromaFont("allura", "Allura", FontCategory.SCRIPT, "cursive", Typeface.ITALIC, 0.03f, 1.02f, "Allura"),
        KromaFont("alex_brush", "Alex Brush", FontCategory.SCRIPT, "cursive", Typeface.ITALIC, 0.03f, 1f, "Alex Brush"),
        KromaFont("parisienne", "Parisienne", FontCategory.SCRIPT, "cursive", Typeface.ITALIC, 0.04f, 1.02f, "Parisienne"),
        KromaFont("tangerine", "Tangerine", FontCategory.SCRIPT, "cursive", Typeface.BOLD_ITALIC, 0.02f, 1.08f, "Tangerine"),
        KromaFont("yellowtail", "Yellowtail", FontCategory.SCRIPT, "cursive", Typeface.BOLD_ITALIC, 0.01f, 0.98f, "Yellowtail"),
        KromaFont("cookie", "Cookie", FontCategory.SCRIPT, "cursive", Typeface.NORMAL, 0.02f, 0.96f, "Cookie"),
        KromaFont("courgette", "Courgette", FontCategory.SCRIPT, "cursive", Typeface.ITALIC, 0.01f, 1f, "Courgette"),
        KromaFont("marck", "Marck Script", FontCategory.SCRIPT, "cursive", Typeface.ITALIC, 0.02f, 1f, "Marck Script"),
        KromaFont("bad_script", "Bad Script", FontCategory.SCRIPT, "cursive", Typeface.NORMAL, 0.02f, 1f, "Bad Script"),
        KromaFont("cursive_sys", "Classic Cursive", FontCategory.SCRIPT, "cursive", Typeface.BOLD, 0.02f, 1f, null),

        // === HANDWRITING / CASUAL (14) ===
        KromaFont("caveat", "Caveat", FontCategory.HAND, "casual", Typeface.BOLD, 0.02f, 1f, "Caveat"),
        KromaFont("perm_marker", "Permanent Marker", FontCategory.HAND, "casual", Typeface.BOLD, 0.03f, 1.05f, "Permanent Marker"),
        KromaFont("indie_flower", "Indie Flower", FontCategory.HAND, "casual", Typeface.NORMAL, 0.02f, 1f, "Indie Flower"),
        KromaFont("shadows", "Shadows Into Light", FontCategory.HAND, "casual", Typeface.NORMAL, 0.05f, 0.94f, "Shadows Into Light"),
        KromaFont("amatic", "Amatic SC", FontCategory.HAND, "sans-serif-condensed-light", Typeface.BOLD, 0.08f, 0.78f, "Amatic SC"),
        KromaFont("patrick", "Patrick Hand", FontCategory.HAND, "casual", Typeface.NORMAL, 0.02f, 0.96f, "Patrick Hand"),
        KromaFont("architects", "Architects Daughter", FontCategory.HAND, "casual", Typeface.NORMAL, 0.04f, 0.98f, "Architects Daughter"),
        KromaFont("gloria", "Gloria Hallelujah", FontCategory.HAND, "casual", Typeface.NORMAL, 0.02f, 1.04f, "Gloria Hallelujah"),
        KromaFont("handlee", "Handlee", FontCategory.HAND, "casual", Typeface.NORMAL, 0.02f, 1f, "Handlee"),
        KromaFont("reenie", "Reenie Beanie", FontCategory.HAND, "casual", Typeface.ITALIC, 0.03f, 0.94f, "Reenie Beanie"),
        KromaFont("neucha", "Neucha", FontCategory.HAND, "casual", Typeface.NORMAL, 0.02f, 0.98f, "Neucha"),
        KromaFont("kalam", "Kalam", FontCategory.HAND, "casual", Typeface.BOLD, 0.01f, 0.98f, "Kalam"),
        KromaFont("sriracha", "Sriracha", FontCategory.HAND, "casual", Typeface.BOLD_ITALIC, 0.01f, 1f, "Sriracha"),
        KromaFont("casual_sys", "Casual Marker", FontCategory.HAND, "casual", Typeface.BOLD, 0.02f, 1f, null),

        // === MONOSPACE / RETRO TECH (12) ===
        KromaFont("mono_sys", "Classic Mono", FontCategory.MONO, "monospace", Typeface.NORMAL, 0f, 1f, null),
        KromaFont("jetbrains", "JetBrains Mono", FontCategory.MONO, "monospace", Typeface.NORMAL, 0f, 0.96f, "JetBrains Mono"),
        KromaFont("fira_code", "Fira Code", FontCategory.MONO, "monospace", Typeface.NORMAL, 0f, 0.95f, "Fira Code"),
        KromaFont("source_code", "Source Code Pro", FontCategory.MONO, "monospace", Typeface.NORMAL, 0f, 0.98f, "Source Code Pro"),
        KromaFont("ibm_plex", "IBM Plex Mono", FontCategory.MONO, "monospace", Typeface.NORMAL, 0.01f, 0.98f, "IBM Plex Mono"),
        KromaFont("inconsolata", "Inconsolata", FontCategory.MONO, "monospace", Typeface.BOLD, 0.01f, 0.94f, "Inconsolata"),
        KromaFont("space_mono", "Space Mono", FontCategory.MONO, "monospace", Typeface.BOLD, 0.03f, 1f, "Space Mono"),
        KromaFont("special_elite", "Special Elite", FontCategory.MONO, "serif-monospace", Typeface.NORMAL, 0.03f, 1f, "Special Elite"),
        KromaFont("vt323", "VT323", FontCategory.MONO, "monospace", Typeface.NORMAL, 0.04f, 0.85f, "VT323"),
        KromaFont("silkscreen", "Silkscreen", FontCategory.MONO, "monospace", Typeface.BOLD, 0.05f, 1.02f, "Silkscreen"),
        KromaFont("major_mono", "Major Mono", FontCategory.MONO, "monospace", Typeface.NORMAL, 0.06f, 1.06f, "Major Mono Display"),
        KromaFont("courier_prime", "Courier Prime", FontCategory.MONO, "serif-monospace", Typeface.BOLD, 0.02f, 1f, "Courier Prime")
    )

    private val loadedCache = ConcurrentHashMap<String, Typeface>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    fun findById(id: String): KromaFont = ALL_FONTS.find { it.id == id } ?: ALL_FONTS.first()

    fun getTypeface(context: Context?, fontId: String, bold: Boolean, italic: Boolean): Typeface {
        val f = findById(fontId)
        val cached = loadedCache[f.id] ?: if (context != null) {
            val file = File(context.filesDir, "fonts/${f.id}.ttf")
            if (file.exists() && file.length() > 1000L) {
                runCatching { Typeface.createFromFile(file) }.getOrNull()?.also { loadedCache[f.id] = it }
            } else null
        } else null
        val style = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> f.fallbackStyle
        }
        return if (cached != null) {
            Typeface.create(cached, style)
        } else {
            Typeface.create(Typeface.create(f.fallbackFamily, f.fallbackStyle), style)
        }
    }

    /**
     * Downloads the real Google Font TTF once and caches it permanently inside filesDir/fonts/
     * so it works 100% offline forever after. Silently falls back to crisp system style if offline.
     */
    suspend fun fetchFontIfNeeded(context: Context, fontId: String): Boolean = withContext(Dispatchers.IO) {
        val f = findById(fontId)
        val familyName = f.googleQuery?.substringBefore(":") ?: return@withContext false
        if (loadedCache.containsKey(f.id)) return@withContext true
        val dir = File(context.filesDir, "fonts").apply { mkdirs() }
        val target = File(dir, "${f.id}.ttf")
        if (target.exists() && target.length() > 1000L) {
            runCatching { loadedCache[f.id] = Typeface.createFromFile(target) }
            return@withContext true
        }
        if (!inFlight.add(f.id)) return@withContext false
        try {
            val encoded = URLEncoder.encode(familyName, "UTF-8")
            val cssUrl = URL("https://fonts.googleapis.com/css2?family=$encoded&display=swap")
            val cssConn = (cssUrl.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 8000
                // Request TTF format (not woff2) using an Android 4 User-Agent
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; U; Android 4.1.2; en-us)")
            }
            val css = cssConn.inputStream.bufferedReader().use { it.readText() }
            cssConn.disconnect()
            val match = Regex("""url\((https://[^)]+\.(?:ttf|otf))\)""").find(css) ?: return@withContext false
            val ttfUrl = match.groupValues[1]
            val ttfConn = (URL(ttfUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 12000
            }
            ttfConn.inputStream.use { inp ->
                target.outputStream().use { out -> inp.copyTo(out) }
            }
            ttfConn.disconnect()
            if (target.exists() && target.length() > 1000L) {
                loadedCache[f.id] = Typeface.createFromFile(target)
                true
            } else false
        } catch (_: Exception) {
            false
        } finally {
            inFlight.remove(f.id)
        }
    }
}
