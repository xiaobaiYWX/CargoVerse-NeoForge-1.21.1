"""Final single-main-building layouts, following single_reference.png per station."""
import argparse
import json
from pathlib import Path
import numpy as np
from build import (V, slab, stair, wall, ring, log, shell, doors, gable, gable_z,
                   safe_lantern, post_lamp, preserve_exterior, base, footings,
                   window_z, window_x, beam, brace, leaf, bench, porch, hip,
                   empty_barrel, chimney, front_path, frame_front)

HERE=Path(__file__).resolve().parent


def fence(v,x1,x2,z,y=3,wood='spruce'):
    for x in range(x1,x2+1):
        v.put(x,y,z,f'{wood}_fence[east=true,west=true,north=false,south=false,waterlogged=false]')


def bedgreens(v,points):
    for x,z in points:leaf(v,x,z)


def g09(v):
    from g09_refined import construct
    return construct(v)


def g10(v):
    from g10_refined import construct
    return construct(v)


def g11(v):
    from g11_refined import construct
    return construct(v)


def g12(v):
    from g12_refined import construct
    return construct(v)


def g13(v):
    from g13_refined import construct
    return construct(v)


def g14(v):
    from g14_refined import construct
    return construct(v)


def g15(v):
    from g15_refined import construct
    return construct(v)


def g16(v):
    from g16_refined import construct
    return construct(v)


def main():
    p=argparse.ArgumentParser();p.add_argument('--jar',type=Path,required=True);p.add_argument('--world',type=Path,required=True)
    args=p.parse_args();records=[]
    prepared=[]
    for spec in json.loads((HERE/'single-designs.json').read_text(encoding='utf8')):
        print('Authoring',spec['id'],flush=True)
        v=V(24,22,args.jar,'building',spec['title'])
        clear=globals()[spec['id']](v)
        # Editing deliveries keep all empty cells as air; structure void is added manually later.
        v.finish()
        folder=args.world/'trade_points'/spec['cat']/'ground_station'/spec['slug']
        out=folder/'building.nbt'
        if out.exists():raise FileExistsError(f'Existing template will not be overwritten: {out}')
        prepared.append((v,spec,clear,folder,out))
    # Finish all authoring before writing; partial batches are not left on authoring failure.
    for v,spec,clear,folder,out in prepared:
        report=v.save(folder)
        report.update(id=spec['id'],title=spec['title'],category=spec['cat'],slug=spec['slug'],
                      structure_id=f'cargoverse:trade_points/{spec["cat"]}/ground_station/{spec["slug"]}/building',
                      relative_file=out.relative_to(args.world).as_posix(),empty_space='air')
        report['solid_blocks']=int(np.count_nonzero(v.a[:v.h]))
        records.append(report);print(spec['id'],report['size'],report['solid_blocks'],flush=True)
    (HERE/'work').mkdir(exist_ok=True)
    (HERE/'work/buildings.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf8')


if __name__=='__main__':main()
