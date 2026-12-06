"""Two generic airbag lift components derived from one concept board."""
import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'container-manufacturing'))
from blocks import V, slab, wall


RIB_X = {3, 8, 12, 16, 21}


def in_envelope(x, y, z, cy):
    return ((x - 12) / 12) ** 2 + ((y - cy) / 5) ** 2 + ((z - 6) / 6) ** 2 <= 1.0


def envelope(v, cy):
    """Solid stepped gas cell; ribs alter surface cells only, never cut the skin."""
    cells = {(x, y, z) for x in range(25) for y in range(cy - 5, cy + 6) for z in range(13)
             if in_envelope(x, y, z, cy)}
    for x, y, z in cells:
        surface = any((x + dx, y + dy, z + dz) not in cells
                      for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))
        material = 'white_wool' if y >= cy else 'light_gray_wool'
        if surface and y == cy:
            material = 'spruce_planks'
        if surface and x in RIB_X:
            material = 'deepslate_tiles'
        v.put(x, y, z, material)
    # Restrained identification patches occupy surface positions, away from ribs.
    for x in (6, 18):
        for z in (0, 12):
            if (x, cy, z) in cells:
                v.put(x, cy, z, 'cyan_terracotta')


def upper_suspension(jar):
    v = V(25, 13, jar, 'upper_suspension_airbag_01', '上方悬吊式气囊')
    v.levels = []
    envelope(v, 11)
    # Continuous lower keel touches the envelope at Y=6.
    v.box(2, 5, 5, 22, 6, 7, 'deepslate_bricks')
    v.box(3, 5, 4, 21, 5, 8, slab('dark_oak', 'top'))
    # Four mounting feet share Y=0. Each chain connects through a lateral frame to the keel.
    for x in (5, 19):
        v.box(x - 1, 5, 3, x + 1, 5, 9, 'polished_deepslate')
        for z in (3, 9):
            v.box(x - 1, 0, z - 1, x + 1, 0, z + 1, 'smooth_stone')
            v.box(x, 1, z, x, 1, z, 'deepslate_bricks')
            v.box(x, 2, z, x, 4, z, 'chain[axis=y,waterlogged=false]')
            # Short side brackets keep the chain from appearing attached to fabric alone.
            v.put(x - 1, 4, z, wall('polished_deepslate', east='low', up=False))
            v.put(x + 1, 4, z, wall('polished_deepslate', west='low', up=False))
    # End caps and service panels sit on the keel rather than replacing gas-cell blocks.
    for x in (2, 22):
        v.box(x, 5, 4, x, 7, 8, 'dark_oak_planks')
        v.put(x, 6, 6, 'waxed_copper_grate')
    v.reserve('bottom_mounts', [4, 0, 2, 20, 0, 10])
    return v.finish(), {
        'face': '-Y',
        'contact': [[4, 0, 2, 6, 0, 4], [4, 0, 8, 6, 0, 10],
                    [18, 0, 2, 20, 0, 4], [18, 0, 8, 20, 0, 10]],
        'note': '四个 3×3 安装脚底面同高；平台屋面紧贴局部 Y=-1。'
    }


def lower_support(jar):
    v = V(25, 13, jar, 'lower_support_airbag_01', '下方承载式气囊')
    v.levels = []
    envelope(v, 5)
    # Rails rest against the upper curvature; four transverse cradles tie them together.
    v.box(2, 9, 3, 22, 9, 3, 'deepslate_bricks')
    v.box(2, 9, 9, 22, 9, 9, 'deepslate_bricks')
    for x in (3, 9, 15, 21):
        v.box(x, 9, 3, x, 10, 9, 'polished_deepslate')
        v.box(x - 1, 11, 5, x + 1, 12, 7, 'deepslate_bricks')
        v.box(x - 1, 13, 5, x + 1, 13, 7, 'smooth_stone')
        # Copper service strip is added to the outside of each load post.
        v.put(x, 11, 4, 'waxed_copper_grate')
        v.put(x, 11, 8, 'waxed_copper_grate')
    # Lengthwise top ties ensure the pads are one load frame, not four isolated posts.
    v.box(3, 11, 4, 21, 11, 4, slab('dark_oak', 'top'))
    v.box(3, 11, 8, 21, 11, 8, slab('dark_oak', 'top'))
    v.reserve('top_mounts', [2, 13, 5, 22, 13, 7])
    return v.finish(), {
        'face': '+Y',
        'contact': [[2, 13, 5, 4, 13, 7], [8, 13, 5, 10, 13, 7],
                    [14, 13, 5, 16, 13, 7], [20, 13, 5, 22, 13, 7]],
        'note': '四个 3×3 顶部承载座同高；平台底层位于局部 Y=14。'
    }


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--out', type=Path, required=True)
    args = p.parse_args()
    records = []
    for make in (upper_suspension, lower_support):
        v, mount = make(args.jar)
        item = v.save(args.out)
        item['id'] = 'cargoverse:common/platform_lift/' + v.name
        item['mount'] = mount
        records.append(item)
        print(item['id'], item['size'], item['solid_blocks'], flush=True)
    work = Path(__file__).resolve().parent / 'work'
    work.mkdir(exist_ok=True)
    (work / 'airbags.json').write_text(json.dumps(records, ensure_ascii=False, indent=2), encoding='utf-8')


if __name__ == '__main__':
    main()
