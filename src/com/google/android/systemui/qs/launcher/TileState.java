/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.qs.launcher;

import android.graphics.drawable.Icon;
import android.os.Parcel;
import android.os.Parcelable;
import android.service.quicksettings.Tile;
import android.text.TextUtils;

/** Quick Settings tile state sent to the launcher. */
public class TileState implements Parcelable {
    // ??? Names reconstructed; R8 inlined the values.
    public static final int ACCESSIBILITY_ROLE_NONE = 0;
    public static final int ACCESSIBILITY_ROLE_SWITCH = 1;
    public static final int ACCESSIBILITY_ROLE_BUTTON = 2;

    public static final int TOGGLEABLE_STATE_NONE = 0;
    public static final int TOGGLEABLE_STATE_ON = 1;
    public static final int TOGGLEABLE_STATE_OFF = 2;

    public Icon mIcon;
    public int mState = Tile.STATE_INACTIVE;
    public int mAccessibilityRole;
    public int mToggleableState;
    public boolean mIsTransient;
    public boolean mSupportClick;
    public boolean mSupportLongClick;
    public boolean mSupportSecondaryClick;
    public boolean mShowChevron;
    public boolean mUnSupported;
    public boolean mIsBooleanState;
    public CharSequence mLabel;
    public CharSequence mSubtitle;
    public CharSequence mContentDescription;
    public CharSequence mStateDescription;
    public CharSequence mTileSpec;
    public CharSequence mClickLabel;

    public TileState() {}

    private TileState(Parcel in) {
        mIcon = in.readTypedObject(Icon.CREATOR);
        mState = in.readInt();
        mAccessibilityRole = in.readInt();
        mToggleableState = in.readInt();
        mIsTransient = in.readBoolean();
        mSupportClick = in.readBoolean();
        mSupportLongClick = in.readBoolean();
        mSupportSecondaryClick = in.readBoolean();
        mShowChevron = in.readBoolean();
        mUnSupported = in.readBoolean();
        mIsBooleanState = in.readBoolean();
        mLabel = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        mSubtitle = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        mContentDescription = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        mStateDescription = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        mTileSpec = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        mClickLabel = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeTypedObject(mIcon, flags);
        dest.writeInt(mState);
        dest.writeInt(mAccessibilityRole);
        dest.writeInt(mToggleableState);
        dest.writeBoolean(mIsTransient);
        dest.writeBoolean(mSupportClick);
        dest.writeBoolean(mSupportLongClick);
        dest.writeBoolean(mSupportSecondaryClick);
        dest.writeBoolean(mShowChevron);
        dest.writeBoolean(mUnSupported);
        dest.writeBoolean(mIsBooleanState);
        TextUtils.writeToParcel(mLabel, dest, flags);
        TextUtils.writeToParcel(mSubtitle, dest, flags);
        TextUtils.writeToParcel(mContentDescription, dest, flags);
        TextUtils.writeToParcel(mStateDescription, dest, flags);
        TextUtils.writeToParcel(mTileSpec, dest, flags);
        TextUtils.writeToParcel(mClickLabel, dest, flags);
    }

    public static final Creator<TileState> CREATOR =
            new Creator<TileState>() {
                @Override
                public TileState createFromParcel(Parcel in) {
                    return new TileState(in);
                }

                @Override
                public TileState[] newArray(int size) {
                    return new TileState[size];
                }
            };
}
