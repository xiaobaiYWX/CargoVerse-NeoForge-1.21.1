"""Read angular terrain NBT once; render individual pieces and overlap examples."""
import argparse
import importlib.util
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('angular_present', HERE.parent / 'platform-lift' / 'present.py')
present = importlib.util.module_from_spec(spec)
spec.loader.exec_module(present)
FONT = 'C:/Windows/Fonts/msyh.ttc'


def assemble(loaded):
    palette = [{'Name': 'minecraft:air'}]
    ids = {'minecraft:air': 0}
    parts = []
    for a, pal in loaded:
        mapping = []
        for state in pal:
            name = state['Name']
            if name not in ids:
                ids[name] = len(palette)
                palette.append(state)
            mapping.append(ids[name])
        parts.append(np.array(mapping, dtype=np.uint16)[a])
    layout = [(0, 2, 8, 29, 0, False), (1, 21, 4, 28, 1, False),
              (2, 39, 9, 29, 3, True), (1, 5, 28, 28, 3, True),
              (2, 24, 25, 27, 0, False), (0, 43, 28, 28, 2, True),
              (3, 18, 43, 27, 0, True), (3, 56, 24, 27, 1, False)]
    scene = np.zeros((30, 76, 90), np.uint16)
    for index, x, z, top, turns, flip in layout:
        part = parts[index]
        if flip:
            part = np.flip(part, axis=2)
        part = np.rot90(part, turns, axes=(1, 2))
        h, d, w = part.shape
        y = top - h + 1
        np.copyto(scene[y:y + h, z:z + d, x:x + w], part, where=(part != 0))
    locations = np.argwhere(scene != 0)
    lo, hi = locations.min(axis=0), locations.max(axis=0) + 1
    return scene[lo[0]:hi[0], lo[1]:hi[1], lo[2]:hi[2]], palette


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--world', type=Path, required=True)
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--assets', type=Path, required=True)
    args = p.parse_args()
    records = json.loads((HERE / 'work' / 'angular.json').read_text(encoding='utf-8'))
    models = present.render.Textures(args.jar)
    board = Image.new('RGB', (2200, 2000), '#f1f2ef')
    draw = ImageDraw.Draw(board)
    draw.text((32, 20), '硬朗岩柱底座 · 三主体与一薄边', font=ImageFont.truetype(FONT, 42), fill='#253b43')
    draw.text((32, 80), '实际 NBT 离线预览 · 大块垂直断面、错落岩脚、单一石材 · 参考所提供的游戏截图', font=ImageFont.truetype(FONT, 24), fill='#52676d')
    loaded = []
    for i, record in enumerate(records):
        a, palette = present.render.load(args.world / record['file'])
        for sid, state in enumerate(palette):
            if state['Name'] == 'minecraft:structure_void':
                a[a == sid] = 0
                palette[sid] = {'Name': 'minecraft:air'}
        loaded.append((a, palette))
        path = args.assets / (Path(record['file']).stem + '.png')
        present.view(a, palette, models, path, record['name'], underside=True, elevation=-.28)
        im = Image.open(path)
        im.thumbnail((1080, 925), Image.Resampling.LANCZOS)
        board.paste(im, ((i % 2) * 1100 + (1100 - im.width) // 2, 125 + (i // 2) * 930))
    board.save(args.assets / 'comparison.png')
    scene, palette = assemble(loaded)
    present.view(scene, palette, models, args.assets / 'overlap_side.png', '四款八次覆盖 · 侧下方轮廓', underside=True, elevation=-.25)
    present.view(scene, palette, models, args.assets / 'overlap_top.png', '同一组合 · 上方接触面', reverse=True, elevation=.65)
    overview = Image.new('RGB', (2400, 1150), '#f1f2ef')
    draw = ImageDraw.Draw(overview)
    draw.text((32, 15), '硬朗岩柱重复拼接 · 仅供布置参考', font=ImageFont.truetype(FONT, 40), fill='#253b43')
    for i, filename in enumerate(('overlap_side.png', 'overlap_top.png')):
        im = Image.open(args.assets / filename)
        im.thumbnail((1190, 1020), Image.Resampling.LANCZOS)
        overview.paste(im, (i * 1200 + (1200 - im.width) // 2, 90))
    overview.save(args.assets / 'overlap.png')
    h, d, w = scene.shape
    print('Assembly preview only:', [w, h, d])


if __name__ == '__main__':
    main()
