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
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.roberrini.sundial.R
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
 * The appearance section of the settings screen: a size switch, a live preview of that
 * size, and the pickers for look, background shape, clock and night details. Thumbnails
 * are rendered by [SundialRenderer] itself, so what's shown is what the widget will draw.
 *
 * One set of rows serves every [WidgetSize]; [size] says which one they are editing, and
 * everything re-reads from it on [refresh]. The palette and the theme are app-wide and
 * live in their own card, so they are not switched with the size.
 */
class AppearanceUi(
    private val activity: AppCompatActivity,
    root: View,
    private val onChanged: () -> Unit,
) {
    private val context: Context get() = activity

    /** Which widget the rows are editing. */
    var size: WidgetSize = WidgetSize.MEDIUM
        private set

    private val preview: ImageView = root.findViewById(R.id.appearance_preview)
    private val sizeHint: TextView = root.findViewById(R.id.size_hint)
    private val sizeSwitch: MaterialButtonToggleGroup = root.findViewById(R.id.size_switch)
    private val rowLook = Row(root.findViewById(R.id.row_look), R.string.row_style) { pickLook() }
    private val rowShape = Row(root.findViewById(R.id.row_shape), R.string.row_shape) { pickShape() }
    private val rowHue = Row(root.findViewById(R.id.row_hue), R.string.row_hue) { pickHue() }
    private val rowTheme = Row(root.findViewById(R.id.row_theme), R.string.row_theme) { pickTheme() }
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

    init {
        sparkles.setOnCheckedChangeListener { _, checked ->
            if (checked != style().sparkles) {
                AppearanceSettings.setSparkles(context, size, checked)
                changed()
            }
        }
        sizeSwitch.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            size = if (checkedId == R.id.size_small) WidgetSize.SMALL else WidgetSize.MEDIUM
            refresh()
        }
        show(WidgetSize.MEDIUM)
    }

    /** Point the rows at one size; the switch follows, which drives [refresh]. */
    fun show(size: WidgetSize) {
        sizeSwitch.check(if (size == WidgetSize.SMALL) R.id.size_small else R.id.size_medium)
    }

    fun refresh() {
        val style = style()
        rowLook.value(context.getString(style.look.label))
        rowShape.value(context.getString(style.shape.label))
        rowHue.value(context.getString(AppearanceSettings.huePreset(context).label))
        rowTheme.value(context.getString(AppearanceSettings.themeMode(context).label))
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

        sizeHint.setText(size.hint)
        // The preview is drawn at the size's own share of the screen, so a 1x1 looks like one.
        val px = dp(size.previewDp)
        preview.layoutParams = preview.layoutParams.apply { width = px; height = px }
        preview.setImageBitmap(renderSample(px, style, AppearanceSettings.colors(context)))
    }

    private fun style(): SundialStyle = AppearanceSettings.style(context, size)

    private fun changed() {
        refresh()
        onChanged()
    }

    // ---- pickers ----

    private fun pickLook() {
        val style = style()
        val colors = AppearanceSettings.colors(context)
        val options = Look.entries.map { look ->
            Thumb(context.getString(look.label), renderSample(dp(THUMB_DP), style.copy(look = look), colors), look == style.look)
        }
        gridDialog(R.string.row_style, options) { AppearanceSettings.setLook(context, size, Look.entries[it]); changed() }
    }

    private fun pickFace() {
        val style = style()
        val colors = AppearanceSettings.colors(context)
        val options = ClockFace.entries.map { face ->
            Thumb(context.getString(face.label), renderSample(dp(THUMB_DP), style.copy(face = face), colors), face == style.face)
        }
        gridDialog(R.string.row_face, options) { AppearanceSettings.setFace(context, size, ClockFace.entries[it]); changed() }
    }

    private fun pickTypeface() {
        val style = style()
        val colors = AppearanceSettings.colors(context)
        val options = ClockTypeface.entries.map { typeface ->
            Thumb(
                context.getString(typeface.label),
                renderSample(dp(THUMB_DP), style.copy(typeface = typeface), colors),
                typeface == style.typeface,
            )
        }
        gridDialog(R.string.row_typeface, options) {
            AppearanceSettings.setTypeface(context, size, ClockTypeface.entries[it]); changed()
        }
    }

    private fun pickWeight() = choiceDialog(
        R.string.row_weight, ClockWeight.entries.map { context.getString(it.label) },
        ClockWeight.entries.indexOf(style().weight),
    ) { AppearanceSettings.setWeight(context, size, ClockWeight.entries[it]); changed() }

    private fun pickHands() = choiceDialog(
        R.string.row_hands, HandWeight.entries.map { context.getString(it.label) },
        HandWeight.entries.indexOf(style().handWeight),
    ) { AppearanceSettings.setHandWeight(context, size, HandWeight.entries[it]); changed() }

    private fun pickStackColors() {
        val style = style()
        val colors = AppearanceSettings.colors(context)
        val options = StackColors.entries.map { stack ->
            Thumb(
                context.getString(stack.label),
                renderSample(dp(THUMB_DP), style.copy(stackColors = stack), colors),
                stack == style.stackColors,
            )
        }
        gridDialog(R.string.row_stack_colors, options) {
            AppearanceSettings.setStackColors(context, size, StackColors.entries[it]); changed()
        }
    }

    private fun pickMoonStyle() = choiceDialog(
        R.string.row_moon_style, MoonStyle.entries.map { context.getString(it.label) },
        MoonStyle.entries.indexOf(style().moonStyle),
    ) { AppearanceSettings.setMoonStyle(context, size, MoonStyle.entries[it]); changed() }

    private fun pickShape() {
        val style = style()
        val colors = AppearanceSettings.colors(context)
        val options = Shape.entries.map { shape ->
            Thumb(context.getString(shape.label), renderSample(dp(THUMB_DP), style.copy(shape = shape), colors), shape == style.shape)
        }
        gridDialog(R.string.row_shape, options) { AppearanceSettings.setShape(context, size, Shape.entries[it]); changed() }
    }

    private fun pickHue() {
        val current = AppearanceSettings.huePreset(context)
        val dark = AppearanceSettings.isDark(context)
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
            .setAdapter(adapter) { _, which -> AppearanceSettings.setHuePreset(context, presets[which]); changed() }
            .show()
    }

    private fun pickTheme() = choiceDialog(
        R.string.row_theme, ThemeMode.entries.map { context.getString(it.label) },
        ThemeMode.entries.indexOf(AppearanceSettings.themeMode(context)),
    ) { AppearanceSettings.setThemeMode(context, ThemeMode.entries[it]); changed() }

    private fun pickTwilightBar() = choiceDialog(
        R.string.row_twilight, TwilightBar.entries.map { context.getString(it.label) },
        TwilightBar.entries.indexOf(style().twilightBar),
    ) { AppearanceSettings.setTwilightBar(context, size, TwilightBar.entries[it]); changed() }

    private fun pickNightSun() = choiceDialog(
        R.string.row_night, NightSun.entries.map { context.getString(it.label) },
        NightSun.entries.indexOf(style().nightSun),
    ) { AppearanceSettings.setNightSun(context, size, NightSun.entries[it]); changed() }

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
    private fun renderSample(px: Int, style: SundialStyle, colors: SundialColors): Bitmap =
        DialPreview.render(context, px, style, colors)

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
    }
}
