package com.winlator.star;

import android.app.Activity;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;

/**
 * XR/OpenXR support was removed in PocketDeck slim builds.
 * Kept as a minimal no-op stub so any legacy callers continue to compile safely.
 */
public class XrActivity extends XServerDisplayActivity implements TextWatcher {
    public enum ControllerAxis {
        L_PITCH, L_YAW, L_ROLL, L_THUMBSTICK_X, L_THUMBSTICK_Y, L_X, L_Y, L_Z,
        R_PITCH, R_YAW, R_ROLL, R_THUMBSTICK_X, R_THUMBSTICK_Y, R_X, R_Y, R_Z,
        HMD_PITCH, HMD_YAW, HMD_ROLL, HMD_X, HMD_Y, HMD_Z, HMD_IPD
    }

    public enum ControllerButton {
        L_GRIP, L_MENU, L_THUMBSTICK_PRESS, L_THUMBSTICK_LEFT, L_THUMBSTICK_RIGHT, L_THUMBSTICK_UP, L_THUMBSTICK_DOWN, L_TRIGGER, L_X, L_Y,
        R_A, R_B, R_GRIP, R_THUMBSTICK_PRESS, R_THUMBSTICK_LEFT, R_THUMBSTICK_RIGHT, R_THUMBSTICK_UP, R_THUMBSTICK_DOWN, R_TRIGGER,
    }

    public static XrActivity getInstance() { return null; }
    public static boolean getImmersive() { return false; }
    public static boolean getSBS() { return false; }
    public static boolean isEnabled(Context context) { return false; }
    public static boolean isSupported() { return false; }
    public static void openIntent(Activity context, int containerId, String path) {}
    public static void updateControllers() {}

    public void init() {}
    public void bindFramebuffer() {}
    public int getWidth() { return 0; }
    public int getHeight() { return 0; }
    public boolean beginFrame(boolean immersive, boolean sbs) { return false; }
    public void endFrame() {}
    public float[] getAxes() { return new float[0]; }
    public boolean[] getButtons() { return new boolean[0]; }

    @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
    @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
    @Override public void afterTextChanged(Editable s) {}
}
