package com.roberrini.sundial.settings

import com.roberrini.sundial.widget.WidgetSize

/**
 * Which saved appearance a read or a write is about.
 *
 * Every placed widget owns a full copy of the settings, so two widgets of the same size
 * can look nothing alike — different palette, different face, even a different city.
 * A [Template] is what a *new* widget of that size will be made from; the copy happens
 * once, when the launcher first asks us to draw the new widget, so editing a template
 * afterwards leaves the widgets already on the home screen alone.
 */
sealed interface StyleTarget {

    val size: WidgetSize

    /** Prefix on this target's preference keys. */
    val prefix: String

    /** The defaults a new widget of [size] is cut from. */
    data class Template(override val size: WidgetSize) : StyleTarget {
        override val prefix: String get() = size.prefix
    }

    /** One widget on a home screen, by its launcher-assigned id. */
    data class Instance(val id: Int, override val size: WidgetSize) : StyleTarget {
        override val prefix: String get() = "w${id}_"
    }
}
