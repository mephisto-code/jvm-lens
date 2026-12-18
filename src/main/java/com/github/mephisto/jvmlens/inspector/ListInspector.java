package com.github.mephisto.jvmlens.inspector;

import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.ArrayListSnapshot;
import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.Link;
import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.LinkedListSnapshot;
import com.github.mephisto.jvmlens.inspector.Inspection.IncompleteSnapshot;
import com.sun.jdi.ArrayReference;
import com.sun.jdi.Field;
import com.sun.jdi.IntegerValue;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.Value;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import static com.github.mephisto.jvmlens.inspector.Inspection.id;

public final class ListInspector implements CollectionInspector {
    @Override
    public boolean supports(String runtimeType) {
        return "java.util.ArrayList".equals(runtimeType) || "java.util.LinkedList".equals(runtimeType);
    }

    @Override
    public CollectionSnapshot inspect(ObjectReference collection, BooleanSupplier cancelled) {
        var type = collection.referenceType();
        boolean array = "java.util.ArrayList".equals(type.name());
        Inspection inspection = new Inspection(cancelled);
        Map<String, Value> fields;
        try {
            fields = array
                    ? Inspection.read(collection, "size", "modCount", "elementData")
                    : Inspection.read(collection, "size", "modCount", "first", "last");
        } catch (IncompleteSnapshot e) {
            return new CollectionSnapshot.Unavailable(e.getMessage());
        }

        int size = ((IntegerValue) fields.get("size")).value();
        int changes = ((IntegerValue) fields.get("modCount")).value();
        ArrayReference data = (ArrayReference) fields.get("elementData");
        int capacity = data == null ? 0 : data.length();
        try {
            inspection.checkSize(size);
            CollectionSnapshot result = array
                    ? readArray(inspection, data, size, changes)
                    : readLinks(inspection, fields, size, changes);
            inspection.verifyUnchanged(collection, changes);
            return result;
        } catch (IncompleteSnapshot e) {
            return array ? new ArrayListSnapshot(size, capacity, changes, List.of(), e.getMessage())
                    : new LinkedListSnapshot(size, changes, null, null, List.of(), e.getMessage());
        }
    }

    private static ArrayListSnapshot readArray(Inspection inspection, ArrayReference data, int size, int changes) {
        if (data == null || size > data.length()) throw new IncompleteSnapshot(Inspection.UNSTABLE);
        List<String> elements = new ArrayList<>(size);
        for (Value value : data.getValues(0, size)) {
            inspection.checkBudget();
            elements.add(inspection.label(value));
        }

        return new ArrayListSnapshot(size, data.length(), changes, elements, "");
    }

    private static LinkedListSnapshot readLinks(Inspection inspection, Map<String, Value> list, int size, int changes) {
        ObjectReference current = (ObjectReference) list.get("first");
        String previous = null;
        List<Link> links = new ArrayList<>(size);
        List<Field> fields = current == null ? List.of()
                : Inspection.fields(current.referenceType(), "prev", "item", "next");
        while (current != null) {
            inspection.checkBudget();
            if (links.size() >= size) {
                throw new IncompleteSnapshot(Inspection.UNSTABLE);
            }

            Map<String, Value> node = Inspection.read(current, fields);
            if (!Objects.equals(previous, id(node.get("prev")))) {
                throw new IncompleteSnapshot(Inspection.UNSTABLE);
            }

            String currentId = id(current);
            links.add(new Link(currentId, inspection.label(node.get("item")), previous, id(node.get("next"))));
            previous = currentId;
            current = (ObjectReference) node.get("next");
        }
        if (links.size() != size || !Objects.equals(previous, id(list.get("last")))) {
            throw new IncompleteSnapshot(Inspection.UNSTABLE);
        }

        return new LinkedListSnapshot(size, changes, id(list.get("first")), previous, links, "");
    }
}
