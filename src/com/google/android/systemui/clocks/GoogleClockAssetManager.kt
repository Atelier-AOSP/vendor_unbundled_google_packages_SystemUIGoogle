/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.clocks

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Parcel
import android.os.PersistableBundle
import android.util.Log
import com.android.systemui.plugins.keyguard.VRectF
import com.android.systemui.plugins.keyguard.ui.clocks.AtlasConfig
import com.android.systemui.plugins.keyguard.ui.clocks.AtlasImageType
import com.android.systemui.plugins.keyguard.ui.clocks.ClockAssets
import com.android.systemui.plugins.keyguard.ui.clocks.GlyphMetrics
import com.android.systemui.shared.clocks.ClockAssetManager
import com.android.systemui.shared.quickaffordance.shared.model.KeyguardPreviewConstants.KEY_CLOCK_PROVIDER_URI
import javax.inject.Inject

/**
 * Loads the assets of a generated preview clock from the content provider the picker names in the
 * preview request.
 */
class GoogleClockAssetManager @Inject constructor(private val context: Context) :
    ClockAssetManager {

    override fun getClockAssets(request: Bundle): ClockAssets? {
        val providerUri = request.getString(KEY_CLOCK_PROVIDER_URI) ?: return null
        return context.contentResolver.query(Uri.parse(providerUri), null, null, null, null)?.use {
            cursor ->
            if (!cursor.moveToFirst()) {
                return@use null
            }
            cursor.getBlob(0).toPersistableBundle()?.let { unpackToClockAssets(it) }
        }
    }

    private fun ByteArray.toPersistableBundle(): PersistableBundle? {
        val parcel = Parcel.obtain()
        return try {
            parcel.unmarshall(this, 0, size)
            parcel.setDataPosition(0)
            PersistableBundle.CREATOR.createFromParcel(parcel)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to deserialize PersistableBundle", e)
            null
        } finally {
            parcel.recycle()
        }
    }

    private fun unpackToClockAssets(bundle: PersistableBundle): ClockAssets? =
        try {
            val name = bundle.getString(KEY_NAME) ?: ""
            val description = bundle.getString(KEY_DESCRIPTION)
            val thumbnail =
                bundle.getString(KEY_THUMBNAIL_URI)?.let {
                    loadBitmap(it, "Failed to load thumbnail")
                }
            val atlasList =
                bundle.getPersistableBundle(KEY_ATLAS_LIST)
                    ?: bundle.getPersistableBundle(KEY_ASSETS)
            val atlasConfigs =
                getList(atlasList ?: bundle, KEY_DATA).mapNotNull { unpackToAtlasConfig(it) }
            ClockAssets(atlasConfigs, thumbnail, name, description)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unpack ClockAssets from PersistableBundle", e)
            null
        }

    private fun unpackToAtlasConfig(atlas: PersistableBundle): AtlasConfig? {
        val imageUri = atlas.getString(KEY_IMAGE_URI) ?: return null
        val fontSize = atlas.getInt(KEY_FONT_SIZE)
        val type =
            if (atlas.getInt(KEY_TYPE) == TYPE_AOD) AtlasImageType.AOD
            else AtlasImageType.Lockscreen
        val bitmap = loadBitmap(imageUri, "Failed to load atlas bitmap: $imageUri") ?: return null
        val metrics = getList(atlas, KEY_METRICS)
        val kernings = getList(atlas, KEY_KERNINGS)
        val glyphs = metrics.associate { metric ->
            val glyph = metric.getInt(KEY_GLYPH)
            val bounds = metric.getPersistableBundle(KEY_BOUNDS)
            val rect =
                if (bounds != null) {
                    VRectF(
                        bounds.getDouble(KEY_LEFT).toFloat(),
                        bounds.getDouble(KEY_TOP).toFloat(),
                        bounds.getDouble(KEY_RIGHT).toFloat(),
                        bounds.getDouble(KEY_BOTTOM).toFloat(),
                    )
                } else {
                    VRectF(0f, 0f, 0f, 0f)
                }
            val glyphKernings =
                kernings
                    .filter { it.getInt(KEY_FIRST_GLYPH) == glyph }
                    .associate {
                        it.getInt(KEY_SECOND_GLYPH).toChar() to it.getDouble(KEY_DISTANCE).toFloat()
                    }
            val width =
                (bounds?.getDouble(KEY_RIGHT)?.toFloat() ?: 0f) -
                    (bounds?.getDouble(KEY_LEFT)?.toFloat() ?: 0f)
            glyph.toChar() to GlyphMetrics(rect, width + GLYPH_ADVANCE_PADDING, glyphKernings)
        }
        return AtlasConfig(bitmap, fontSize, type, glyphs)
    }

    private fun loadBitmap(uri: String, errorMessage: String): Bitmap? =
        try {
            context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                BitmapFactory.decodeStream(it)
            }
        } catch (e: Exception) {
            Log.e(TAG, errorMessage, e)
            null
        }

    private companion object {
        const val TAG = "GoogleClockAssetManager"

        const val KEY_NAME = "name"
        const val KEY_DESCRIPTION = "description"
        const val KEY_THUMBNAIL_URI = "thumbnailUri"
        const val KEY_ATLAS_LIST = "atlasList"
        const val KEY_ASSETS = "assets"
        const val KEY_DATA = "data"
        const val KEY_IMAGE_URI = "imageUri"
        const val KEY_FONT_SIZE = "fontSize"
        const val KEY_TYPE = "type"
        const val KEY_METRICS = "metrics"
        const val KEY_KERNINGS = "kernings"
        const val KEY_GLYPH = "glyph"
        const val KEY_BOUNDS = "bounds"
        const val KEY_LEFT = "left"
        const val KEY_TOP = "top"
        const val KEY_RIGHT = "right"
        const val KEY_BOTTOM = "bottom"
        const val KEY_FIRST_GLYPH = "firstGlyph"
        const val KEY_SECOND_GLYPH = "secondGlyph"
        const val KEY_DISTANCE = "distance"

        const val TYPE_AOD = 1
        // ??? Name: the padding stock adds to the glyph width to get its advance.
        const val GLYPH_ADVANCE_PADDING = 8f

        /** Reads a list stored as `<key>_count` and `<key>_<index>` entries. */
        fun getList(bundle: PersistableBundle, key: String): List<PersistableBundle> =
            (0 until bundle.getInt("${key}_count", 0)).mapNotNull {
                bundle.getPersistableBundle("${key}_$it")
            }
    }
}
