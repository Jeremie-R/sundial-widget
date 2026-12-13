package com.roberrini.sundial.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import android.widget.EditText
import android.widget.LinearLayout
import com.roberrini.sundial.R
import com.roberrini.sundial.location.Cities
import com.roberrini.sundial.location.City
import com.roberrini.sundial.location.Place
import com.roberrini.sundial.location.WidgetPlace
import com.roberrini.sundial.render.CityLabel
import com.roberrini.sundial.render.ClockFace
import com.roberrini.sundial.render.ClockTypeface
import com.roberrini.sundial.render.ClockWeight
import com.roberrini.sundial.render.DialPreview
import com.roberrini.sundial.render.HandWeight
import com.roberrini.sundial.render.MoonStyle
import com.roberrini.sundial.render.Look
import com.roberrini.sundial.render.NightSun
import com.roberrini.sundial.render.Shape
import com.roberrini.sundial.render.StackColors
import com.roberrini.sundial.render.SundialColors
import com.roberrini.sundial.render.SundialRenderer
import com.roberrini.sundial.render.SundialStyle
import com.roberrini.sundial.render.TwilightBar
import com.roberrini.sundial.widget.WidgetSize
import kotlin.math.roundToInt

/**
 * The widget library: a strip of every widget on a home screen, plus one tile per size
 * for what a new widget will look like, and below it the pickers that edit whichever
 * tile is selected. Thumbnails are rendered by [SundialRenderer] itself, so what's shown
 * is what the widget will draw.
 *
 * One set of rows serves every widget; [target] says which one they are editing, and
 * everything re-reads from it on [refresh]. A widget's palette, its city and its whole
 * style belong to it alone — two 2x2 widgets side by side can look nothing alike.
 */
