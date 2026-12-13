package com.roberrini.sundial.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.roberrini.sundial.widget.WidgetSize

/**
 * The widget library: the ordered list of saved designs, and which design each widget on
 * a home screen is showing.
 *
 * The first design is the main one. It is what the app's own screen previews, what an
 * unrecognised widget falls back to, and the one design that cannot be deleted — there
 * is always something to show.
 *
 * A placed widget is a *reference* to a design, not a copy, so a design placed twice
 * gives two widgets that stay in step.
 */
object WidgetLibrary {

    private const val PREFS = "sundial"
    private const val KEY_ORDER = "library"
    private const val KEY_NEXT_ID = "library_next_id"
    private const val KEY_SIZE = "size"
    private const val BIND = "bind_"
    private const val KEY_PENDING = "library_pending"
    private const val KEY_PENDING_AT = "library_pending_at"

    /** How long a requested pin stays claimable, in case the user never confirms it. */
    private const val PENDING_MS = 10 * 60 * 1000L

    /** Every design, in library order; never empty. */
    fun designs(context: Context): List<WidgetDesign> {
        migrate(context)
        val p = prefs(context)
        return order(p).map { WidgetDesign(it, sizeOf(p, it)) }
    }

    /** The design the app's own screen shows, and the fallback for anything unbound. */
    fun main(context: Context): WidgetDesign = designs(context).first()

    fun byId(context: Context, id: Int): WidgetDesign? = designs(context).firstOrNull { it.id == id }

    /** A new design, at the end of the library, with the default look. */
    fun create(context: Context, size: WidgetSize): WidgetDesign {
        migrate(context)
        val p = prefs(context)
        val id = p.getInt(KEY_NEXT_ID, 1)
        p.edit {
            putInt(KEY_NEXT_ID, id + 1)
            putString(KEY_ORDER, (order(p) + id).joinToString(","))
            putString("d${id}_$KEY_SIZE", size.name)
        }
        return WidgetDesign(id, size)
    }

    /**
     * Drop a design and everything saved under it. The first design stays: widgets on a
     * home screen that pointed at this one fall back to it.
     */
    fun delete(context: Context, design: WidgetDesign): Boolean {
        val all = designs(context)
        if (all.size < 2 || all.first().id == design.id) return false
        val p = prefs(context)
        p.edit {
            putString(KEY_ORDER, all.map { it.id }.filterNot { it == design.id }.joinToString(","))
            remove("d${design.id}_$KEY_SIZE")
            AppearanceSettings.removeAll(this, design)
            // Anything showing it now shows the main design instead.
            for ((key, value) in p.all) {
                if (key.startsWith(BIND) && value == design.id) remove(key)
            }
        }
        return true
    }

    /** Switch a design between the 2x2 and the 1x1. Everything else it has is kept. */
    fun setSize(context: Context, design: WidgetDesign, size: WidgetSize): WidgetDesign {
        if (design.size == size) return design
        prefs(context).edit { putString("d${design.id}_$KEY_SIZE", size.name) }
        return design.copy(size = size)
    }

    // ---- what each placed widget shows ----

    /**
     * Note that a pin was just asked for, so the widget the launcher is about to hand
     * back shows this design rather than whichever one happens to fit. The request may
     * never be confirmed, so the claim lapses after a few minutes.
     */
    fun expect(context: Context, design: WidgetDesign) = prefs(context).edit {
        putInt(KEY_PENDING, design.id)
        putLong(KEY_PENDING_AT, System.currentTimeMillis())
    }

    fun bind(context: Context, appWidgetId: Int, design: WidgetDesign) =
        prefs(context).edit { putInt(BIND + appWidgetId, design.id) }

    fun unbind(context: Context, appWidgetId: Int) = prefs(context).edit { remove(BIND + appWidgetId) }

    /**
     * Which design a placed widget is showing. A widget added straight from the
     * launcher's picker has no binding yet, so it takes the first design that fits its
     * size — and if the library has none of that size, one is made.
     */
    fun designFor(context: Context, appWidgetId: Int, size: WidgetSize): WidgetDesign {
        val all = designs(context)
        prefs(context).getInt(BIND + appWidgetId, -1).takeIf { it >= 0 }
            ?.let { id -> all.firstOrNull { it.id == id } }
            ?.let { return it }
        val chosen = claimPending(context, all, size) ?: all.firstOrNull { it.size == size }
            ?: create(context, size)
        bind(context, appWidgetId, chosen)
        return chosen
    }

    private fun claimPending(context: Context, all: List<WidgetDesign>, size: WidgetSize): WidgetDesign? {
        val p = prefs(context)
        val pending = all.firstOrNull { it.id == p.getInt(KEY_PENDING, -1) } ?: return null
        if (System.currentTimeMillis() - p.getLong(KEY_PENDING_AT, 0) > PENDING_MS) return null
        if (pending.size != size) return null
        p.edit { remove(KEY_PENDING); remove(KEY_PENDING_AT) }
        return pending
    }

    /** How many widgets on a home screen are showing this design. */
    fun placedCount(context: Context, design: WidgetDesign): Int =
        WidgetSize.entries.sumOf { size ->
            size.ids(context).count { prefs(context).getInt(BIND + it, -1) == design.id }
        }

    // ---- moving the old per-size settings into the library ----

    /**
     * Before the library, settings were keyed per size: the 2x2's unprefixed and the
     * 1x1's under `small_`, with a short-lived `w<id>_` scheme for placed widgets in
     * between. Each of those becomes a design, so nothing anyone set up is lost.
     */
    private fun migrate(context: Context) {
        val p = prefs(context)
        if (p.contains(KEY_ORDER)) return

        var next = 1
        val ids = mutableListOf<Int>()
        fun adopt(prefix: String, size: WidgetSize): Int {
            val id = next++
            ids += id
            p.edit {
                putString("d${id}_$KEY_SIZE", size.name)
                AppearanceSettings.copyAll(p, this, prefix, "d${id}_")
            }
            return id
        }

        // The 2x2's settings become design 1 — the main one — whether or not they were
        // ever touched, so the library is never empty.
        val medium = adopt("", WidgetSize.MEDIUM)
        val small = if (p.all.keys.any { it.startsWith("small_") }) adopt("small_", WidgetSize.SMALL) else null

        val bindings = mutableMapOf<Int, Int>()
        for (size in WidgetSize.entries) {
            for (appWidgetId in size.ids(context)) {
                val own = "w${appWidgetId}_"
                bindings[appWidgetId] = when {
                    p.all.keys.any { it.startsWith(own) } -> adopt(own, size)
                    size == WidgetSize.SMALL -> small ?: adopt("small_", WidgetSize.SMALL).also { ids }
                    else -> medium
                }
            }
        }

        p.edit {
            putString(KEY_ORDER, ids.joinToString(","))
            putInt(KEY_NEXT_ID, next)
            for ((appWidgetId, design) in bindings) putInt(BIND + appWidgetId, design)
        }
    }

    private fun order(p: SharedPreferences): List<Int> =
        p.getString(KEY_ORDER, null).orEmpty().split(",").mapNotNull { it.trim().toIntOrNull() }

    private fun sizeOf(p: SharedPreferences, id: Int): WidgetSize =
        p.getString("d${id}_$KEY_SIZE", null)
            ?.let { name -> WidgetSize.entries.firstOrNull { it.name == name } }
            ?: WidgetSize.MEDIUM

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
