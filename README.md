# Kensei (modid `kensei`, package `com.kensei`)
Minecraft 1.20.1 · Forge 47.3.0 · Java 17 · GeckoLib 4.4.9 · AAA Particles 1.4.x (optional, reflection)

> **สถานะตรงไปตรงมา:** โค้ดชุดนี้ถูกเขียนในสภาพแวดล้อมที่ **ไม่มี Java/Gradle** จึง **ยังไม่เคยคอมไพล์และยังไม่เคยรันในเกม**
> ต้องให้ GitHub Actions (`.github/workflows/build.yml`) บิลด์ครั้งแรก แล้วแก้ error คอมไพล์ที่อาจเหลืออยู่ (คาดว่ามีเล็กน้อย — ชื่อคลาส/ซิกเนเจอร์ของ Forge/GeckoLib ที่เขียนจากความจำ)
> ที่ตรวจแล้วจริง: แอสเซ็ตทั้งหมดถูกสร้างและ PNG เปิดได้ (`node tools/gen_assets.mjs`)

## Build
```
git init && git add . && git commit -m init && git push     # แล้วดู Actions -> artifact "kensei-jar"
# หรือในเครื่อง (ต้องมี JDK 17 + Gradle 8.8):  gradle build   -> build/libs/kensei-0.1.0.jar
```
ต้องติดตั้งในเกม: Forge 47.x, **GeckoLib 4.4+**, (แนะนำ) **AAA Particles 1.20.1** + Architectury API 9.2.14

## หลักการสำคัญ
* Kensei / ศิษย์ / วิญญาณอาจารย์ / เงาบรรพบุรุษ **สืบทอดจาก `Chicken` ของ vanilla** และใช้ `ChickenModel` + `textures/entity/chicken.png` เดิม
  (ไม่มีการออกแบบตัวใหม่, ไม่มีเกราะ) เพิ่มแค่เลเยอร์ "คาบดาบ" (`BeakItemLayer`) ที่ตามหัว
* ทุก damage type (`kensei:kensei_strike`, `kensei:kensei_pierce`) อยู่ใน tag `minecraft:bypasses_cooldown` (`pierce` อยู่ใน `bypasses_armor` ด้วย)
* ทุกสกิล/ระเบิดใช้ `KenseiUtil.hit()` → ไม่โดนเจ้าของ/เพื่อน/ศิษย์/โกเล็ม/สัตว์เลี้ยง, ไม่ทำลายบล็อก (ไม่มี `Explosion`)
* มอดบอส (`forgotten_guardian`) ใช้ผ่าน **entity-type tag แบบ optional** (`data/kensei/tags/entity_types/*.json`, `"required": false`) — ไม่มีโค้ดอ้างอิงมอดบอสเลย
  * `bosses`, `extra_hostile` (ทีมเห็นเป็นศัตรู), `true_guardian` (ลดเหลือ 25%), `never_attack` (`great_sheep`)

## 7 ขั้นตอน — ไฟล์ / วิธีทดสอบ / สิ่งที่ยังไม่ได้ทดสอบ
> ทั้ง 7 ขั้นอยู่ในโค้ดเดียวกันแล้ว แต่ **ไม่มีขั้นไหนผ่านการบิลด์/ทดสอบจริง**

### (1) โมเดลและการต่อสู้
ไฟล์: `entity/KenseiBase, KenseiEntity, ai/*`, `client/KenseiChickenModel|Renderer, BeakItemLayer, ClosedEyesLayer`, `models/item/old_katana.json`
ทดสอบ: `/give @p kensei:kensei_spawn_egg` → เสกไก่ ดูว่าเป็นไก่ปกติคาบดาบไม้ขวางปาก · ใช้ไข่เสกซอมบี้ใกล้ ๆ → Kensei ฟัน 3 ครั้ง (35) เว้น ≥10 tick
· ตีมัน 20 ครั้ง ดูว่าหลบ ~65% (ผู้เล่นตี Kensei ไม่ได้ ให้ใช้ skeleton ยิง) · ก้าวเงา/สวนกลับ/เหยียบอากาศ (ยืนบนที่สูงล่อ phantom/ยืนบนบล็อกสูง)
**ยังไม่ได้ทดสอบ:** ตำแหน่ง/มุมดาบในปาก, ตำแหน่งแถบ "หลับตา" บนหน้าไก่ (เดาพิกัด), ชื่อ part ของ `ChickenModel` (`head`,`beak`,`red_thing`,`right_wing`,`left_wing`)

