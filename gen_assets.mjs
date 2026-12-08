// Generates every textual/PNG asset of the Kensei mod. Run:  node tools/gen_assets.mjs
// (Outputs are committed too; this script exists so they can be tweaked & regenerated.)
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { fileURLToPath } from 'node:url';

const ROOT = path.join(path.dirname(fileURLToPath(import.meta.url)), '..', 'src', 'main', 'resources');
const ASSETS = path.join(ROOT, 'assets', 'kensei');
const DATA = path.join(ROOT, 'data');

function write(file, content) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, content);
}
const json = (file, obj) => write(file, JSON.stringify(obj, null, 2) + '\n');

// ---------------------------------------------------------------- tiny PNG encoder
const crcTable = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; }
  return t;
})();
const crc32 = (buf) => { let c = 0xffffffff; for (const b of buf) c = crcTable[(c ^ b) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
class Img {
  constructor(w, h) { this.w = w; this.h = h; this.px = new Uint8Array(w * h * 4); }
  set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.px[i] = c[0]; this.px[i + 1] = c[1]; this.px[i + 2] = c[2]; this.px[i + 3] = c[3] ?? 255; }
  rect(x, y, w, h, c) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.set(x + i, y + j, c); }
  save(file) {
    const raw = Buffer.alloc((this.w * 4 + 1) * this.h);
    for (let y = 0; y < this.h; y++) {
      raw[y * (this.w * 4 + 1)] = 0;
      Buffer.from(this.px.buffer, y * this.w * 4, this.w * 4).copy(raw, y * (this.w * 4 + 1) + 1);
    }
    const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(this.w, 0); ihdr.writeUInt32BE(this.h, 4); ihdr[8] = 8; ihdr[9] = 6;
    const png = Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
    write(file, png);
  }
}

const BLACK = [14, 10, 12], INK = [24, 18, 20], RED = [150, 18, 28], DRED = [92, 10, 20], BLOOD = [120, 4, 14],
  GOLD = [168, 132, 52], DGOLD = [110, 84, 34], CLOTH = [150, 128, 96], DCLOTH = [100, 84, 62], WOOD = [52, 36, 30], LWOOD = [84, 62, 48],
  IRON = [70, 70, 76];

// ---------------------------------------------------------------- textures
const T = (p) => path.join(ASSETS, 'textures', p);

// white square used (tinted by vertex colour) for code-drawn effects & closed-eyes layer
{ const i = new Img(4, 4); i.rect(0, 0, 4, 4, [255, 255, 255, 255]); i.save(T('entity/solid.png')); }

// old katana (Kensei's starting weapon): patches picked by the 3D model's UVs
{
  const i = new Img(16, 16);
  i.rect(0, 0, 4, 4, WOOD);       // dark wood blade
  i.rect(4, 0, 4, 4, DCLOTH);     // old wrapped cloth
  i.rect(8, 0, 4, 4, IRON);       // tsuba
  i.rect(12, 0, 4, 4, LWOOD);     // chipped edge
  i.set(1, 1, LWOOD); i.set(2, 2, INK); i.set(5, 1, CLOTH); i.set(6, 2, [70, 56, 40]);
  i.save(T('item/old_katana.png'));
}

// charm: jade-gold talisman with red tassel
{
  const i = new Img(16, 16);
  i.rect(6, 1, 4, 2, RED); i.rect(7, 3, 2, 1, DRED);
  i.rect(3, 4, 10, 8, GOLD);
  i.rect(4, 5, 8, 6, DGOLD);
  i.rect(5, 6, 6, 4, [40, 120, 90]);
  i.rect(7, 7, 2, 2, [190, 235, 210]);
  i.rect(7, 12, 2, 3, RED); i.set(7, 15, DRED); i.set(8, 15, DRED);
  i.save(T('item/sword_immortal_charm.png'));
}

