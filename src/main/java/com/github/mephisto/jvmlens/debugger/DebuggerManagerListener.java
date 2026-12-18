package com.github.mephisto.jvmlens.debugger;

import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.util.Disposer;
import com.intellij.util.concurrency.ThreadingAssertions;
import com.intellij.xdebugger.XDebugProcess;
import com.intellij.xdebugger.XDebugSession;
import com.intellij.xdebugger.XDebuggerManager;
import com.intellij.xdebugger.XDebuggerManagerListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public final class DebuggerManagerListener implements XDebuggerManagerListener {
    private static final Logger LOG = Logger.getInstance(DebuggerManagerListener.class);

    private final DebuggerSessionRegistry registry;

    private DebuggerManagerListener(DebuggerSessionRegistry registry) {
        this.registry = registry;
    }

    public static void subscribe(Project project, Disposable parent, Consumer<DebuggerSnapshot> onSnapshot) {
        ThreadingAssertions.assertEventDispatchThread();

        JavaFrameReader reader = new JavaFrameReader(project, onSnapshot);
        DebuggerSessionRegistry registry = new DebuggerSessionRegistry(reader::refresh);
        Disposer.register(parent, registry);
        Disposer.register(registry, reader);

        project.getMessageBus().connect(registry)
                .subscribe(XDebuggerManager.TOPIC, new DebuggerManagerListener(registry));

        for (XDebugSession session : XDebuggerManager.getInstance(project).getDebugSessions()) {
            registry.register(session);
        }
        registry.requestRefresh();
    }

    @Override
    public void processStarted(@NotNull XDebugProcess debugProcess) {
        LOG.debug("JVM Lens: debug process started");
        XDebugSession session = debugProcess.getSession();
        ApplicationManager.getApplication().invokeLater(() -> {
            registry.register(session);
            registry.requestRefresh();
        });
    }

    @Override
    public void processStopped(@NotNull XDebugProcess debugProcess) {
        LOG.debug("JVM Lens: debug process stopped");
        XDebugSession session = debugProcess.getSession();
        ApplicationManager.getApplication().invokeLater(() -> {
            registry.unregister(session);
            registry.requestRefresh();
        });
    }

    @Override
    public void currentSessionChanged(@Nullable XDebugSession previousSession, @Nullable XDebugSession currentSession) {
        LOG.debug("JVM Lens: debug current session changed");
        registry.requestRefresh();
    }
}
