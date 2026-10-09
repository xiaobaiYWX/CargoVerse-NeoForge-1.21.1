"""Present four saved foundations and an in-memory overlap example.

Each delivery is read once. The example is an image, never an extra world NBT.
"""
import argparse
import importlib.util
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('foundation_present', HERE.parent / 'platform-lift' / 'present.py')
present = importlib.util.module_from_spec(spec)
spec.loader.exec_module(present)
FONT = 'C:/Windows/Fonts/msyh.ttc'


def assemble(loaded):
    palette = [{'Name': 'minecraft:air'}]
    names = {'minecraft:air': 0}
    arrays = []
    for a, pal in loaded:
        mapping = []
        for entry in pal:
            name = entry['Name']
            if name not in names:
                names[name] = len(palette)
                palette.append(entry)
            mapping.append(names[name])
        arrays.append(np.array(mapping, dtype=np.uint16)[a])
    # Piece index, x/z origin, top datum, quarter turns, mirror-X.
    layout = [(0, 2, 8, 23, 0, False), (1, 21, 4, 22, 1, False),
              (2, 39, 9, 23, 3, True), (1, 5, 28, 22, 3, True),
              (2, 24, 25, 21, 0, False), (0, 43, 28, 22, 2, True),
              (3, 18, 43, 21, 0, True), (3, 56, 24, 21, 1, False)]
    scene = np.zeros((24, 76, 90), np.uint16)
    for kind, x, z, top, turns, mirrored in layout:
        a = arrays[kind]
        if mirrored:
            a = np.flip(a, axis=2)
        a = np.rot90(a, turns, axes=(1, 2))
        h, d, w = a.shape
        y = top - h + 1
        region = scene[y:y + h, z:z + d, x:x + w]
        # Same semantics as the NBT structure_void exterior: only terrain writes.
        np.copyto(region, a, where=(a != 0))
    occupied = np.argwhere(scene != 0)
    lower, upper = occupied.min(axis=0), occupied.max(axis=0) + 1
    scene = scene[lower[0]:upper[0], lower[1]:upper[1], lower[2]:upper[2]]
    return scene, palette


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--world', type=Path, required=True)
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--assets', type=Path, required=True)
    args = p.parse_args()
    args.assets.mkdir(parents=True, exist_ok=True)
    records = json.loads((HERE / 'work' / 'foundations.json').read_text(encoding='utf-8'))
    models = present.render.Textures(args.jar)
    board = Image.new('RGB', (2240, 2070), '#f1f2ef')
    draw = ImageDraw.Draw(board)
    draw.text((35, 20), '建筑底部岩块 · 三款主体与一款薄边', font=ImageFont.truetype(FONT, 44), fill='#253b43')
    draw.text((35, 81), '实际 NBT 原版纹理预览 · 平缓接触面、不规则边缘、宽缓收底 · 不同图片各自适配画幅', font=ImageFont.truetype(FONT, 24), fill='#52676d')
    loaded = []
    for i, record in enumerate(records):
        a, palette = present.render.load(args.world / record['file'])
        for sid, entry in enumerate(palette):
            if entry['Name'] == 'minecraft:structure_void':
                a[a == sid] = 0
                palette[sid] = {'Name': 'minecraft:air'}
        loaded.append((a, palette))
        stem = Path(record['file']).stem
        out = args.assets / f'{stem}.png'
        present.view(a, palette, models, out, record['name'])
        im = Image.open(out)
        im.thumbnail((1100, 943), Image.Resampling.LANCZOS)
        x, y = (i % 2) * 1120, 130 + (i // 2) * 950
        board.paste(im, (x + (1120 - im.width) // 2, y))
    draw.text((35, 2032), '空白区为结构空位；实体重叠区由后放的岩块覆盖。没有草色染色依赖。', font=ImageFont.truetype(FONT, 22), fill='#52676d')
    board.save(args.assets / 'comparison.png')
    scene, palette = assemble(loaded)
    present.view(scene, palette, models, args.assets / 'overlap_top.png', '四款组件，共八次旋转、镜像与错位覆盖')
    present.view(scene, palette, models, args.assets / 'overlap_bottom.png', '同一组合 · 底部连续岩腹', underside=True, reverse=True)
    summary = Image.new('RGB', (2400, 1140), '#f1f2ef')
    draw = ImageDraw.Draw(summary)
    draw.text((35, 18), '重复粘贴示例 · 仅为摆放参考，不额外交付结构文件', font=ImageFont.truetype(FONT, 37), fill='#253b43')
    for i, name in enumerate(('overlap_top.png', 'overlap_bottom.png')):
        im = Image.open(args.assets / name)
        im.thumbnail((1190, 1020), Image.Resampling.LANCZOS)
        summary.paste(im, (i * 1200 + (1200 - im.width) // 2, 90))
    summary.save(args.assets / 'overlap.png')


if __name__ == '__main__':
    main()
