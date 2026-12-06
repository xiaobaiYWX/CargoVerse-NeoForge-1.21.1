"""Pre-export construction guards for future multiview structure scripts.

These helpers operate on the small V builder used by the structure generators.
They prevent detail placement from silently damaging the already-built envelope.
"""


def _air(v, x, y, z):
    return v.get(x, y, z) == 'air'


def bay_centres(axes):
    """Return integer bay centres; reject uneven spans with no exact centre."""
    axes = tuple(axes)
    assert len(axes) >= 2 and all(b > a for a, b in zip(axes, axes[1:])), axes
    centres = []
    for left, right in zip(axes, axes[1:]):
        assert (right - left) % 2 == 0, ('bay has no block-centred midpoint', left, right)
        centres.append((left + right) // 2)
    return centres


def hanging_lamp(v, x, y, z, drop=0, chain='chain'):
    """Place a hanging lantern only in empty cells below a real support."""
    assert drop >= 0
    cells = [(x, y, z)] + [(x, y + n, z) for n in range(1, drop + 1)]
    assert all(_air(v, *cell) for cell in cells), ('lamp would replace structure', cells)
    support_y = y + drop + 1
    assert not _air(v, x, support_y, z), ('hanging lamp has no support', x, support_y, z)
    for n in range(1, drop + 1):
        v.put(x, y + n, z, chain)
    v.put(x, y, z, 'lantern[hanging=true,waterlogged=false]')


def wall_lamp(v, x, y, z, support):
    """Place a lantern beside a wall without replacing the wall cell."""
    sx, sy, sz = support
    assert _air(v, x, y, z), ('wall lamp would replace structure', x, y, z)
    assert not _air(v, sx, sy, sz), ('wall lamp support is missing', support)
    assert abs(x - sx) + abs(y - sy) + abs(z - sz) == 1, ('support is not adjacent', support)
    v.put(x, y, z, 'lantern[hanging=false,waterlogged=false]')


def sealed_slab_edge(v, axis, fixed, start, end, y, slab_state, backing_state):
    """Build a thin eave with a full backing course so no half-block slot remains."""
    assert axis in ('x', 'z') and end >= start and y > 0
    if axis == 'x':
        v.box(start, y - 1, fixed, end, y - 1, fixed, backing_state)
        v.box(start, y, fixed, end, y, fixed, slab_state)
    else:
        v.box(fixed, y - 1, start, fixed, y - 1, end, backing_state)
        v.box(fixed, y, start, fixed, y, end, slab_state)


def assert_local_symmetry(v, bounds, axis='x', material_sensitive=False, ignore=()):
    """Check one explicitly symmetric feature, without constraining the whole building."""
    x1, y1, z1, x2, y2, z2 = bounds
    assert axis in ('x', 'z')
    ignored = set(ignore)
    for y in range(y1, y2 + 1):
        for z in range(z1, z2 + 1):
            for x in range(x1, x2 + 1):
                mx, mz = (x1 + x2 - x, z) if axis == 'x' else (x, z1 + z2 - z)
                a, b = v.get(x, y, z), v.get(mx, y, mz)
                if a.split('[')[0] in ignored or b.split('[')[0] in ignored:
                    continue
                same = a == b if material_sensitive else ((a == 'air') == (b == 'air'))
                assert same, ('local symmetry mismatch', bounds, (x, y, z), (mx, y, mz), a, b)
