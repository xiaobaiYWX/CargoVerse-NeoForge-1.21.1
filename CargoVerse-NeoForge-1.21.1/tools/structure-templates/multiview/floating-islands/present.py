"""Render each delivered island once; structure void is hidden in presentation."""
import argparse
import importlib.util
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
source = HERE.parent / 'platform-lift' / 'present.py'
spec = importlib.util.spec_from_file_location('lift_present', source)
present = importlib.util.module_from_spec(spec)
spec.loader.exec_module(present)
FONT = 'C:/Windows/Fonts/msyh.ttc'


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--world', type=Path, required=True)
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--assets', type=Path, required=True)
    args = p.parse_args()
    args.assets.mkdir(parents=True, exist_ok=True)
    records = json.loads((HERE / 'work' / 'islands.json').read_text(encoding='utf-8'))
    models = present.render.Textures(args.jar)
    board = Image.new('RGB', (2400, 1600), '#f1f2ef')
    draw = ImageDraw.Draw(board)
    draw.text((34, 18), '自然小空岛组件 · 实际 NBT', font=ImageFont.truetype(FONT, 42), fill='#253b43')
    draw.text((34, 76), '六种轮廓、厚度与岩锥均不同；用于旋转、错位和重叠拼接。原版纹理离线预览，非游戏截图。', font=ImageFont.truetype(FONT, 23), fill='#52676d')
    for i, record in enumerate(records):
        a, palette = present.render.load(args.world / record['file'])
        for sid, entry in enumerate(palette):
            if entry['Name'] == 'minecraft:structure_void':
                a[a == sid] = 0
                palette[sid] = {'Name': 'minecraft:air'}
        out = args.assets / (Path(record['file']).stem + '.png')
        present.view(a, palette, models, out, record['name'])
        im = Image.open(out)
        im.thumbnail((780, 675), Image.Resampling.LANCZOS)
        col, row = i % 3, i // 3
        board.paste(im, (col * 800 + (800 - im.width) // 2, 125 + row * 710 + (675 - im.height) // 2))
    draw.text((34, 1563), '空白区使用结构空位：后加载组件不会用空气挖除先前结构；实体重叠区由后加载方块覆盖。', font=ImageFont.truetype(FONT, 22), fill='#52676d')
    board.save(args.assets / 'comparison.png')


if __name__ == '__main__':
    main()
