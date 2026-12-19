#!/bin/sh
set -eu
cd "$(dirname "$0")"
maps=$(cd "$1" && pwd)
deps=$(cd "$2" && pwd)
out=$(mkdir -p "$3" && cd "$3" && pwd)
test "$(git -C "$maps" rev-parse HEAD)" = 43f52224cdd29d03eb09279df2983805c3981574
test "$(shasum -a 256 "$deps/node_modules/node-win-x64/bin/node.exe" | cut -d' ' -f1)" = 0d0f5e39f9f3d9587bc19f73eab3c2c9c4903fd02d6dbf9c853dd81b3d95fad4
NODE_PATH="$deps/node_modules" "$deps/node_modules/.bin/esbuild" probe.mjs --bundle --minify --platform=node --format=cjs --target=node22 \
    --alias:sector-parser="$maps/packages/clis/parser/game-files/sector-parser.ts" \
    --alias:@truckermudgeon="$maps/packages/libs" --outfile="$out/probe.cjs"
cp "$deps/node_modules/node-win-x64/bin/node.exe" "$deps/NODE-LICENSE" "$out/"
cp ../../LICENSE "$out/"
for dep in binary-parser consola; do cp "$deps/node_modules/$dep/LICENSE" "$out/$dep-LICENSE"; done
cp *.cmd *.md "$out/"
mkdir -p "$out/source"
mkdir -p "$out/source/tools/route-probe" "$out/source/html/skins/route-advisor"
cp *.mjs build.sh package*.json "$out/source/tools/route-probe/"
cp ../../html/skins/route-advisor/path.js "$out/source/html/skins/route-advisor/"
git -C "$maps" archive HEAD packages/libs/base packages/libs/map packages/clis/parser | tar -xf - -C "$out/source"
node test.mjs "$out/probe.cjs"
node routing-test.mjs
