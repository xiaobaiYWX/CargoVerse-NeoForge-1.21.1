/** Bake tinted particle layers to RGBA fluid sprites. Node.js + sharp. */
const fs = require('node:fs/promises');
const path = require('node:path');
const assert = require('node:assert/strict');
const sharp = require('sharp');

const root = path.resolve(__dirname, '..');
const art = path.join(__dirname, 'art/void-mixture');
const textures = path.join(root, 'src/main/resources/assets/cargoverse/textures/block');
const preview = path.join(root, 'build/previews/void-mixture');
const size = 32, count = 512, frameTicks = 1;
const cycleMs = count * frameTicks * 50;
const background = { rgb: [2, 6, 8] };
// Boost only the particle contribution above the dark base, including tails.
const particleBrightness = 2.4;
// Flatten the complete material first, then apply 90% opacity uniformly.
const transparency = 0.10;
const textureAlpha = Math.round(255 * (1 - transparency));
// Integer tile displacements guarantee a periodic loop with no direction reversal.
// All layers move right along the pixel grid; nearer layers move faster.
const specs = [
    { name: 'far', sprite: 0, particles: 14, wind: [1, 0], rgb: [55, 73, 119], opacity: 0.30 },
    { name: 'middle_far', sprite: 1, particles: 8, wind: [1, 0], rgb: [29, 86, 105], opacity: 0.43 },
    { name: 'middle_near', sprite: 2, particles: 4, wind: [2, 0], rgb: [41, 116, 108], opacity: 0.65 },
    { name: 'near', sprite: 3, particles: 2, wind: [2, 0], rgb: [86, 174, 145], opacity: 0.90 }
];
const mod = n => ((n % size) + size) % size;
const at = (x, y, width = size) => (y * width + x) * 4;
let seed = 0x564F4944;
function random() {
    seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
    return seed / 4294967296;
}

// Read the fixed generated artwork; keep its silhouette and alpha. Its luminance
// gives the short tail a falling opacity when the renderer tints it by depth.
async function readSprites() {
    const source = path.join(art, 'particle-sprites.png');
    const meta = await sharp(source).metadata();
    assert.ok(meta.hasAlpha, 'Particle artwork must have genuine transparency');
    const sprites = [];
    for (let i = 0; i < 4; i++) {
        const x = i % 2, y = Math.floor(i / 2);
        const left = Math.round(x * meta.width / 2), top = Math.round(y * meta.height / 2);
        const width = Math.round((x + 1) * meta.width / 2) - left;
        const height = Math.round((y + 1) * meta.height / 2) - top;
        const raw = await sharp(source).extract({ left, top, width, height })
            .resize(8, 8, { kernel: 'nearest' }).ensureAlpha().raw().toBuffer();
        assert.equal(raw.length, 8 * 8 * 4);
        assert.ok(raw.some((value, p) => p % 4 === 3 && value === 0));
        assert.ok(raw.some((value, p) => p % 4 === 3 && value > 128));
        sprites.push(raw);
    }
    return sprites;
}

function makeLayer(spec, sprite) {
    const layer = new Float64Array(size * size * 4);
    const length = Math.hypot(...spec.wind);
    const cos = spec.wind[0] / length, sin = spec.wind[1] / length;
    for (let p = 0; p < spec.particles; p++) {
        const px = Math.floor(random() * size), py = Math.floor(random() * size);
        const strength = 0.82 + random() * 0.18;
        for (let y = 0; y < 8; y++) {
            for (let x = 0; x < 8; x++) {
                const index = at(x, y, 8);
                const luminance = (sprite[index] + sprite[index + 1] + sprite[index + 2]) / (3 * 255);
                const alpha = sprite[index + 3] / 255 * Math.pow(luminance, 1.4) * spec.opacity * strength;
                if (alpha === 0) continue;
                // Art faces right; rotate the entire head and tail into the
                // layer's velocity, so the tail always points behind the head.
                const tx = px + (x - 4) * cos - (y - 4) * sin;
                const ty = py + (x - 4) * sin + (y - 4) * cos;
                const ix = Math.floor(tx), iy = Math.floor(ty), fx = tx - ix, fy = ty - iy;
                for (let dy = 0; dy <= 1; dy++) {
                    for (let dx = 0; dx <= 1; dx++) {
                        const weight = (dx ? fx : 1 - fx) * (dy ? fy : 1 - fy);
                        const a = alpha * weight, dest = at(mod(ix + dx), mod(iy + dy));
                        for (let c = 0; c < 3; c++) layer[dest + c] = spec.rgb[c] * a + layer[dest + c] * (1 - a);
                        layer[dest + 3] = a + layer[dest + 3] * (1 - a);
                    }
                }
            }
        }
    }
    return layer;
}