// scabbard (glossy black lacquer, red band)
{
  const i = new Img(16, 16);
  for (let k = 0; k < 14; k++) { const x = 2 + k, y = 13 - k; i.rect(x, y, 2, 2, k % 5 === 2 ? RED : BLACK); i.set(x + 1, y, [60, 60, 70]); }
  i.rect(1, 13, 2, 2, GOLD); i.rect(13, 1, 2, 2, GOLD);
  i.save(T('item/aurorakan_scabbard.png'));
}

// hilt (black-red braided cord, aged guard)
{
  const i = new Img(16, 16);
  for (let k = 0; k < 10; k++) { const x = 4 + k, y = 11 - k; i.rect(x, y, 2, 2, k % 2 ? RED : BLACK); }
  i.rect(11, 2, 4, 4, DGOLD); i.rect(12, 3, 2, 2, BLACK);
  i.rect(2, 11, 3, 3, BLACK);
  i.save(T('item/aurorakan_hilt.png'));
}

// journal
{
  const i = new Img(16, 16);
  i.rect(3, 2, 10, 12, [60, 36, 28]); i.rect(4, 3, 8, 10, [96, 62, 44]);
  i.rect(3, 2, 2, 12, BLACK);
  i.rect(7, 6, 4, 4, RED); i.rect(8, 7, 2, 2, DRED);
  i.rect(5, 13, 7, 1, [210, 190, 150]);
  i.save(T('item/aurorakan_journal.png'));
}

// Aurorakan geo texture 32x32:
//  [0..8 , 0..11]  handle wrap (black / red diamonds)     [10..28, 0..5] tsuba (old crest)
//  [0..28, 12..21] blade (jet black ancient wood)          [0..8 , 22..30] blood (deep red)
{
  const i = new Img(32, 32);
  i.rect(0, 0, 32, 32, [0, 0, 0, 0]);
  for (let y = 0; y < 11; y++) for (let x = 0; x < 8; x++) i.set(x, y, (x + y) % 4 < 2 ? BLACK : RED);
  for (let y = 0; y < 5; y++) for (let x = 10; x < 28; x++) i.set(x, y, (x + y) % 6 === 0 ? GOLD : (x % 3 === 0 ? DGOLD : INK));
  for (let y = 12; y < 22; y++) for (let x = 0; x < 30; x++) i.set(x, y, (x * 7 + y * 3) % 11 === 0 ? [34, 28, 30] : [8, 6, 8]);
  for (let y = 22; y < 31; y++) for (let x = 0; x < 9; x++) i.set(x, y, (x + y) % 5 === 0 ? [170, 10, 20] : BLOOD);
  i.save(T('item/aurorakan.png'));
}

// ---------------------------------------------------------------- 3D old katana (vanilla json model)
{
  const faces = (u) => Object.fromEntries(['north', 'east', 'south', 'west', 'up', 'down'].map((f) => [f, { uv: u, texture: '#0' }]));
  const W = [0, 0, 4, 4], C = [4, 0, 8, 4], M = [8, 0, 12, 4], L = [12, 0, 16, 4];
  const el = (from, to, uv) => ({ from, to, faces: faces(uv) });
  const elements = [
    el([7.2, 0, 7.2], [8.8, 7.6, 8.8], C),              // grip (old wrapped cloth)
    el([7.1, -1, 7.1], [8.9, 0, 8.9], M),               // pommel
    el([5.8, 7.6, 6.6], [10.2, 8.5, 9.4], M),           // tsuba
    el([7.6, 8.5, 7.4], [8.4, 13.0, 8.6], W),           // blade segments (stepped curve)
    el([7.6, 13.0, 7.3], [8.4, 17.0, 8.5], W),
    el([7.6, 17.0, 7.1], [8.4, 21.0, 7.8], W),          // chipped section: edge half is cut away higher up
    el([7.6, 17.0, 7.8], [8.4, 19.0, 8.3], L),
    el([7.6, 21.0, 6.8], [8.4, 25.0, 8.0], W),
    el([7.7, 25.0, 6.4], [8.3, 28.0, 7.6], W),
    el([7.8, 28.0, 6.1], [8.2, 29.6, 7.0], L),          // tip
  ];
  json(path.join(ASSETS, 'models/item/old_katana.json'), {
    textures: { '0': 'kensei:item/old_katana', particle: 'kensei:item/old_katana' },
    texture_size: [16, 16],
    elements,
    display: {
      thirdperson_righthand: { rotation: [0, -90, 55], translation: [0, 2, 1], scale: [0.6, 0.6, 0.6] },
      firstperson_righthand: { rotation: [0, -90, 25], translation: [1.1, 2.5, 1.1], scale: [0.55, 0.55, 0.55] },
      gui: { rotation: [0, 0, 45], translation: [0, -2, 0], scale: [0.5, 0.5, 0.5] },
      ground: { scale: [0.4, 0.4, 0.4] },
      fixed: { rotation: [0, 0, 0], scale: [1, 1, 1] },
    },
  });
}

