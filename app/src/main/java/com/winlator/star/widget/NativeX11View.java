package com.winlator.star.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Display;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.annotation.Keep;
import androidx.preference.PreferenceManager;

import com.winlator.star.container.Container;
import com.winlator.star.renderer.ViewTransformation;
import com.winlator.star.xserver.Keyboard;
import com.winlator.star.xserver.Pointer;
import com.winlator.star.xserver.XServer;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.TreeSet;

/**
 * Android surface and input adapter for the native X++ (ludashix11) display server.
 * X11 clients, resources, DRI3, and Present live in C++ (libludashix11.so).
 */
public final class NativeX11View extends SurfaceView implements SurfaceHolder.Callback,
        Pointer.OnPointerMotionListener, Keyboard.OnKeyboardListener {
    private static final String TAG = "LudashiX11";

    public interface WindowMappedListener {
        void onWindowMapped(int pid, String className, boolean wow64);
    }

    public final ViewTransformation viewTransformation = new ViewTransformation();
    private final XServer xServer;
    private long handle;
    private final int backend;
    private final boolean presentAtRefreshRate;
    private boolean fullscreen, cursorVisible, destroyed;
    private int fpsLimit;
    private boolean guestRefreshUnlocked = true;
    private int guestRefreshCap;
    private volatile float zoom = 1f;
    private int filterMode, postFXMode, stretchMode;
    private float sharpness = 0.5f;
    private boolean frameGenRequested, frameGenEnabled, paused;
    private String frameGenCache;
    private String frameGenEngine = "zerofg";
    private int frameGenMultiplier = 2, frameGenTargetRate = -1, frameGenFlowScale = 70;
    private float frameGenRefresh = 60f;
    private long visualRevision, generatedFrames;
    private Runnable frameGenListener;
    private WindowMappedListener windowMappedListener;

    private final Runnable frameGenCheck = new Runnable() {
        @Override
        public void run() {
            synchronized (NativeX11View.this) {
                if (destroyed || paused || handle == 0) return;
                long[] state = nativeVisualState(handle);
                boolean pending = state == null || state.length < 3 || state[0] < visualRevision || (state[1] & 1) == 0;
                if (!pending) {
                    boolean enabled = (state[1] & 4) != 0;
                    generatedFrames = state[2];
                    boolean rejected = frameGenRequested && !enabled;
                    if (rejected) {
                        frameGenRequested = false;
                        applyVisualOptions();
                        pending = true;
                    }
                    if (frameGenEnabled != enabled || rejected) {
                        frameGenEnabled = enabled;
                        notifyFrameGenerationStateChanged();
                    }
                }
                if (pending || frameGenRequested || frameGenEnabled) postDelayed(this, 100L);
            }
        }
    };

    private Runnable readyCallback;
    private boolean ready;
    private boolean started;
    private final boolean highRefreshRate;
    private final DisplayManager displayManager;
    private boolean displayListenerRegistered, diagnosticsEnabled;
    private Surface votedSurface;
    private float displayFrameRate, peakRate, votedRate;
    private float reportedRefresh = -1f, reportedMode = -1f, reportedRequest = -1f;
    private boolean displayTimelineActive;

    private final DisplayManager.DisplayListener displayListener = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) {}
        @Override public void onDisplayRemoved(int id) {}
        @Override
        public void onDisplayChanged(int id) {
            synchronized (NativeX11View.this) {
                Display display = getDisplay();
                if (!destroyed && display != null && display.getDisplayId() == id) updateOptions();
            }
        }
    };

    private final Runnable startupCheck = new Runnable() {
        @Override
        public void run() {
            synchronized (NativeX11View.this) {
                if (destroyed || handle == 0 || ready) return;
                String error = nativeError(handle);
                if (error != null && !error.isEmpty()) {
                    Log.e(TAG, error);
                    Toast.makeText(getContext(), "X++: " + error, Toast.LENGTH_LONG).show();
                    ready = true;
                    if (readyCallback != null) readyCallback.run();
                    return;
                }
                if (started && nativeStartupContent(handle)) {
                    ready = true;
                    if (readyCallback != null) readyCallback.run();
                    return;
                }
            }
            postDelayed(this, 25L);
        }
    };

    static {
        System.loadLibrary("ludashix11");
    }

    public NativeX11View(Context context, XServer inputProxy) {
        this(context, inputProxy, false, "", "", "", 2, false, 0, 6, "");
    }

    public NativeX11View(Context context, XServer inputProxy, boolean validationEnabled) {
        this(context, inputProxy, validationEnabled, "", "", "", 2, false, 0, 6, "");
    }

    public NativeX11View(Context context, XServer inputProxy, boolean validationEnabled,
                         String driverPath, String libraryName, String nativeLibDir,
                         int presentMode, boolean swapRB, int backend, int displayXFlags,
                         String cacheDir) {
        super(context);
        this.xServer = inputProxy;
        this.backend = backend == 1 || backend == 2 ? backend : 0;
        this.presentAtRefreshRate = (displayXFlags & 4) != 0;
        highRefreshRate = PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean("high_refresh_rate_mode", false);
        displayManager = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);

        String safeDriverPath = driverPath != null ? driverPath : "";
        String safeLibraryName = libraryName != null ? libraryName : "";
        String safeNativeLibDir = nativeLibDir != null ? nativeLibDir : "";
        String safeCacheDir = cacheDir != null ? cacheDir : "";
        if (this.backend == 0 && !safeCacheDir.isEmpty()) {
            File dir = new File(safeCacheDir);
            if (!dir.isDirectory() && !dir.mkdirs()) {
                safeCacheDir = "";
            }
        }

        handle = nativeCreate(
                inputProxy.screenInfo.width,
                inputProxy.screenInfo.height,
                validationEnabled,
                safeDriverPath,
                safeLibraryName,
                safeNativeLibDir,
                presentMode,
                swapRB,
                this.backend,
                displayXFlags,
                safeCacheDir
        );
        if (handle == 0) {
            throw new IllegalStateException("nativeCreate returned 0 for X++ backend");
        }
        setRawInputEnabled(!inputProxy.isRelativeMouseMovement());
        nativeWindowListener(handle, this);
        if (inputProxy instanceof NativeX11InputProxy) {
            ((NativeX11InputProxy) inputProxy).setNativeX11View(this);
        }
        inputProxy.cursorLocker.setEnabled(false);
        inputProxy.pointer.addOnPointerMotionListener(this);
        inputProxy.keyboard.addOnKeyboardListener(this);
        setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));
        getHolder().addCallback(this);
        updateOptions();
    }

    public void setWindowMappedListener(WindowMappedListener listener) {
        this.windowMappedListener = listener;
    }

    @Keep
    private void onNativeWindowMapped(int pid, String className, boolean wow64) {
        post(() -> {
            WindowMappedListener listener = windowMappedListener;
            if (!destroyed && listener != null) {
                listener.onWindowMapped(pid, className != null ? className : "", wow64);
            }
        });
    }

    private void startDisplayTimeline() {
        if (backend == 2 && presentAtRefreshRate && !paused && !destroyed && !displayTimelineActive
                && handle != 0 && Build.VERSION.SDK_INT >= 33) {
            displayTimelineActive = nativeStartDisplayTimeline(handle);
        }
    }

    private void stopDisplayTimeline() {
        if (displayTimelineActive && handle != 0) {
            nativeStopDisplayTimeline(handle);
        }
        displayTimelineActive = false;
        if (handle != 0) nativeFrameTimeline(handle, -1);
    }

    public boolean isVulkanBackend() { return backend == 0; }
    public boolean isDisplayXBackend() { return backend == 2; }
    public String getBackendName() { return backend == 2 ? "DisplayX" : backend == 1 ? "EGL" : "Vulkan"; }
    public boolean isIntegerScaling() { return stretchMode == 2; }

    public synchronized void setReadyCallback(Runnable callback) {
        readyCallback = callback;
        if (ready && callback != null) callback.run();
    }

    public synchronized void setDiagnosticsEnabled(boolean enabled) {
        setDiagnosticsEnabled(enabled, true);
    }

    public synchronized void setDiagnosticsEnabled(boolean enabled, boolean commandCacheEnabled) {
        diagnosticsEnabled = enabled;
        if (enabled) {
            reportedRefresh = reportedMode = reportedRequest = -1f;
            post(this::updateOptions);
        }
        if (handle != 0) nativeDiagnostics(handle, enabled, commandCacheEnabled);
    }

    private synchronized void startDisplayListener() {
        if (!destroyed && !displayListenerRegistered && displayManager != null && isAttachedToWindow()) {
            displayManager.registerDisplayListener(displayListener, new Handler(Looper.getMainLooper()));
            displayListenerRegistered = true;
        }
    }

    private synchronized void stopDisplayListener() {
        if (displayListenerRegistered && displayManager != null) {
            displayManager.unregisterDisplayListener(displayListener);
            displayListenerRegistered = false;
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startDisplayListener();
        updateOptions();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopDisplayListener();
        super.onDetachedFromWindow();
    }

    public synchronized void start(String socket, String shm) {
        if (handle == 0 || destroyed) throw new IllegalStateException("Native X11 session was closed");
        File parent = new File(socket).getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IllegalStateException("Cannot create native X11 socket directory");
        }
        nativeStart(handle, socket, shm);
        started = true;
        post(startupCheck);
    }

    // A single writer owns both the Activity vote and the optional peak-rate
    // preference. Keep the request even if the Surface has not been created.
    public synchronized void setDisplayFrameRate(float rate) {
        if (destroyed) return;
        displayFrameRate = rate;
        applyFrameRate();
    }

    private void applyFrameRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return;
        Surface surface = getHolder().getSurface();
        if (surface == null || !surface.isValid()) return;
        float requested = paused ? 0f : (displayFrameRate > 0f ? displayFrameRate : peakRate);
        if (surface == votedSurface && requested == votedRate) return;
        if (requested == 0f && votedSurface == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 31 && displayFrameRate > 0f && !paused) {
                surface.setFrameRate(requested, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
                        Surface.CHANGE_FRAME_RATE_ALWAYS);
            } else {
                surface.setFrameRate(requested, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
            }
            votedSurface = surface;
            votedRate = requested;
            if (diagnosticsEnabled) Log.i(TAG, "X11FrameRate applied=" + requested
                    + " source=" + (requested == 0f ? "clear" : displayFrameRate > 0f ? "activity" : "peak"));
        } catch (IllegalArgumentException | IllegalStateException error) {
            // Only successful writes are cached. A later callback can retry.
            Log.w(TAG, "Surface refresh-rate vote failed", error);
        }
    }

    // The X++ guest reads native RandR. The Java XServer is only its input proxy.
    public synchronized void setGuestRefreshRates(boolean unlocked, int maxHz) {
        if (destroyed || (guestRefreshUnlocked == unlocked && guestRefreshCap == maxHz)) return;
        guestRefreshUnlocked = unlocked;
        guestRefreshCap = maxHz;
        updateOptions();
    }

    private synchronized void updateOptions() {
        if (handle == 0) return;
        Display display = getDisplay();
        float refresh = display != null ? display.getRefreshRate() : 60f;
        peakRate = 0f;
        TreeSet<Integer> rates = new TreeSet<>(Collections.reverseOrder());
        if (display != null) {
            Display.Mode current = display.getMode();
            for (Display.Mode mode : display.getSupportedModes()) {
                int hz = Math.round(mode.getRefreshRate());
                if (guestRefreshUnlocked && hz > 0 && (guestRefreshCap <= 0 || hz <= guestRefreshCap)) {
                    rates.add(hz);
                }
                if (highRefreshRate && mode.getPhysicalWidth() == current.getPhysicalWidth()
                        && mode.getPhysicalHeight() == current.getPhysicalHeight()) {
                    peakRate = Math.max(peakRate, mode.getRefreshRate());
                }
            }
        }
        applyFrameRate();
        float modeHz = display != null ? display.getMode().getRefreshRate() : 0f;
        if (diagnosticsEnabled && (refresh != reportedRefresh || modeHz != reportedMode
                || displayFrameRate != reportedRequest)) {
            Log.i(TAG, "X11Refresh active=" + refresh + " mode=" + modeHz
                    + " requested=" + displayFrameRate + " peak=" + peakRate + " applied=" + votedRate);
            reportedRefresh = refresh;
            reportedMode = modeHz;
            reportedRequest = displayFrameRate;
        }
        // Locked always advertises one virtual 60 Hz mode, even on high-refresh-only panels.
        // Keep the physical panel cadence for Present timestamps and frame generation.
        if (!guestRefreshUnlocked) rates.add(60);
        if (rates.isEmpty()) {
            rates.add(guestRefreshCap > 0 ? Math.min(60, guestRefreshCap) : Math.round(refresh));
        }
        int[] supported = new int[rates.size()];
        int index = 0;
        for (int hz : rates) supported[index++] = hz;
        nativeRefreshRates(handle, supported);
        nativeOptions(handle, fullscreen, cursorVisible, fpsLimit, refresh);
        if (frameGenRefresh != refresh) {
            frameGenRefresh = refresh;
            if (frameGenRequested) applyVisualOptions();
        }
    }

    private void updateViewTransformation(int width, int height) {
        int mode = isIntegerScaling() ? Container.FULLSCREEN_INTEGER
                : (fullscreen ? Container.FULLSCREEN_STRETCH : Container.FULLSCREEN_FIT);
        viewTransformation.update(width, height, xServer.screenInfo.width, xServer.screenInfo.height, mode);
    }

    @Override
    public synchronized void surfaceCreated(SurfaceHolder holder) {
        updateOptions();
        startDisplayTimeline();
    }

    @Override
    public synchronized void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
        updateViewTransformation(w, h);
        if (handle != 0) nativeSurface(handle, holder.getSurface());
        updateOptions();
    }

    @Override
    public synchronized void surfaceDestroyed(SurfaceHolder holder) {
        stopDisplayTimeline();
        votedSurface = null;
        votedRate = 0f;
        if (handle != 0) nativeSurface(handle, null);
    }

    public synchronized void onPause() {
        paused = true;
        applyFrameRate();
        stopDisplayTimeline();
        stopDisplayListener();
        removeCallbacks(frameGenCheck);
        if (handle != 0) nativeHudEnabled(handle, false);
    }

    public synchronized void onResume() {
        paused = false;
        startDisplayTimeline();
        startDisplayListener();
        updateOptions();
        if (frameGenRequested || frameGenEnabled) {
            removeCallbacks(frameGenCheck);
            post(frameGenCheck);
        }
    }

    public void onDestroy() {
        close();
    }

    public synchronized void close() {
        if (destroyed) return;
        destroyed = true;
        stopDisplayTimeline();
        stopDisplayListener();
        removeCallbacks(startupCheck);
        removeCallbacks(frameGenCheck);
        frameGenListener = null;
        frameGenEnabled = false;
        windowMappedListener = null;
        xServer.pointer.removeOnPointerMotionListener(this);
        xServer.keyboard.removeOnKeyboardListener(this);
        if (xServer instanceof NativeX11InputProxy) {
            NativeX11InputProxy proxy = (NativeX11InputProxy) xServer;
            if (proxy.getNativeX11View() == this) {
                proxy.setNativeX11View(null);
            }
        }
        long old = handle;
        handle = 0;
        if (old != 0) nativeDestroy(old);
    }

    @Override
    public synchronized void onPointerMove(short x, short y) {
        if (handle != 0) nativeInput(handle, 0, x, y);
    }

    public synchronized void moveRelative(int dx, int dy) {
        if (handle != 0) nativeInput(handle, 3, dx, dy);
    }

    public synchronized void warpPointer(int x, int y) {
        if (handle != 0) nativeInput(handle, 4, x, y);
    }

    public synchronized void setRawInputEnabled(boolean enabled) {
        if (handle != 0) nativeInput(handle, 5, enabled ? 1 : 0, 0);
    }

    public synchronized long getFocusedWindowHandle() {
        return handle != 0 ? nativeFocusHandle(handle) : 0;
    }

    public synchronized boolean hasWindowHandle(long hwnd) {
        return handle != 0 && nativeHasWindow(handle, hwnd);
    }

    public synchronized boolean hasContent() {
        return handle != 0 && nativeHasContent(handle);
    }

    @Override
    public synchronized void onPointerButtonPress(Pointer.Button button) {
        if (handle != 0) nativeInput(handle, 1, button.code(), 1);
    }

    @Override
    public synchronized void onPointerButtonRelease(Pointer.Button button) {
        if (handle != 0) nativeInput(handle, 1, button.code(), 0);
    }

    @Override
    public synchronized void onKeyPress(byte code, int keysym) {
        if (handle != 0) nativeInput(handle, 2, code & 255, 1);
    }

    @Override
    public synchronized void onKeyRelease(byte code) {
        if (handle != 0) nativeInput(handle, 2, code & 255, 0);
    }

    public void toggleFullscreen() {
        fullscreen = !fullscreen;
        updateOptions();
    }

    public boolean isFullscreen() {
        return fullscreen;
    }

    public void setCursorVisible(boolean value) {
        cursorVisible = value;
        updateOptions();
    }

    public synchronized void setCursorColors(int insideRgb, int outlineRgb) {
        if (handle != 0) nativeCursorColors(handle, insideRgb, outlineRgb);
    }

    public synchronized void setFpsLimit(int value) {
        fpsLimit = Math.max(0, value);
        updateOptions();
    }

    public synchronized boolean enableVulkanPacer(File state, int dxvkLimit) {
        return handle != 0 && state != null && nativeEnableVulkanPacer(handle, state.getAbsolutePath(), fpsLimit, dxvkLimit);
    }

    public int getFpsLimit() {
        return fpsLimit;
    }

    public synchronized void setMagnifierZoom(float value) {
        zoom = Float.isFinite(value) ? Math.max(1f, Math.min(3f, value)) : 1f;
        if (handle != 0) nativeMagnifierZoom(handle, zoom);
    }

    public float getMagnifierZoom() {
        return zoom;
    }

    public synchronized void setUnviewableWMClasses(String... values) {
        if (handle != 0) nativeUnviewableWMClasses(handle, values);
    }

    public synchronized void setHudEnabled(boolean enabled) {
        if (handle != 0 && !destroyed) nativeHudEnabled(handle, enabled);
    }

    public synchronized long getPresentedFrameCount() {
        return (handle != 0 && !destroyed) ? nativePresentedFrames(handle) : -1L;
    }

    public synchronized String[] getHudSnapshot() {
        return (handle != 0 && !destroyed) ? nativeHudSnapshot(handle) : null;
    }

    private boolean supportsFrameGen() {
        return isVulkanBackend() || isDisplayXBackend();
    }

    private int resolveEngineId() {
        if (isDisplayXBackend()) return 2;
        if ("zerofg".equals(frameGenEngine)) return 2;
        if ("wfg".equals(frameGenEngine)) return 1;
        return 0;
    }

    private void applyVisualOptions() {
        if (handle == 0 || destroyed) return;
        visualRevision = nativeVisualOptions(handle, filterMode, postFXMode, stretchMode, sharpness,
                frameGenRequested, frameGenCache, frameGenMultiplier, frameGenTargetRate,
                frameGenFlowScale, frameGenRefresh, resolveEngineId());
        if (frameGenRequested || frameGenEnabled) {
            removeCallbacks(frameGenCheck);
            post(frameGenCheck);
        }
    }

    public synchronized void setFilterMode(int mode) {
        final boolean upscale = mode == 2 || mode == 3 || mode == 4 || mode == 6;
        if (backend == 2) filterMode = upscale ? mode : 0;
        else if (backend == 1) filterMode = (mode == 1 || upscale) ? mode : 0;
        else filterMode = Math.max(0, Math.min(6, mode));
        applyVisualOptions();
    }

    public synchronized void setPostFXMode(int mode) {
        postFXMode = isVulkanBackend() ? Math.max(0, Math.min(21, mode)) : 0;
        applyVisualOptions();
    }

    public synchronized void setStretchMode(int mode) {
        stretchMode = (isVulkanBackend() || backend == 2) ? Math.max(0, Math.min(2, mode)) : 0;
        updateViewTransformation(getWidth(), getHeight());
        applyVisualOptions();
    }

    public synchronized void setSharpness(float value) {
        sharpness = Float.isNaN(value) ? 0.5f : Math.max(0f, Math.min(1f, value));
        applyVisualOptions();
    }

    public synchronized void setScreenEffects(String effectsCsv) {
        if (!destroyed && handle != 0) nativeSetScreenEffects(handle, effectsCsv != null ? effectsCsv : "");
    }

    public synchronized void setTonemap(int curve, float brightness, float exposure, float contrast, float saturation, float gamma) {
        if (!destroyed && handle != 0) nativeSetTonemap(handle, curve, brightness, exposure, contrast, saturation, gamma);
    }

    public synchronized void readFrameHistory(ByteBuffer buffer, boolean enabled) {
        if (handle != 0) nativeReadFrameHistory(handle, buffer, enabled);
    }

    public synchronized Bitmap getWindowIcon(int pid, String processName) {
        if (destroyed || handle == 0) return null;
        int[] packed = nativeWindowIcon(handle, pid, processName);
        if (packed == null || packed.length < 2) return null;
        int w = packed[0];
        int h = packed[1];
        if (w <= 0 || h <= 0 || w > 256 || h > 256 || packed.length != 2 + w * h) return null;
        return Bitmap.createBitmap(packed, 2, w, w, h, Bitmap.Config.ARGB_8888);
    }

    private void notifyFrameGenerationStateChanged() {
        if (frameGenListener != null) post(frameGenListener);
    }

    // Native methods matching app/src/main/cpp/ludashix11/src/native_jni.cpp (Java_com_winlator_star_widget_NativeX11View_*)
    private static native void nativeWindowListener(long handle, NativeX11View view);
    private static native long nativeCreate(int width, int height, boolean validationEnabled,
            String driverPath, String libraryName, String nativeLibDir, int presentMode, boolean swapRB,
            int backend, int displayXFlags, String cacheDir);
    private static native void nativeStart(long handle, String socket, String shm);
    private static native void nativeDestroy(long handle);
    private static native void nativeSurface(long handle, Surface surface);
    private static native void nativeFrameTimeline(long handle, long id);
    private static native boolean nativeStartDisplayTimeline(long handle);
    private static native void nativeStopDisplayTimeline(long handle);
    private static native void nativeInput(long handle, int kind, int a, int b);
    private static native void nativeOptions(long handle, boolean fullscreen, boolean cursor, int fps, float refresh);
    private static native void nativeCursorColors(long handle, int insideRgb, int outlineRgb);
    private static native void nativeMagnifierZoom(long handle, float zoom);
    private static native String nativeError(long handle);
    private static native long nativeVisualOptions(long handle, int filter, int postFX, int stretch,
            float sharpness, boolean frameGen, String cachePath, int multiplier, int targetRate,
            int flowScale, float refreshRate, int engine);
    private static native long[] nativeVisualState(long handle);
    private static native void nativeSetScreenEffects(long handle, String effectsCsv);
    private static native void nativeSetTonemap(long handle, int curve, float brightness, float exposure,
            float contrast, float saturation, float gamma);
    private static native void nativeDiagnostics(long handle, boolean enabled, boolean commandCacheEnabled);
    private static native void nativeUnviewableWMClasses(long handle, String[] values);
    private static native void nativeRefreshRates(long handle, int[] values);
    private static native boolean nativeHasContent(long handle);
    private static native boolean nativeEnableVulkanPacer(long handle, String path, int fps, int dxvkLimit);
    private static native long nativeFocusHandle(long handle);
    private static native boolean nativeHasWindow(long handle, long hwnd);
    private static native boolean nativeStartupContent(long handle);
    private static native void nativeHudEnabled(long handle, boolean enabled);
    private static native long nativePresentedFrames(long handle);
    private static native String[] nativeHudSnapshot(long handle);
    private static native void nativeReadFrameHistory(long handle, ByteBuffer buffer, boolean enabled);
    private static native int[] nativeWindowIcon(long handle, int pid, String processName);
}
