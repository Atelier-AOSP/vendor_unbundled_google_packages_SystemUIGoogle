/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.columbus.legacy.sensors;

import android.hardware.Sensor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;

/** Real-time back tap recognizer fed with accelerometer and gyroscope samples. */
public class TapRT {
    private static final int TAP_CLASS_BACK = 1;
    private static final int TAP_CLASS_OTHERS = 6;
    private static final int NUM_CLASSES = 7;

    private static final long SIZE_WINDOW_NS = 153_600_000L;
    private static final int SIZE_FEATURE_WINDOW = 50;
    private static final int FRAME_ALIGN_PEAK = 12;
    private static final int FRAME_PRIOR_PEAK = 6;
    private static final long MIN_TIME_GAP_NS = 100_000_000L;
    private static final long MAX_TIME_GAP_NS = 500_000_000L;

    private static final float SLOPE_SCALE = 2_400_000f;
    private static final float HIGHPASS_PARA = 0.05f;
    private static final float GYRO_SCALE = 10f;
    private static final float PEAK_MIN_NOISE_TOLERATE = 0.03f;
    private static final float VALLEY_MIN_NOISE_TOLERATE = 0.015f;
    private static final int PEAK_WINDOW_SIZE = 64;

    private ArrayList<Float> mFeatureVector = new ArrayList<>();
    private final TfClassifier mClassifier;
    private final Deque<Float> mAccXs = new ArrayDeque<>();
    private final Deque<Float> mAccYs = new ArrayDeque<>();
    private final Deque<Float> mAccZs = new ArrayDeque<>();
    private final Deque<Float> mGyroXs = new ArrayDeque<>();
    private final Deque<Float> mGyroYs = new ArrayDeque<>();
    private final Deque<Float> mGyroZs = new ArrayDeque<>();
    private boolean mGotAcc = false;
    private boolean mGotGyro = false;
    private long mSyncTime = 0;
    private final Resample3C mResampleAcc = new Resample3C();
    private final Resample3C mResampleGyro = new Resample3C();
    private final Slope3C mSlopeAcc = new Slope3C();
    private final Slope3C mSlopeGyro = new Slope3C();
    private final Lowpass3C mLowpassAcc = new Lowpass3C();
    private final Lowpass3C mLowpassGyro = new Lowpass3C();
    private final Highpass3C mHighpassAcc = new Highpass3C();
    private final Highpass3C mHighpassGyro = new Highpass3C();
    private final long mSizeWindowNs;
    private final int mSizeFeatureWindow;
    private final int mNumberFeature;

    private final PeakDetector mPeakDetector = new PeakDetector();
    private final PeakDetector mValleyDetector = new PeakDetector();
    private final Deque<Long> mTimestampsBackTap = new ArrayDeque<>();
    private boolean mWasPeakApproaching = true;
    private int mResult;

    public TapRT(TfClassifier classifier) {
        mClassifier = classifier;
        mSizeWindowNs = SIZE_WINDOW_NS;
        mSizeFeatureWindow = SIZE_FEATURE_WINDOW;
        mNumberFeature = mSizeFeatureWindow * 6;
        setHighpassPara();
    }

    public void reset() {
        setHighpassPara();
        mPeakDetector.setMinNoiseTolerate(PEAK_MIN_NOISE_TOLERATE);
        mPeakDetector.setWindowSize(PEAK_WINDOW_SIZE);
        mValleyDetector.setMinNoiseTolerate(VALLEY_MIN_NOISE_TOLERATE);
        mValleyDetector.setWindowSize(PEAK_WINDOW_SIZE);
        mAccXs.clear();
        mAccYs.clear();
        mAccZs.clear();
        mGyroXs.clear();
        mGyroYs.clear();
        mGyroZs.clear();
        mGotAcc = false;
        mGotGyro = false;
        mSyncTime = 0;
        mFeatureVector = new ArrayList<>(mNumberFeature);
        for (int i = 0; i < mNumberFeature; i++) {
            mFeatureVector.add(0f);
        }
    }

    public void updateData(int type, float x, float y, float z, long t, long interval) {
        mResult = TAP_CLASS_OTHERS;
        if (type == Sensor.TYPE_ACCELEROMETER) {
            mGotAcc = true;
            if (mSyncTime == 0) {
                mResampleAcc.init(x, y, z, t, interval);
            }
            if (!mGotGyro) {
                return;
            }
        } else if (type == Sensor.TYPE_GYROSCOPE) {
            mGotGyro = true;
            if (mSyncTime == 0) {
                mResampleGyro.init(x, y, z, t, interval);
            }
            if (!mGotAcc) {
                return;
            }
        }
        if (mSyncTime == 0) {
            mSyncTime = t;
            mResampleAcc.setResampledLastT(t);
            mResampleGyro.setResampledLastT(t);
            mSlopeAcc.init(mResampleAcc.getResults().getPoint());
            mSlopeGyro.init(mResampleGyro.getResults().getPoint());
            mHighpassAcc.init(new Point3f(0f, 0f, 0f));
            mHighpassGyro.init(new Point3f(0f, 0f, 0f));
            return;
        }
        if (type == Sensor.TYPE_ACCELEROMETER) {
            while (mResampleAcc.update(x, y, z, t)) {
                processAcc();
            }
        } else if (type == Sensor.TYPE_GYROSCOPE) {
            while (mResampleGyro.update(x, y, z, t)) {
                processGyro();
                recognizeTapML();
            }
            if (mResult == TAP_CLASS_BACK) {
                mTimestampsBackTap.addLast(t);
            }
        }
    }

