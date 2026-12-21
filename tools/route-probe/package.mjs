// Run from the repository root after installing the locked dependencies in target/route-deps.
import {cpSync,copyFileSync,mkdirSync,readFileSync,readdirSync,writeFileSync} from 'node:fs';
import {resolve,join} from 'node:path';
import {createHash} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {createRequire} from 'node:module';
import assert from 'node:assert/strict';

const out=resolve(process.argv[2]), source=join(out,'source'), deps=resolve('target/route-deps/node_modules');
const revision='43f52224cdd29d03eb09279df2983805c3981574';
const parts=['packages/libs/base','packages/libs/map','packages/clis/parser'];
const offline=process.argv[3];
const maps=offline ? resolve(offline,'source') : resolve('target/maps-source');
mkdirSync(source,{recursive:true});
if (!offline) {
    const git=(...args)=>execFileSync('git',['-C',maps,...args],{stdio:'inherit'});
    mkdirSync(maps,{recursive:true});
    git('init');
    git('fetch','--depth=1','https://github.com/truckermudgeon/maps.git',revision);
    git('-c','core.autocrlf=false','checkout',revision,'--',...parts);
}
for (const part of parts) cpSync(join(maps,part),join(source,part),{recursive:true});
const license=offline ? readFileSync(join(offline,'NODE-LICENSE')) :
    Buffer.from(await (await fetch('https://raw.githubusercontent.com/nodejs/node/v22.23.2/LICENSE')).arrayBuffer());
const hash=data=>createHash('sha256').update(data).digest('hex');
assert.equal(hash(license),'c738ae413cf561f174e34f6961f8ca458aae2369a73640dda6234c629b98bcc4');
writeFileSync(join(out,'NODE-LICENSE'),license);
const node=join(deps,'node-win-x64/bin/node.exe');
assert.equal(hash(readFileSync(node)),'0d0f5e39f9f3d9587bc19f73eab3c2c9c4903fd02d6dbf9c853dd81b3d95fad4');
copyFileSync(node,join(out,'node.exe'));
for (const dep of ['binary-parser','consola']) copyFileSync(join(deps,dep,'LICENSE'),join(out,dep+'-LICENSE'));
copyFileSync('LICENSE',join(out,'LICENSE'));
copyFileSync('tools/route-probe/NOTICE.md',join(out,'NOTICE.md'));
for (const file of readdirSync('tools/route-probe').filter(f=>/\.(mjs|json|sh)$/.test(f))) {
    cpSync('tools/route-probe/'+file,join(source,'tools/route-probe',file));
}
const pathJS='html/skins/route-advisor/path.js';
cpSync(pathJS,join(source,pathJS));
const outfile=join(out,'probe.cjs');
createRequire(resolve('target/route-deps/package.json'))('esbuild').buildSync({
    entryPoints:['tools/route-probe/probe.mjs'],bundle:true,minify:true,platform:'node',format:'cjs',
    target:'node22',nodePaths:[deps],outfile,alias:{
        'sector-parser':join(source,'packages/clis/parser/game-files/sector-parser.ts'),
        '@truckermudgeon':join(source,'packages/libs')
    }
});
execFileSync(process.execPath,['tools/route-probe/test.mjs',outfile],{stdio:'inherit'});
