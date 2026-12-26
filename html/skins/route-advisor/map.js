export function mapView(canvas, select) {
    const ctx = canvas.getContext('2d');
    let width, height, zoom = .015, cx = 0, cy = 0, angle = 0, tilt = false;
    let network, line = [], stops = [], matched, truck, day = false, following = false;
    let drag, frame, fitted = false;
    const tiles = new Map(), tile = 2000;
    function project([x,y,z=0]) {
        const dx = (x-cx)*zoom, dy = (y-cy)*zoom;
        const u = dx*Math.cos(angle)-dy*Math.sin(angle);
        const v = dx*Math.sin(angle)+dy*Math.cos(angle);
        const k = tilt ? 1/Math.max(.18,1-v/(height*1.35)) : 1;
        const elevation = following && truck ? z-truck[2] : 0;
        return [width/2+u*k,height*(following ? .64 : .5)+
            (tilt ? v*.72-elevation*zoom*.65 : v)*k];
    }
    function draw() {
        frame = null;
        ctx.clearRect(0,0,width,height);
        if (!network) return;
        const radius = Math.max(width,height)*(tilt?4:1.2)/zoom;
        const visible = [];
        for (const {x,y,items} of tiles.values()) {
            if (Math.abs(cx-x)>radius+tile || Math.abs(cy-y)>radius+tile) continue;
            for (const [a,b] of items) {
                const p=project(a), q=project(b);
                if (Math.max(p[0],q[0])<0 || Math.min(p[0],q[0])>width ||
                    Math.max(p[1],q[1])<0 || Math.min(p[1],q[1])>height) continue;
                visible.push([p,q,a[2]+b[2]]);
            }
        }
        ctx.lineCap='round';
        ctx.lineJoin='round';
        function stroke(parts,color,size) {
            ctx.beginPath();
            for (const [a,b] of parts) { ctx.moveTo(...a); ctx.lineTo(...b); }
            ctx.strokeStyle=color;
            ctx.lineWidth=size;
            ctx.stroke();
        }
        const size=Math.max(1.2,Math.min(18,zoom*14));
        const border=day?'#b4cbd2':'#07131d', road=day?'#fff':'#435e74';
        // A shared outline prevents transverse seams between adjacent links.
        stroke(visible,border,size+2);
        stroke(visible,road,size);
        if (tilt && zoom>.35) {
            // Restore the sides of elevated crossings without outlining end caps.
            visible.sort((a,b)=>a[2]-b[2]);
            for (const [a,b] of visible) {
                const length=Math.hypot(b[0]-a[0],b[1]-a[1]);
                if (length<2*size) continue;
                const f=size/length;
                const p=[a[0]+f*(b[0]-a[0]),a[1]+f*(b[1]-a[1])];
                const q=[b[0]-f*(b[0]-a[0]),b[1]-f*(b[1]-a[1])];
                ctx.lineCap='butt';
                stroke([[p,q]],border,size+2);
                ctx.lineCap='round';
                stroke([[a,b]],road,size);
            }
        }
        const route = [];
        for (let i=matched?.index ?? 0; i<line.length; i++) {
            const points=line[i], active=i===matched?.index;
            const start=active ? matched.part??0 : 0;
            let a=project(active ? matched.position : points[0]);
            for (let k=start+1;k<points.length;k++) {
                const b=project(points[k]);
                route.push([a,b]);
                a=b;
            }
        }
        stroke(route,day?'#f8ffff':'#0a1c30',Math.max(9,size+4));
        stroke(route,day?'#196cef':'#38bcff',Math.max(5,size));
        const occupied=[];
        ctx.font='650 14px system-ui';
        ctx.textAlign='center';
        ctx.lineWidth=4;
        for (const [name,point] of network.labels) {
            const [x,y]=project(point);
            if (x<40 || x>width-40 || y<32 || y>height ||
                occupied.some(([a,b])=>Math.abs(a-x)<115 && Math.abs(b-y)<38)) continue;
            occupied.push([x,y]);
            ctx.strokeStyle=day?'#fff':'#0c1a28';
            ctx.fillStyle=day?'#173458':'#e2edfa';
            ctx.strokeText(name,x,y-14);
            ctx.fillText(name,x,y-14);
        }
        function dot(point,color,r) {
            const [x,y]=project(point);
            ctx.fillStyle=color;
            ctx.strokeStyle='#fff';
            ctx.lineWidth=2;
            ctx.beginPath(); ctx.arc(x,y,r,0,Math.PI*2); ctx.fill(); ctx.stroke();
        }
        if (line.length && !truck) dot(line[0][0],day?'#007764':'#21c7ad',7);
        if (zoom>.15) for (const d of network.depots) dot(network.nodes.get(d.ids[0]),'#d58a26',4);
        stops.forEach((s,i)=>dot(s,i===stops.length-1?'#ff6655':'#16ab96',8));
        if (truck) {
            ctx.save();
            ctx.translate(...project(truck));
            ctx.rotate(angle-truck[3]*Math.PI*2);
            ctx.beginPath(); ctx.moveTo(0,-18); ctx.lineTo(13,13); ctx.lineTo(0,8);
            ctx.lineTo(-13,13); ctx.closePath();
            ctx.fillStyle='#007aff'; ctx.fill(); ctx.strokeStyle='white'; ctx.lineWidth=3; ctx.stroke();
            ctx.restore();
        }
    }
    function paint() { frame ??= requestAnimationFrame(draw); }
    function resize() {
        width=canvas.clientWidth; height=canvas.clientHeight;
        const ratio=Math.min(2,window.devicePixelRatio || 1);
        canvas.width=width*ratio; canvas.height=height*ratio;
        ctx.setTransform(ratio,0,0,ratio,0,0);
        if (fitted) fit(); else paint();
    }
    new ResizeObserver(resize).observe(canvas);
    resize();
    function fit() {
        if (!network) return;
        following=false; fitted=true; angle=0;
        const points=line.length ? line.flat() : [...network.vertices].map(id=>network.nodes.get(id));
        let x=Infinity,y=Infinity,r=-Infinity,b=-Infinity;
        for (const [a,c] of points) { x=Math.min(x,a); y=Math.min(y,c); r=Math.max(r,a); b=Math.max(b,c); }
        cx=(x+r)/2; cy=(y+b)/2;
        zoom=Math.min(2,Math.max(120,width-165)/(r-x+1),Math.max(70,height-195)/(b-y+1))*(tilt ? .72 : 1);
        paint();
    }
    function scale(f) { fitted=false; zoom=Math.min(5,Math.max(.002,zoom*f)); paint(); }
    canvas.onwheel=e=>{e.preventDefault(); scale(e.deltaY>0 ? .8 : 1.25);};
    canvas.onpointerdown=e=>{
        if (!network) return;
        canvas.setPointerCapture(e.pointerId);
        drag=[e.clientX,e.clientY,cx,cy];
    };
    canvas.onpointermove=e=>{
        if (!drag) return;
        const dx=e.clientX-drag[0],dy=e.clientY-drag[1];
        if (Math.hypot(dx,dy)<6) return;
        drag[4]=true; following=false; fitted=false;
        cx=drag[2]-(dx*Math.cos(angle)+dy*Math.sin(angle))/zoom;
        cy=drag[3]-(dy*Math.cos(angle)-dx*Math.sin(angle))/zoom;
        paint();
    };
    canvas.onpointercancel=()=>{drag=null;};
    canvas.onpointerup=e=>{
        const click=drag && !drag[4]; drag=null;
        if (!click) return;
        let found, best=36;
        for (const id of network.vertices) {
            const [x,y]=project(network.nodes.get(id));
            const dist=Math.hypot(x-e.offsetX,y-e.offsetY);
            if (dist<best) { best=dist;found=id; }
        }
        select(found);
    };
    function track() {
        if (!truck) return;
        cx=truck[0]; cy=truck[1];
        angle=tilt?truck[3]*Math.PI*2:0;
        paint();
    }
    return {
        load(data) {
            network=data; tiles.clear(); line=[]; stops=[];
            const seen=new Set();
            for (const e of data.edges) {
                const key=e.a<e.b?e.a+':'+e.b:e.b+':'+e.a;
                if (!e.points && seen.has(key)) continue;
                seen.add(key);
                const points=e.points||[data.nodes.get(e.a),data.nodes.get(e.b)];
                for (let k=1;k<points.length;k++) {
                    const a=points[k-1],b=points[k];
                    const x=Math.floor(a[0]/tile)*tile,y=Math.floor(a[1]/tile)*tile;
                    const cell=x+','+y;
                    if (!tiles.has(cell)) tiles.set(cell,{x,y,items:[]});
                    tiles.get(cell).items.push([a,b]);
                }
            }
            fit();
        },
        route(path,points) { matched=null; line=path;stops=points;paint(); },
        position(p,match=null) { matched=match; truck=match?.position ?? p; if (following && p) track(); else paint(); },
        follow() { fitted=false;following=true;zoom=1;track(); },
        tilt(value) { tilt=value; if(following) track(); else if(fitted) fit(); else paint(); },
        theme(light) { day=light;paint(); },
        fit,scale
    };
}
