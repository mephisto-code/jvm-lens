// Each user selection is local to the diagram. No JVM objects or methods are accessed here.
const showCollections = (() => {
    const byId = id => document.getElementById(id);
    const pageSize = 16;
    const explorer = byId('explorer');
    const choice = byId('map-choice');
    const occupied = byId('occupied');
    const diagram = byId('diagram');
    const info = byId('node-info');
    let collections = [];
    let isSet;
    let isTree;
    let selectedCollection;
    let selectedIndex;
    let selectedNode;
    let chainMode = false;
    let buckets = new Map();
    let nodes = new Map();
    let current;
    let capacity;
    let index;

    function element(tag, text, className) {
        const item = document.createElement(tag);
        if (text != null) item.textContent = text;
        if (className) item.className = className;
        return item;
    }

    function button(text, title, action) {
        const item = element('button', text);
        item.title = title;
        item.setAttribute('aria-label', title);
        item.onclick = action;
        return item;
    }

    function statistics(items) {
        const stats = element('section', null, 'map-stats');
        const fields = element('dl');
        for (const [name, value] of items) {
            const field = element('div');
            field.append(element('dt', name), element('dd', value));
            fields.append(field);
        }
        stats.append(fields);
        return stats;
    }

    const showList = createListView({byId, element, button, statistics, pageSize});

    function collectionType(variable) {
        return variable.runtimeType.slice('java.util.'.length);
    }

    function collectionId(variable) {
        return variable.name + variable.value;
    }

    function kind(bucket) {
        if (!bucket) return 'empty';
        if (bucket.root) return 'tree';
        return bucket.nodes.length > 1 ? 'chain' : 'single';
    }

    function selectCollection(variable) {
        const identity = collectionId(variable);
        if (selectedCollection !== identity) {
            selectedIndex = selectedNode = undefined;
            chainMode = false;
            selectedCollection = identity;
        }
        const type = collectionType(variable);
        const summary = byId('map-summary');
        byId('kind').textContent = type;
        summary.replaceChildren();
        const list = type.endsWith('List');
        byId('list-diagram').hidden = !list;
        byId('map-diagram').hidden = list;
        if (list) {
            showList(variable.collection, type, identity, summary);
        } else {
            showMap(variable.collection, type, summary);
        }
    }

    function showMap(snapshot, type, summary) {
        isSet = type.endsWith('Set');
        isTree = type.startsWith('Tree');
        summary.append(isTree
            ? statistics([['Size', snapshot.size], ['modCount', snapshot.modCount], ['Comparator', snapshot.comparator]])
            : hashMapDetails(snapshot));
        if (isSet) {
            summary.append(element('div', 'Elements are keys in the backing ' +
                (isTree ? 'TreeMap' : 'HashMap') + '.', 'note'));
        }
        byId('buckets').hidden = isTree;
        byId('map-diagram').hidden = !!snapshot.warning || !(isTree ? snapshot.root : snapshot.capacity);
        if (snapshot.warning) summary.append(element('div', snapshot.warning, 'note'));
        else if (isTree && !snapshot.root) summary.append(element('div', 'Empty tree · root = null', 'note'));
        if (byId('map-diagram').hidden) {
            diagram.replaceChildren();
            info.replaceChildren();
            return;
        }
        if (isTree) {
            current = snapshot;
            chainMode = false;
            displayNodes('Red-black tree');
        } else {
            showBuckets(snapshot);
        }
    }

    function showBuckets(snapshot) {
        capacity = snapshot.capacity;
        buckets = new Map(snapshot.buckets.map(bucket => [bucket.index, bucket]));
        const collisions = snapshot.size - buckets.size;
        const stats = byId('occupancy');
        stats.textContent = buckets.size + ' occupied · ' + collisions + (collisions === 1 ? ' collision' : ' collisions');
        stats.title = 'Collisions count entries beyond the first in each occupied bucket.';
        occupied.replaceChildren(new Option('Jump to bucket…', ''));
        let largest;
        for (const bucket of buckets.values()) {
            if (!largest || bucket.nodes.length > largest.nodes.length) largest = bucket;
            const label = '[' + bucket.index + '] ' + (bucket.root ? 'Tree' : bucket.nodes.length > 1 ? 'Chain' : 'Node');
            occupied.add(new Option(label + ' · ' + bucket.nodes.length, bucket.index));
        }
        occupied.disabled = !buckets.size;
        if (selectedIndex >= capacity) selectedIndex = undefined;
        displayBucket(selectedIndex ?? largest?.index ?? 0);
    }

    function chooseBucket(i) {
        selectedIndex = i;
        selectedNode = undefined;
        chainMode = false;
        displayBucket(i);
    }

    function displayBucket(i) {
        index = i;
        current = buckets.get(i);
        occupied.value = current ? String(i) : '';
        const start = Math.floor(i / pageSize) * pageSize;
        const end = Math.min(start + pageSize, capacity);
        byId('range').textContent = start + '–' + (end - 1);
        byId('previous').disabled = start === 0;
        byId('following').disabled = end === capacity;
        byId('previous').onclick = () => chooseBucket(start - pageSize);
        byId('following').onclick = () => chooseBucket(end);
        const slots = byId('slots');
        slots.classList.toggle('wide-index', end > 1000);
        slots.replaceChildren();
        for (let slot = start; slot < end; slot++) {
            const bucket = buckets.get(slot);
            const count = bucket?.nodes.length ?? 0;
            const cell = button(slot, 'Bucket ' + slot + ' · ' + kind(bucket) + ' · ' + count, () => {
                chooseBucket(slot);
                slots.querySelector('[aria-pressed="true"]').focus({preventScroll: true});
            });
            cell.className = kind(bucket);
            cell.setAttribute('aria-pressed', slot === i);
            slots.append(cell);
        }

        displayNodes('Bucket [' + i + ']');
    }

    function displayNodes(title) {
        nodes = new Map(current?.nodes.map(node => [node.id, node]));
        if (!nodes.has(selectedNode)) selectedNode = current?.root ?? current?.nodes[0].id;
        byId('bucket-title').textContent = title + ' · ' + nodes.size + (nodes.size === 1 ? ' node' : ' nodes');
        byId('modes').hidden = isTree || !current?.root;
        draw();
    }

    function draw() {
        diagram.replaceChildren();
        info.replaceChildren();
        if (!current) {
            diagram.append(element('div', 'table[' + index + '] = null', 'note'));
            return;
        }
        const tree = current.root && !chainMode;
        byId('tree-mode').setAttribute('aria-pressed', !!tree);
        byId('chain-mode').setAttribute('aria-pressed', !tree);
        const view = element('div', null, 'viewport');
        diagram.append(view);
        if (tree) drawTree(view);
        else drawChain(view);
        selectNode(selectedNode, false);
    }

    function nodeButton(node, text, className) {
        const label = isSet ? node.key : node.key + ' → ' + node.value;
        const item = button(text, isTree ? label : label + ' · hash ' + node.hash, () => selectNode(node.id));
        item.className = className;
        item.dataset.node = node.id;
        item.setAttribute('aria-pressed', false);
        return item;
    }

    function drawChain(view) {
        const list = element('div', null, 'chain-list');
        for (const node of current.nodes) {
            if (list.childElementCount) list.append(element('div', '↓ next', 'link'));
            const item = nodeButton(node, '', 'chain-node');
            item.append(element('span', node.key));
            if (!isSet) item.append(element('span', '→'), element('span', node.value));
            list.append(item);
        }
        list.append(element('div', '↓ next = null', 'link'));
        view.append(list);
        // Keep a selection from the tree visible without scrolling the whole tool window.
        const selected = list.querySelector('[data-node="' + selectedNode + '"]');
        const offset = selected.getBoundingClientRect().bottom - view.getBoundingClientRect().bottom;
        if (offset > 0) view.scrollTop = offset + 12;
    }

    function drawTree(view) {
        // In-order placement keeps each left/right child on the correct side, even with one child.
        const points = new Map();
        let depth = 0;
        function place(id, level) {
            if (!id) return;
            const node = nodes.get(id);
            place(node.left, level + 1);
            points.set(id, {x: 34 + points.size * 31, y: 28 + level * 58});
            depth = Math.max(depth, level);
            place(node.right, level + 1);
        }
        place(current.root, 0);
        const width = 68 + (points.size - 1) * 31;
        const height = 56 + depth * 58;
        const canvas = element('div', null, 'tree-canvas');
        canvas.style.width = width + 'px';
        canvas.style.height = height + 'px';
        const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
        svg.setAttribute('aria-hidden', 'true');
        canvas.append(svg);
        for (const [id, point] of points) {
            const node = nodes.get(id);
            if (node.parent) {
                const parent = points.get(node.parent);
                const line = document.createElementNS(svg.namespaceURI, 'path');
                line.setAttribute('d', 'M' + parent.x + ' ' + (parent.y + 14) +
                    ' L' + point.x + ' ' + (point.y - 14));
                svg.append(line);
            }
            const item = nodeButton(node, node.key, 'tree-node ' + (node.red ? 'red' : 'black'));
            item.style.left = point.x + 'px';
            item.style.top = point.y + 'px';
            canvas.append(item);
        }
        view.append(canvas);
        let scale = 1;
        const maxHeight = parseFloat(getComputedStyle(view).maxHeight);
        const fitScale = () => Math.min(1, view.clientWidth / width, maxHeight / height);
        function zoom(next) {
            scale = Math.max(Math.min(.35, fitScale()), Math.min(2, next));
            canvas.style.zoom = scale;
            view.scrollLeft = points.get(selectedNode).x * scale - view.clientWidth / 2;
            view.scrollTop = points.get(selectedNode).y * scale - view.clientHeight / 2;
        }
        const fit = () => zoom(fitScale());
        const controls = element('div', null, 'controls zoom');
        controls.append(button('−', 'Zoom out', () => zoom(scale / 1.2)),
            button('Fit', 'Fit tree', fit), button('+', 'Zoom in', () => zoom(scale * 1.2)),
            button('Root', 'Show root', () => selectNode(current.root)));
        diagram.append(controls);
        zoom(Math.max(.8, Math.min(1, view.clientWidth / width)));
    }

    function selectNode(id, reveal = true) {
        selectedNode = id;
        diagram.querySelector('[data-node][aria-pressed="true"]')?.setAttribute('aria-pressed', false);
        const selected = diagram.querySelector('[data-node="' + id + '"]');
        selected.setAttribute('aria-pressed', true);
        if (reveal) selected.scrollIntoView({block: 'nearest', inline: 'nearest'});
        const node = nodes.get(id);
        const heading = element('div', null, 'identity');
        heading.append(element('span', (isTree ? 'Entry' : current.root ? 'TreeNode' : 'Node') + ' @' + id));
        const flags = [];
        if (!isTree && id === current.nodes[0].id) flags.push('Head');
        if (id === current.root) flags.push('Root');
        if (current.root) flags.push(node.red ? 'Red' : 'Black');
        heading.append(element('span', flags.join(' · '), node.red ? 'red' : ''));
        const fields = element('dl');
        const add = (name, text, target) => {
            const row = element('div');
            const value = element('dd');
            if (target) value.append(button(text, 'Follow ' + name + ' to ' + text, () => selectNode(target)));
            else value.textContent = text;
            row.append(element('dt', name), value);
            fields.append(row);
        };
        add(isSet ? 'element' : 'key', node.key);
        if (!isSet) add('value', node.value);
        if (!isTree) add('hash', node.hash + '  ·  0x' + (node.hash >>> 0).toString(16).padStart(8, '0'));
        const links = isTree ? [] : ['next'];
        if (current.root) links.push('parent', 'left', 'right');
        for (const link of links) {
            const target = nodes.get(node[link]);
            add(link, target ? target.key + '  @' + target.id : 'null', target?.id);
        }
        info.replaceChildren(heading, fields);
    }

    choice.onchange = () => selectCollection(collections[choice.selectedIndex]);
    occupied.onchange = () => { if (occupied.value !== '') chooseBucket(Number(occupied.value)); };
    byId('tree-mode').onclick = () => { chainMode = false; draw(); };
    byId('chain-mode').onclick = () => { chainMode = true; draw(); };

    return variables => {
        collections = variables.filter(v => v.collection && !v.collection.message);
        explorer.hidden = !collections.length;
        if (!collections.length) {
            buckets.clear();
            nodes.clear();
            current = undefined;
            for (const id of ['list-diagram', 'map-summary', 'occupied', 'slots', 'diagram', 'node-info', 'map-choice']) {
                byId(id).replaceChildren();
            }
            return;
        }
        choice.replaceChildren(...collections.map(v =>
            new Option(v.name + ' · ' + collectionType(v) + ' ' + v.value, v.name)));
        choice.selectedIndex = Math.max(0, collections.findIndex(v => collectionId(v) === selectedCollection));
        selectCollection(collections[choice.selectedIndex]);
    };
})();
