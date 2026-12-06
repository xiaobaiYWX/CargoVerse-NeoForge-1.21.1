"""Render the published NBT with local Minecraft/CargoVerse models and textures.

Usage: python render-ground-stations.py <minecraft-client.jar> [G01 G02 ...]
No editor templates are modified. Block-entity renderers are simplified explicitly.
"""
import importlib
import importlib.util
import argparse
import io
import json
import sys
import zipfile
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

TOOLS = Path(__file__).resolve().parent
PROJECT = TOOLS.parents[1]
WORKSPACE = PROJECT.parent
sys.path.insert(0, str(TOOLS))
base = importlib.import_module('render-reference-models')
reader = importlib.import_module('analyze-reference-nbt')
spec = importlib.util.spec_from_file_location('textured_preview', TOOLS / 'experiments/airship-reference-unrestricted/render.py')
textured = importlib.util.module_from_spec(spec)
spec.loader.exec_module(textured)
FONT = 'C:/Windows/Fonts/msyh.ttc'
AIR = reader.AIR


class Models(textured.Textures):
    def __init__(self, jar, asset_jars=()):
        super().__init__(jar)
        self.asset_jars = [zipfile.ZipFile(file) for file in asset_jars]
        self.simplified = set()
        self.colors = {}

    def local(self, key):
        for directory in ('src/main/resources', 'src/generated/resources'):
            file = PROJECT / directory / key
            if file.is_file():
                return file
        return None

    @lru_cache(None)
    def resource(self, key):
        file = self.local(key)
        if file:
            return json.loads(file.read_text('utf-8'))
        for jar in self.asset_jars:
            try:
                return json.loads(jar.read(key))
            except KeyError:
                pass
        return super().resource(key)

    @lru_cache(None)
    def bitmap(self, ref):
        if ref.startswith('flat:'):
            return Image.new('RGBA', (16, 16), self.colors[ref] + (255,))
        if ref.startswith('tint:'):
            source = np.array(self.bitmap(ref[5:])).copy()
            source[:, :, :3] = (source[:, :, :3].astype(float) * np.array([.52, .77, .35])).astype(np.uint8)
            return Image.fromarray(source)
        ns, key = ref.split(':', 1) if ':' in ref else ('minecraft', ref)
        file = self.local(f'assets/{ns}/textures/{key}.png')
        if file:
            image = Image.open(file).convert('RGBA')
            return image.crop((0, 0, image.width, min(image.width, image.height)))
        for jar in self.asset_jars:
            try:
                image = Image.open(io.BytesIO(jar.read(f'assets/{ns}/textures/{key}.png'))).convert('RGBA')
                return image.crop((0, 0, image.width, min(image.width, image.height)))
            except KeyError:
                pass
        try:
            return super().bitmap(ref)
        except KeyError:
            self.simplified.add('texture:' + ref)
            return Image.new('RGBA', (16, 16), (130, 145, 143, 255))

    @lru_cache(None)
    def mesh(self, name, properties):
        if name in AIR:
            return [], False
        ns, key = name.split(':', 1)
        props = dict(properties)
        data = self.resource(f'assets/{ns}/blockstates/{key}.json')
        selected = []
        for condition, variant in data.get('variants', {}).items():
            if self.match(dict(v.split('=') for v in condition.split(',') if v), props):
                selected.append(variant[0] if isinstance(variant, list) else variant)
                break
        for part in data.get('multipart', []):
            if self.match(part.get('when', {}), props):
                selected.append(part['apply'][0] if isinstance(part['apply'], list) else part['apply'])
        partial_models = {
            'container_loader': 'container_loader/complete', 'cargo_unloader': 'cargo_unloader/complete',
            'trade_point_information_cabinet': 'trade_point_information_cabinet/complete',
            'warehouse_input_information_cabinet': 'warehouse_information_cabinet/body',
            'warehouse_output_information_cabinet': 'warehouse_information_cabinet/body',
        }
        if ns == 'cargoverse' and key in partial_models:
            if props.get('part') != 'controller':
                return [], False
            # JSON model rotation is clockwise; the renderer uses YP's opposite sign.
            selected = [{'model': 'cargoverse:block/' + partial_models[key],
                         'y': {'north': 0, 'east': 90, 'south': 180, 'west': 270}[props['facing']]}]
        polygons, opaque, empty = [], False, False
        for variant in selected:
            model = self.model(variant['model'])
            textures, elements = model.get('textures', {}), model.get('elements', [])
            empty |= 'elements' in model and not elements
            if len(elements) == 1 and elements[0].get('from') == [0, 0, 0] and elements[0].get('to') == [16, 16, 16]:
                opaque |= not any(k in name for k in ('glass', 'leaves', 'water', 'ice'))
            for element in elements:
                lo, hi = element['from'], element['to']
                for face, face_spec in element.get('faces', {}).items():
                    normal = base.NORMAL[face]
                    vertices = [tuple(lo[i] + p[i] * (hi[i] - lo[i]) for i in range(3)) for p in base.FACES[face]]
                    rotation = element.get('rotation')
                    if rotation:
                        vertices = [base.rotate(v, rotation['axis'], rotation['angle'], rotation['origin'], rotation.get('rescale', False)) for v in vertices]
                        normal = base.rotate(normal, rotation['axis'], rotation['angle'])
                    for axis in ('x', 'y'):
                        if variant.get(axis):
                            vertices = [base.rotate(v, axis, variant[axis], (8, 8, 8)) for v in vertices]
                            normal = base.rotate(normal, axis, variant[axis])
                    ref = self.resolve(face_spec['texture'], textures)
                    if 'tintindex' in face_spec:
                        ref = 'tint:' + ref
                    uv = face_spec.get('uv')
                    if uv is None:
                        uv = [lo[0], 16-hi[1], hi[0], 16-lo[1]] if face in ('north', 'south') else (
                            [lo[2], 16-hi[1], hi[2], 16-lo[1]] if face in ('east', 'west') else [lo[0], lo[2], hi[0], hi[2]])
                    order = [3, 2, 1, 0] if face not in ('up', 'down') else [0, 1, 2, 3]
                    polygons.append((np.array([vertices[i] for i in order], float)/16,
                                     np.array(normal), ref, tuple(uv), face_spec.get('rotation', 0)))
        if not polygons and not empty:
            self.simplified.add(name)
            for vertices, normal, color in self.geometry(name, properties):
                ref = 'flat:' + ','.join(map(str, color))
                self.colors[ref] = color
                polygons.append((np.array(vertices), np.array(normal), ref, (0, 0, 16, 16), 0))
        return polygons, opaque


