"""One-pass offline preview of the delivered underslung propeller NBT."""
import argparse
import importlib.util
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
    models = present.render.Textures(args.jar)
    a, palette = present.render.load(args.world / 'underslung_lift_propeller_01.nbt')
    paths = []
    for label, underside, reverse in (('main', True, False), ('top', False, True)):
        out = args.assets / f'underslung_lift_propeller_01_{label}.png'
        present.view(a, palette, models, out, '下撑式升力螺旋桨', underside=underside, reverse=reverse)
        paths.append(out)
    board = Image.new('RGB', (1900, 1040), '#f1f2ef')
    draw = ImageDraw.Draw(board)
    draw.text((32, 20), '下撑式升力螺旋桨 · 实际 NBT', font=ImageFont.truetype(FONT, 40), fill='#253b43')
    draw.text((32, 75), '15×9×15（宽×高×深） · 左：下方观察旋翼与定子；右：上方观察法兰与承力斜撑', font=ImageFont.truetype(FONT, 22), fill='#52676d')
    for i, path in enumerate(paths):
        im = Image.open(path)
        im.thumbnail((930, 900), Image.Resampling.LANCZOS)
        board.paste(im, (i * 950 + (950 - im.width) // 2, 120 + (900 - im.height) // 2))
    board.save(args.assets / 'underslung_lift_propeller_01_comparison.png')


if __name__ == '__main__':
    main()