### (2) สกิล
ไฟล์: `skill/KenseiSkills.java` (คลื่นจันทร์เสี้ยว, พายุขนนก, อิไอผ่าฟ้า, เรียกศิษย์, ค่ายกลเซียน, ดาบเดียวสยบฟ้า + เสียงขันสยบทัพ/อรุณเบิกฟ้า),
`entity/SlashWaveEntity`, `AllyChickenEntity`, `util/StunManager`
ทดสอบ: `/data modify entity @e[type=kensei:kensei,limit=1] Health set value 140` (ต่ำกว่า 30%) ให้ใช้ดาบเดียวสยบฟ้า · ดูคูลดาวน์ใน `KenseiSkills.Skill`
**ยังไม่ได้ทดสอบ:** ทุกสกิลในเกมจริง, สมดุลการเลือกสกิล

### (3) ภารกิจรับเข้าทีม
ไฟล์: `quest/KenseiQuests`, `event/CommonEvents` (spawn ในหมู่บ้านทะเลทราย), `net/QuestPacket`, HUD ใน `client/ClientSetup`
ทดสอบ: ไข่เสก Kensei → คลิกขวา (รับภารกิจ) → ฆ่ามอนสเตอร์ 100 (ดูตัวนับบนจอ) → คลิกขวาอีกครั้ง ได้เครื่องราง · มือเปล่าคลิกขวา = ตาม/รอ
· ย่อ+มือเปล่า = ลูบหัว · ถือเครื่องรางคลิกขวาที่ Kensei = ใส่ (ฟื้น 8/วิ) · ย่อ+ขนนก = ขอคืน
**ยังไม่ได้ทดสอบ:** การเกิด 1 ตัว/โลกในหมู่บ้านทะเลทราย (`StructureManager.getStructureAt`), การวาร์ปข้ามมิติ

### (4) ความตายและคัตซีน
ไฟล์: `quest/KenseiCutscene`, `net/CutscenePacket`, `client/ClientHooks|ClientEvents|ClientSetup`
ทดสอบ: ให้ Kensei ที่เป็นศิษย์เลือด 1 แล้วให้ skeleton ยิงจนถึงจุดตาย (หรือยิงดาเมจแรง) → กล้องไป Kensei + ซูม + แถบดำ + คำสั่งเสีย + เพลง + คลื่น 1000
**ข้อจำกัด:** Minecraft 1.20.1 ไม่มี `/tick rate` และไม่ใช้ Mixin → "เวลาช้าลง" ทำแบบจำลอง = แช่แข็งมอนสเตอร์รอบ ๆ + กล้องซูมช้า + Kensei หมุนช้า (ไม่ใช่ slow-motion ทั้งเกม)
เพลงเศร้าตอนนี้เป็นเสียงแทนที่ (`music_disc.mellohi`) — ใส่ไฟล์ของคุณที่ `assets/kensei/sounds/` แล้วแก้ `sounds.json`
**ยังไม่ได้ทดสอบ:** ทั้งหมดของขั้นนี้

### (5) อรุณขาน
ไฟล์: `item/AurorakanItem` (GeckoLib), `geo/item/aurorakan.geo.json`, `animations/item/aurorakan.animation.json`, `quest/ShrineBuilder`, `block/ShrineAltarBlock`, `item/JournalItem`
ทดสอบ: ลูบหัว 3 วันในเกม (`/time add 24000` สลับลูบ) → ได้บันทึก · `/give @p kensei:aurorakan_scabbard` และ `kensei:aurorakan_hilt` · อ่านบันทึก (สร้างศาลเจ้า) → คลิกขวาแท่นตอนรุ่งสาง (`/time set 23500`)
· ดูคลิปดวล · ชนะแล้ว Kensei ถืออรุณขานฟัน 110 · ถ้าแพ้ได้ของคืน ท้าใหม่วันรุ่งขึ้น (`/time set 24500`) · `/give @p kensei:aurorakan` ทดสอบฝั่งผู้เล่น
**ส่วนที่ต่างจากโจทย์ (บอกตรง ๆ):** ศาลเจ้า **ไม่ใช่โครงสร้าง worldgen** (ต้องใช้ไฟล์ NBT จาก structure block) แต่ถูก *สร้างด้วยโค้ดตอนอ่านบันทึกครั้งแรก* บนจุดสูงสุดใกล้ biome ภูเขาที่ใกล้ที่สุด
· "หัวหน้า Pillager" = Pillager ที่เป็น patrol leader / สวมธง (ไม่ได้ผูกกับโครงสร้างด่านโดยเฉพาะ)
**ยังไม่ได้ทดสอบ:** transform ท่าถือ/GUI ของโมเดล (ต้องปรับตาในเกม), การไหลของของเหลวสีแดง, พฤติกรรมดวลทั้งหมด

