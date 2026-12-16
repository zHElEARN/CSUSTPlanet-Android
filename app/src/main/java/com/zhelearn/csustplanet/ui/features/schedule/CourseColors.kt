package com.zhelearn.csustplanet.ui.features.schedule

import androidx.compose.ui.graphics.Color
import com.zhelearn.csustplanet.data.schedule.ScheduleCourse

// Matches the iOS palette order; system colors use fixed Android equivalents.
private val colors = listOf(
    0xff007aff, 0xff249b42, 0xffed7900, 0xffaf52de, 0xffff2d55,
    0xffff3b30, 0xffb98100, 0xff009fb8, 0xff008e78, 0xff5856d6,
    0xff008d9a, 0xffa2845e, 0xff6cbe45, 0xffff6f61, 0xff845ec2,
    0xffd99618, 0xff008e9b, 0xffe66f4a, 0xff008da8, 0xffc34a36,
)

internal fun coursePaletteColor(index: Int): Color = Color(colors[index.mod(colors.size)])

internal fun courseColors(courses: List<ScheduleCourse>): Map<String, Color> =
    courses.map { it.name }.distinct().sorted()
        .mapIndexed { index, name -> name to coursePaletteColor(index) }.toMap()