    /** Returns 0 for no tap, 1 for a single tap and 2 for a double tap. */
    public int checkDoubleTapTiming(long timestamp) {
        Iterator<Long> iterator = mTimestampsBackTap.iterator();
        while (iterator.hasNext()) {
            if (timestamp - iterator.next() > MAX_TIME_GAP_NS) {
                iterator.remove();
            }
        }
        if (mTimestampsBackTap.isEmpty()) {
            return 0;
        }
        for (long backTap : mTimestampsBackTap) {
            if (mTimestampsBackTap.getLast() - backTap > MIN_TIME_GAP_NS) {
                mTimestampsBackTap.clear();
                return 2;
            }
        }
        return 1;
    }

    private void processAcc() {
        Point3f update = filter(mResampleAcc, mSlopeAcc, mHighpassAcc);
        mAccXs.add(update.x);
        mAccYs.add(update.y);
        mAccZs.add(update.z);
        int size = (int) (mSizeWindowNs / mResampleAcc.getInterval());
        while (mAccXs.size() > size) {
            mAccXs.removeFirst();
            mAccYs.removeFirst();
            mAccZs.removeFirst();
        }
        mPeakDetector.update(mAccZs.getLast(), mResampleAcc.getResults().getT());
        mValleyDetector.update(-mAccZs.getLast(), mResampleAcc.getResults().getT());
    }

    private void processGyro() {
        Point3f update = filter(mResampleGyro, mSlopeGyro, mHighpassGyro);
        mGyroXs.add(update.x);
        mGyroYs.add(update.y);
        mGyroZs.add(update.z);
        int size = (int) (mSizeWindowNs / mResampleGyro.getInterval());
        while (mGyroXs.size() > size) {
            mGyroXs.removeFirst();
            mGyroYs.removeFirst();
            mGyroZs.removeFirst();
        }
    }

    private Point3f filter(Resample3C resample, Slope3C slope, Highpass3C highpass) {
        return highpass.update(
                slope.update(
                        resample.getResults().getPoint(), SLOPE_SCALE / resample.getInterval()));
    }

    private void recognizeTapML() {
        int gyroOffset =
                (int)
                        ((mResampleAcc.getResults().getT() - mResampleGyro.getResults().getT())
                                / mResampleAcc.getInterval());
        int peakIndex =
                mPeakDetector.getAmplitude() > mValleyDetector.getAmplitude()
                        ? Math.max(0, mPeakDetector.getPeakId())
                        : Math.max(0, mValleyDetector.getPeakId());
        if (peakIndex > FRAME_ALIGN_PEAK) {
            mWasPeakApproaching = true;
        }
        int accStart = peakIndex - FRAME_PRIOR_PEAK;
        int gyroStart = accStart - gyroOffset;
        int size = mAccZs.size();
        if (accStart < 0
                || gyroStart < 0
                || accStart + mSizeFeatureWindow > size
                || gyroStart + mSizeFeatureWindow > size
                || !mWasPeakApproaching
                || peakIndex > FRAME_ALIGN_PEAK) {
            return;
        }
        mWasPeakApproaching = false;
        addToFeatureVector(mAccXs, accStart, 0);
        addToFeatureVector(mAccYs, accStart, mSizeFeatureWindow);
        addToFeatureVector(mAccZs, accStart, mSizeFeatureWindow * 2);
        addToFeatureVector(mGyroXs, gyroStart, mSizeFeatureWindow * 3);
        addToFeatureVector(mGyroYs, gyroStart, mSizeFeatureWindow * 4);
        addToFeatureVector(mGyroZs, gyroStart, mSizeFeatureWindow * 5);
        for (int i = mFeatureVector.size() / 2; i < mFeatureVector.size(); i++) {
            mFeatureVector.set(i, mFeatureVector.get(i) * GYRO_SCALE);
        }
        ArrayList<ArrayList<Float>> prediction = mClassifier.predict(mFeatureVector, NUM_CLASSES);
        if (!prediction.isEmpty()) {
            ArrayList<Float> scores = prediction.get(0);
            float maxScore = -Float.MAX_VALUE;
            int maxIndex = 0;
            for (int i = 0; i < scores.size(); i++) {
                if (maxScore < scores.get(i)) {
                    maxScore = scores.get(i);
                    maxIndex = i;
                }
            }
            mResult = maxIndex;
        }
    }

    private void addToFeatureVector(Deque<Float> values, int start, int offset) {
        Iterator<Float> iterator = values.iterator();
        int i = 0;
        while (iterator.hasNext()) {
            if (i < start) {
                iterator.next();
            } else if (i < start + mSizeFeatureWindow) {
                mFeatureVector.set(offset, iterator.next());
                offset++;
            } else {
                return;
            }
            i++;
        }
    }

    private void setHighpassPara() {
        mHighpassAcc.setPara(HIGHPASS_PARA);
        mHighpassGyro.setPara(HIGHPASS_PARA);
    }
}
