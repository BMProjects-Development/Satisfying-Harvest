import { readFileSync, writeFileSync, mkdirSync, readdirSync, rmSync } from 'node:fs';
import { dirname, join, relative } from 'node:path';
import assert from 'node:assert/strict';

const [version, loader, kind, output] = process.argv.slice(2);
const targets = JSON.parse(readFileSync('gradle/targets.json'));
assert(Object.hasOwn(targets, version) && ['fabric', 'neoforge'].includes(loader));
assert(['main', 'test'].includes(kind));
assert.equal(relative('.', output).replaceAll('\\', '/'), `${loader}/build/${version}/generated/${kind}`);
const since = min => version.localeCompare(min, 'en', { numeric: true }) >= 0;
const flags = {
    fabric: loader === 'fabric',
    neoforge: loader === 'neoforge',
    indigo: loader === 'fabric' && since('1.21.5') && !since('26.1'),
};
function enabled(condition) {
    if (Object.hasOwn(flags, condition)) return flags[condition];
    assert(Object.hasOwn(targets, condition), `Unknown condition: ${condition}`);
    return since(condition);
}

// One-to-one Mojang renames. Changes in behaviour live next to their call sites.
const names = {};
if (since('1.21.2')) names.getMinBuildHeight = 'getMinY';
if (since('1.21.5')) {
    names.BakedModel = 'BlockStateModel';
    names.getOrigin = 'getRenderOrigin';
}
if (since('1.21.6')) names.RenderChunkRegion = 'RenderSectionRegion';
if (since('1.21.9')) names.noCollission = 'noCollision';
if (since('1.21.11')) {
    names.ResourceLocation = 'Identifier';
    names.getPosition = 'position';
}
if (since('26.1')) {
    names.FarmBlock = 'FarmlandBlock';
    names.GuiGraphics = 'GuiGraphicsExtractor';
    names.drawCenteredString = 'centeredText';
}
if (since('26.2')) names.getMainCamera = 'mainCamera';

function generate(source) {
    let active = true;
    const stack = [];
    const result = [];
    for (let line of readFileSync(source, 'utf8').split(/\r?\n/)) {
        const match = line.trim().match(/^\/\/#(if|elif|else|endif)(?: (\S+))?$/);
        if (match) {
            const [, command, condition] = match;
            if (command === 'if') stack.push({ parent: active, taken: false });
            const frame = stack.at(-1);
            assert(frame, source);
            if (command === 'endif') {
                active = stack.pop().parent;
            } else {
                const pass = command === 'else' || enabled(condition);
                active = frame.parent && !frame.taken && pass;
                frame.taken ||= pass;
            }
        } else if (active) {
            line = line.replace(/^(\s*)\/\/\| ?/, '$1');
            result.push(line.replace(/\b\w+\b/g, word => Object.hasOwn(names, word) ? names[word] : word));
        }
    }
    assert.equal(stack.length, 0, source);
    return result.join('\n');
}

rmSync(output, { recursive: true, force: true });
for (const project of ['common', loader]) {
    const dir = `${project}/src/${kind}/java`;
    if (kind === 'test' && project !== 'common') continue;
    for (const file of readdirSync(dir, { recursive: true }).filter(f => f.endsWith('.java'))) {
        const dest = join(output, file);
        const code = generate(join(dir, file));
        if (!code.trim()) continue;
        mkdirSync(dirname(dest), { recursive: true });
        writeFileSync(dest, code);
    }
}
