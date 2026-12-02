/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.minmode

/** The provider paths of [MinModeProvider], with their [android.content.UriMatcher] codes. */
enum class MinModeEnum(val value: Int) {
    MINMODE_ON(1),
    MINMODE_ACTIVITY(2),
    MINMODE_PACKAGE(3),
    MAIN_ACTIVITY(4),
    MAIN_PACKAGE(5),
    MINMODE_FORCE_EXIT(6),
    MINMODE_VERSION(7);

    val path: String
        get() =
            when (this) {
                MINMODE_ON -> "minModeOn"
                MINMODE_ACTIVITY -> "minModeActivity"
                MINMODE_PACKAGE -> "minModePackage"
                MAIN_ACTIVITY -> "mainActivity"
                MAIN_PACKAGE -> "mainPackage"
                MINMODE_FORCE_EXIT -> "minModeForceExit"
                MINMODE_VERSION -> "minModeVersion"
            }

    companion object {
        fun fromInt(value: Int): MinModeEnum? = entries.firstOrNull { it.value == value }
    }
}
