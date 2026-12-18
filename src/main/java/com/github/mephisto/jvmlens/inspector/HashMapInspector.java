package com.github.mephisto.jvmlens.inspector;

import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.Bucket;
import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.HashMapSnapshot;
import com.github.mephisto.jvmlens.inspector.Inspection.IncompleteSnapshot;
import com.sun.jdi.ArrayReference;
import com.sun.jdi.FloatValue;
import com.sun.jdi.IntegerValue;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.Value;

import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

public final class HashMapInspector implements CollectionInspector {
    @Override
    public boolean supports(String runtimeType) {
        return "java.util.HashMap".equals(runtimeType);
    }

    @Override
    public CollectionSnapshot inspect(ObjectReference collection, BooleanSupplier cancelled) {
        return read(collection, cancelled, false);
    }

    static CollectionSnapshot read(ObjectReference collection, BooleanSupplier cancelled, boolean elementsOnly) {
        Inspection inspection = new Inspection(cancelled);
        Map<String, Value> fields;
        try {
            fields = Inspection.read(collection, "size", "table", "threshold", "loadFactor", "modCount");
        } catch (IncompleteSnapshot e) {
            return new CollectionSnapshot.Unavailable(e.getMessage());
        }

        if (!(fields.get("size") instanceof IntegerValue size)
                || !(fields.get("threshold") instanceof IntegerValue threshold)
                || !(fields.get("loadFactor") instanceof FloatValue factor)
                || !(fields.get("modCount") instanceof IntegerValue changes)
                || (fields.get("table") != null && !(fields.get("table") instanceof ArrayReference))) {
            return new CollectionSnapshot.Unavailable("Unrecognized HashMap layout in this JVM.");
        }

        ArrayReference table = (ArrayReference) fields.get("table");
        int capacity = table == null ? 0 : table.length();
        List<Bucket> buckets;
        String warning = "";
        try {
            inspection.checkSize(size.value());
            buckets = new HashMapTableReader(inspection, elementsOnly).read(table, size.value());
            inspection.verifyUnchanged(collection, changes.value());
        } catch (IncompleteSnapshot e) {
            buckets = List.of();
            warning = e.getMessage();
        }

        return new HashMapSnapshot(size.value(), capacity, threshold.value(),
                Float.toString(factor.value()), changes.value(), buckets, warning);
    }
}
