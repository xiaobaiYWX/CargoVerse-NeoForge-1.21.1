"""One read of each delivered NBT for presentation, with no geometry edits."""
import argparse
import importlib.util
import json
from functools import lru_cache
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageChops

HERE=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('ground_present',HERE.parent/'platform-lift/present.py')
present=importlib.util.module_from_spec(spec);spec.loader.exec_module(present)
FONT='C:/Windows/Fonts/msyh.ttc'


class Textures(present.render.Textures):
    @lru_cache(None)
    def bitmap(self,ref):
        texture=super().bitmap(ref)
        if '_leaves' in ref:
            tinted=ImageChops.multiply(texture.convert('RGB'),Image.new('RGB',texture.size,(112,158,70))).convert('RGBA')
            tinted.putalpha(texture.getchannel('A'))
            return tinted
        return texture


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--world',type=Path,required=True)
    parser.add_argument('--jar',type=Path,required=True)
    parser.add_argument('--assets',type=Path,required=True)
    args=parser.parse_args()
    models=Textures(args.jar)
    records=json.loads((HERE/'work/buildings.json').read_text(encoding='utf8'))
    board=Image.new('RGB',(2400,2740),'#f1f2ef')
    draw=ImageDraw.Draw(board)
    draw.text((36,22),'G09–G16 · 单主建筑模板',font=ImageFont.truetype(FONT,42),fill='#253b43')
    draw.text((36,80),'实际 NBT 原版纹理离线预览 · 占地均为 24×22 · 未包含整站装卸场与营业设备',font=ImageFont.truetype(FONT,24),fill='#52676d')
    for i,record in enumerate(records):
        a,palette=present.render.load(args.world/record['relative_file'])
        for sid,state in enumerate(palette):
            if state['Name']=='minecraft:structure_void':
                a[a==sid]=0;palette[sid]={'Name':'minecraft:air'}
        folder=args.assets/record['category']/'ground_station'/record['slug']/'actual'
        folder.mkdir(parents=True,exist_ok=True)
        for reverse in (False,True):
            out=folder/('rear.png' if reverse else 'front.png')
            present.view(a,palette,models,out,record['title'],reverse=reverse,elevation=.75)
        pair=Image.new('RGB',(2400,1120),'#f1f2ef')
        pd=ImageDraw.Draw(pair)
        pd.text((30,18),record['title']+' · 实际 NBT 预览',font=ImageFont.truetype(FONT,36),fill='#253b43')
        pd.text((30,65),'原版纹理离线绘制，非游戏截图；前后视图来自同一结构文件。',font=ImageFont.truetype(FONT,24),fill='#52676d')
        for j,name in enumerate(('front.png','rear.png')):
            im=Image.open(folder/name)
            im.thumbnail((1180,1000),Image.Resampling.LANCZOS)
            pair.paste(im,(j*1200+(1200-im.width)//2,110))
        pair.save(folder/'overview.png')
        im=Image.open(folder/'front.png');im.thumbnail((1180,640),Image.Resampling.LANCZOS)
        board.paste(im,((i%2)*1200+(1200-im.width)//2,130+(i//2)*650))
        print('Presented',record['id'],flush=True)
    collection=args.assets/'common/ground_g09_g16'
    collection.mkdir(parents=True,exist_ok=True)
    board.save(collection/'single_buildings.png')
    print(collection/'single_buildings.png',flush=True)


if __name__=='__main__':main()
