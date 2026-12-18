package com.github.mephisto.jvmlens.debugger;

import com.intellij.xdebugger.XDebugSession;
import org.jetbrains.annotations.Nullable;

public enum DebuggerState {
    INACTIVE,
    RUNNING,
    SUSPENDED;

    public static DebuggerState fromSession(@Nullable XDebugSession session) {
        if (session == null || session.isStopped()) {
            return INACTIVE;
        }

        return session.isSuspended() ? SUSPENDED : RUNNING;
    }
}
