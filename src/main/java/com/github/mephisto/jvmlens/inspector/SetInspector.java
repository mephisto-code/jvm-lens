package com.github.mephisto.jvmlens.inspector;

import com.sun.jdi.Field;
import com.sun.jdi.ObjectReference;

import java.util.function.BooleanSupplier;

public final class SetInspector implements CollectionInspector {
    @Override
    public boolean supports(String runtimeType) {
        return "java.util.HashSet".equals(runtimeType) || "java.util.TreeSet".equals(runtimeType);
    }

    @Override
    public CollectionSnapshot inspect(ObjectReference collection, BooleanSupplier cancelled) {
        boolean sorted = "java.util.TreeSet".equals(collection.referenceType().name());
        Field field = collection.referenceType().fieldByName(sorted ? "m" : "map");
        String expected = sorted ? "java.util.TreeMap" : "java.util.HashMap";
        if (field == null || !(collection.getValue(field) instanceof ObjectReference map)
                || !expected.equals(map.referenceType().name())) {
            return new CollectionSnapshot.Unavailable("Unsupported backing map for this set.");
        }

        return sorted ? TreeMapInspector.read(map, cancelled, true)
                : HashMapInspector.read(map, cancelled, true);
    }
}
