import java.util.HashMap;
import java.util.Map;

// Run with Java 25. At the breakpoint, open JVM Lens and use Step Over.
public class HashMapBucketsDemo {
    public static void main(String[] args) {
        Map<Integer, String> map = new HashMap<>(64);
        map.put(null, null);
        map.put(2, "two");
        map.put(66, "same bucket as two");
        map.put(35, "another page");

        // All eight keys have the same low six bits, so they share bucket 1.
        for (int i = 0; i < 8; i++) {
            map.put(1 + 64 * i, "item " + i);
        }

        map.put(513, "item 8"); // Breakpoint here. Step over to see the tree.
        map.put(193, "updated");
        map.remove(65);
        map.clear();
        System.out.println(map.size());
    }
}