// ---------------------------------------------------------------- Aurorakan GeckoLib model
{
  const SEG = 5, segH = 5.2;
  const zoff = [0, -0.2, -0.6, -1.2, -2.0];
  const rot = [0, -3, -6, -9, -12];
  const bladeUV = [[0, 12], [7, 12], [14, 12], [21, 12], [0, 17]];
  const bladeCubes = [], bloodCubes = [];
  for (let i = 0; i < SEG; i++) {
    const y0 = 1 + i * segH;
    bladeCubes.push({ origin: [-0.5, y0, zoff[i] - 1.1], size: [1, segH, 2.2], pivot: [0, y0, zoff[i]], rotation: [rot[i], 0, 0], uv: bladeUV[i] });
    bloodCubes.push({ origin: [-0.68, y0 - 0.1, zoff[i] - 1.28], size: [1.36, segH + 0.2, 2.56], pivot: [0, y0, zoff[i]], rotation: [rot[i], 0, 0], uv: [0, 22] });
  }
  const yt = 1 + SEG * segH;
  bladeCubes.push({ origin: [-0.4, yt, -3.0 - 0.6], size: [0.8, 3, 1.3], pivot: [0, yt, -2.4], rotation: [-16, 0, 0], uv: [14, 17] });
  bloodCubes.push({ origin: [-0.56, yt - 0.1, -3.0 - 0.75], size: [1.12, 3.2, 1.6], pivot: [0, yt, -2.4], rotation: [-16, 0, 0], uv: [0, 22] });

  const geo = {
    format_version: '1.12.0',
    'minecraft:geometry': [{
      description: { identifier: 'geometry.aurorakan', texture_width: 32, texture_height: 32, visible_bounds_width: 4, visible_bounds_height: 4, visible_bounds_offset: [0, 1, 0] },
      bones: [
        { name: 'root', pivot: [0, 0, 0] },
        { name: 'handle', parent: 'root', pivot: [0, 0, 0], cubes: [{ origin: [-1, -9, -1], size: [2, 9, 2], uv: [0, 0] }, { origin: [-1.3, -9.6, -1.3], size: [2.6, 0.8, 2.6], uv: [10, 0] }] },
        { name: 'tsuba', parent: 'root', pivot: [0, 0, 0], cubes: [{ origin: [-2.5, 0, -2], size: [5, 1, 4], uv: [10, 0] }] },
        { name: 'blade', parent: 'root', pivot: [0, 1, 0], cubes: bladeCubes },
        { name: 'blood', parent: 'blade', pivot: [0, 1, 0], cubes: bloodCubes },
      ],
    }],
  };
  json(path.join(ASSETS, 'geo/item/aurorakan.geo.json'), geo);

  const anim = {
    format_version: '1.8.0',
    animations: {
      // sealed: blood hidden, blade breathes slightly
      'animation.aurorakan.sealed_idle': {
        loop: true, animation_length: 4,
        bones: {
          blood: { scale: { '0.0': [0.001, 0.001, 0.001] } },
          root: { position: { '0.0': [0, 0, 0], '2.0': [0, 0.12, 0], '4.0': [0, 0, 0] } },
        },
      },
      // unseal ("เปิดผนึก"): blade shudders, thick dark-red liquid creeps from guard to tip
      'animation.aurorakan.unseal': {
        animation_length: 2.6,
        bones: {
          blood: { scale: { '0.0': [1, 0.001, 1], '0.5': [1, 0.04, 1], '1.0': [1, 0.3, 1], '1.8': [1, 0.78, 1], '2.5': [1, 1, 1] } },
          root: { rotation: { '0.0': [0, 0, 0], '0.2': [0, 0, -3], '0.4': [0, 0, 3], '0.6': [0, 0, -2], '0.8': [0, 0, 1.5], '1.0': [0, 0, 0] } },
          tsuba: { position: { '0.0': [0, 0, 0], '0.4': [0, 0.2, 0], '0.8': [0, 0, 0] } },
        },
      },
      // unsealed: liquid coats the blade, slow pulse
      'animation.aurorakan.unsealed_idle': {
        loop: true, animation_length: 2,
        bones: {
          blood: { scale: { '0.0': [1, 1, 1], '1.0': [1.07, 1, 1.07], '2.0': [1, 1, 1] } },
          root: { position: { '0.0': [0, 0, 0], '1.0': [0, 0.08, 0], '2.0': [0, 0, 0] } },
        },
      },
    },
  };
  json(path.join(ASSETS, 'animations/item/aurorakan.animation.json'), anim);

  // item model for a GeckoLib item + hand/GUI transforms (tweak visually in-game)
  json(path.join(ASSETS, 'models/item/aurorakan.json'), {
    parent: 'builtin/entity',
    display: {
      thirdperson_righthand: { rotation: [-80, 0, 0], translation: [0, 3, 2], scale: [0.55, 0.55, 0.55] },
      thirdperson_lefthand: { rotation: [-80, 0, 0], translation: [0, 3, 2], scale: [0.55, 0.55, 0.55] },
      firstperson_righthand: { rotation: [-60, 20, 0], translation: [3, 2, 2], scale: [0.5, 0.5, 0.5] },
      firstperson_lefthand: { rotation: [-60, -20, 0], translation: [-3, 2, 2], scale: [0.5, 0.5, 0.5] },
      gui: { rotation: [0, 0, 45], translation: [0, 0, 0], scale: [0.42, 0.42, 0.42] },
      ground: { translation: [0, 2, 0], scale: [0.4, 0.4, 0.4] },
      fixed: { rotation: [0, 0, 0], scale: [1, 1, 1] },
      head: { translation: [0, 0, 0], scale: [0.6, 0.6, 0.6] },
    },
  });
}

