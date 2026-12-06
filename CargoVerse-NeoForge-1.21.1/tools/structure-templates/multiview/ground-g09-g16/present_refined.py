"""Read a refined delivery once for presentation; never mutate the NBT."""
import argparse
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from present_g09_refined import GroundTextures, present, FONT

HERE = Path(__file__).resolve().parent


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--id', required=True)
    p.add_argument('--world', type=Path, required=True)
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--assets', type=Path, required=True)
    args = p.parse_args()
    record = json.loads((HERE / 'work' / f'{args.id}_refined.json').read_text(encoding='utf8'))
    a, palette = present.render.load(args.world / record['relative_file'])
    models = GroundTextures(args.jar)
    folder = args.assets / record['category'] / 'ground_station' / record['slug'] / 'actual'
    folder.mkdir(parents=True, exist_ok=True)
    for reverse in (False, True):
        out = folder / ('rear_refined.png' if reverse else 'front_refined.png')
        present.view(a, palette, models, out, record['title'] + ' · 精细版', reverse=reverse, elevation=.48)
    pair = Image.new('RGB', (2400, 1120), '#f1f2ef')
    draw = ImageDraw.Draw(pair)
    draw.text((30, 18), record['title'] + ' · 精细版实际 NBT', font=ImageFont.truetype(FONT, 36), fill='#253b43')
    size = '×'.join(str(i) for i in record['size'])
    draw.text((30, 65), size + ' · 原版纹理离线预览，非游戏截图 · 同一结构的前后视图', font=ImageFont.truetype(FONT, 24), fill='#52676d')
    for i, name in enumerate(('front_refined.png', 'rear_refined.png')):
        im = Image.open(folder / name)
        im.thumbnail((1180, 1000), Image.Resampling.LANCZOS)
        pair.paste(im, (i * 1200 + (1200 - im.width) // 2, 110))
    pair.save(folder / 'overview_refined.png')
    # Reuse existing PNGs for the other stations, without reading their NBT again.
    records = json.loads((HERE / 'work/buildings.json').read_text(encoding='utf8'))
    refined = '、'.join(r['id'].upper() for r in records if r.get('version') == 'refined')
    progress = '八款均已更新精细版' if all(r.get('version') == 'refined' for r in records) else f'{refined} 已更新精细版；其余保留首版'
    board = Image.new('RGB', (2400, 2740), '#f1f2ef')
    draw = ImageDraw.Draw(board)
    draw.text((36, 22), 'G09–G16 · 单主建筑模板', font=ImageFont.truetype(FONT, 42), fill='#253b43')
    draw.text((36, 80), f'实际 NBT 离线预览 · {progress} · 未含整站装卸场', font=ImageFont.truetype(FONT, 24), fill='#52676d')
    for i, r in enumerate(records):
        filename = 'front_refined.png' if r.get('version') == 'refined' else 'front.png'
        im = Image.open(args.assets / r['category'] / 'ground_station' / r['slug'] / 'actual' / filename)
        im.thumbnail((1180, 640), Image.Resampling.LANCZOS)
        board.paste(im, ((i % 2) * 1200 + (1200 - im.width) // 2, 130 + (i // 2) * 650))
    board.save(args.assets / 'common/ground_g09_g16/single_buildings.png')
    print(folder / 'overview_refined.png', flush=True)


if __name__ == '__main__':
    main()
