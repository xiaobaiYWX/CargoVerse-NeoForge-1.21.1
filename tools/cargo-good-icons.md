# CargoGood UI icon assets

Runtime asset: `src/main/resources/assets/cargoverse/textures/gui/cargo_goods/none.png`.

The 32×32 RGBA question mark is a UI-only final fallback. It does not replace
`textures/block/decal/cargo_class/none.png`, the physical container's empty-crate decal.
Existing goods without `icon` show the question mark, never a CargoClass decal. New PNGs can be
supplied by resource packs and referenced via the optional CargoGood `icon` field.

All GUI callers use `client.gui.CargoGoodIcon.render(...)` or `renderGrid(...)`.
The component owns icon lookup, transformed/clipped hit testing and vanilla deferred
name tooltips. CargoClass only owns physical container decals; there is no class-based
UI fallback. Missing art retains the specific CargoGood's name on hover.

## Default asset provenance

Created with the built-in image generation tool (not the CLI), then mechanically
exported to 32×32 with nearest-neighbour sampling, preserving transparency.
The original generated image is retained outside the project; runtime only uses
the packaged PNG, with no dependency on its original location.

Final generation prompt:

> Use case: stylized-concept. Asset type: Minecraft mod game UI fallback icon, a static square transparent PNG. Primary request: one large readable question mark "?" centered, and NOTHING else. Crisp minimalist pixel art designed on a 32x32 pixel grid, hard square pixel edges, thick cream-white question mark with thin dark brown outline and subtle gold bottom-right pixel shadow to be legible on dark brown and black UI panels. Flat front-facing 2D, no perspective, no crate, no badge, no frame, no letters, no numbers, no watermark. Transparent alpha background, not a checkerboard illustration. Generous transparent padding 3 grid pixels on all sides; the entire question mark including separate dot fits in the canvas. Output a square image suitable for a 32x32 game texture; keep pixel-grid geometry extremely simple.

## Export helper

From the mod project root, using an existing source PNG:

```powershell
./tools/Resize-CargoGoodIcon.ps1 -Source '<source.png>' -Destination '<new-destination.png>'
```

The helper preserves the source and refuses to overwrite an existing destination.
It only resizes and exports art; it does not generate new art or fetch images.

`CargoGoodIconResourcesTest` checks the packaged fallback's size, alpha, visible
strokes and separation from world decals. In-game GUI 5x readability, resource-pack
reloads and multiplayer catalog sync still require manual acceptance.