// Bilinear motion sampling in premultiplied RGBA prevents black fringes.
// The output still has a fixed coarse 32px grid: no spatial image upscaling.
function sample(layer, x, y) {
    const ix = Math.floor(x), iy = Math.floor(y), fx = x - ix, fy = y - iy;
    const result = [0, 0, 0, 0];
    for (let dy = 0; dy <= 1; dy++) {
        for (let dx = 0; dx <= 1; dx++) {
            const weight = (dx ? fx : 1 - fx) * (dy ? fy : 1 - fy);
            const index = at(mod(ix + dx), mod(iy + dy));
            for (let c = 0; c < 4; c++) result[c] += layer[index + c] * weight;
        }
    }
    return result;
}

function bake(layers, frame) {
    const result = Buffer.alloc(size * size * 4);
    for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
            const color = background.rgb.slice();
            for (let i = 0; i < layers.length; i++) {
                const wind = specs[i].wind;
                const source = sample(layers[i], x - wind[0] * size * frame / count,
                    y - wind[1] * size * frame / count);
                for (let c = 0; c < 3; c++) color[c] = source[c] + color[c] * (1 - source[3]);
            }
            const index = at(x, y);
            for (let c = 0; c < 3; c++) {
                result[index + c] = Math.round(Math.min(255,
                    background.rgb[c] + (color[c] - background.rgb[c]) * particleBrightness));
            }
            result[index + 3] = textureAlpha;
        }
    }
    return result;
}

function flowing(frame) {
    const result = Buffer.alloc(size * size * 4 * 4);
    for (let y = 0; y < size * 2; y++) {
        for (let x = 0; x < size * 2; x++) {
            const index = at(x % size, y % size);
            frame.copy(result, at(x, y, size * 2), index, index + 4);
        }
    }
    return result;
}

async function writeSprite(name, frames, width) {
    // Minecraft reads the row-major frames using the explicit width/height.
    // A multi-column sheet avoids very tall 16k/32k PNG strips.
    const columns = 8, rows = count / columns, sheetWidth = width * columns;
    const raw = Buffer.alloc(sheetWidth * width * rows * 4);
    for (let i = 0; i < count; i++) {
        for (let y = 0; y < width; y++) {
            frames[i].copy(raw, at(i % columns * width, Math.floor(i / columns) * width + y, sheetWidth),
                y * width * 4, (y + 1) * width * 4);
        }
    }
    const filename = path.join(textures, name + '.png');
    await sharp(raw, { raw: { width: sheetWidth, height: width * rows, channels: 4 } }).png().toFile(filename);
    // Bake every tick to preserve continuous motion; output alpha is uniform.
    await fs.writeFile(filename + '.mcmeta', JSON.stringify({
        animation: { width, height: width, frametime: frameTicks, interpolate: false }
    }, null, 2) + '\n');
    const decoded = await sharp(filename).raw().toBuffer({ resolveWithObject: true });
    assert.equal(decoded.info.channels, 4);
    assert.deepEqual(decoded.data, raw);
    for (let i = 3; i < decoded.data.length; i += 4) assert.equal(decoded.data[i], textureAlpha);
    return { name, frameSize: width, sheetSize: [sheetWidth, width * rows], frames: count, seconds: cycleMs / 1000 };
}

function difference(a, b) {
    let delta = 0;
    for (let i = 0; i < a.length; i++) delta += Math.abs(a[i] - b[i]);
    return delta / a.length;
}

