package com.roberrini.sundial.settings

import com.roberrini.sundial.widget.WidgetSize

/**
 * One saved widget in the library: a complete look — style, palette, clock face, city —
 * that exists whether or not it is on a home screen. The same design can be placed more
 * than once; editing it changes every copy, which is the point of calling it a design.
 *
 * [id] is permanent and never reused, so a design's preferences (`d<id>_…`) can't be
 * inherited by a later one.
 */
data class WidgetDesign(val id: Int, val size: WidgetSize) {

    /** Prefix on this design's preference keys. */
    val prefix: String get() = "d${id}_"
}
