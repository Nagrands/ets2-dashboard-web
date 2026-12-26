'use strict';

// Pack in reading order. Breaks are transient and never become saved pages.
Amber.pack = function (entries,width,height) {
    const cols = width >= 600 ? 8 : 4;
    const rows = Math.max(2,Math.floor((height+6)/54));
    const screens = [[]];
    let occupied = new Set();
    function place(w,h) {
        for (let y=0;y+h<=rows;y++) {
            for (let x=0;x+w<=cols;x++) {
                const cells = [];
                for (let dy=0;dy<h;dy++) for (let dx=0;dx<w;dx++) cells.push((y+dy)*cols+x+dx);
                if (cells.some(cell => occupied.has(cell))) continue;
                cells.forEach(cell => occupied.add(cell));
                return {x,y,w,h};
            }
        }
    }
    for (const [id,size] of entries) {
        let [w,h] = Amber.sizes[size];
        if (id==='route' && size==='M') w=cols;
        let slot = place(w,h);
        if (!slot) {
            occupied = new Set();
            screens.push([]);
            slot = place(w,h);
        }
        screens.at(-1).push({id,...slot});
    }
    return {cols,screens};
};
