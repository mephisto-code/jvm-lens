package com.github.mephisto.jvmlens.debugger;

import com.intellij.openapi.diagnostic.Logger;
import com.intellij.xdebugger.XDebugSessionListener;

final class DebuggerSessionListener implements XDebugSessionListener {
    private static final Logger LOG = Logger.getInstance(DebuggerSessionListener.class);
    private final Runnable requestRefresh;

    DebuggerSessionListener(Runnable requestRefresh) {
        this.requestRefresh = requestRefresh;
    }

    @Override
    public void sessionPaused() {
        LOG.debug("JVM Lens: session paused");
        requestRefresh.run();
    }

    @Override
    public void sessionResumed() {
        LOG.debug("JVM Lens: session resumed");
        requestRefresh.run();
    }

    @Override
    public void sessionStopped() {
        LOG.debug("JVM Lens: session stopped");
        requestRefresh.run();
    }

    @Override
    public void stackFrameChanged() {
        LOG.debug("JVM Lens: stack frame changed");
        requestRefresh.run();
    }
}