def view(root, models, title, reverse=False):
    w, h, d = root['size']
    palette = root['palette']
    meshes = [models.mesh(s['Name'], tuple(sorted(s.get('Properties', {}).items()))) for s in palette]
    positions = {tuple(b['pos']): b['state'] for b in root['blocks'] if palette[b['state']]['Name'] not in AIR}
    extent = max(w, d)
    target = np.array([w/2, h*.35, d/2])
    eye = target + np.array([-1.45 if reverse else 1.45, 1.35, -1.65 if reverse else 1.65])*extent
    forward = target-eye
    forward /= np.linalg.norm(forward)
    right = np.cross([0, 1, 0], forward)
    right /= np.linalg.norm(right)
    up = np.cross(forward, right)
    basis = np.array([right, up, forward])
    light = np.array([-.4, 1., .25])
    light /= np.linalg.norm(light)
    polygons = []
    for (x, y, z), sid in positions.items():
        offset = np.array([x, y, z])
        for vertices, normal, ref, uv, rotation in meshes[sid][0]:
            if np.dot(normal, eye-offset-.5) <= 0:
                continue
            dx, dy, dz = np.rint(normal).astype(int)
            boundary = any(abs(normal[i]) > .99 and np.all(np.abs(vertices[:, i] - (1 if normal[i] > 0 else 0)) < .001) for i in range(3))
            neighbor = positions.get((x+dx, y+dy, z+dz))
            if boundary and neighbor is not None and (meshes[neighbor][1] or neighbor == sid and 'glass' in palette[sid]['Name']):
                continue
            coords = (vertices+offset-eye) @ basis.T
            projection = np.stack((coords[:, 0]/coords[:, 2], -coords[:, 1]/coords[:, 2]), axis=1)
            shade = .67+.32*max(0, np.dot(normal, light))
            polygons.append((float(coords[:, 2].mean()), projection, ref, uv, rotation, int(shade*100)))
    points = np.concatenate([p[1] for p in polygons])
    lo, hi = points.min(axis=0), points.max(axis=0)
    width, height = 1200, 900
    scale = min((width-70)/(hi[0]-lo[0]), (height-175)/(hi[1]-lo[1]))
    shift = np.array([width/2, 115+(height-175)/2])-(hi+lo)/2*scale
    image = Image.new('RGBA', (width, height), '#e6e9e8')
    for _, vertices, ref, uv, rotation, shade in sorted(polygons, key=lambda p: -p[0]):
        points = vertices*scale+shift
        low = np.floor(points.min(axis=0)).astype(int)
        high = np.ceil(points.max(axis=0)).astype(int)+1
        tw, th = (high-low).tolist()
        if min(tw, th) < 1:
            continue
        local = points-low
        texture = models.shaded(ref, uv, rotation, shade)
        src = np.array([[0, 0], [texture.width, 0], [texture.width, texture.height]], float)
        dest = np.c_[local[:3], np.ones(3)]
        if abs(np.linalg.det(dest)) < .0001:
            continue
        coeff = np.linalg.solve(dest, src)
        patch = texture.transform((tw, th), Image.Transform.AFFINE, tuple(coeff[:, 0])+tuple(coeff[:, 1]), Image.Resampling.NEAREST)
        mask = Image.new('L', (tw, th))
        ImageDraw.Draw(mask).polygon([tuple(p) for p in local], fill=255)
        patch.putalpha(Image.fromarray(np.minimum(np.array(mask), np.array(patch.getchannel('A')))))
        image.alpha_composite(patch, tuple(map(int, low)))
    draw = ImageDraw.Draw(image)
    draw.text((28, 20), title + (' · 背侧' if reverse else ' · 收发场侧'), font=ImageFont.truetype(FONT, 27), fill='#283b40')
    draw.text((28, 62), f'实际尺寸 {w} × {h} × {d}  /  X × Y × Z', font=ImageFont.truetype(FONT, 18), fill='#576a6f')
    draw.text((28, 864), '发布 NBT 与本地模型纹理 · 离线预览，非游戏截图 · 特殊方块实体简化', font=ImageFont.truetype(FONT, 16), fill='#576a6f')
    return image.convert('RGB')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('jar', type=Path)
    parser.add_argument('codes', nargs='*')
    parser.add_argument('--asset-jar', type=Path, action='append', default=[])
    args = parser.parse_args()
    manifest = json.loads((WORKSPACE/'CargoVerse-Assets/structures/tradepoints/manifest.json').read_text('utf-8'))
    models = Models(args.jar, args.asset_jar)
    selection = set(args.codes)
    sites = sorted([s for s in manifest['structures'] if '/ground_station/' in s['definition'] and (not selection or s['code'] in selection)], key=lambda s: s['code'])
    thumbnails = []
    for site in sites:
        file = PROJECT/'src/main/resources/data/cargoverse/structure'/(site['template'].split(':', 1)[1]+'.nbt')
        root = reader.read_nbt(file)
        title = site['code'] + ' ' + site['name']
        front, rear = view(root, models, title), view(root, models, title, True)
        sheet = Image.new('RGB', (2400, 900))
        sheet.paste(front, (0, 0))
        sheet.paste(rear, (1200, 0))
        output = (WORKSPACE/site['design']).parent/'assets/structure_preview.png'
        output.parent.mkdir(parents=True, exist_ok=True)
        sheet.save(output, optimize=True)
        thumbnails.append(front.resize((600, 450)))
        print(json.dumps({'code': site['code'], 'preview': str(output)}, ensure_ascii=False), flush=True)
    report = PROJECT/'build/ground-stations-20261004'
    report.mkdir(parents=True, exist_ok=True)
    overview = Image.new('RGB', (1200, ((len(thumbnails)+1)//2)*450), '#e6e9e8')
    for i, image in enumerate(thumbnails):
        overview.paste(image, ((i % 2)*600, (i//2)*450))
    overview.save(report/'previews.png')
    (report/'preview-report.json').write_text(json.dumps({'stations': len(sites), 'simplified': sorted(models.simplified)}, ensure_ascii=False, indent=2), 'utf-8')


if __name__ == '__main__':
    main()
