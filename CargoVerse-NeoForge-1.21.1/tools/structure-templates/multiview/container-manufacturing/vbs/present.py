"""Read the final VBS NBT once. Apply fixed foliage display tints to vanilla grayscale textures."""
import argparse,sys
from functools import lru_cache
from pathlib import Path
from PIL import Image,ImageChops
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from presentation import render

class VegetationTextures(render.Textures):
    @lru_cache(None)
    def bitmap(self,ref):
        im=super().bitmap(ref)
        key=ref.split('/')[-1]
        tint=(110,163,58) if key=='oak_leaves' else ((135,181,76) if key in ('fern','large_fern_top','large_fern_bottom') else None)
        return ImageChops.multiply(im,Image.new('RGBA',im.size,(*tint,255))) if tint else im

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    a,pal=render.load(args.world/'open_yard_01.nbt')
    render.view(a,pal,VegetationTextures(args.jar),args.assets/'actual.png','VBS 绿植高台制造场 01')
    render.plans(a,pal,[1,7],args.assets/'plan.png','VBS 地面／二层')
    print('Saved actual view and floor plans; NBT unchanged. Foliage tint is illustrative.')

if __name__=='__main__':main()
