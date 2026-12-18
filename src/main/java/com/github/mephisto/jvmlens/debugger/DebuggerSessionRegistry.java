package com.github.mephisto.jvmlens.debugger;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.util.concurrency.ThreadingAssertions;
import com.intellij.xdebugger.XDebugSession;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

final class DebuggerSessionRegistry implements Disposable {
    private final Map<XDebugSession, DebuggerSessionListener> listeners = new IdentityHashMap<>();
    private final Runnable onStateChanged;

    private final AtomicBoolean refreshQueued = new AtomicBoolean();
    private boolean disposed;

    DebuggerSessionRegistry(Runnable onStateChanged) {
        this.onStateChanged = onStateChanged;
    }

    void requestRefresh() {
        if (!refreshQueued.compareAndSet(false, true)) return;
        ApplicationManager.getApplication().invokeLater(() -> {
            refreshQueued.set(false);
            if (!disposed) onStateChanged.run();
        });
    }

    void register(XDebugSession session) {
        ThreadingAssertions.assertEventDispatchThread();

        if (disposed || session.isStopped() || listeners.containsKey(session)) {
            return;
        }

        DebuggerSessionListener listener = new DebuggerSessionListener(this::requestRefresh);
        session.addSessionListener(listener);
        listeners.put(session, listener);
    }

    void unregister(XDebugSession session) {
        ThreadingAssertions.assertEventDispatchThread();

        DebuggerSessionListener listener = listeners.remove(session);
        if (listener != null) {
            session.removeSessionListener(listener);
        }
    }

    @Override
    public void dispose() {
        ThreadingAssertions.assertEventDispatchThread();

        if (disposed) {
            return;
        }

        disposed = true;

        listeners.forEach(XDebugSession::removeSessionListener);
        listeners.clear();
    }
}
