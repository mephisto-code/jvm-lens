package com.github.mephisto.jvmlens.inspector;

import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.Node;
import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.TreeMapSnapshot;
import com.github.mephisto.jvmlens.inspector.Inspection.IncompleteSnapshot;
import com.sun.jdi.BooleanValue;
import com.sun.jdi.Field;
import com.sun.jdi.IntegerValue;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.Value;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;

import static com.github.mephisto.jvmlens.inspector.Inspection.id;

public final class TreeMapInspector implements CollectionInspector {
    @Override
    public boolean supports(String runtimeType) {
        return "java.util.TreeMap".equals(runtimeType);
    }

    @Override
    public CollectionSnapshot inspect(ObjectReference collection, BooleanSupplier cancelled) {
        return read(collection, cancelled, false);
    }

    static CollectionSnapshot read(ObjectReference collection, BooleanSupplier cancelled, boolean elementsOnly) {
        Inspection inspection = new Inspection(cancelled);
        Map<String, Value> map;
        try {
            map = Inspection.read(collection, "size", "root", "comparator", "modCount");
        } catch (IncompleteSnapshot e) {
            return new CollectionSnapshot.Unavailable(e.getMessage());
        }

        int size = ((IntegerValue) map.get("size")).value();
        int changes = ((IntegerValue) map.get("modCount")).value();
        ObjectReference root = (ObjectReference) map.get("root");
        String comparator = map.get("comparator") == null ? "Natural order" : "Unavailable";

        try {
            if (map.get("comparator") != null) comparator = inspection.label(map.get("comparator"));
            inspection.checkSize(size);
            List<Node> nodes = entries(root, size, inspection, elementsOnly);
            inspection.verifyUnchanged(collection, changes);
            return new TreeMapSnapshot(size, changes, comparator, id(root), nodes, "");
        } catch (IncompleteSnapshot e) {
            return new TreeMapSnapshot(size, changes, comparator, null, List.of(), e.getMessage());
        }
    }
    private static List<Node> entries(@Nullable ObjectReference root, int size, Inspection inspection,
                                      boolean elementsOnly) {
        if (root == null && size == 0) return List.of();
        if (root == null || size <= 0) throw new IncompleteSnapshot(Inspection.UNSTABLE);

        List<Field> fields = elementsOnly
                ? Inspection.fields(root.referenceType(), "key", "color", "parent", "left", "right")
                : Inspection.fields(root.referenceType(), "key", "value", "color", "parent", "left", "right");
        List<Node> nodes = new ArrayList<>(size);
        Set<Long> visited = new HashSet<>();
        ArrayDeque<Pending> pending = new ArrayDeque<>();
        pending.add(new Pending(root, null));
        while (!pending.isEmpty()) {
            inspection.checkBudget();
            Pending item = pending.remove();
            ObjectReference entry = item.entry();
            if (!visited.add(entry.uniqueID()) || visited.size() > size) {
                throw new IncompleteSnapshot(Inspection.UNSTABLE);
            }

            Map<String, Value> values = Inspection.read(entry, fields);
            if (!Objects.equals(id(values.get("parent")), item.parent())) {
                throw new IncompleteSnapshot(Inspection.UNSTABLE);
            }

            ObjectReference left = (ObjectReference) values.get("left");
            ObjectReference right = (ObjectReference) values.get("right");
            boolean red = !((BooleanValue) values.get("color")).value();
            String entryId = id(entry);
            nodes.add(new Node(entryId, inspection.label(values.get("key")),
                    elementsOnly ? null : inspection.label(values.get("value")),
                    null, null, item.parent(), id(left), id(right), red));
            if (left != null) pending.add(new Pending(left, entryId));
            if (right != null) pending.add(new Pending(right, entryId));
        }

        if (nodes.size() != size) throw new IncompleteSnapshot(Inspection.UNSTABLE);
        return nodes;
    }

    private record Pending(ObjectReference entry, @Nullable String parent) {}
}