async function main() {
    await fs.mkdir(textures, { recursive: true });
    await fs.mkdir(preview, { recursive: true });
    const sprites = await readSprites();
    const layers = specs.map((spec) => makeLayer(spec, sprites[spec.sprite]));
    const still = Array.from({ length: count }, (_, i) => bake(layers, i));
    const flow = still.map(flowing);
    assert.deepEqual(bake(layers, count), still[0], 'All layers must wrap at the same time without reversing');
    for (const layer of layers) {
        for (const [x, y] of [[0, 0], [4.25, -3.5], [31.5, 12.75]]) {
            assert.deepEqual(sample(layer, x, y), sample(layer, x + size, y + size));
        }
    }
    const outputs = [
        await writeSprite('void_mixture_still', still, size),
        await writeSprite('void_mixture_flow', flow, size * 2)
    ];
    // Keep the existing camera tint resource reproducible.
    const overlay = path.join(textures, '../misc/void_mixture_underwater.png');
    await fs.mkdir(path.dirname(overlay), { recursive: true });
    await sharp({ create: { width: 16, height: 16, channels: 3,
        background: { r: 36, g: 107, b: 98 } } }).png().toFile(overlay);

    // Opaque GIF comparison: actual RGBA composited on dark and checkerboard
    // backgrounds. GIF binary transparency cannot represent the fluid's alpha.
    const w = 384, h = 192, half = w / 2, previews = [];
    for (const source of still) {
        const rgb = Buffer.alloc(w * h * 3);
        for (let y = 0; y < h; y++) {
            for (let x = 0; x < w; x++) {
                const index = at(Math.floor((x % half) / 3) % size, Math.floor(y / 3) % size);
                const a = source[index + 3] / 255;
                const check = (Math.floor((x % half) / 24) + Math.floor(y / 24)) % 2;
                const bg = x < half ? [3, 8, 14] : (check ? [94, 102, 93] : [68, 78, 72]);
                for (let c = 0; c < 3; c++) rgb[(y * w + x) * 3 + c] = Math.round(source[index + c] * a + bg[c] * (1 - a));
            }
        }
        previews.push(rgb);
    }
    await sharp(Buffer.concat(previews), { raw: { width: w, height: h * count, channels: 3, pageHeight: h } })
        .gif({ loop: 0, delay: Array(count).fill(50), colours: 256, dither: 0 })
        .toFile(path.join(preview, 'void-mixture-preview.gif'));
    const gif = await sharp(path.join(preview, 'void-mixture-preview.gif'), { animated: true }).metadata();
    assert.equal(gif.delay.reduce((a, b) => a + b, 0), cycleMs);
    await sharp(previews[0], { raw: { width: w, height: h, channels: 3 } })
        .png().toFile(path.join(preview, 'void-mixture-tiling.png'));

    const deltas = still.map((f, i) => difference(f, still[(i + 1) % count]));
    assert.ok(deltas[count - 1] < Math.max(...deltas.slice(0, -1)) * 1.15, 'Loop boundary must not flash');
    let minAlpha = 255, maxAlpha = 0;
    for (const frame of still) for (let i = 3; i < frame.length; i += 4) {
        minAlpha = Math.min(minAlpha, frame[i]);
        maxAlpha = Math.max(maxAlpha, frame[i]);
    }
    assert.equal(minAlpha, textureAlpha);
    assert.equal(maxAlpha, textureAlpha, 'The entire fluid texture must have one uniform alpha');
    const report = {
        outputs, fps: 20, cycleMs, particleBrightness, minimumAlpha: minAlpha, maximumAlpha: maxAlpha,
        requestedTransparency: transparency, actualTransparency: 1 - textureAlpha / 255,
        layers: specs.map(s => ({ ...s, pixelsPerSecond: s.wind.map(v => v * size / (cycleMs / 1000)) })),
        loop: { meanRgbaDelta: deltas[count - 1], maximumInternalDelta: Math.max(...deltas.slice(0, -1)), exactPeriod: true },
        validation: 'RGBA round trip; toroidal spatial tiling; exact periodic motion; GIF duration; uniform alpha in both sprites.',
        note: 'Offline asset validation only; no in-game render capture.'
    };
    await fs.writeFile(path.join(preview, 'validation.json'), JSON.stringify(report, null, 2) + '\n');
    console.log(JSON.stringify(report, null, 2));
}
main().catch(error => { console.error(error); process.exitCode = 1; });
