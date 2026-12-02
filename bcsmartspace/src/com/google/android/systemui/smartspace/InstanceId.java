/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.smartspace;

import android.app.smartspace.SmartspaceTarget;

import java.util.UUID;

public abstract class InstanceId {
    public static int create(SmartspaceTarget smartspaceTarget) {
        if (smartspaceTarget == null) {
            return SmallHash.hash(UUID.randomUUID().toString());
        }
        String smartspaceTargetId = smartspaceTarget.getSmartspaceTargetId();
        return (smartspaceTargetId == null || smartspaceTargetId.isEmpty())
                ? SmallHash.hash(String.valueOf(smartspaceTarget.getCreationTimeMillis()))
                : SmallHash.hash(smartspaceTargetId);
    }

    public static int create(String id) {
        if (id != null && !id.isEmpty()) {
            return SmallHash.hash(id);
        }
        return SmallHash.hash(UUID.randomUUID().toString());
    }
}
