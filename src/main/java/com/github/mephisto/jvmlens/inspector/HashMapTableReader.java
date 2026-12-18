package com.github.mephisto.jvmlens.inspector;

import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.Bucket;
import com.github.mephisto.jvmlens.inspector.CollectionSnapshot.Node;
import com.github.mephisto.jvmlens.inspector.Inspection.IncompleteSnapshot;
import com.sun.jdi.ArrayReference;
import com.sun.jdi.BooleanValue;
import com.sun.jdi.Field;
import com.sun.jdi.IntegerValue;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.ReferenceType;
import com.sun.jdi.Value;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.github.mephisto.jvmlens.inspector.Inspection.UNSTABLE;
import static com.github.mephisto.jvmlens.inspector.Inspection.id;

final class HashMapTableReader {
    private static final int MAX_CAPACITY = 65_536;
    private static final String TREE_NODE = "java.util.HashMap$TreeNode";
    private final Inspection inspection;
    private final boolean elementsOnly;
    private final Set<Long> visited = new HashSet<>();
    private final Map<ReferenceType, List<Field>> fieldsByType = new HashMap<>();

    HashMapTableReader(Inspection inspection, boolean elementsOnly) {
        this.inspection = inspection;
        this.elementsOnly = elementsOnly;
    }

    List<Bucket> read(@Nullable ArrayReference table, int size) {
        if (table == null) {
            if (size != 0) throw new IncompleteSnapshot(UNSTABLE);
            return List.of();
        }
        if (table.length() > MAX_CAPACITY) {
            throw new IncompleteSnapshot("Overview only. The diagram supports up to " + MAX_CAPACITY + " buckets.");
        }

        List<Bucket> buckets = new ArrayList<>();
        List<Value> heads = table.getValues();
        for (int index = 0; index < heads.size(); index++) {
            if (heads.get(index) instanceof ObjectReference head) {
                buckets.add(readBucket(index, head, size));
            }
        }
        if (visited.size() != size) {
            throw new IncompleteSnapshot(UNSTABLE);
        }
        return buckets;
    }

    private Bucket readBucket(int index, ObjectReference head, int size) {
        boolean tree = TREE_NODE.equals(head.referenceType().name());
        List<Field> fields = fieldsByType.computeIfAbsent(head.referenceType(), this::nodeFields);
        List<Node> nodes = new ArrayList<>();
        ObjectReference current = head;
        String root = null;

        while (current != null) {
            inspection.checkBudget();
            if (!visited.add(current.uniqueID()) || visited.size() > size) {
                throw new IncompleteSnapshot(UNSTABLE);
            }

            if (tree != TREE_NODE.equals(current.referenceType().name())) {
                throw new IncompleteSnapshot(UNSTABLE);
            }
            Map<String, Value> node = Inspection.read(current, fields);

            String id = id(current);
            String parent = id(node.get("parent"));
            if (tree && parent == null) {
                if (root != null) {
                    throw new IncompleteSnapshot(UNSTABLE);
                }
                root = id;
            }

            ObjectReference next = (ObjectReference) node.get("next");
            nodes.add(new Node(id, inspection.label(node.get("key")),
                    elementsOnly ? null : inspection.label(node.get("value")),
                    ((IntegerValue) node.get("hash")).value(), id(next), parent,
                    id(node.get("left")), id(node.get("right")),
                    tree ? ((BooleanValue) node.get("red")).value() : null));
            current = next;
        }

        if (tree) {
            validateTree(root, nodes);
        }

        return new Bucket(index, root, nodes);
    }

    private static void validateTree(@Nullable String root, List<Node> nodes) {
        Map<String, Node> byId = new HashMap<>();
        for (Node node : nodes) {
            byId.put(node.id(), node);
        }

        if (root == null) {
            throw new IncompleteSnapshot(UNSTABLE);
        }

        ArrayDeque<String> pending = new ArrayDeque<>();
        pending.add(root);
        while (!pending.isEmpty()) {
            Node node = byId.remove(pending.remove());
            if (node == null) {
                throw new IncompleteSnapshot(UNSTABLE);
            }
            for (String child : new String[]{node.left(), node.right()}) {
                if (child != null) {
                    Node target = byId.get(child);
                    if (target == null || !node.id().equals(target.parent())) {
                        throw new IncompleteSnapshot(UNSTABLE);
                    }
                    pending.add(child);
                }
            }
        }

        if (!byId.isEmpty()) {
            throw new IncompleteSnapshot(UNSTABLE);
        }
    }

    private List<Field> nodeFields(ReferenceType type) {
        List<String> names = new ArrayList<>(List.of("hash", "key", "next"));
        if (!elementsOnly) names.add("value");
        if (TREE_NODE.equals(type.name())) names.addAll(List.of("parent", "left", "right", "red"));
        return Inspection.fields(type, names.toArray(String[]::new));
    }
}
