package com.github.mephisto.jvmlens.inspector;

import com.sun.jdi.Field;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.ReferenceType;
import com.sun.jdi.StringReference;
import com.sun.jdi.Value;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

public final class ValuePreview {
    private static final Set<String> BOXED = Set.of("java.lang.Integer", "java.lang.Long", "java.lang.Short",
            "java.lang.Byte", "java.lang.Boolean", "java.lang.Character", "java.lang.Double", "java.lang.Float");

    private ValuePreview() {}

    public static String local(@Nullable Value value) {
        return switch (value) {
            case null -> "null";
            case StringReference string -> truncate(string.value(), 120);
            case ObjectReference object -> "@" + object.uniqueID();
            default -> value.toString();
        };
    }

    static String element(ObjectReference ref) {
        if (ref instanceof StringReference string) {
            return "\"" + truncate(string.value(), 80) + "\"";
        }
        ReferenceType type = ref.referenceType();
        String name = type.name();
        if (BOXED.contains(name)) {
            Field field = type.fieldByName("value");
            if (field != null) {
                return ref.getValue(field).toString();
            }
        }
        return name.substring(name.lastIndexOf('.') + 1) + "@" + ref.uniqueID();
    }

    private static String truncate(String text, int limit) {
        if (text.length() <= limit) return text;
        int end = Character.isHighSurrogate(text.charAt(limit - 1)) ? limit - 1 : limit;
        return text.substring(0, end) + "…";
    }
}
