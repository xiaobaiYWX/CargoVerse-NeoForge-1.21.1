"""Present the refined G09 delivery. Reads its NBT once; never changes it."""
import argparse
import json
from functools import lru_cache
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageChops
from present_single import present, Textures, FONT

HERE=Path(__file__).resolve().parent


class GroundTextures(Textures):
    @lru_cache(None)
    def bitmap(self,ref):
        tex=super().bitmap(ref)
        suffix=ref.split('/')[-1]
        if suffix in ('grass_block_top','grass_block_side_overlay','short_grass','fern','vine'):
            colored=ImageChops.multiply(tex.convert('RGB'),Image.new('RGB',tex.size,(124,167,82))).convert('RGBA')
            colored.putalpha(tex.getchannel('A'))
            return colored
        return tex


def main():
    p=argparse.ArgumentParser();p.add_argument('--world',type=Path,required=True)
    p.add_argument('--jar',type=Path,required=True);p.add_argument('--assets',type=Path,required=True)
    args=p.parse_args()
    record=json.loads((HERE/'work/g09_refined.json').read_text(encoding='utf8'))
    a,palette=present.render.load(args.world/record['relative_file'])
    for sid,state in enumerate(palette):
        if state['Name']=='minecraft:structure_void':
            a[a==sid]=0;palette[sid]={'Name':'minecraft:air'}
    models=GroundTextures(args.jar)
    folder=args.assets/'market/ground_station/roadside_freight_inn/actual'
    folder.mkdir(parents=True,exist_ok=True)
    for reverse in (False,True):
        out=folder/('rear_refined.png' if reverse else 'front_refined.png')
        present.view(a,palette,models,out,'G09 路畔货运驿站 · 精细版',reverse=reverse,elevation=.48)
    pair=Image.new('RGB',(2400,1120),'#f1f2ef')
    draw=ImageDraw.Draw(pair)
    draw.text((30,18),'G09 路畔货运驿站 · 精细版实际 NBT',font=ImageFont.truetype(FONT,36),fill='#253b43')
    draw.text((30,65),'24×17×22 · 原版纹理离线预览，非游戏截图 · 同一结构的前后视图',font=ImageFont.truetype(FONT,24),fill='#52676d')
    for i,name in enumerate(('front_refined.png','rear_refined.png')):
        im=Image.open(folder/name);im.thumbnail((1180,1000),Image.Resampling.LANCZOS)
        pair.paste(im,(i*1200+(1200-im.width)//2,110))
    pair.save(folder/'overview_refined.png')
    # Recompose the collection from saved previews; the other seven NBTs are not read again.
    batch=json.loads((HERE/'work/buildings.json').read_text(encoding='utf8'))
    board=Image.new('RGB',(2400,2740),'#f1f2ef');dr=ImageDraw.Draw(board)
    dr.text((36,22),'G09–G16 · 单主建筑模板',font=ImageFont.truetype(FONT,42),fill='#253b43')
    dr.text((36,80),'实际 NBT 离线预览 · G09 已更新为精细版；其余七站保留首版 · 未含整站装卸场',font=ImageFont.truetype(FONT,24),fill='#52676d')
    for i,r in enumerate(batch):
        name='front_refined.png' if r['id']=='g09' else 'front.png'
        im=Image.open(args.assets/r['category']/'ground_station'/r['slug']/'actual'/name)
        im.thumbnail((1180,640),Image.Resampling.LANCZOS)
        board.paste(im,((i%2)*1200+(1200-im.width)//2,130+(i//2)*650))
    board.save(args.assets/'common/ground_g09_g16/single_buildings.png')
    print(folder/'overview_refined.png',flush=True)


if __name__=='__main__':main()
