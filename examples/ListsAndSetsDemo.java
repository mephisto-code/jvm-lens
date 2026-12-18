import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

// Step over the insertions to compare a growing array with a linked chain.
public class ListsAndSetsDemo {
    public static void main(String[] args) {
        List<String> array = new ArrayList<>(6);
        List<String> linked = new LinkedList<>();
        Set<Integer> sorted = new TreeSet<>();
        for (String color : new String[]{"blue", "mint", null, "gold", "red", "lilac"}) {
            array.add(color);
            linked.add(color);
        }
        for (int n : new int[]{40, 20, 60, 10, 30, 50, 70, 80}) {
            sorted.add(n);
        }

        array.add(1, "teal"); // Breakpoint here. The backing array is full.
        linked.add(1, "teal");
        sorted.add(90);
        linked.removeFirst();
        array.remove(0);
        sorted.remove(40);
        System.out.println(array.size() + linked.size() + sorted.size());
    }
}
