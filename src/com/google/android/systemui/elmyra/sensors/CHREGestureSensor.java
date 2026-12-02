/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.elmyra.sensors;

import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.location.ContextHubClient;
import android.hardware.location.ContextHubClientCallback;
import android.hardware.location.ContextHubInfo;
import android.hardware.location.ContextHubManager;
import android.hardware.location.ContextHubTransaction;
import android.hardware.location.NanoAppMessage;
import android.util.Log;
import android.util.TypedValue;

import com.android.systemui.Dumpable;
import com.android.systemui.dagger.SysUISingleton;

import com.google.android.systemui.elmyra.SnapshotConfiguration;
import com.google.android.systemui.elmyra.proto.nano.ChassisProtos;
import com.google.android.systemui.elmyra.proto.nano.ContextHubMessages;
import com.google.android.systemui.elmyra.proto.nano.SnapshotProtos;
import com.google.android.systemui.elmyra.sensors.config.GestureConfiguration;
import com.google.android.systemui.res.R;
import com.google.protobuf.nano.InvalidProtocolBufferNanoException;
import com.google.protobuf.nano.MessageNano;

import java.io.PrintWriter;
import java.util.List;

import javax.inject.Inject;

/** Gesture sensor backed by the Elmyra CHRE nanoapp. */
@SysUISingleton
public final class CHREGestureSensor implements Dumpable, GestureSensor {
    private static final String TAG = "Elmyra/GestureSensor";
    private static final long NANOAPP_ID = 0x476f6f676c00100eL;

    // Message types; R8 inlined the constants, so the names are reconstructed.
    private static final int MSG_NANOAPP_STARTED = 1;
    private static final int MSG_START_RECOGNIZER = 200;
    private static final int MSG_STOP_RECOGNIZER = 201;
    private static final int MSG_SENSITIVITY_UPDATE = 202;
    private static final int MSG_SNAPSHOT_REQUEST = 203;
    private static final int MSG_CHASSIS_REQUEST = 204;
    private static final int MSG_GESTURE_PROGRESS = 300;
    private static final int MSG_GESTURE_DETECTED = 301;
    private static final int MSG_SNAPSHOT = 302;
    private static final int MSG_CHASSIS = 303;
    // Sent by the nanoapp but ignored by stock.
    private static final int MSG_UNUSED_304 = 304; // ???
    private static final int MSG_UNUSED_305 = 305; // ???

    private final Context mContext;
    private final AssistGestureController mController;
    private final GestureConfiguration mGestureConfiguration;
    private final float mProgressDetectThreshold;
    private ContextHubClient mContextHubClient;
    private int mContextHubRetryCount;
    private boolean mIsListening;

    private final ContextHubClientCallback mContextHubClientCallback =
            new ContextHubClientCallback() {
                @Override
                public void onMessageFromNanoApp(ContextHubClient client, NanoAppMessage message) {
                    if (message.getNanoAppId() != NANOAPP_ID) {
                        return;
                    }
                    try {
                        switch (message.getMessageType()) {
                            case MSG_NANOAPP_STARTED:
                                if (mIsListening) {
                                    startRecognizer();
                                }
                                break;
                            case MSG_GESTURE_PROGRESS:
                                mController.onGestureProgress(
                                        ContextHubMessages.GestureProgress.parseFrom(
                                                        message.getMessageBody())
                                                .progress);
                                break;
                            case MSG_GESTURE_DETECTED:
                                ContextHubMessages.GestureDetected detected =
                                        ContextHubMessages.GestureDetected.parseFrom(
                                                message.getMessageBody());
                                mController.onGestureDetected(
                                        new DetectionProperties(
                                                detected.hapticConsumed, detected.hostSuspended));
                                break;
                            case MSG_SNAPSHOT:
                                SnapshotProtos.Snapshot snapshot =
                                        MessageNano.mergeFrom(
                                                new SnapshotProtos.Snapshot(),
                                                message.getMessageBody());
                                snapshot.sensitivitySetting =
                                        mGestureConfiguration.getSensitivity();
                                mController.onSnapshotReceived(snapshot);
                                break;
                            case MSG_CHASSIS:
                                mController.storeChassisConfiguration(
                                        MessageNano.mergeFrom(
                                                new ChassisProtos.Chassis(),
                                                message.getMessageBody()));
                                break;
                            case MSG_UNUSED_304:
                            case MSG_UNUSED_305:
                                break;
                            default:
                                Log.e(TAG, "Unknown message type: " + message.getMessageType());
                                break;
                        }
                    } catch (InvalidProtocolBufferNanoException e) {
                        Log.e(TAG, "Invalid protocol buffer", e);
                    }
                }

                @Override
                public void onHubReset(ContextHubClient client) {
                    Log.d(TAG, "HubReset: " + client.getAttachedHub().getId());
                }

                @Override
                public void onNanoAppAborted(ContextHubClient client, long nanoAppId, int error) {
                    if (nanoAppId == NANOAPP_ID) {
                        Log.e(TAG, "Nanoapp aborted, code: " + error);
                    }
                }
            };

