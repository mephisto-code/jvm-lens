package com.github.mephisto.jvmlens.debugger;

import com.github.mephisto.jvmlens.inspector.CollectionInspector;
import com.github.mephisto.jvmlens.inspector.CollectionSnapshot;
import com.github.mephisto.jvmlens.inspector.HashMapInspector;
import com.github.mephisto.jvmlens.inspector.ListInspector;
import com.github.mephisto.jvmlens.inspector.SetInspector;
import com.github.mephisto.jvmlens.inspector.TreeMapInspector;
import com.github.mephisto.jvmlens.inspector.ValuePreview;
import com.intellij.debugger.engine.JavaStackFrame;
import com.intellij.debugger.engine.SuspendContextImpl;
import com.intellij.debugger.engine.evaluation.EvaluateException;
import com.intellij.debugger.engine.events.SuspendContextCommandImpl;
import com.intellij.openapi.Disposable;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.progress.ProcessCanceledException;
import com.intellij.openapi.project.Project;
import com.intellij.util.concurrency.ThreadingAssertions;
import com.intellij.xdebugger.XDebuggerManager;
import com.sun.jdi.AbsentInformationException;
import com.sun.jdi.LocalVariable;
import com.sun.jdi.Location;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.StackFrame;
import com.sun.jdi.Value;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static com.github.mephisto.jvmlens.debugger.DebuggerState.SUSPENDED;

final class JavaFrameReader implements Disposable {
    private static final Logger LOG = Logger.getInstance(JavaFrameReader.class);
    private static final List<CollectionInspector> INSPECTORS = List.of(
            new HashMapInspector(), new SetInspector(), new TreeMapInspector(), new ListInspector());
    private final Project project;
    private final Consumer<DebuggerSnapshot> publish;
    private volatile long revision;

    JavaFrameReader(Project project, Consumer<DebuggerSnapshot> publish) {
        this.project = project;
        this.publish = publish;
    }

    void refresh() {
        ThreadingAssertions.assertEventDispatchThread();
        long request = ++revision;
        if (project.isDisposed()) {
            return;
        }

        var manager = XDebuggerManager.getInstance(project);
        var session = manager.getCurrentSession();
        DebuggerState state = DebuggerState.fromSession(session);
        if (state != SUSPENDED || session == null) {
            publish.accept(DebuggerSnapshot.status(state, ""));
            return;
        }

        if (!(session.getCurrentStackFrame() instanceof JavaStackFrame frame)
                || !(session.getSuspendContext() instanceof SuspendContextImpl context)) {
            publish.accept(DebuggerSnapshot.status(SUSPENDED, "Select a Java frame in the Debug window."));
            return;
        }

        publish.accept(DebuggerSnapshot.status(SUSPENDED, "Reading local variables…"));
        context.getManagerThread().schedule(new SuspendContextCommandImpl(context) {
            @Override
            public void contextAction(@NonNull SuspendContextImpl suspendContext) {
                BooleanSupplier cancelled = () -> request != revision || suspendContext.isResumed();
                if (cancelled.getAsBoolean()) {
                    return;
                }
                try {
                    deliver(read(frame.getStackFrameProxy().getStackFrame(), cancelled));
                } catch (ProcessCanceledException e) {
                    throw e;
                } catch (EvaluateException | RuntimeException e) {
                    LOG.debug("Cannot read the selected Java frame", e);
                    deliver(DebuggerSnapshot.status(SUSPENDED, "This frame is unavailable. Select another Java frame."));
                }
            }

            @Override
            protected void commandCancelled() {
                deliver(DebuggerSnapshot.status(SUSPENDED, "The selected frame is no longer available."));
            }

            private void deliver(DebuggerSnapshot snapshot) {
                ApplicationManager.getApplication().invokeLater(() -> {
                    // The selection can change between reading the frame and returning to the EDT.
                    if (request == revision && !project.isDisposed() && manager.getCurrentSession() == session
                            && session.isSuspended() && !session.isStopped()
                            && session.getSuspendContext() == context && session.getCurrentStackFrame() == frame) {
                        publish.accept(snapshot);
                    }
                });
            }
        });
    }

    static DebuggerSnapshot read(StackFrame frame, BooleanSupplier cancelled) {
        Location location = frame.location();
        String label = location.declaringType().name() + "." + location.method().name() + "()";
        if (location.lineNumber() > 0) {
            label += ":" + location.lineNumber();
        }

        List<LocalVariable> locals;
        try {
            locals = frame.visibleVariables();
        } catch (AbsentInformationException e) {
            return new DebuggerSnapshot(SUSPENDED, label, List.of(),
                    "Local variable information is missing. Recompile with javac -g.");
        }

        Map<LocalVariable, Value> values = frame.getValues(locals);
        List<DebuggerSnapshot.Variable> variables = new ArrayList<>(locals.size());
        Map<Long, CollectionSnapshot> collections = new HashMap<>();
        for (LocalVariable local : locals) {
            if (cancelled.getAsBoolean()) {
                break;
            }

            Value value = values.get(local);
            String runtimeType = value == null ? "" : value.type().name();
            CollectionSnapshot collection = value instanceof ObjectReference object
                    ? collections.computeIfAbsent(object.uniqueID(), id -> inspect(object, runtimeType, cancelled))
                    : null;
            variables.add(new DebuggerSnapshot.Variable(local.name(), local.typeName(), runtimeType,
                    ValuePreview.local(value), local.isArgument(), collection));
        }

        return new DebuggerSnapshot(SUSPENDED, label, variables,
                locals.isEmpty() ? "No local variables are visible at this line." : "");
    }

    private static @Nullable CollectionSnapshot inspect(ObjectReference object, String runtimeType,
                                                        BooleanSupplier cancelled) {
        for (CollectionInspector inspector : INSPECTORS) {
            if (inspector.supports(runtimeType)) {
                try {
                    return inspector.inspect(object, cancelled);
                } catch (ProcessCanceledException e) {
                    throw e;
                } catch (RuntimeException e) {
                    LOG.debug("Cannot inspect " + runtimeType, e);
                    return new CollectionSnapshot.Unavailable("Collection details are unavailable.");
                }
            }
        }

        return null;
    }

    @Override
    public void dispose() {
        revision++;
    }
}
