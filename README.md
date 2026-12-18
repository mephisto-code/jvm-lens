# JVM Lens

**See how Java collections change as you step through code in IntelliJ IDEA.**
Pause at a breakpoint, select a local variable, and follow the references stored in the JVM. One step can turn a chain of collisions into a red-black tree or grow the array behind a list.

[Examples](examples/) · [Changelog](CHANGELOG.md) · [MIT license](LICENSE)

<p align="center">
  <img src="docs/images/map.png" width="31%" alt="HashMap with nine keys in one red-black tree bin">
  <img src="docs/images/array.png" width="31%" alt="ArrayList with a null element and two free slots">
  <img src="docs/images/linked.png" width="31%" alt="LinkedList nodes with previous and next references">
</p>

## What you can inspect

| Runtime class | Inside the collection |
| --- | --- |
| [`HashMap`](docs/images/map.png) | Bucket indices, size, capacity, load factor, threshold, stored hashes, collision chains and tree bins. Switch between **Tree** and **next** for the same bin. |
| [`HashSet`](docs/images/set.png) | The backing hash table, including `null`, duplicate insertion effects and collisions. Only elements are shown. |
| [`TreeMap`](docs/images/tree.png) | The root, red and black entries, keys, values, comparator and links to parents and children. |
| [`TreeSet`](docs/images/sorted.png) | The backing red-black tree and its elements. Select an element to follow its links. |
| [`ArrayList`](docs/images/array.png) | The `elementData` array, logical size, capacity and free space. A stored `null` occupies a slot. |
| [`LinkedList`](docs/images/linked.png) | The actual nodes and their object IDs. Jump to `first` or `last`, then follow `prev` and `next`. |

## Install

JVM Lens 0.1.0 targets **desktop IntelliJ IDEA 2026.2** with the bundled Java and JCEF plugins and JetBrains Runtime. The tested IDE build is `IU-262.12573.58`. The examples use Java 25.

1. Get `jvm-lens-0.1.0.zip` from the GitHub release assets when available, or [build it locally](#build). If you download the Actions artifact, unpack the outer artifact once.
2. In **Settings → Plugins**, open the gear menu and choose **Install Plugin from Disk**. Select the intact plugin ZIP. Restart if prompted.
3. Open **View → Tool Windows → JVM Lens**. Start a Java debug session and pause in a frame with local variables.

## Try it in one minute

Copy [CollectionsDemo.java](examples/CollectionsDemo.java) into a Java project's source folder. Set a breakpoint on `map.put(513, "item 8");` and start **Debug**.

1. Select `map`. Eight keys share bucket `[1]` because their low six bits match and the table has 64 slots.
2. **Step Over** (F8 in the default keymap). On OpenJDK 25 the ninth insertion makes a tree with root `193`. Select **next** to see that the linked order still exists.
3. Select `set`. Step over `set.add(513)` to see the same transition. Bucket `[0]` holds the null element.
4. Select `tree` and step through insertion, removal and `clear()`. Click a node to see its fields and follow a link.

For lists, debug [ListsAndSetsDemo.java](examples/ListsAndSetsDemo.java) at `array.add(1, "teal");`. The next step grows the array from 6 to 9 slots. Select `linked` to compare insertion in a doubly linked list, then select `sorted` to follow a `TreeSet` update.

## How it works

The [debugger integration](src/main/java/com/github/mephisto/jvmlens/debugger/) tracks the selected session and Java frame. The [inspectors](src/main/java/com/github/mephisto/jvmlens/inspector/) read fields through JDI on the debugger manager thread. They copy the data into immutable snapshots. A [local JCEF page](src/main/resources/web/) draws the links and colors from those snapshots. Clicking a node only navigates the current snapshot.

- The inspector does not call application getters, `hashCode`, `equals` or `toString`. It previews strings and boxed primitives. Other objects appear as `Type@ID`.
- The UI loads from the plugin JAR. JVM Lens keeps snapshots in memory and does not send debugger data to an external service. Check screenshots for private values before sharing.
- Collision count means the number of entries beyond the first in each occupied bucket. It describes the current table, not the history of insertions.

## Limits and troubleshooting

- Select a **Java stack frame** with visible local variables or arguments. For missing debug metadata, recompile with `javac -g`. A variable declared as `Map`, `Set` or `List` works when its actual class matches the table above.
- This version reads standard OpenJDK layouts. Subclasses, wrappers, range views, watches and fields of `this` are outside its scope.
- Pause all threads after a collection operation for a consistent snapshot. A step can cover several rotations. Intermediate or changing structures may produce a warning.
- Diagrams support up to 512 entries and hash tables up to 65,536 buckets. The reader checks a two-second budget between JDI requests per collection. It cannot interrupt an in-flight request. A warning replaces the diagram if a limit is reached.

## Build

Use a JDK 25 installation and the included Gradle wrapper. The first build downloads IntelliJ IDEA and build dependencies. On Windows use `gradlew.bat`.

```bash
./gradlew verifyPluginProjectConfiguration buildPlugin verifyPluginStructure
./gradlew verifyPlugin
./gradlew runIde
```

The installer is `build/distributions/jvm-lens-0.1.0.zip`. `verifyPlugin` checks the configured IDE build. `runIde` starts a sandbox IDE for manual testing.

[Release checklist](docs/RELEASING.md) · [MIT © 2026 JVM Lens contributors](LICENSE)