    @Inject
    public CHREGestureSensor(
            Context context,
            GestureConfiguration gestureConfiguration,
            SnapshotConfiguration snapshotConfiguration) {
        mContext = context;
        TypedValue typedValue = new TypedValue();
        context.getResources().getValue(R.dimen.elmyra_progress_detect_threshold, typedValue, true);
        mProgressDetectThreshold = typedValue.getFloat();
        mController =
                new AssistGestureController(
                        context, this, gestureConfiguration, snapshotConfiguration);
        mController.setSnapshotListener(header ->
                sendMessageToNanoApp(MSG_SNAPSHOT_REQUEST, MessageNano.toByteArray(header)));
        mGestureConfiguration = gestureConfiguration;
        mGestureConfiguration.setListener(configuration -> {
            ContextHubMessages.SensitivityUpdate update =
                    new ContextHubMessages.SensitivityUpdate();
            update.sensitivity = configuration.getSensitivity();
            sendMessageToNanoApp(MSG_SENSITIVITY_UPDATE, MessageNano.toByteArray(update));
        });
        initializeContextHubClientIfNull();
    }

    @Override
    public boolean isListening() {
        return mIsListening;
    }

    @Override
    public void setGestureListener(GestureSensor.Listener listener) {
        mController.setGestureListener(listener);
    }

    @Override
    public void startListening() {
        mIsListening = true;
        startRecognizer();
    }

    @Override
    public void stopListening() {
        sendMessageToNanoApp(MSG_STOP_RECOGNIZER, new byte[0]);
        mIsListening = false;
    }

    private void startRecognizer() {
        ContextHubMessages.RecognizerStart recognizerStart =
                new ContextHubMessages.RecognizerStart();
        recognizerStart.progressReportThreshold = mProgressDetectThreshold;
        recognizerStart.sensitivity = mGestureConfiguration.getSensitivity();
        sendMessageToNanoApp(MSG_START_RECOGNIZER, MessageNano.toByteArray(recognizerStart));
        if (mController.getChassisConfiguration() == null) {
            sendMessageToNanoApp(MSG_CHASSIS_REQUEST, new byte[0]);
        }
    }

    private void initializeContextHubClientIfNull() {
        if (!mContext.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CONTEXT_HUB)
                || mContextHubClient != null) {
            return;
        }
        ContextHubManager contextHubManager =
                (ContextHubManager) mContext.getSystemService(Context.CONTEXTHUB_SERVICE);
        List<ContextHubInfo> contextHubs = contextHubManager.getContextHubs();
        if (contextHubs.size() == 0) {
            Log.e(TAG, "No context hubs found");
            return;
        }
        mContextHubClient =
                contextHubManager.createClient(contextHubs.get(0), mContextHubClientCallback);
        mContextHubRetryCount++;
    }

    private void sendMessageToNanoApp(int messageType, byte[] bytes) {
        initializeContextHubClientIfNull();
        if (mContextHubClient == null) {
            Log.e(TAG, "ContextHubClient null");
            return;
        }
        int result =
                mContextHubClient.sendMessageToNanoApp(
                        NanoAppMessage.createMessageToNanoApp(NANOAPP_ID, messageType, bytes));
        if (result != ContextHubTransaction.RESULT_SUCCESS) {
            Log.e(
                    TAG,
                    String.format(
                            "Unable to send message %d to nanoapp, error code %d",
                            messageType, result));
        }
    }

    @Override
    public void dump(PrintWriter pw, String[] args) {
        pw.println("CHREGestureSensor state:");
        pw.println("  mIsListening: " + mIsListening);
        if (mContextHubClient == null) {
            pw.println("  mContextHubClient is null. Likely no context hubs were found");
        }
        pw.println("  mContextHubRetryCount: " + mContextHubRetryCount);
        mController.dump(pw, args);
    }
}
