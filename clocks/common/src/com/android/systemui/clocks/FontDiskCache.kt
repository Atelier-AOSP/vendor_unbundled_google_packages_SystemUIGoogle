/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks

import android.content.Context
import java.io.File

// Stock also has a network font downloader here: a logger, an executor, cssRegex and
// downloadToFile(Async). Omitted: no design uses a network font, so it is unreachable.
class FontDiskCache(private val context: Context) {
    private fun getCacheFile(key: String): File = File(context.filesDir, "fonts/$key.ttf")

    fun keys(): List<String> {
        return getCacheFile("temp").parentFile?.listFiles()?.map { it.name } ?: emptyList()
    }

    fun free(key: String) {
        getCacheFile(key).delete()
    }

    fun freeAll() {
        keys().forEach { free(it) }
    }
}
