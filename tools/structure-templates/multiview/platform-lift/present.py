"""Read each delivered NBT once and render it without changing geometry.

The local orthographic camera supports underside views required by lift units.
"""
import argparse
import importlib.util
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('lift_textures', HERE.parent / 'remnant-exchange' / 'render_v2.py')
render = importlib.util.module_from_spec(spec)
spec.loader.exec_module(render)
FONT = 'C:/Windows/Fonts/msyh.ttc'


def view(a, palette, models, out, title, underside=False, reverse=False, elevation=None):
    h, d, w = a.shape
    target = np.array([w / 2, h / 2, d / 2])
    camera_y = (-.9 if underside else 1.15) if elevation is None else elevation
    direction = np.array([.9, camera_y, -1.3])
    if reverse:
        direction[[0, 2]] *= -1
    eye = target + direction * 100
    forward = target - eye
    forward /= np.linalg.norm(forward)
    right = np.cross([0, 1, 0], forward)
    right /= np.linalg.norm(right)
    up = np.cross(forward, right)
    basis = np.array([right, up, forward])
    light = np.array([-.5, -.9 if underside else 1., -.45])
    light /= np.linalg.norm(light)
    meshes = [([], False) if s['Name'] == 'minecraft:air' else models.mesh(s['Name'], tuple(sorted(s.get('Properties', {}).items()))) for s in palette]
    full = np.array([m[1] for m in meshes])
    polys = []
    for y, z, x in np.argwhere(a != 0):
        sid = int(a[y, z, x])
        offset = np.array([x, y, z])
        for verts, normal, ref, uv, rotation in meshes[sid][0]:
            if np.dot(normal, -forward) <= 0:
                continue
            dx, dy, dz = np.rint(normal).astype(int)
            boundary = any(abs(normal[i]) > .99 and np.all(np.abs(verts[:, i] - (1 if normal[i] > 0 else 0)) < .001) for i in range(3))
            if boundary and 0 <= x + dx < w and 0 <= y + dy < h and 0 <= z + dz < d:
                neighbor = int(a[y + dy, z + dz, x + dx])
                if neighbor and (full[neighbor] or neighbor == sid and 'glass' in palette[sid]['Name']):
                    continue
            coords = (verts + offset - eye) @ basis.T
            proj = np.stack((coords[:, 0], -coords[:, 1]), axis=1)
            shade = .69 + .30 * max(0, np.dot(normal, light))
            if any(s in ref for s in ('sea_lantern', 'shroomlight', 'magma')):
                shade = 1.
            polys.append((float(coords[:, 2].mean()), proj, ref, uv, rotation, round(shade * 100)))
    allpoints = np.concatenate([p[1] for p in polys])
    lo, hi = allpoints.min(axis=0), allpoints.max(axis=0)
    width, height = 1400, 1200
    scale = min((width - 130) / (hi[0] - lo[0]), (height - 200) / (hi[1] - lo[1]))
    shift = np.array([width / 2, 130 + (height - 190) / 2]) - (hi + lo) / 2 * scale
    image = Image.new('RGBA', (width, height), '#e5e8e8')
    for _, vs, ref, uv, rotation, shade in sorted(polys, key=lambda p: -p[0]):
        ps = vs * scale + shift
        low = np.floor(ps.min(axis=0)).astype(int)
        high = np.ceil(ps.max(axis=0)).astype(int) + 1
        tw, th = (high - low).tolist()
        if tw < 1 or th < 1:
            continue
        local = ps - low
        tex = models.shaded(ref, uv, rotation, shade)
        src = np.array([[0, 0], [tex.width, 0], [tex.width, tex.height]], float)
        dest = np.c_[local[:3], np.ones(3)]
        if abs(np.linalg.det(dest)) < .0001:
            continue
        coeff = np.linalg.solve(dest, src)
        patch = tex.transform((tw, th), Image.Transform.AFFINE, tuple(coeff[:, 0]) + tuple(coeff[:, 1]), Image.Resampling.NEAREST)
        mask = Image.new('L', (tw, th))
        ImageDraw.Draw(mask).polygon([tuple(p) for p in local], fill=255)
        patch.putalpha(Image.fromarray(np.minimum(np.array(mask), np.array(patch.getchannel('A')))))
        image.alpha_composite(patch, (int(low[0]), int(low[1])))
    draw = ImageDraw.Draw(image)
    draw.text((35, 22), title + (' · 下方观察' if underside else ' · 上方观察'), font=ImageFont.truetype(FONT, 35), fill='#253b43')
    draw.text((35, 74), f'{w} × {h} × {d}（宽 × 高 × 深）', font=ImageFont.truetype(FONT, 25), fill='#52676d')
    image.convert('RGB').save(out)
    print(out.name, f'{len(polys)} faces', flush=True)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--world', type=Path, required=True)
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--assets', type=Path, required=True)
    args = p.parse_args()
    args.assets.mkdir(parents=True, exist_ok=True)
    models = render.Textures(args.jar)
    records = json.loads((HERE / 'work' / 'components.json').read_text(encoding='utf-8'))
    board = Image.new('RGB', (2160, 1400), '#f1f2ef')
    draw = ImageDraw.Draw(board)
    draw.text((30, 18), '悬浮平台装饰组件 · 实际 NBT 对照', font=ImageFont.truetype(FONT, 38), fill='#253b43')
    draw.text((30, 70), '原版纹理离线预览，非游戏截图；每款上下两种视角。图像分别适配画幅，不代表相同比例。', font=ImageFont.truetype(FONT, 22), fill='#52676d')
    for i, record in enumerate(records):
        a, palette = render.load(args.world / record['file'])
        stem = Path(record['file']).stem
        for row in range(2):
            underside = (i != 1) if row == 0 else (i == 1)
            out = args.assets / f'{stem}_{"main" if row == 0 else "reverse"}.png'
            view(a, palette, models, out, record['name'], underside, row == 1)
            im = Image.open(out)
            im.thumbnail((720, 620), Image.Resampling.LANCZOS)
            board.paste(im, (i * 720 + (720 - im.width) // 2, 116 + row * 624))
    draw.text((30, 1366), '静态装饰：不含升力、叶片动画或动力系统。暖色热端 / 水平风道 / 冷色环形发生器。', font=ImageFont.truetype(FONT, 20), fill='#52676d')
    board.save(args.assets / 'comparison.png')


if __name__ == '__main__':
    main()
