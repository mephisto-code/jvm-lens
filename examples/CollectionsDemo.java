import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

// Debug with Java 25 and select a variable in View > Tool Windows > JVM Lens.
public class CollectionsDemo {
    public static void main(String[] args) {
        Map<Integer, String> map = new HashMap<>(64);
        Set<Integer> set = new HashSet<>(64);
        Map<Integer, String> tree = new TreeMap<>();
        for (int i = 0; i < 8; i++) {
            int key = 1 + 64 * i;
            map.put(key, "item " + i);
            set.add(key);
            tree.put((i + 1) * 10, "item " + i);
        }
        set.add(null);
        set.add(65); // Duplicate, so size stays the same.

        map.put(513, "item 8"); // Breakpoint here. Step over each insertion.
        set.add(513);
        tree.put(90, "item 8");
        tree.remove(40);
        tree.clear();
        System.out.println(map.size() + set.size() + tree.size());
    }
}