// ---------------------------------------------------------------- flat item models, eggs, altar
const flat = (name, tex) => json(path.join(ASSETS, 'models/item', `${name}.json`), { parent: 'minecraft:item/generated', textures: { layer0: `kensei:item/${tex ?? name}` } });
flat('sword_immortal_charm'); flat('aurorakan_scabbard'); flat('aurorakan_hilt'); flat('aurorakan_journal');
json(path.join(ASSETS, 'models/item/kensei_spawn_egg.json'), { parent: 'minecraft:item/template_spawn_egg' });
json(path.join(ASSETS, 'models/item/hero_golem_spawn_egg.json'), { parent: 'minecraft:item/template_spawn_egg' });
json(path.join(ASSETS, 'models/item/shrine_altar.json'), { parent: 'kensei:block/shrine_altar' });
json(path.join(ASSETS, 'models/block/shrine_altar.json'), {
  parent: 'minecraft:block/cube_bottom_top',
  textures: { top: 'minecraft:block/chiseled_polished_blackstone', side: 'minecraft:block/polished_blackstone_bricks', bottom: 'minecraft:block/polished_blackstone_bricks' },
});
json(path.join(ASSETS, 'blockstates/shrine_altar.json'), { variants: { '': { model: 'kensei:block/shrine_altar' } } });

