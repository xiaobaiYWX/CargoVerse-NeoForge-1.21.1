"""Read the delivered tower once for the exterior and floor-plan presentation."""
import argparse,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from presentation import render

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    a,pal=render.load(args.world/'control_tower_01.nbt')
    render.view(a,pal,render.Textures(args.jar),args.assets/'actual.png','SPL 圆柱物流塔台 01')
    render.plans(a,pal,[1,7,12],args.assets/'plan.png','SPL 塔台')
    print('Saved exterior and plans; NBT unchanged.')

if __name__=='__main__':main()
