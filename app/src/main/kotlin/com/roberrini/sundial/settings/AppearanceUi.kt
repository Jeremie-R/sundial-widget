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
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import android.widget.EditText
import android.widget.GridLayout
import com.roberrini.sundial.R
import com.roberrini.sundial.location.Cities
import com.roberrini.sundial.location.City
import com.roberrini.sundial.location.Place
import com.roberrini.sundial.location.WidgetPlace
import com.roberrini.sundial.render.AnalogStyle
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
import com.roberrini.sundial.render.SunMarker
import com.roberrini.sundial.render.SundialColors
import com.roberrini.sundial.render.SundialRenderer
import com.roberrini.sundial.render.SundialStyle
import com.roberrini.sundial.render.TwilightBar
import com.roberrini.sundial.widget.WidgetSize
import kotlin.math.roundToInt

/**
 * The widget library: a grid of every saved widget with a + at the end, and below it
 * the pickers that edit whichever tile is selected. Thumbnails are rendered by
 * [SundialRenderer] itself, so what's shown is what the widget will draw.
 *
 * One set of rows serves every widget; [design] says which one they are editing, and
 * everything re-reads from it on [refresh]. A widget's palette, its city and its whole
 * style belong to it alone — two side by side can look nothing alike.
 */
class AppearanceUi(
    private val activity: AppCompatActivity,
    private val root: View,
    private val onChanged: () -> Unit,
) {
    private val context: Context get() = activity

    /** Which saved widget the rows are editing. */
    var design: WidgetDesign = WidgetLibrary.main(activity)
        private set

    /**
     * Set when the screen is configuring one widget the launcher has already placed: its
     * size is fixed, so only designs that fit are offered and the size switch goes away.
     */
    private var fixedSize: WidgetSize? = null

    /**
     * Set when the screen was opened on one widget from the home page. The library and
     * everything the app owns step aside, and the widget rides along the top instead,
     * so a choice can be judged without scrolling back up to look.
     */
    private var editingOne = false

    /** The setting that has the screen to itself, if any: its name and how to redraw it. */
    private var focused: Focus? = null

    private val size: WidgetSize get() = design.size

    private val preview: ImageView = root.findViewById(R.id.appearance_preview)
    private val editBar: View = root.findViewById(R.id.edit_bar)
    private val editBack: View = root.findViewById(R.id.edit_back)
    private val editPreview: ImageView = root.findViewById(R.id.edit_preview)
    private val editName: TextView = root.findViewById(R.id.edit_name)
    private val editorBody: View = root.findViewById(R.id.editor_body)
    private val focusPane: LinearLayout = root.findViewById(R.id.focus_pane)
    private val scroller: View? = root.findViewById(R.id.settings_scroll)
    private val sizeHint: TextView = root.findViewById(R.id.size_hint)
    private val grid: GridLayout = root.findViewById(R.id.widget_grid)
    private val sizeSwitch: MaterialButtonToggleGroup = root.findViewById(R.id.size_switch)
    private val removeWidget: MaterialButton = root.findViewById(R.id.remove_widget)
    private val rowLook = Row(root.findViewById(R.id.row_look), R.string.row_style) { pickLook() }
    private val rowSunMarker =
        Row(root.findViewById(R.id.row_sun_marker), R.string.row_sun_marker) { pickSunMarker() }
    private val rowShape = Row(root.findViewById(R.id.row_shape), R.string.row_shape) { pickShape() }
    private val rowHue = Row(root.findViewById(R.id.row_hue), R.string.row_hue) { pickHue(design) }
    private val rowTheme = Row(root.findViewById(R.id.row_theme), R.string.row_theme) { pickTheme(design) }
    private val rowAppHue = Row(root.findViewById(R.id.row_app_hue), R.string.row_hue) { pickHue(null) }
    private val rowAppTheme = Row(root.findViewById(R.id.row_app_theme), R.string.row_theme) { pickTheme(null) }
    private val rowCity = Row(root.findViewById(R.id.row_widget_city), R.string.row_widget_city) { pickCity() }
    private val rowCityLabel =
        Row(root.findViewById(R.id.row_city_label), R.string.row_city_label) { pickCityLabel() }
    private val rowLabelText = Row(root.findViewById(R.id.row_label_text), R.string.row_label_text) { editLabel() }
    private val rowFace = Row(root.findViewById(R.id.row_face), R.string.row_face) { pickFace() }
    private val rowTypeface = Row(root.findViewById(R.id.row_typeface), R.string.row_typeface) { pickTypeface() }
    private val rowWeight = Row(root.findViewById(R.id.row_weight), R.string.row_weight) { pickWeight() }
    private val rowAnalog = Row(root.findViewById(R.id.row_analog), R.string.row_analog) { pickAnalogStyle() }
    private val rowHands = Row(root.findViewById(R.id.row_hands), R.string.row_hands) { pickHands() }
    private val rowStackColors =
        Row(root.findViewById(R.id.row_stack_colors), R.string.row_stack_colors) { pickStackColors() }
    private val rowMoonStyle = Row(root.findViewById(R.id.row_moon_style), R.string.row_moon_style) { pickMoonStyle() }
    private val rowTwilight = Row(root.findViewById(R.id.row_twilight), R.string.row_twilight) { pickTwilightBar() }
    private val rowNight = Row(root.findViewById(R.id.row_night), R.string.row_night) { pickNightSun() }
    private val sparkles: MaterialSwitch = root.findViewById(R.id.sparkles_switch)
    private val dayTint: MaterialSwitch = root.findViewById(R.id.day_tint_switch)
    private val smallLabel: MaterialSwitch = root.findViewById(R.id.small_label_switch)

    init {
        sparkles.setOnCheckedChangeListener { _, checked ->
            if (checked != style().sparkles) {
                AppearanceSettings.setSparkles(context, design, checked)
                changed()
            }
        }
        dayTint.setOnCheckedChangeListener { _, checked ->
            if (checked != style().dayTint) {
                AppearanceSettings.setDayTint(context, design, checked)
                changed()
            }
        }
        sizeSwitch.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val wanted = if (checkedId == R.id.size_small) WidgetSize.SMALL else WidgetSize.MEDIUM
            if (wanted == design.size) return@addOnButtonCheckedListener
            design = WidgetLibrary.setSize(context, design, wanted)
            changed()
        }
        removeWidget.setOnClickListener { confirmRemove() }
        smallLabel.setOnCheckedChangeListener { _, checked ->
            if (checked != style().smallLabel) {
                AppearanceSettings.setSmallLabel(context, design, checked)
                changed()
            }
        }
        refresh()
    }

    init {
        editBack.setOnClickListener { back() }
    }

    /** Point the rows at one saved widget. */
    fun show(design: WidgetDesign) {
        this.design = design
        refresh()
    }

    /** Open on one widget alone: no library, no app settings, the widget pinned on top. */
    fun editOne(design: WidgetDesign, onBack: () -> Unit) {
        editingOne = true
        leave = onBack
        show(design)
    }

    /** What back does: close the open setting first, then leave. True if it was used here. */
    fun back(): Boolean {
        if (focused != null) {
            focused = null
            refresh()
            return true
        }
        leave?.let { it(); return true }
        return false
    }

    /** How to leave the screen, once there is no open setting left to close. */
    private var leave: (() -> Unit)? = null

    /** Configure flow: one placed widget, of a size that cannot change. */
    fun configure(design: WidgetDesign, size: WidgetSize) {
        fixedSize = size
        show(design)
    }

    /** Drop this widget from the library, after asking. Never offered for the first. */
    private fun confirmRemove() {
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.remove_title)
            .setMessage(R.string.remove_body)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.remove_confirm) { _, _ ->
                if (WidgetLibrary.delete(context, design)) design = WidgetLibrary.main(context)
                changed()
            }
            .show()
    }

    fun refresh() {
        // The library may have changed under us: a deleted design, or a size swapped.
        design = WidgetLibrary.byId(context, design.id)?.takeIf { fixedSize == null || it.size == fixedSize }
            ?: fixedSize?.let { wanted -> WidgetLibrary.designs(context).firstOrNull { it.size == wanted } }
            ?: WidgetLibrary.main(context)
        buildGrid()
        val style = style()
        val colors = AppearanceSettings.colors(context, design)
        val place = WidgetPlace.of(context, design)
        rowLook.value(context.getString(style.look.label))
        rowSunMarker.value(context.getString(style.sunMarker.label))
        rowShape.value(context.getString(style.shape.label))
        rowHue.value(context.getString(AppearanceSettings.huePreset(context, design).label))
        rowTheme.value(context.getString(AppearanceSettings.themeMode(context, design).label))
        rowAppHue.value(context.getString(AppearanceSettings.huePreset(context).label))
        rowAppTheme.value(context.getString(AppearanceSettings.themeMode(context).label))
        rowCity.value(
            AppearanceSettings.city(context, design)?.label ?: context.getString(R.string.city_follow_app),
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
        rowAnalog.value(context.getString(style.analogStyle.label))
        rowAnalog.show(size.showsClock && style.face == ClockFace.ANALOG)
        rowHands.value(context.getString(style.handWeight.label))
        // Orbit has rings, not hands, so their weight has nothing to act on.
        rowHands.show(
            size.showsClock && style.face == ClockFace.ANALOG && style.analogStyle == AnalogStyle.HANDS,
        )
        rowStackColors.value(context.getString(style.stackColors.label))
        rowStackColors.show(size.showsClock && style.face == ClockFace.STACKED)
        rowMoonStyle.value(context.getString(style.moonStyle.label))
        rowMoonStyle.show(size.showsClock && style.face == ClockFace.MOON)
        rowTwilight.value(context.getString(style.twilightBar.label))
        rowNight.value(context.getString(style.nightSun.label))
        sparkles.isChecked = style.sparkles
        dayTint.isChecked = style.dayTint

        // The place's letters: on the city face, and on a 1x1 that opted into a label.
        val writesPlace = style.face == ClockFace.CITY || (!size.showsClock && style.smallLabel)
        rowCityLabel.value(context.getString(style.cityLabel.label))
        rowCityLabel.show(writesPlace)
        rowLabelText.value(
            AppearanceSettings.labelText(context, design).ifBlank {
                context.getString(R.string.row_label_text_hint)
            },
        )
        rowLabelText.show(writesPlace)
        smallLabel.visibility = if (size.showsClock) View.GONE else View.VISIBLE
        smallLabel.isChecked = style.smallLabel

        sizeSwitch.check(if (size == WidgetSize.SMALL) R.id.size_small else R.id.size_medium)
        sizeSwitch.visibility = if (fixedSize == null) View.VISIBLE else View.GONE
        // Something has to stay in the library, so the first widget has no Remove.
        removeWidget.visibility =
            if (fixedSize != null || WidgetLibrary.main(context).id == design.id) View.GONE else View.VISIBLE
        sizeHint.text = hint(place)
        applyEditMode()
        // The preview is drawn at the size's own share of the screen, so a 1x1 looks like one.
        val px = dp(size.previewDp)
        preview.layoutParams = preview.layoutParams.apply { width = px; height = px }
        preview.setImageBitmap(renderSample(px, style, colors))
    }

    /** Everything that is not this one widget, shown or hidden in one place. */
    private fun applyEditMode() {
        val open = focused
        // A setting with the screen to itself takes the body's place, and borrows the
        // bar so the widget it changes stays in sight while the choices are tapped.
        editorBody.visibility = if (open == null) View.VISIBLE else View.GONE
        focusPane.visibility = if (open == null) View.GONE else View.VISIBLE
        if (open != null) drawFocus(open)
        val library = if (editingOne) View.GONE else View.VISIBLE
        editBar.visibility = if (editingOne || open != null) View.VISIBLE else View.GONE
        for (id in LIBRARY_VIEWS) root.findViewById<View>(id).visibility = library
        if (!editingOne && open == null) return
        editName.text = if (open != null) context.getString(open.title) else nameOf(design)
        // Big enough to judge a choice by, small enough to leave the rows room.
        val px = dp(EDIT_PREVIEW_DP)
        editPreview.setImageBitmap(
            renderSample(px, AppearanceSettings.style(context, design), AppearanceSettings.colors(context, design)),
        )
    }

    /** One setting's choices, listed down the page under the widget they change. */
    private class Focus(val title: Int, val build: () -> List<Choice>, val onPick: (Int) -> Unit)

    /** A choice on a focused setting's page: a name, a thumbnail where one helps, a tick. */
    private class Choice(val label: String, val bitmap: Bitmap?, val selected: Boolean)

    private fun drawFocus(open: Focus) {
        focusPane.removeAllViews()
        val inflater = LayoutInflater.from(context)
        open.build().forEachIndexed { index, choice ->
            val row = inflater.inflate(R.layout.item_choice, focusPane, false)
            val image = row.findViewById<ImageView>(R.id.choice_image)
            if (choice.bitmap == null) {
                image.visibility = View.GONE
            } else {
                image.setImageBitmap(choice.bitmap)
            }
            row.findViewById<TextView>(R.id.choice_label).text = choice.label
            row.findViewById<View>(R.id.choice_tick).visibility =
                if (choice.selected) View.VISIBLE else View.INVISIBLE
            row.setOnClickListener { open.onPick(index) }
            focusPane.addView(row)
        }
    }

    /** Give one setting the screen. Picking applies at once and leaves the page open. */
    private fun focusOn(title: Int, build: () -> List<Choice>, onPick: (Int) -> Unit) {
        focused = Focus(title, build, onPick)
        refresh()
        scroller?.scrollTo(0, 0)
    }

    /** What this widget is called in the library: the first is Main, the rest by place or number. */
    private fun nameOf(of: WidgetDesign): String {
        val all = WidgetLibrary.designs(context)
        val index = all.indexOfFirst { it.id == of.id }
        return when {
            index <= 0 -> context.getString(R.string.widget_main)
            else -> AppearanceSettings.city(context, of)?.name
                ?: context.getString(R.string.widget_nth, index + 1)
        }
    }

    /** What the selected tile is, in words: its size, its place, and where it is shown. */
    private fun hint(place: Place?): String {
        val placed = WidgetLibrary.placedCount(context, design)
        return listOfNotNull(
            context.getString(size.hint),
            place?.name,
            when (placed) {
                0 -> null
                1 -> context.getString(R.string.widget_placed)
                else -> context.getString(R.string.widget_placed_many, placed)
            },
        ).joinToString(" · ")
    }

    // ---- the library grid ----

    /** One tile per saved widget, then a + to make another. */
    private fun buildGrid() {
        grid.removeAllViews()
        val inflater = LayoutInflater.from(context)
        // Named over the whole library, so a widget keeps its name when the configure
        // flow hides the ones that don't fit. A widget pinned to a city is named for it;
        // one that just follows the phone is numbered, because calling them all by the
        // same place would say nothing.
        val named = WidgetLibrary.designs(context).mapIndexed { index, saved ->
            saved to when {
                index == 0 -> context.getString(R.string.widget_main)
                else -> AppearanceSettings.city(context, saved)?.name
                    ?: context.getString(R.string.widget_nth, index + 1)
            }
        }
        val counts = named.groupingBy { it.second }.eachCount()
        val seen = mutableMapOf<String, Int>()
        for ((saved, name) in named) {
            val n = seen.merge(name, 1, Int::plus)!!
            val caption = if (counts.getValue(name) > 1) "$name $n" else name
            if (fixedSize == null || saved.size == fixedSize) addTile(inflater, saved, caption)
        }
        addNewTile(inflater)
    }

    private fun addTile(inflater: LayoutInflater, tile: WidgetDesign, caption: String) {
        val view = inflater.inflate(R.layout.item_thumb, grid, false)
        val px = dp(TILE_DP)
        val image = view.findViewById<ImageView>(R.id.thumb_image)
        image.layoutParams = image.layoutParams.apply { width = px; height = px }
        image.setImageBitmap(
            renderSample(px, AppearanceSettings.style(context, tile), AppearanceSettings.colors(context, tile), tile),
        )
        view.findViewById<TextView>(R.id.thumb_label).text = caption
        view.findViewById<View>(R.id.thumb_frame).isSelected = tile == design
        view.setOnClickListener { show(tile) }
        place(view)
    }

    /** The + at the end of the grid: a new widget, started from the defaults. */
    private fun addNewTile(inflater: LayoutInflater) {
        val view = inflater.inflate(R.layout.item_add_tile, grid, false)
        val px = dp(TILE_DP)
        view.findViewById<ImageView>(R.id.add_image).layoutParams =
            view.findViewById<ImageView>(R.id.add_image).layoutParams.apply { width = px; height = px }
        view.setOnClickListener {
            design = WidgetLibrary.create(context, fixedSize ?: WidgetSize.MEDIUM)
            changed()
        }
        place(view)
    }

    private fun place(view: View) {
        view.layoutParams = GridLayout.LayoutParams().apply {
            width = GridLayout.LayoutParams.WRAP_CONTENT
            height = GridLayout.LayoutParams.WRAP_CONTENT
            setMargins(0, 0, dp(10f), dp(10f))
        }
        grid.addView(view)
    }

    private fun style(): SundialStyle = AppearanceSettings.style(context, design)

    private fun changed() {
        refresh()
        onChanged()
    }

    // ---- pickers ----

    private fun pickLook() = focusOn(R.string.row_style, {
        thumbs(Look.entries, SundialRenderer.Parts.DIAL, { it.label }, { s, v -> s.copy(look = v) }) { it.look }
    }) { AppearanceSettings.setLook(context, design, Look.entries[it]); changed() }

    /** The faces this look can carry. The counterweight's disc holds no second line. */
    private fun facesFor(look: Look): List<ClockFace> =
        if (look == Look.COUNTERWEIGHT) {
            listOf(ClockFace.DIGITAL, ClockFace.STACKED, ClockFace.ANALOG, ClockFace.MOON)
        } else {
            ClockFace.entries
        }

    private fun pickFace() = focusOn(R.string.row_face, {
        thumbs(
            facesFor(style().look), SundialRenderer.Parts.CLOCK,
            { it.label }, { s, v -> s.copy(face = v) },
        ) { it.face }
    }) { AppearanceSettings.setFace(context, design, facesFor(style().look)[it]); changed() }

    private fun pickTypeface() = focusOn(R.string.row_typeface, {
        thumbs(
            ClockTypeface.entries, SundialRenderer.Parts.CLOCK,
            { it.label }, { s, v -> s.copy(typeface = v) },
        ) { it.typeface }
    }) { AppearanceSettings.setTypeface(context, design, ClockTypeface.entries[it]); changed() }

    private fun pickWeight() = choiceDialog(
        R.string.row_weight, ClockWeight.entries.map { context.getString(it.label) },
        ClockWeight.entries.indexOf(style().weight),
    ) { AppearanceSettings.setWeight(context, design, ClockWeight.entries[it]); changed() }

    private fun pickHands() = choiceDialog(
        R.string.row_hands, HandWeight.entries.map { context.getString(it.label) },
        HandWeight.entries.indexOf(style().handWeight),
    ) { AppearanceSettings.setHandWeight(context, design, HandWeight.entries[it]); changed() }

    private fun pickSunMarker() = focusOn(R.string.row_sun_marker, {
        thumbs(
            SunMarker.entries, SundialRenderer.Parts.DIAL,
            { it.label }, { s, v -> s.copy(sunMarker = v) },
        ) { it.sunMarker }
    }) { AppearanceSettings.setSunMarker(context, design, SunMarker.entries[it]); changed() }

    private fun pickStackColors() = focusOn(R.string.row_stack_colors, {
        thumbs(
            StackColors.entries, SundialRenderer.Parts.CLOCK,
            { it.label }, { s, v -> s.copy(stackColors = v, face = ClockFace.STACKED) },
        ) { it.stackColors }
    }) { AppearanceSettings.setStackColors(context, design, StackColors.entries[it]); changed() }

    private fun pickShape() = focusOn(R.string.row_shape, {
        thumbs(Shape.entries, SundialRenderer.Parts.SHAPE, { it.label }, { s, v -> s.copy(shape = v) }) { it.shape }
    }) { AppearanceSettings.setShape(context, design, Shape.entries[it]); changed() }

    private fun pickHue(of: WidgetDesign?) {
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

    private fun pickTheme(of: WidgetDesign?) = choiceDialog(
        R.string.row_theme, ThemeMode.entries.map { context.getString(it.label) },
        ThemeMode.entries.indexOf(AppearanceSettings.themeMode(context, of)),
    ) { AppearanceSettings.setThemeMode(context, of, ThemeMode.entries[it]); changed() }

    /** Which city this widget looks at; "same as the app" leaves it following the phone. */
    private fun pickCity() {
        val cities = Cities.all
        val labels = listOf(context.getString(R.string.city_follow_app)) + cities.map { it.label }
        val current = AppearanceSettings.city(context, design)
        val checked = if (current == null) 0 else cities.indexOf(current) + 1
        choiceDialog(R.string.row_widget_city, labels, checked) { which ->
            AppearanceSettings.setCity(context, design, if (which == 0) null else cities[which - 1])
            changed()
        }
    }

    private fun pickCityLabel() = choiceDialog(
        R.string.row_city_label, CityLabel.entries.map { context.getString(it.label) },
        CityLabel.entries.indexOf(style().cityLabel),
    ) { AppearanceSettings.setCityLabel(context, design, CityLabel.entries[it]); changed() }

    /** Letters of the user's own, for a place whose name they would rather shorten themselves. */
    private fun editLabel() {
        val input = EditText(context).apply {
            setText(AppearanceSettings.labelText(context, design))
            hint = context.getString(R.string.row_label_text_hint)
            setSingleLine()
            val pad = dp(24f)
            setPadding(pad, dp(8f), pad, 0)
        }
        MaterialAlertDialogBuilder(context)
            .setTitle(R.string.row_label_text)
            .setView(input)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                AppearanceSettings.setLabelText(context, design, input.text.toString())
                changed()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun pickAnalogStyle() = focusOn(R.string.row_analog, {
        thumbs(
            AnalogStyle.entries, SundialRenderer.Parts.CLOCK,
            { it.label }, { s, v -> s.copy(analogStyle = v, face = ClockFace.ANALOG) },
        ) { it.analogStyle }
    }) { AppearanceSettings.setAnalogStyle(context, design, AnalogStyle.entries[it]); changed() }

    private fun pickMoonStyle() = focusOn(R.string.row_moon_style, {
        thumbs(
            MoonStyle.entries, SundialRenderer.Parts.CLOCK,
            { it.label }, { s, v -> s.copy(moonStyle = v, face = ClockFace.MOON) },
        ) { it.moonStyle }
    }) { AppearanceSettings.setMoonStyle(context, design, MoonStyle.entries[it]); changed() }

    private fun pickTwilightBar() = focusOn(R.string.row_twilight, {
        thumbs(
            TwilightBar.entries, SundialRenderer.Parts.DIAL,
            { it.label }, { s, v -> s.copy(twilightBar = v) },
        ) { it.twilightBar }
    }) { AppearanceSettings.setTwilightBar(context, design, TwilightBar.entries[it]); changed() }

    private fun pickNightSun() = choiceDialog(
        R.string.row_night, NightSun.entries.map { context.getString(it.label) },
        NightSun.entries.indexOf(style().nightSun),
    ) { AppearanceSettings.setNightSun(context, design, NightSun.entries[it]); changed() }

    /**
     * A setting whose choices are words. Same page as the ones with thumbnails: the
     * labels are rebuilt on every pick, so a list that depends on another setting
     * (the city, say) is always the list as it stands.
     */
    private fun choiceDialog(title: Int, labels: List<String>, checked: Int, onPick: (Int) -> Unit) =
        focusOn(title, { labels.mapIndexed { i, label -> Choice(label, null, i == checked) } }, onPick)

    // ---- rendering ----

    /** The face as the widget would draw it right now, with the current time painted in. */
    private fun renderSample(
        px: Int,
        style: SundialStyle,
        colors: SundialColors,
        of: WidgetDesign = design,
        parts: SundialRenderer.Parts = SundialRenderer.Parts.ALL,
    ): Bitmap {
        val place = WidgetPlace.of(context, of)
        return DialPreview.render(
            context, px, style, colors, place, WidgetPlace.labelFor(context, of, place), parts,
        )
    }

    /**
     * The choices for one setting, each drawn with that setting's layer and nothing
     * else: nine backgrounds differ in the background, not in nine copies of the same
     * clock. [apply] puts the candidate into a style; [current] says which is in force.
     */
    private fun <T> thumbs(
        entries: List<T>,
        parts: SundialRenderer.Parts,
        label: (T) -> Int,
        apply: (SundialStyle, T) -> SundialStyle,
        current: (SundialStyle) -> T,
    ): List<Choice> {
        val style = style()
        val colors = AppearanceSettings.colors(context, design)
        val now = current(style)
        return entries.map { entry ->
            Choice(
                context.getString(label(entry)),
                renderSample(dp(CHOICE_DP), apply(style, entry), colors, parts = parts),
                entry == now,
            )
        }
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
        /** The widget pinned to the top while one is being edited, in dp. */
        const val EDIT_PREVIEW_DP = 88f

        /** Hidden while editing one widget: the library, and everything the app owns. */
        val LIBRARY_VIEWS = listOf(
            R.id.settings_title, R.id.widgets_title, R.id.widgets_hint,
            R.id.widget_grid, R.id.preview_frame, R.id.app_only, R.id.done,
        )

        /** The thumbnail beside a choice on a focused setting's page. */
        const val CHOICE_DP = 64f

        /** Side of a library tile. Small enough that three or four fit on screen at once. */
        const val TILE_DP = 76f
    }
}