// ---------------------------------------------------------------- sounds (placeholders -> vanilla events)
const ev = (name, volume = 1, pitch = 1) => ({ name, type: 'event', volume, pitch });
const sounds = {
  slash1: ev('minecraft:entity.player.attack.sweep', 1, 1.2),
  slash2: ev('minecraft:entity.player.attack.strong', 0.9, 1.3),
  slash3: ev('minecraft:entity.player.attack.crit', 1, 1.0),
  shadow_step: ev('minecraft:entity.enderman.teleport', 0.5, 1.7),
  counter: ev('minecraft:item.trident.return', 0.8, 1.6),
  air_step: ev('minecraft:entity.phantom.flap', 0.8, 1.6),
  crescent: ev('minecraft:item.trident.throw', 1, 1.3),
  storm: ev('minecraft:entity.phantom.swoop', 1, 1.2),
  iai: ev('minecraft:item.trident.riptide_1', 1, 1.5),
  summon: ev('minecraft:block.beacon.activate', 1, 1.2),
  formation: ev('minecraft:block.beacon.power_select', 1, 0.8),
  ultimate: ev('minecraft:entity.lightning_bolt.thunder', 1, 1.2),
  roar: ev('minecraft:entity.ravager.roar', 1, 1.1),
  dawn: ev('minecraft:entity.warden.sonic_boom', 1, 1.1),
  unseal: ev('minecraft:block.respawn_anchor.charge', 1, 0.6),
  aurora_wave: ev('minecraft:entity.warden.attack_impact', 1, 1.2),
  spirit_call: ev('minecraft:entity.vex.charge', 1, 0.7),
  pet: ev('minecraft:entity.chicken.ambient', 0.6, 0.55),
  charm: ev('minecraft:entity.player.levelup', 0.6, 1.5),
  death_music: ev('minecraft:music_disc.mellohi', 1, 1),
  death_wave: ev('minecraft:entity.wither.break_block', 1.5, 0.7),
  golem_roar: ev('minecraft:entity.ravager.roar', 1.4, 0.55),
  golem_slam: ev('minecraft:entity.iron_golem.attack', 1.4, 0.5),
  golem_explode: ev('minecraft:entity.generic.explode', 1.5, 0.7),
  golem_throw: ev('minecraft:entity.iron_golem.attack', 1.0, 0.7),
};
json(path.join(ASSETS, 'sounds.json'), Object.fromEntries(Object.entries(sounds).map(([k, v]) => [k, { category: 'neutral', sounds: [v], subtitle: `subtitles.kensei.${k}` }])));

