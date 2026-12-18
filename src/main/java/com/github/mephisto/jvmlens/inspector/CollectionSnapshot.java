package com.github.mephisto.jvmlens.inspector;

import org.jetbrains.annotations.Nullable;

import java.util.List;

public sealed interface CollectionSnapshot {
    record HashMapSnapshot(int size, int capacity, int threshold, String loadFactor, int modCount,
                           List<Bucket> buckets, String warning) implements CollectionSnapshot {
        public HashMapSnapshot {
            buckets = List.copyOf(buckets);
        }
    }

    record TreeMapSnapshot(int size, int modCount, String comparator, @Nullable String root,
                           List<Node> nodes, String warning) implements CollectionSnapshot {
        public TreeMapSnapshot {
            nodes = List.copyOf(nodes);
        }
    }

    record ArrayListSnapshot(int size, int capacity, int modCount, List<String> elements,
                             String warning) implements CollectionSnapshot {
        public ArrayListSnapshot {
            elements = List.copyOf(elements);
        }
    }

    record LinkedListSnapshot(int size, int modCount, @Nullable String first, @Nullable String last,
                              List<Link> nodes, String warning) implements CollectionSnapshot {
        public LinkedListSnapshot {
            nodes = List.copyOf(nodes);
        }
    }

    record Link(String id, String item, @Nullable String prev, @Nullable String next) {}

    record Bucket(int index, @Nullable String root, List<Node> nodes) {
        public Bucket {
            nodes = List.copyOf(nodes);
        }
    }

    record Node(String id, String key, @Nullable String value, @Nullable Integer hash, @Nullable String next,
                @Nullable String parent, @Nullable String left, @Nullable String right,
                @Nullable Boolean red) {}

    record Unavailable(String message) implements CollectionSnapshot {}
}
