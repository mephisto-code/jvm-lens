function createListView({byId, element, button, statistics, pageSize}) {
    // Only identifiers and indices persist between debugger steps.
    let listIdentity;
    let listPosition = 0;
    let linkId;

    function showList(snapshot, type, identity, summary) {
        const panel = byId('list-diagram');
        const fields = [['Size', snapshot.size]];
        if (type === 'ArrayList') {
            fields.push(['Capacity', snapshot.capacity], ['Free', snapshot.capacity - snapshot.size]);
        }
        fields.push(['modCount', snapshot.modCount]);
        summary.append(statistics(fields));
        panel.replaceChildren();
        if (identity !== listIdentity) {
            listPosition = 0;
            linkId = undefined;
            listIdentity = identity;
        }
        if (snapshot.warning) {
            panel.append(element('div', snapshot.warning, 'note'));
        } else if (type === 'ArrayList') {
            drawArray(panel, snapshot);
        } else {
            drawLinks(panel, snapshot);
        }
    }

    function drawArray(panel, {capacity, size, elements}) {
        if (!capacity) {
            panel.append(element('div', 'Empty array · elementData.length = 0', 'note'));
            return;
        }
        const toolbar = element('div', null, 'map-toolbar');
        const controls = element('div', null, 'controls');
        const range = element('span');
        const grid = element('div', null, 'array-grid');
        const details = element('div', null, 'list-detail');
        const prev = button('‹', 'Previous slots', () => select(start - pageSize));
        const next = button('›', 'Next slots', () => select(start + pageSize));
        const first = button('0', 'First slot', () => select(0));
        const end = button('End', 'Last slot in elementData', () => select(capacity - 1));
        let start;
        controls.append(first, prev, range, next, end);
        toolbar.append(element('b', 'elementData'), controls);
        panel.append(toolbar, grid, details);

        function select(index) {
            listPosition = index;
            start = Math.floor(index / pageSize) * pageSize;
            const limit = Math.min(capacity, start + pageSize);
            range.textContent = start + '–' + (limit - 1);
            first.disabled = index === 0;
            prev.disabled = start === 0;
            next.disabled = limit === capacity;
            end.disabled = index === capacity - 1;
            grid.replaceChildren();
            grid.classList.toggle('long-index', limit > 10000);
            for (let i = start; i < limit; i++) {
                const used = i < size;
                const text = used ? elements[i] : 'free';
                const cell = button('', 'elementData[' + i + '] · ' + text, () => {
                    select(i);
                    grid.querySelector('[aria-pressed="true"]').focus({preventScroll: true});
                });
                cell.className = used ? 'used' : 'spare';
                cell.setAttribute('aria-pressed', i === index);
                cell.append(element('small', '[' + i + ']'), element('span', text));
                grid.append(cell);
            }
            details.replaceChildren(element('b', 'elementData[' + index + ']'),
                element('code', index < size ? elements[index] : 'Free slot · outside size'));
        }
        select(Math.min(listPosition, capacity - 1));
    }

    function drawLinks(panel, {first, last, nodes}) {
        if (!nodes.length) {
            panel.append(element('div', 'Empty list · first = last = null', 'note'));
            return;
        }
        const positions = new Map(nodes.map((node, i) => [node.id, i]));
        const toolbar = element('div', null, 'map-toolbar');
        const controls = element('div', null, 'controls');
        const chain = element('div', null, 'linked-chain');
        const details = element('div', null, 'list-detail');
        const heading = element('b');
        controls.append(button('first', 'Go to first node', () => select(first)),
            button('last', 'Go to last node', () => select(last)));
        toolbar.append(heading, controls);
        panel.append(toolbar, chain, details);
        const buttons = nodes.map((node, i) => {
            const item = button('', 'Node @' + node.id + ' · ' + node.item, () => select(node.id));
            item.setAttribute('aria-pressed', false);
            item.append(element('small', '[' + i + ']'), element('span', node.item),
                element('small', '@' + node.id));
            if (i) chain.append(element('div', '↑ prev     next ↓', 'directions'));
            chain.append(item);
            return item;
        });

        let previousButton;
        function select(id) {
            // Keep the same node selected if a nearby insertion changes its index.
            linkId = id;
            listPosition = positions.get(id);
            const node = nodes[listPosition];
            heading.textContent = 'Node [' + listPosition + ']';
            previousButton?.setAttribute('aria-pressed', false);
            const selected = buttons[listPosition];
            selected.setAttribute('aria-pressed', true);
            previousButton = selected;
            const top = selected.getBoundingClientRect().top - chain.getBoundingClientRect().top;
            if (top < 0 || top + selected.offsetHeight > chain.clientHeight) {
                chain.scrollTop += top - (chain.clientHeight - selected.offsetHeight) / 2;
            }
            const flags = [id === first && 'first', id === last && 'last'].filter(Boolean);
            details.replaceChildren(element('b', ['Node @' + id, ...flags].join(' · ')), element('code', node.item));
            const links = element('div', null, 'controls');
            for (const field of ['prev', 'next']) {
                const target = node[field];
                const name = field + (target ? ' @' + target : ' = null');
                const link = button(name, name, () => select(target));
                link.disabled = !target;
                links.append(link);
            }
            details.append(links);
        }
        select(positions.has(linkId) ? linkId : nodes[Math.min(listPosition, nodes.length - 1)].id);
    }

    return showList;
}
