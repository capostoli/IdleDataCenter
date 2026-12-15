# Idle Data Center: 3D icon set

Every icon is modelled from scratch in `build_icons.py` using bpy/bmesh primitives, bevel modifiers and bezier tubes. The script uses no downloaded assets. Blender 5.1 renders the icons headless with EEVEE.

## Regenerate

Run from this `art/` folder:

```sh
"C:\Program Files\Blender Foundation\Blender 5.1\blender.exe" -b --factory-startup -P build_icons.py
```

This rebuilds all 26 `renders/<name>.png` files (512x512 RGBA, transparent background) and then `renders/contact_sheet.png`. The contact sheet step calls the system `python` because Pillow is not in Blender's bundled Python.

Options go after `--`:

| Command | Effect |
| --- | --- |
| `... -P build_icons.py -- gen7_fusion trophy` | Renders only the named icons, then rebuilds the contact sheet |
| `... -P build_icons.py -- gen7_fusion --no-sheet` | Renders one icon and skips the contact sheet (fastest way to iterate) |
| `... -P build_icons.py -- --list` | Lists the icon names |
| `--out DIR` / `--samples N` / `--res N` | Sets the output folder (default `renders/`), EEVEE samples (default 64) and resolution (default 512) |
| `python build_icons.py --sheet` | Builds only the contact sheet with the system Python and Pillow |
| `python build_icons.py --webp DIR [names]` | Exports app drawables (see below). Add `--sheet` to also rebuild the contact sheet |

A full run of all 26 icons takes about 15 s on an RTX 4060 once the shader cache is warm (about 12 s of that is rendering). The first run on a machine takes about 30 s more while EEVEE compiles its shaders.

## App drawables (WebP)

The app ships the icons as 256x256 RGBA WebP files in `app/src/main/res/drawable-nodpi/`. The gen icons drop their suffix (`gen0_laptop` becomes `art_gen0.webp`). Every other icon keeps its full name (`perk_alumni` becomes `art_perk_alumni.webp`). Export with the system Python, naming only the icons you changed so the other drawables are left alone:

```sh
python build_icons.py --webp ../app/src/main/res/drawable-nodpi perk_alumni rocket
```

Each file is a Pillow LANCZOS downscale saved with `save(dst, "WEBP", quality=90, method=6)`, about 8-25 KB.

## Icons

- **Generators:** `gen0_laptop`, `gen1_workstation`, `gen2_rack`, `gen3_cluster`, `gen4_datahall`, `gen5_campus`, `gen6_fab`, `gen7_fusion`, `gen8_orbital`, `gen9_dyson`
- **General:** `citation`, `research`, `viral`, `trophy`
- **Perks:** `perk_peer_review` (magnifier over a checked sheet), `perk_head_start` (checkered flag), `perk_alumni` (mortarboard), `perk_grants` (pen, document and wax seal), `perk_press` (megaphone), `perk_night_shift` (coffee mug and moon), `perk_retention` (gift box), `perk_procurement` (box robot)
- **Viral boosts:** `boost_hype` (flame), `boost_overclock` (lightning bolt), `boost_grant` (coin stack)
- **Other:** `rocket`. It points straight up with no exhaust because the game draws the flame.

## Style rig (shared by every icon)

- **Camera:** orthographic, 36 deg yaw from the front and 29 deg elevation. For each icon the camera is re-centred and its ortho scale set so the model's larger projected extent fills 80% of the frame.
- **Lights:** four sun lights. A warm key from front-left casts soft shadows. There is also a cool low fill, a cool rim from behind and a faint top light. A soft gradient world (navy to slate) provides ambient fill. All base materials add a subtle cool fresnel rim so silhouettes separate from #0A0E1A / #121829. Two icons also have a practical light inside the model: RGB lighting inside the workstation and the star in the Dyson icon.
- **Materials:** matte "clay" Principled materials in off-white, bone, slate, steel, navy and graphite. Emissive accents use the app palette: teal #4FE3C1, amber #FFC857, violet #B69CFF and orange #FF8A3D.
- **Colour management:** the view transform is Standard, so a surface emitting at strength 1 shows its exact palette hex.
- **Bloom:** EEVEE in 5.1 has no bloom setting. Emissive materials write their glow into an AOV called `glow`, and the compositor runs a Glare (Bloom) node on that AOV and adds the result back. The glow's brightness is also added to alpha, so the halo survives in the transparent PNG.
- **Ground shadow:** grounded icons get an invisible floor that keeps only the darkening caused by the model. It works by sending a diffuse shader through Shader to RGB and turning the shadowed amount into alpha. The space icons (`gen8_orbital`, `gen9_dyson`), `viral`, `boost_hype`, `boost_overclock` and `rocket` float, so they have no floor. `perk_alumni` and `perk_press` hover just above their shadow.

## Adding an icon

1. Write a `build_<name>()` function. By convention the model's front faces -Y, it stands on z = 0 and it is roughly 3 units across.
2. Build the parts with the `MB` mesh builder (`box`, `cyl`, `sphere`, `ico`, `torus`, `prism`, `puff`, `lathe`), `tube()` (its optional `radii` tapers the tube) and the `mat_*` helpers. `smooth_outline()` turns a few control points into a smooth outline for `puff`/`prism` while keeping chosen corners pointed. The flame uses it.
3. Return `(shadow_radius, (x, y))` to get a ground shadow, or `None` for a floating model.
4. Add the name to `ICONS` and `BUILDERS`.
