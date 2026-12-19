import fs from 'node:fs';

// Diagnostic chords only. Never infer a junction from a crossing on screen.
export function preview(roads, companies, coords, route) {
    let left = Infinity, top = Infinity, right = -Infinity, bottom = -Infinity;
    function point(id) {
        const [x,y] = coords(id);
        left = Math.min(left,x);
        right = Math.max(right,x);
        top = Math.min(top,y);
        bottom = Math.max(bottom,y);
        return Math.round(x) + ',' + Math.round(y);
    }
    const lines = roads.filter(r => !r[2] && !r[3]);
    if (!lines.length) return;
    const d = lines.map(([a,b]) => 'M' + point(a) + 'L' + point(b)).join('');
    const unit = Math.max(1, (right-left)/1800, (bottom-top)/1200);
    const markers = companies.filter(c => Number.isFinite(c[3]) && Number.isFinite(c[4]))
        .map(c => '<circle cx="' + c[3] + '" cy="' + c[4] + '" r="' + 2.5*unit + '"/>').join('');
    const trace = route?.path.map(e=>'M'+point(e.a)+'L'+point(e.b)).join('') || '';
    const highlight = '<path stroke="#35ff94" stroke-width="'+4*unit+'" fill="none" d="'+trace+'"/>';
    const box = [left-5*unit, top-5*unit, right-left+10*unit, bottom-top+10*unit];
    fs.writeFileSync('overview.local.svg', '<svg xmlns="http://www.w3.org/2000/svg" viewBox="' +
        box.join(' ') + '" style="background:#102131"><path stroke="#baddfa" stroke-width="' +
        unit + '" fill="none" d="' + d + '"/><g fill="#ffb747">' + markers + '</g>' + highlight + '</svg>');
}
