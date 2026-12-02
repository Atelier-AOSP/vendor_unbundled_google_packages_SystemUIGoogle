/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenprotector;

import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.NOTIFICATION_ENABLED;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.NOTIFICATION_RESPONSE;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.RESPONSE_DISABLE_NOTIFICATION;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.RESPONSE_DISMISSED;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.RESPONSE_GOT_IT;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.RESPONSE_GO_TO_SETTINGS;
import static com.google.android.systemui.screenprotector.ScreenProtectorSharedPreferenceUtils.RESPONSE_NONE;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;

import com.google.android.systemui.res.R;

/** Dialog shown from the screen protector notification. */
public class ScreenProtectorNotificationActivity extends Activity implements View.OnClickListener {
    private static final String TAG = "ScreenProtectorNotificationActivity";

    static final String EXTRA_NOTIFY_ID = "notify_id";

    private static final String ACTION_TOUCH_SENSITIVITY_SETTINGS =
            "com.google.android.settings.touch.TOUCH_SENSITIVITY_SETTINGS";
    private static final String EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key";
    private static final String EXTRA_SHOW_FRAGMENT_ARGUMENTS = ":settings:show_fragment_args";
    private static final String KEY_TOUCH_SENSITIVITY = "touch_sensitivity";

    private TextView mDisableNotification;
    private TextView mGoToSettings;
    private TextView mGotIt;
    private TextView mMessage;
    private TextView mTitle;
    private byte mResponse = RESPONSE_DISMISSED;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Window window = getWindow();
        window.addSystemFlags(
                WindowManager.LayoutParams.SYSTEM_FLAG_HIDE_NON_SYSTEM_OVERLAY_WINDOWS);
        window.setType(WindowManager.LayoutParams.TYPE_SYSTEM_DIALOG);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.screen_protector_notification_dialog);

        int notifyId = getIntent().getIntExtra(EXTRA_NOTIFY_ID, 0);
        mDisableNotification = findViewById(R.id.disableNotification);
        mGotIt = findViewById(R.id.gotIt);
        mGoToSettings = findViewById(R.id.goToSettings);
        mMessage = findViewById(R.id.message);
        mTitle = findViewById(R.id.title);

        mDisableNotification.setText(getString(R.string.screen_protector_disable_notification));
        mGotIt.setText(getString(R.string.screen_protector_got_it));
        mGoToSettings.setText(getString(R.string.screen_protector_go_to_settings));

        boolean v2 =
                getApplicationContext()
                        .getResources()
                        .getBoolean(R.bool.config_screen_protector_notification_v2);
        if (notifyId == ScreenProtectorNotifierService.NOTIFY_ID_ABSENT) {
            if (v2) {
                mTitle.setText(getString(R.string.screen_protector_v2_absent_title));
                mMessage.setText(getString(R.string.screen_protector_v2_absent_message));
            } else {
                mTitle.setText(getString(R.string.screen_protector_mode_title));
                mMessage.setText(getString(R.string.screen_protector_absent_message));
            }
        } else {
            if (v2) {
                mTitle.setText(getString(R.string.screen_protector_v2_present_title));
                mMessage.setText(getString(R.string.screen_protector_v2_present_message));
            } else {
                mTitle.setText(getString(R.string.screen_protector_mode_title));
                mMessage.setText(getString(R.string.screen_protector_present_message));
            }
        }

        ScreenProtectorSharedPreferenceUtils.getSharedPreferences(getApplicationContext())
                .edit()
                .putInt(NOTIFICATION_RESPONSE, RESPONSE_NONE)
                .apply();
        mDisableNotification.setOnClickListener(this);
        mGotIt.setOnClickListener(this);
        mGoToSettings.setOnClickListener(this);
    }

    @Override
    public void onDestroy() {
        ScreenProtectorSharedPreferenceUtils.getSharedPreferences(getApplicationContext())
                .edit()
                .putInt(NOTIFICATION_RESPONSE, mResponse)
                .apply();
        super.onDestroy();
    }

    @Override
    public void onClick(View view) {
        if (view == mGoToSettings) {
            mResponse = RESPONSE_GO_TO_SETTINGS;
            Log.i(TAG, "Button clicked - Go To Settings");
            Bundle args = new Bundle();
            args.putString(EXTRA_FRAGMENT_ARG_KEY, KEY_TOUCH_SENSITIVITY);
            Intent intent = new Intent(ACTION_TOUCH_SENSITIVITY_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
            intent.addCategory(Intent.CATEGORY_DEFAULT);
            intent.putExtra(EXTRA_SHOW_FRAGMENT_ARGUMENTS, args);
            startActivity(intent);
        } else if (view == mDisableNotification) {
            mResponse = RESPONSE_DISABLE_NOTIFICATION;
            Log.i(TAG, "Button clicked - Disable Notification");
            ScreenProtectorSharedPreferenceUtils.getSharedPreferences(getApplicationContext())
                    .edit()
                    .putBoolean(NOTIFICATION_ENABLED, false)
                    .apply();
        } else if (view == mGotIt) {
            mResponse = RESPONSE_GOT_IT;
            Log.i(TAG, "Button clicked -  Got It");
        }
        finish();
    }
}
