package com.github.mephisto.jvmlens.inspector;

import com.sun.jdi.Field;
import com.sun.jdi.IntegerValue;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.ReferenceType;
import com.sun.jdi.Value;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

final class Inspection {
    private static final int MAX_NODES = 512;
    static final String UNSTABLE = "Incomplete structure. Pause after the collection operation finishes.";
    private static final long TIME_BUDGET_NANOS = TimeUnit.SECONDS.toNanos(2);

    private final BooleanSupplier cancelled;
    private final long started = System.nanoTime();
    private final Map<Long, String> labels = new HashMap<>();

    Inspection(BooleanSupplier cancelled) {
        this.cancelled = cancelled;
    }

    static Map<String, Value> read(ObjectReference object, String... names) {
        return read(object, fields(object.referenceType(), names));
    }

    static List<Field> fields(ReferenceType type, String... names) {
        return Arrays.stream(names).map(name -> {
            Field field = type.fieldByName(name);
            if (field == null) {
                throw new IncompleteSnapshot("This JDK does not expose the expected collection fields.");
            }
            return field;
        }).toList();
    }

    static Map<String, Value> read(ObjectReference object, List<Field> fields) {
        Map<String, Value> result = HashMap.newHashMap(fields.size());
        object.getValues(fields).forEach((field, value) -> result.put(field.name(), value));
        return result;
    }

    static @Nullable String id(@Nullable Value reference) {
        return reference == null ? null : Long.toString(((ObjectReference) reference).uniqueID());
    }

    String label(@Nullable Value value) {
        if (value == null) return "null";
        ObjectReference ref = (ObjectReference) value;
        return labels.computeIfAbsent(ref.uniqueID(), ignored -> {
            checkBudget();
            return ValuePreview.element(ref);
        });
    }

    void checkSize(int size) {
        checkBudget();
        if (size < 0) throw new IncompleteSnapshot(UNSTABLE);
        if (size > MAX_NODES) {
            throw new IncompleteSnapshot("Overview only. The diagram supports up to " + MAX_NODES + " entries.");
        }
    }

    void verifyUnchanged(ObjectReference collection, int expectedModCount) {
        checkBudget();
        Field field = collection.referenceType().fieldByName("modCount");
        if (((IntegerValue) collection.getValue(field)).value() != expectedModCount) {
            throw new IncompleteSnapshot("The collection changed during inspection. Pause all threads and try again.");
        }
    }

    void checkBudget() {
        if (cancelled.getAsBoolean()) {
            throw new IncompleteSnapshot("Inspection cancelled.");
        }
        if (System.nanoTime() - started > TIME_BUDGET_NANOS) {
            throw new IncompleteSnapshot("Overview only. Reading the collection took more than two seconds.");
        }
    }

    static final class IncompleteSnapshot extends RuntimeException {
        IncompleteSnapshot(String message) {
            super(message);
        }
    }
}
