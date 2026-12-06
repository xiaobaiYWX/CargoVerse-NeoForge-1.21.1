"""A single NBT read for the final presentation; no structure mutation."""
import argparse,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from presentation import render

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    a,pal=render.load(args.world/'open_yard_01.nbt')
    render.view(a,pal,render.Textures(args.jar),args.assets/'actual.png','SPL 双层物流制造场 01')
    render.plans(a,pal,[1,8],args.assets/'plan.png','SPL 首层／二层')
    print('Saved actual view and two floor plans; NBT unchanged.')

if __name__=='__main__':main()
