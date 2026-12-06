"""Geometry helpers only; each station defines its own plan from its concept."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / 'container-manufacturing'))
from blocks import V, slab, stair, wall, ring


def log(kind='spruce', axis='y', stripped=True):
    return f'{"stripped_" if stripped else ""}{kind}_log[axis={axis}]'


def shell(v, r, floor, eave, material, frame=None, floor_mat='spruce_planks'):
    x1, z1, x2, z2 = r
    v.box(x1, floor, z1, x2, floor, z2, floor_mat)
    v.box(x1, floor+1, z1, x2, eave, z2, material)
    v.box(x1+1, floor+1, z1+1, x2-1, eave, z2-1, 'air')
    if frame:
        for x in (x1, x2):
            for z in (z1, z2):
                v.box(x, floor+1, z, x, eave, z, frame)
        ring(v, r, eave, frame)


def opening(v, x1, x2, z, y1, y2, material='glass'):
    """Caller specifies a bay already measured between structural posts."""
    v.box(x1, y1, z, x2, y2, z, material)


def doors(v, x, z, floor, wood='spruce', width=2, facing='south'):
    for i in range(width):
        for dy, half in ((1, 'lower'), (2, 'upper')):
            v.put(x+i, floor+dy, z,
                  f'{wood}_door[facing={facing},half={half},hinge={"left" if i==0 else "right"},open=false,powered=false]')


def gable(v, r, eave, roof, fill, frame=None):
    """Ridge follows X. Solid triangular end walls close stair/roof junctions."""
    x1, z1, x2, z2 = r
    mid = (z1+z2)//2
    for z in range(z1, z2+1):
        rise = min(z-z1, z2-z)
        y = eave+rise
        for x in (x1+1, x2-1):
            if rise:
                v.box(x, eave, z, x, y-1, z, fill)
        if z == mid and (z2-z1)%2 == 0:
            v.box(x1, y, z, x2, y, z, slab(roof))
        else:
            v.box(x1, y, z, x2, y, z, stair(roof, 'south' if z<=mid else 'north'))
        # End fascia stays attached to the full-height gable wall underneath.
        if frame and rise > 1:
            for x in (x1+1, x2-1):
                v.put(x, y-1, z, frame)


def shed(v, r, floor, eave, post, roof, rise_to_north=True, step=3):
    """Open lean-to, with continuous beams and a deliberately shallow roof."""
    x1, z1, x2, z2 = r
    for x in (x1+1, x2-1):
        for z in (z1+1, z2-1):
            rise = (z2-z)//step if rise_to_north else (z-z1)//step
            v.box(x, floor+1, z, x, eave+rise-1, z, post)
    for z in range(z1, z2+1):
        rise = (z2-z)//step if rise_to_north else (z-z1)//step
        y = eave+rise
        v.box(x1, y, z, x2, y, z, slab(roof, 'top'))
        if z in (z1+1, z2-1):
            v.box(x1+1, y-1, z, x2-1, y-1, z, post)
        if z<z2:
            next_rise = (z2-z-1)//step if rise_to_north else (z+1-z1)//step
            if next_rise != rise:
                low = min(rise, next_rise)+eave
                # Vertical riser seals the two roof levels instead of leaving a half gap.
                v.box(x1, low, z if rise>next_rise else z+1, x2, low, z if rise>next_rise else z+1, slab(roof, 'double'))


def safe_lantern(v, x, y, z, hanging=True):
    assert v.get(x, y, z) in ('air', 'structure_void'), ('lamp collision', x,y,z)
    support = v.get(x, y+1 if hanging else y-1, z)
    assert support not in ('air', 'structure_void'), ('unsupported lamp', x,y,z)
    v.put(x, y, z, f'lantern[hanging={str(hanging).lower()},waterlogged=false]')


def post_lamp(v, x, z, floor=2, kind='cobblestone'):
    v.box(x, floor+1, z, x, floor+2, z, wall(kind))
    safe_lantern(v, x, floor+3, z, hanging=False)


def sill(v, x1, x2, z, y, material='stone_brick'):
    v.box(x1, y, z, x2, y, z, slab(material, 'top'))


def tank(v, cx, cz, radius, bottom, top, skin='smooth_quartz', band='polished_andesite'):
    """Small closed octagonal tank; no fluids or free supplies."""
    for z in range(cz-radius, cz+radius+1):
        for x in range(cx-radius, cx+radius+1):
            dx, dz = abs(x-cx), abs(z-cz)
            if max(dx,dz)<=radius and dx+dz<=radius*2-1:
                v.box(x, bottom, z, x, top, z, skin)
                for y in (bottom, top):
                    v.put(x, y, z, band)
    v.put(cx, top+1, cz, slab('smooth_stone'))


def preserve_exterior(v, interior_boxes):
    """Keep terrain outside relevant enclosed rooms; clear only explicit volumes."""
    empty = v.sid('structure_void')
    v.a[v.a == 0] = empty
    for x1,y1,z1,x2,y2,z2 in interior_boxes:
        region = v.a[y1:y2+1,z1:z2+1,x1:x2+1]
        region[region == empty] = 0
