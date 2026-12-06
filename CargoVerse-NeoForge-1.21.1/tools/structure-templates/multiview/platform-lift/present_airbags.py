"""One-pass offline presentation of the two delivered airbag NBT files."""
import argparse
import importlib.util
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location('lift_present', HERE / 'present.py')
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
    records = json.loads((HERE / 'work' / 'airbags.json').read_text(encoding='utf-8'))
    models = present.render.Textures(args.jar)
    board = Image.new('RGB', (2000, 1410), '#f1f2ef')
    draw = ImageDraw.Draw(board)
    draw.text((32, 20), '气囊升力组件 · 实际 NBT 对照', font=ImageFont.truetype(FONT, 40), fill='#253b43')
    draw.text((32, 75), '原版纹理离线预览，非游戏截图；上排为主要安装关系，下排为另一侧外形。', font=ImageFont.truetype(FONT, 23), fill='#52676d')
    for col, record in enumerate(records):
        a, palette = present.render.load(args.world / record['file'])
        stem = Path(record['file']).stem
        for row in range(2):
            # Suspended type: show lower mounts first. Support type: show top saddle first.
            underside = (col == 0 and row == 0) or (col == 1 and row == 1)
            out = args.assets / f'{stem}_{"main" if row == 0 else "reverse"}.png'
            present.view(a, palette, models, out, record['name'], underside=underside, reverse=(row == 1))
            im = Image.open(out)
            im.thumbnail((980, 620), Image.Resampling.LANCZOS)
            board.paste(im, (col * 1000 + (1000 - im.width) // 2, 120 + row * 625))
    draw.text((32, 1370), '上方悬吊式：四脚向下连接平台屋面。    下方承载式：四座向上托住平台底面。', font=ImageFont.truetype(FONT, 22), fill='#52676d')
    board.save(args.assets / 'airbag_comparison.png')


if __name__ == '__main__':
    main()
