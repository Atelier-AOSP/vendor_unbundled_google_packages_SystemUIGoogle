/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.android.systemui.statusbar.phone.SystemUIDialog;

import com.google.android.systemui.res.R;

import javax.inject.Inject;

public class ColumbusTargetRequestDialogDelegate implements SystemUIDialog.Delegate {
    private final SystemUIDialog.Factory mSystemUIDialogFactory;

    private TextView mTitle;
    private TextView mContent;
    private Button mPositiveButton;
    private Button mNegativeButton;

    @Inject
    public ColumbusTargetRequestDialogDelegate(SystemUIDialog.Factory systemUIDialogFactory) {
        mSystemUIDialogFactory = systemUIDialogFactory;
    }

    @Override
    public SystemUIDialog createDialog() {
        return mSystemUIDialogFactory.create(this);
    }

    @Override
    public void onCreate(SystemUIDialog dialog, @Nullable Bundle savedInstanceState) {
        dialog.setContentView(R.layout.columbus_target_request_dialog);
        mTitle = dialog.requireViewById(R.id.title);
        mContent = dialog.requireViewById(R.id.content);
        mPositiveButton = dialog.requireViewById(R.id.positive_button);
        mNegativeButton = dialog.requireViewById(R.id.negative_button);
    }

    public TextView getTitle() {
        return mTitle;
    }

    public TextView getContent() {
        return mContent;
    }

    public Button getPositiveButton() {
        return mPositiveButton;
    }

    public Button getNegativeButton() {
        return mNegativeButton;
    }
}