// ---------------------------------------------------------------- lang
const en = {
  'itemGroup.kensei': 'Kensei',
  'item.kensei.kensei_spawn_egg': 'Kensei Spawn Egg',
  'item.kensei.hero_golem_spawn_egg': 'Hero Golem Spawn Egg',
  'item.kensei.sword_immortal_charm': 'Sword Immortal Charm',
  'item.kensei.old_katana': 'Old Dark Wooden Katana',
  'item.kensei.aurorakan_scabbard': 'Aurorakan Scabbard',
  'item.kensei.aurorakan_hilt': 'Aurorakan Hilt',
  'item.kensei.aurorakan_journal': 'Aurorakan Journal',
  'item.kensei.aurorakan': 'Aurorakan',
  'block.kensei.shrine_altar': 'Shrine Altar',
  'entity.kensei.kensei': 'Kensei',
  'entity.kensei.disciple': 'Kensei Disciple',
  'entity.kensei.master_spirit': 'Master Spirit',
  'entity.kensei.ancestor_shadow': 'Ancestor Shadow',
  'entity.kensei.hero_golem': 'Hero Golem',
  'entity.kensei.slash_wave': 'Slash Wave',
  'death.attack.kensei_strike': '%1$s was cut down',
  'death.attack.kensei_strike.player': '%1$s was cut down by %2$s',
  'death.attack.kensei_pierce': '%1$s was pierced by a blade wave',
  'death.attack.kensei_pierce.player': '%1$s was pierced by %2$s',
};
const th = {
  ...en,
  'item.kensei.kensei_spawn_egg': 'ไข่เสก Kensei',
  'item.kensei.hero_golem_spawn_egg': 'ไข่เสกโกเล็มวีรบุรุษ',
  'item.kensei.sword_immortal_charm': 'เครื่องรางเซียนดาบ',
  'item.kensei.old_katana': 'คาตานะไม้สีเข้มเก่า',
  'item.kensei.aurorakan_scabbard': 'ฝักดาบอรุณขาน',
  'item.kensei.aurorakan_hilt': 'ด้ามดาบอรุณขาน',
  'item.kensei.aurorakan_journal': 'บันทึกอรุณขาน',
  'item.kensei.aurorakan': 'อรุณขาน',
  'block.kensei.shrine_altar': 'แท่นศาลเจ้า',
  'entity.kensei.disciple': 'ศิษย์ของ Kensei',
  'entity.kensei.master_spirit': 'วิญญาณอาจารย์',
  'entity.kensei.ancestor_shadow': 'เงาบรรพบุรุษ',
  'entity.kensei.hero_golem': 'โกเล็มวีรบุรุษ',
  'entity.kensei.slash_wave': 'คลื่นดาบ',
};
for (const k of Object.keys(sounds)) { en[`subtitles.kensei.${k}`] = k.replace(/_/g, ' '); th[`subtitles.kensei.${k}`] = k.replace(/_/g, ' '); }
json(path.join(ASSETS, 'lang/en_us.json'), en);
json(path.join(ASSETS, 'lang/th_th.json'), th);

// ---------------------------------------------------------------- data: damage types + tags
json(path.join(DATA, 'kensei/damage_type/kensei_strike.json'), { exhaustion: 0.0, message_id: 'kensei_strike', scaling: 'never' });
json(path.join(DATA, 'kensei/damage_type/kensei_pierce.json'), { exhaustion: 0.0, message_id: 'kensei_pierce', scaling: 'never' });
// REQUIRED: all damage types of this mod are in bypasses_cooldown (multi-hit on the same tick works)
json(path.join(DATA, 'minecraft/tags/damage_type/bypasses_cooldown.json'), { replace: false, values: ['kensei:kensei_strike', 'kensei:kensei_pierce'] });
json(path.join(DATA, 'minecraft/tags/damage_type/bypasses_armor.json'), { replace: false, values: ['kensei:kensei_pierce'] });

const opt = (id) => ({ id, required: false });   // boss mod is NOT required
const FG = {
  forgotten_one: opt('forgotten_guardian:forgotten_one'),
  ancient: opt('forgotten_guardian:ancient_guardian'),
  true: opt('forgotten_guardian:true_guardian'),
  sheep: opt('forgotten_guardian:great_sheep'),
};
const tag = (name, values) => json(path.join(DATA, 'kensei/tags/entity_types', `${name}.json`), { replace: false, values });
tag('bosses', ['minecraft:wither', 'minecraft:ender_dragon', FG.forgotten_one, FG.ancient, FG.true]);
tag('extra_hostile', [FG.forgotten_one, FG.ancient, FG.true]);   // team must see these as enemies
tag('true_guardian', [FG.true]);                                  // takes only 25% from Kensei / disciples / golem
tag('never_attack', [FG.sheep]);                                  // great_sheep must never be hit

console.log('assets generated in', ROOT);
