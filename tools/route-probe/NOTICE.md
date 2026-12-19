Route Advisor probe • GPL-3.0
Uses the sector decoder, PPD 25 structure and HashFS v2 layout from TruckSim Maps
https://github.com/truckermudgeon/maps/tree/43f52224cdd29d03eb09279df2983805c3981574
See source/packages, LICENSE, binary-parser-LICENSE, consola-LICENSE and NODE-LICENSE.
Path lookup adapts the string functions in packages/clis/parser/cityhash/city.cc.
// Copyright (c) 2011 Google, Inc.
//
// Permission is hereby granted, free of charge, to any person obtaining a copy
// of this software and associated documentation files (the "Software"), to deal
// in the Software without restriction, including without limitation the rights
// to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
// copies of the Software, and to permit persons to whom the Software is
// furnished to do so, subject to the following conditions:
//
// The above copyright notice and this permission notice shall be included in
// all copies or substantial portions of the Software.
//
// THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
// IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
// FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
// AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
// LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
// OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
// THE SOFTWARE.

## Rebuild on macOS with Node.js 22.23.2

From the repository root, clone https://github.com/truckermudgeon/maps into
a separate directory and check out 43f52224cdd29d03eb09279df2983805c3981574.
Copy tools/route-probe/package*.json to a separate empty dependency directory.
Inside that directory run npm ci --force --ignore-scripts (cross-platform Windows runtime)
and save https://raw.githubusercontent.com/nodejs/node/v22.23.2/LICENSE as NODE-LICENSE.
Run from the repository root with absolute paths for both directories.

    sh tools/route-probe/build.sh /path/to/maps /path/to/dependencies ../../target/RouteProbe

The script checks the Windows runtime digest and runs synthetic integration tests.
Use an empty output directory. Never package a folder containing a previous check.
