"""Read the final DMC NBT once to make an actual view and both floor plans."""
import argparse,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from presentation import render

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    a,pal=render.load(args.world/'open_yard_01.nbt')
    render.view(a,pal,render.Textures(args.jar),args.assets/'actual.png','DMC 二层监控制造场 01')
    render.plans(a,pal,[1,7],args.assets/'plan.png','DMC 地面／二层')
    print('Saved actual view and both floor plans; NBT unchanged.')

if __name__=='__main__':main()
