/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.dreams.suppression.data.repository.model

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** An activity recognition event, as packed into 32 bits by the CHRE nanoapp. */
data class ActivityRecognitionEventData(
    val activityType: ActivityType,
    val numVotes: Int,
    val confidence: Int,
    val motionConfidence: Int,
) {
    enum class ActivityType(val value: Int) {
        ACTIVITY_TYPE_IN_VEHICLE(0),
        ACTIVITY_TYPE_ON_BICYCLE(1),
        ACTIVITY_TYPE_WALKING(2),
        ACTIVITY_TYPE_RUNNING(3),
        ACTIVITY_TYPE_STILL(4),
        ACTIVITY_TYPE_INCONSISTENT(5);

        companion object {
            fun fromValue(value: Int): ActivityType? = entries.firstOrNull { it.value == value }
        }
    }

    fun toByteArray(): ByteArray {
        val packed =
            (motionConfidence shl MOTION_CONFIDENCE_SHIFT) or
                activityType.value or
                (numVotes shl NUM_VOTES_SHIFT) or
                (confidence shl CONFIDENCE_SHIFT)
        return ByteBuffer.allocate(Int.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(packed)
            .array()
    }

    companion object {
        private const val ACTIVITY_TYPE_MASK = 0xf
        private const val NUM_VOTES_SHIFT = 4
        private const val NUM_VOTES_MASK = 0xf
        private const val CONFIDENCE_SHIFT = 8
        private const val CONFIDENCE_MASK = 0x3ff
        private const val MOTION_CONFIDENCE_SHIFT = 20
        private const val MOTION_CONFIDENCE_MASK = 0x3ff

        fun fromByteArray(bytes: ByteArray?): ActivityRecognitionEventData {
            require(bytes != null && bytes.size >= Int.SIZE_BYTES) {
                "Input ByteArray must not be null and must be at least 4 bytes long."
            }
            val packed =
                ByteBuffer.wrap(bytes, 0, Int.SIZE_BYTES).order(ByteOrder.LITTLE_ENDIAN).int
            return ActivityRecognitionEventData(
                activityType =
                    ActivityType.fromValue(packed and ACTIVITY_TYPE_MASK)
                        ?: ActivityType.ACTIVITY_TYPE_INCONSISTENT,
                numVotes = (packed shr NUM_VOTES_SHIFT) and NUM_VOTES_MASK,
                confidence = (packed shr CONFIDENCE_SHIFT) and CONFIDENCE_MASK,
                motionConfidence = (packed shr MOTION_CONFIDENCE_SHIFT) and MOTION_CONFIDENCE_MASK,
            )
        }
    }
}
