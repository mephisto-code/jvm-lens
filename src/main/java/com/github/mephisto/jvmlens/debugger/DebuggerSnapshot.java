package com.github.mephisto.jvmlens.debugger;

import com.github.mephisto.jvmlens.inspector.CollectionSnapshot;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public record DebuggerSnapshot(DebuggerState state, String location, List<Variable> variables, String message) {
    public record Variable(String name, String declaredType, String runtimeType, String value, boolean argument,
                           @Nullable CollectionSnapshot collection) {}

    public DebuggerSnapshot {
        variables = List.copyOf(variables);
    }

    static DebuggerSnapshot status(DebuggerState state, String message) {
        return new DebuggerSnapshot(state, "", List.of(), message);
    }
}
