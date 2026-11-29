package com.localcanvas.app;

import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.List;

/**
 * Bounded undo/redo history for editor bitmap transformations. The history
 * owns its bitmaps and evicts old states to avoid unbounded native heap use.
 */
public final class BitmapHistory {
    private final int capacity;
    private final List<Bitmap> states = new ArrayList<>();
    private int cursor = -1;

    public BitmapHistory(int capacity) {
        if (capacity < 2) throw new IllegalArgumentException("history capacity must be at least 2");
        this.capacity = capacity;
    }

    public synchronized void reset(Bitmap initial) {
        if (initial == null) return;
        if (states.size() == 1 && states.get(0) == initial) { cursor = 0; return; }
        clearLocked();
        states.add(initial);
        cursor = 0;
    }

    /** Takes ownership of the supplied bitmap as the new current state. */
    public synchronized void push(Bitmap state) {
        if (state == null) return;
        while (states.size() > cursor + 1) recycle(states.remove(states.size() - 1));
        if (cursor >= 0 && states.get(cursor) == state) return;
        states.add(state);
        cursor = states.size() - 1;
        while (states.size() > capacity) {
            Bitmap old = states.remove(0);
            recycle(old);
            cursor--;
        }
    }

    public synchronized Bitmap undo() {
        if (cursor <= 0) return current();
        cursor--;
        return current();
    }

    public synchronized Bitmap redo() {
        if (cursor < 0 || cursor >= states.size() - 1) return current();
        cursor++;
        return current();
    }

    public synchronized Bitmap current() {
        return cursor >= 0 && cursor < states.size() ? states.get(cursor) : null;
    }

    public synchronized boolean canUndo() { return cursor > 0; }
    public synchronized boolean canRedo() { return cursor >= 0 && cursor < states.size() - 1; }

    public synchronized void clear() { clearLocked(); }

    private void clearLocked() {
        for (Bitmap b : states) recycle(b);
        states.clear();
        cursor = -1;
    }

    private static void recycle(Bitmap b) {
        if (b != null && !b.isRecycled()) b.recycle();
    }
}