### (6) โกเล็มวีรบุรุษ
ไฟล์: `entity/HeroGolemEntity`  ทดสอบ: ไข่ `hero_golem_spawn_egg` + มอนสเตอร์/ฟานทอม ดูทุบพื้น/คำราม/ส่ง Kensei/ระเบิดตอนตาย (บอส 100)
โมเดลใช้ vanilla iron golem ขยาย 1.15 เท่า (ยังไม่มีเท็กซ์เจอร์ใหม่)

### (7) เอฟเฟกต์
ไฟล์: `client/fx/Fx, AaaBridge, CodeFx`  — ลำดับ: AAA `.efkefc` (ถ้ามี) → ไม่มีก็วาดรอยฟัน/วงแหวน/เสาแสงด้วยโค้ด (ดำ-แดงเมื่อเป็นอรุณขาน)
AAA เรียกผ่านรีเฟลกชัน (`ParticleEmitterInfo`, `AAALevel.addParticle`) → บิลด์ผ่านแม้ไม่มี AAA · **ทิศ/มุมหมุนของ effek ยังไม่ได้ยืนยัน**

## Effect files you need to prepare  (`assets/kensei/effeks/<name>.efkefc`)
เวอร์ชันดำ-แดงของอรุณขานตั้งชื่อ `<name>_aurora.efkefc` (ไม่ทำก็ได้ จะใช้ไฟล์ปกติ)

| ไฟล์ | ใช้ตอนไหน |
|---|---|
| `slash_1` `slash_2` `slash_3` | ฟันปกติครั้งที่ 1/2/3 |
| `counter_slash` | สวนกลับ |
| `shadow_step` · `dodge_afterimage` | ก้าวเงา · ภาพติดตาตอนหลบ |
| `air_step` | เหยียบอากาศ / กระโดดสองชั้น |
| `crescent_cast` · `crescent_wave` | คลื่นจันทร์เสี้ยว (ตอนปล่อย · ตัวคลื่นที่วิ่ง) |
| `storm_spin` | พายุขนนก |
| `iai_line` · `iai_afterimage` | อิไอผ่าฟ้า (เส้นพุ่ง · ภาพติดตา) |
| `summon_circle` · `summon_poof` | เรียกศิษย์ (วงเวทย์ · ควันตอนเกิด/หาย) |
| `formation_array` · `formation_slash` | ค่ายกลเซียน (ค่ายกล · รอยฟันของศิษย์) |
| `ultimate_sky` · `ultimate_slash` | ดาบเดียวสยบฟ้า |
| `roar_shout` | เสียงขันสยบทัพ |
| `dawn_warning` · `dawn_pillar` | อรุณเบิกฟ้า (วงเตือน · เสาแสงแดง) |
| `giant_wave` | คลื่นดาบยักษ์ 1000 ตอนตาย |
| `pet_glow` | ลูบหัว / รับเข้าทีม |
| `unseal_mist` · `blood_mist` | เปิดผนึก (ปล่อยหมอก · หมอกแดงดำจากหยดเลือดที่พื้น) |
| `aurora_wave_cast` | คลื่นอรุณ (ผู้เล่น) |
| `spirit_summon` · `spirit_slash` | วิญญาณอาจารย์ |
| `golem_roar` `golem_slam` `golem_throw` `golem_explosion` | โกเล็ม |

## Sound events (ใส่ .ogg ของคุณใน `assets/kensei/sounds/` แล้วแก้ `sounds.json`; ตอนนี้ชี้ไปเสียง vanilla แทนที่)
`slash1 slash2 slash3 shadow_step counter air_step crescent storm iai summon formation ultimate roar dawn unseal aurora_wave spirit_call pet charm death_music death_wave golem_roar golem_slam golem_explode golem_throw`

## ไฟล์ที่ต้องปรับ/ทำเองภายหลัง
* ไฟล์ `.efkefc` ทั้งหมด (ด้านบน) · เสียงจริง · เท็กซ์เจอร์โกเล็มวีรบุรุษ
* ปรับ `display` transform ใน `models/item/aurorakan.json` ตามที่เห็นในเกม · ปรับ `BeakItemLayer` ถ้าดาบไม่อยู่ตรงปาก
