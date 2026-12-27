# Cave Story+ (2026) (KAGE) support

The 2026 update of Cave Story+ uses a new engine (referred to as KAGE in the
executable's RTTI) and moves saves to CBOR files and resources to loose `data/`
files.

## Save files

| File | Format |
| --- | --- |
| `Profile-<Mode>-<slot>.dat` | CBOR map, one save slot |
| `Save.dat` | CBOR map, global options and unlock lists |
| `Profile.dat` | New binary compatibility container. Still starts with `Do041220`, but is **not** a Cave Story+ (2011) profile |
| `Profile-<Mode>-<slot>.dat` of size `0x680` | New compact binary slot (converted saves from older versions) |

Format detection is content-based (`backend/profile/ProfileFormatDetector`).
Cave Story (freeware) and Cave Story+ (2011) profiles are recognized by their exact structure and by the `FLAG`
marker at `0x218`. The new binary files store it at `0x27C`; the container is
detected as `KAGE_BINARY`, the compact slot as `KAGE_BINARY_SLOT`, and both are
deliberately refused until their read/write behavior is confirmed.

### CBOR slot

Root keys observed in `Profile-StoryMode-2.dat`:

- `code` — array of 8 integers spelling `Do041220`;
- `stage`, `music`, `direct`, `x`, `y` — map, song, direction, position.
  `x`/`y` are fixed-point pixels (`pixel * 256`);
- `life`, `max_life` — multi-element arrays; the editor maps element 0 to
  current/max HP;
- `select_arms`, `equip`, `arms`, `arms_lvl` — 8 weapon entries. `arms[]` has
  `code` and `max_num`; `arms_lvl[0][]` has `level`, `exp`, `num`. The second
  `arms_lvl` row is preserved unchanged;
- `items` — 32 entries `{code, count}`. The editor edits `code`; `count` is
  preserved;
- `flags` — 10000 booleans;
- `permit_mapping` — 128 map flags;
- `permitstage` — 8 entries `{index, event}`;
- `counter`, `wii_time`, `difficulty` — play counter, Unix timestamp,
  difficulty string (`normal`/`easy`/`hard`);
- `star`, `boost_cnt`, `character`, `mimiga_mask`, `unit`, `select_item`, `a`
  and any unknown keys are preserved as-is.

The CBOR codec keeps map insertion order and re-encodes only values that were
edited. Unknown keys and unknown sub-keys survive a save.

### CBOR Save.dat

`options` contains scalar options (`music_volume`, `sfx_volume`, `language`,
`developer_mode`, `modern_speed`, `shared_health_bar`, `rumble_enabled`,
`unlock_notifications`, `music_mode`, `framebuffer_shader`, `graphics`,
`flags1`, `music_bits`) and the root contains `CostumeUnlocks` (64),
`arms_ever_obtained` (256) and `items_ever_obtained` (256). Sizes are taken
from the file. `flags1` is a byte of flags; bit 0 is the Seasonal Art toggle
inverted (`1` = off, `0` = on; the game computes the option as
`NOT flags1 & 1`), and other bits must be preserved.

`beat_hell` is a plain CBOR boolean (not inverted): `false` by default and
set to `true` once the best-ending credits sequence (`<STC` in
StoryMode/CurlyStory) runs. It satisfies the `"best ending"` expansion
requirement (Boss Attack, Sanctuary Time Attack, Wind Fortress), so it is the
"Beat Bloodstained Sanctuary" flag and can be edited in Save.dat.

Known option values: `music_mode` is a `data/Music/Soundtrack` folder name
(`Organya`, `CaveStory+`, `Remastered`, `Famitracks`, `Ridiculon`);
`framebuffer_shader` is
a `data/Shader` folder name (`Stretch`, `Sharp`, `CRT-Curved`, `CRT-Flat`);
`graphics` is a `data/Graphic` folder name (`Classic`, `Neo-Classic`) or empty
for the default style; `language` is the integer runtime language index
(`0` = English, `1` = Japanese; must be a CBOR integer, not a string — the
`0`/`2` ids in `data/StringTable.sta` are internal table ids and are not the
value stored in `Save.dat`).

## Resources

Select `CaveStory+.exe` (or `data/Setting.json`) via *Load Game Resources...*.
A directory is treated as a 2026 installation when `data/Stage/Table` and
`data/Setting.json` exist.

- Maps: `data/Stage/Table/<id>/Metadata.json` provides `name`, `map`, `parts`,
  `back`, `bkType` and `npc`.
- PXM: `XPXM` has a 10-byte header and 16-bit tile IDs; some files still use
  the legacy `PXM` layout with 8-bit IDs and are supported as a fallback.
- Tileset: `data/Stage/Prt<parts>.1.png`; backgrounds: `data/<back>.1.png`.
  `.0.png` images and `Graphic/Classic` are used as scaled-up fallbacks.
- PXA: `data/Stage/<parts>.pxa`, used for background/foreground layering.
- PXE entities and Lua NPC scripts are not drawn yet: the old `npc.tbl`
  metadata does not exist in the 2026 layout.
