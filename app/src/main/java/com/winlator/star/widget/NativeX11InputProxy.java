package com.winlator.star.widget;

import com.winlator.star.xserver.ScreenInfo;
import com.winlator.star.xserver.XServer;

/** UI input state proxy only. No Java X11 connector is started for this object. */
public final class NativeX11InputProxy extends XServer {
    private volatile NativeX11View nativeX11View;

    public NativeX11InputProxy(ScreenInfo screenInfo) {
        super(screenInfo);
        cursorLocker.setEnabled(false);
    }

    public void setNativeX11View(NativeX11View view) {
        this.nativeX11View = view;
        if (view != null) {
            view.setRawInputEnabled(!isRelativeMouseMovement());
        }
    }

    public NativeX11View getNativeX11View() {
        return nativeX11View;
    }

    @Override
    public void setRelativeMouseMovement(boolean enabled) {
        super.setRelativeMouseMovement(enabled);
        cursorLocker.setEnabled(false);
        NativeX11View view = nativeX11View;
        if (view != null) {
            view.setRawInputEnabled(!enabled);
        }
    }

    @Override
    public void injectPointerMove(int x, int y) {
        NativeX11View view = nativeX11View;
        if (view != null) {
            pointer.setX(x);
            pointer.setY(y);
            view.warpPointer(x, y);
        } else {
            super.injectPointerMove(x, y);
        }
    }

    public void injectPointerWarp(int x, int y) {
        injectPointerMove(x, y);
    }

    @Override
    public void injectPointerMoveDelta(int dx, int dy) {
        NativeX11View view = nativeX11View;
        if (view != null) {
            // Preserve the UI's local coordinates without deriving a new delta from them:
            // Wine may have independently warped the native pointer in the meantime.
            pointer.setX(pointer.getX() + dx);
            pointer.setY(pointer.getY() + dy);
            view.moveRelative(dx, dy);
        } else {
            super.injectPointerMoveDelta(dx, dy);
        }
    }
}