class AppearanceUi(
    private val activity: AppCompatActivity,
    root: View,
    private val onChanged: () -> Unit,
) {
    private val context: Context get() = activity

    /** Which widget — or which size's defaults — the rows are editing. */
    var target: StyleTarget = StyleTarget.Template(WidgetSize.MEDIUM)
        private set

    /** Whether the rows are editing a size's defaults rather than a placed widget. */
    val editingTemplate: Boolean get() = target is StyleTarget.Template

    private val size: WidgetSize get() = target.size

    private val preview: ImageView = root.findViewById(R.id.appearance_preview)
    private val sizeHint: TextView = root.findViewById(R.id.size_hint)
    private val strip: LinearLayout = root.findViewById(R.id.widget_strip)
    private val rowLook = Row(root.findViewById(R.id.row_look), R.string.row_style) { pickLook() }
    private val rowShape = Row(root.findViewById(R.id.row_shape), R.string.row_shape) { pickShape() }
    private val rowHue = Row(root.findViewById(R.id.row_hue), R.string.row_hue) { pickHue(target) }
    private val rowTheme = Row(root.findViewById(R.id.row_theme), R.string.row_theme) { pickTheme(target) }
    private val rowAppHue = Row(root.findViewById(R.id.row_app_hue), R.string.row_hue) { pickHue(null) }
    private val rowAppTheme = Row(root.findViewById(R.id.row_app_theme), R.string.row_theme) { pickTheme(null) }
    private val rowCity = Row(root.findViewById(R.id.row_widget_city), R.string.row_widget_city) { pickCity() }
    private val rowCityLabel =
        Row(root.findViewById(R.id.row_city_label), R.string.row_city_label) { pickCityLabel() }
    private val rowLabelText = Row(root.findViewById(R.id.row_label_text), R.string.row_label_text) { editLabel() }
    private val rowFace = Row(root.findViewById(R.id.row_face), R.string.row_face) { pickFace() }
    private val rowTypeface = Row(root.findViewById(R.id.row_typeface), R.string.row_typeface) { pickTypeface() }
    private val rowWeight = Row(root.findViewById(R.id.row_weight), R.string.row_weight) { pickWeight() }
    private val rowHands = Row(root.findViewById(R.id.row_hands), R.string.row_hands) { pickHands() }
    private val rowStackColors =
        Row(root.findViewById(R.id.row_stack_colors), R.string.row_stack_colors) { pickStackColors() }
    private val rowMoonStyle = Row(root.findViewById(R.id.row_moon_style), R.string.row_moon_style) { pickMoonStyle() }
    private val rowTwilight = Row(root.findViewById(R.id.row_twilight), R.string.row_twilight) { pickTwilightBar() }
    private val rowNight = Row(root.findViewById(R.id.row_night), R.string.row_night) { pickNightSun() }
    private val sparkles: MaterialSwitch = root.findViewById(R.id.sparkles_switch)
    private val smallLabel: MaterialSwitch = root.findViewById(R.id.small_label_switch)

    init {
        sparkles.setOnCheckedChangeListener { _, checked ->
            if (checked != style().sparkles) {
                AppearanceSettings.setSparkles(context, target, checked)
                changed()
            }
        }
        smallLabel.setOnCheckedChangeListener { _, checked ->
            if (checked != style().smallLabel) {
                AppearanceSettings.setSmallLabel(context, target, checked)
                changed()
            }
        }
        refresh()
    }

    /** Point the rows at one widget, or at a size's defaults. */
    fun show(target: StyleTarget) {
        this.target = target
        refresh()
    }

    fun refresh() {
        buildStrip()
        val style = style()
        val colors = AppearanceSettings.colors(context, target)
        val place = WidgetPlace.of(context, target)
        rowLook.value(context.getString(style.look.label))
        rowShape.value(context.getString(style.shape.label))
        rowHue.value(context.getString(AppearanceSettings.huePreset(context, target).label))
        rowTheme.value(context.getString(AppearanceSettings.themeMode(context, target).label))
        rowAppHue.value(context.getString(AppearanceSettings.huePreset(context).label))
        rowAppTheme.value(context.getString(AppearanceSettings.themeMode(context).label))
        rowCity.value(
            AppearanceSettings.city(context, target)?.label ?: context.getString(R.string.city_follow_app),
        )
        rowFace.value(context.getString(style.face.label))
        // A single cell has no room for a clock, so that whole group of rows goes away.
        rowFace.show(size.showsClock)
        // Sub-options belong to one face each, so the list only shows what applies.
        rowTypeface.value(context.getString(style.typeface.label))
        rowTypeface.show(size.showsClock && style.face.isDigital)
        rowWeight.value(context.getString(style.weight.label))
        // Modak and Comic Neue Light ship in one style each, so there is nothing to choose.
        rowWeight.show(size.showsClock && style.face.isDigital && style.typeface.hasWeights)
        rowHands.value(context.getString(style.handWeight.label))
        rowHands.show(size.showsClock && style.face == ClockFace.ANALOG)
        rowStackColors.value(context.getString(style.stackColors.label))
        rowStackColors.show(size.showsClock && style.face == ClockFace.STACKED)
        rowMoonStyle.value(context.getString(style.moonStyle.label))
        rowMoonStyle.show(size.showsClock && style.face == ClockFace.MOON)
        rowTwilight.value(context.getString(style.twilightBar.label))
        rowNight.value(context.getString(style.nightSun.label))
        sparkles.isChecked = style.sparkles

        // The place's letters: on the city face, and on a 1x1 that opted into a label.
        val writesPlace = style.face == ClockFace.CITY || (!size.showsClock && style.smallLabel)
        rowCityLabel.value(context.getString(style.cityLabel.label))
        rowCityLabel.show(writesPlace)
        rowLabelText.value(
            AppearanceSettings.labelText(context, target).ifBlank {
                context.getString(R.string.row_label_text_hint)
            },
        )
        rowLabelText.show(writesPlace)
        smallLabel.visibility = if (size.showsClock) View.GONE else View.VISIBLE
        smallLabel.isChecked = style.smallLabel

        sizeHint.text = hint(place)
        // The preview is drawn at the size's own share of the screen, so a 1x1 looks like one.
        val px = dp(size.previewDp)
        preview.layoutParams = preview.layoutParams.apply { width = px; height = px }
        preview.setImageBitmap(renderSample(px, style, colors))
    }

    /** What the selected tile is, in words: the widget's place, or what a new one copies. */
    private fun hint(place: Place?): String = when {
        editingTemplate -> context.getString(size.hint)
        else -> listOfNotNull(
            context.getString(size.label),
            place?.name,
        ).joinToString(" · ")
    }

    // ---- the library strip ----

    /** One tile per placed widget, then one per size for what a new widget would be. */
    private fun buildStrip() {
        strip.removeAllViews()
        val inflater = LayoutInflater.from(context)
        val placed = WidgetSize.entries.flatMap { size ->
            size.ids(context).map { id -> StyleTarget.Instance(id, size) }
        }
        // A widget just dropped on the home screen may not have been drawn yet; give it
        // its copy of the template now so the strip shows what it will actually look like.
        placed.forEach { AppearanceSettings.materialise(context, it) }
        // A widget is named for the city it watches; two watching the same one are
        // numbered, since otherwise the strip would be a row of identical labels.
        val names = placed.map { tile ->
            AppearanceSettings.city(context, tile)?.name
                ?: WidgetPlace.of(context, tile)?.name
                ?: context.getString(tile.size.label)
        }
        val seen = mutableMapOf<String, Int>()
        val counts = names.groupingBy { it }.eachCount()
        for ((tile, name) in placed.zip(names)) {
            val n = seen.merge(name, 1, Int::plus)!!
            addTile(inflater, tile, if (counts.getValue(name) > 1) "$name $n" else name)
        }
        for (size in WidgetSize.entries) {
            val template = StyleTarget.Template(size)
            addTile(inflater, template, context.getString(R.string.widget_new, context.getString(size.label)))
        }
    }

    private fun addTile(inflater: LayoutInflater, tile: StyleTarget, caption: String) {
        val view = inflater.inflate(R.layout.item_thumb, strip, false)
        val px = dp(TILE_DP)
        val image = view.findViewById<ImageView>(R.id.thumb_image)
        image.layoutParams = image.layoutParams.apply { width = px; height = px }
        image.setImageBitmap(
            renderSample(px, AppearanceSettings.style(context, tile), AppearanceSettings.colors(context, tile), tile),
        )
        view.findViewById<TextView>(R.id.thumb_label).text = caption
        view.findViewById<View>(R.id.thumb_frame).isSelected = tile == target
        view.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { marginEnd = dp(12f) }
        view.setOnClickListener { show(tile) }
        strip.addView(view)
    }

    private fun style(): SundialStyle = AppearanceSettings.style(context, target)

    private fun changed() {
        refresh()
        onChanged()
    }

    // ---- pickers ----

    private fun pickLook() {
        val style = style()
        val colors = AppearanceSettings.colors(context, target)
        val options = Look.entries.map { look ->
            Thumb(context.getString(look.label), renderSample(dp(THUMB_DP), style.copy(look = look), colors), look == style.look)
        }
        gridDialog(R.string.row_style, options) { AppearanceSettings.setLook(context, target, Look.entries[it]); changed() }
    }

    private fun pickFace() {
        val style = style()
        val colors = AppearanceSettings.colors(context, target)
        val options = ClockFace.entries.map { face ->
            Thumb(context.getString(face.label), renderSample(dp(THUMB_DP), style.copy(face = face), colors), face == style.face)
        }
        gridDialog(R.string.row_face, options) { AppearanceSettings.setFace(context, target, ClockFace.entries[it]); changed() }
    }

    private fun pickTypeface() {
        val style = style()
        val colors = AppearanceSettings.colors(context, target)
        val options = ClockTypeface.entries.map { typeface ->
            Thumb(
                context.getString(typeface.label),
                renderSample(dp(THUMB_DP), style.copy(typeface = typeface), colors),
                typeface == style.typeface,
            )
        }
        gridDialog(R.string.row_typeface, options) {
            AppearanceSettings.setTypeface(context, target, ClockTypeface.entries[it]); changed()
        }
    }

    private fun pickWeight() = choiceDialog(
        R.string.row_weight, ClockWeight.entries.map { context.getString(it.label) },
        ClockWeight.entries.indexOf(style().weight),
    ) { AppearanceSettings.setWeight(context, target, ClockWeight.entries[it]); changed() }

    private fun pickHands() = choiceDialog(
        R.string.row_hands, HandWeight.entries.map { context.getString(it.label) },
        HandWeight.entries.indexOf(style().handWeight),
    ) { AppearanceSettings.setHandWeight(context, target, HandWeight.entries[it]); changed() }

    private fun pickStackColors() {
        val style = style()
        val colors = AppearanceSettings.colors(context, target)
        val options = StackColors.entries.map { stack ->
            Thumb(
                context.getString(stack.label),
                renderSample(dp(THUMB_DP), style.copy(stackColors = stack), colors),
                stack == style.stackColors,
            )
        }
        gridDialog(R.string.row_stack_colors, options) {
            AppearanceSettings.setStackColors(context, target, StackColors.entries[it]); changed()
        }
    }

    private fun pickMoonStyle() = choiceDialog(
        R.string.row_moon_style, MoonStyle.entries.map { context.getString(it.label) },
        MoonStyle.entries.indexOf(style().moonStyle),
    ) { AppearanceSettings.setMoonStyle(context, target, MoonStyle.entries[it]); changed() }

    private fun pickShape() {
        val style = style()
        val colors = AppearanceSettings.colors(context, target)
        val options = Shape.entries.map { shape ->
            Thumb(context.getString(shape.label), renderSample(dp(THUMB_DP), style.copy(shape = shape), colors), shape == style.shape)
        }
        gridDialog(R.string.row_shape, options) { AppearanceSettings.setShape(context, target, Shape.entries[it]); changed() }
    }

    private fun pickHue(of: StyleTarget?) {
        val current = AppearanceSettings.huePreset(context, of)
        val dark = AppearanceSettings.isDark(context, of)
        val presets = HuePreset.entries
        val adapter = object : BaseAdapter() {
            override fun getCount() = presets.size
            override fun getItem(position: Int) = presets[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_hue, parent, false)
                val preset = presets[position]
                val palette = preset.degrees?.let { SundialColors.fromHue(it, dark) } ?: SundialColors.fromSystem(context, dark)
                row.findViewById<View>(R.id.hue_swatch).background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(palette.primary)
                    setStroke(dp(2f), palette.primaryContainer)
                }
                row.findViewById<TextView>(R.id.hue_label).text = context.getString(preset.label)
                row.findViewById<TextView>(R.id.hue_label).setTypeface(null, if (preset == current) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
                return row
            }
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.row_hue)
            .setAdapter(adapter) { _, which -> AppearanceSettings.setHuePreset(context, of, presets[which]); changed() }
            .show()
    }

    private fun pickTheme(of: StyleTarget?) = choiceDialog(
        R.string.row_theme, ThemeMode.entries.map { context.getString(it.label) },
        ThemeMode.entries.indexOf(AppearanceSettings.themeMode(context, of)),
    ) { AppearanceSettings.setThemeMode(context, of, ThemeMode.entries[it]); changed() }

    /** Which city this widget looks at; "same as the app" leaves it following the phone. */
    private fun pickCity() {
        val cities = Cities.all
        val labels = listOf(context.getString(R.string.city_follow_app)) + cities.map { it.label }
        val current = AppearanceSettings.city(context, target)
        val checked = if (current == null) 0 else cities.indexOf(current) + 1
        choiceDialog(R.string.row_widget_city, labels, checked) { which ->
            AppearanceSettings.setCity(context, target, if (which == 0) null else cities[which - 1])
            changed()
        }
    }

    private fun pickCityLabel() = choiceDialog(
        R.string.row_city_label, CityLabel.entries.map { context.getString(it.label) },
        CityLabel.entries.indexOf(style().cityLabel),
    ) { AppearanceSettings.setCityLabel(context, target, CityLabel.entries[it]); changed() }

    /** Letters of the user's own, for a place whose name they would rather shorten themselves. */
    private fun editLabel() {
        val input = EditText(context).apply {
            setText(AppearanceSettings.labelText(context, target))
            hint = context.getString(R.string.row_label_text_hint)
            setSingleLine()
            val pad = dp(24f)
            setPadding(pad, dp(8f), pad, 0)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.row_label_text)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                AppearanceSettings.setLabelText(context, target, input.text.toString())
                changed()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun pickTwilightBar() = choiceDialog(
        R.string.row_twilight, TwilightBar.entries.map { context.getString(it.label) },
        TwilightBar.entries.indexOf(style().twilightBar),
    ) { AppearanceSettings.setTwilightBar(context, target, TwilightBar.entries[it]); changed() }

    private fun pickNightSun() = choiceDialog(
        R.string.row_night, NightSun.entries.map { context.getString(it.label) },
        NightSun.entries.indexOf(style().nightSun),
    ) { AppearanceSettings.setNightSun(context, target, NightSun.entries[it]); changed() }

    private fun choiceDialog(title: Int, labels: List<String>, checked: Int, onPick: (Int) -> Unit) {
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setSingleChoiceItems(labels.toTypedArray(), checked) { dialog, which -> onPick(which); dialog.dismiss() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private class Thumb(val label: String, val bitmap: Bitmap, val selected: Boolean)

    private fun gridDialog(title: Int, options: List<Thumb>, onPick: (Int) -> Unit) {
        val grid = LayoutInflater.from(context).inflate(R.layout.dialog_grid, null) as GridView
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = options.size
            override fun getItem(position: Int) = options[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val cell = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_thumb, parent, false)
                val option = options[position]
                cell.findViewById<ImageView>(R.id.thumb_image).setImageBitmap(option.bitmap)
                cell.findViewById<TextView>(R.id.thumb_label).text = option.label
                cell.findViewById<View>(R.id.thumb_frame).isSelected = option.selected
                return cell
            }
        }
        var dialog: AlertDialog? = null
        grid.setOnItemClickListener { _, _, position, _ -> onPick(position); dialog?.dismiss() }
        dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(grid)
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---- rendering ----

    /** The face as the widget would draw it right now, with the current time painted in. */
    private fun renderSample(
        px: Int,
        style: SundialStyle,
        colors: SundialColors,
        of: StyleTarget = target,
    ): Bitmap {
        val place = WidgetPlace.of(context, of)
        return DialPreview.render(context, px, style, colors, place, WidgetPlace.labelFor(context, of, place))
    }

    private fun dp(value: Float): Int = (value * context.resources.displayMetrics.density).roundToInt()

    private inner class Row(view: View, title: Int, onClick: () -> Unit) {
        private val root = view
        private val valueView: TextView = view.findViewById(R.id.row_value)
        init {
            view.findViewById<TextView>(R.id.row_title).text = context.getString(title)
            view.setOnClickListener { onClick() }
        }
        fun value(text: String) { valueView.text = text }
        fun show(visible: Boolean) { root.visibility = if (visible) View.VISIBLE else View.GONE }
    }

    private companion object {
        const val THUMB_DP = 96f

        /** Side of a library tile. Small enough that three or four fit on screen at once. */
        const val TILE_DP = 76f
    }
}
