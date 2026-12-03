# Codex 接入清单 — 塔科夫装备 3D 模型、换皮与高清图标资源包

> 本文档可直接交给 **Codex** 用于 NeoForge Mod 资产导入与 GUI 渲染接入。
> 所有 **8 件装备、28 款配色** 的 3D Java 模型（`.json`）、`256×256` 模型贴图（`.png`）以及 **Blockbench 模型直出透明底图标（`64×64` & `128×128`）** 均已制作验收完成，无需重新建模或重绘图标。

---

## 一、资源根目录与目录结构

根目录：`C:\Users\shanghua\.gemini\antigravity\scratch\tarkov-gear-models\`

每个装备目录下统一包含：
- `<中文名>.bbmodel`：Blockbench 主工程（已预装全部换皮贴图与 `display` 视角）
- `<stem>.json` + `<stem>.png`：默认款 Java 3D 模型与 `256×256` 贴图
- `skins/<stem>_<skin>.json` + `skins/<stem>_<skin>.png`：全部换皮款（单贴图独立 JSON，复用同套几何与 UV）
- `icons/<stem>[_<skin>]_64.png` 与 `icons/<stem>[_<skin>]_128.png`：统一**左向微侧 22°** 的模型直出透明 PNG 图标（非 AI，100% MC 体素风，与 3D 模型 1:1 一致）

---

## 二、全量 28 款资产索引表

| 装备 | 目录（相对根目录） | 默认款 Stem | 换皮 Suffix 列表 | 总款数 |
| :--- | :--- | :--- | :--- | :---: |
| **AS重型医疗胸挂** | `AS精英系列/AS重型医疗胸挂/` | `as_medical_rig` | `snow_camo`, `desert_camo`, `urban_gray`, `night_black`, `police_blue` | 6 |
| **AS精英单兵作战背包** | `AS精英系列/AS精英单兵作战背包/` | `as_elite_backpack` | `snow_camo`, `desert_camo`, `urban_gray`, `night_black`, `police_blue` | 6 |
| **FX便携式胸挂** | `FX轻装系列/FX便携式胸挂/` | `fx_portable_rig` | — | 1 |
| **FX轻量背包** | `FX轻装系列/FX轻量背包/` | `fx_light_backpack` | — | 1 |
| **运动背包** | `运动系列/运动背包/` | `sport_backpack` | `crimson_street`, `cyber_mint` | 3 |
| **运动挎包** | `运动系列/运动挎包/` | `sport_sling` | `flame_red`, `volt_grape` | 3 |
| **简易挎包** | `简易挎包/` | `simple_satchel` | `forest`, `snow`, `night` | 4 |
| **帆布包** | `帆布包/` | `canvas_sack` | `forest`, `snow`, `night` | 4 |

### GeckoLib 4 穿戴护甲套装（`.geo.json`）

| 套装与部件 | 目录（相对根目录） | 模型文件 | 贴图 | GeckoLib 4 骨骼 | 图标 (`icons/`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **AS雪地重装套装（整套）** | `AS精英系列/AS雪地重装套装/` | `as_snow_armor.geo.json`（推荐直接供 `GeoArmorRenderer` 复用） | `as_snow_armor.png` (`512×512`) | `armorHead`, `armorBody`, `armorRightArm`, `armorLeftArm`, `armorRightLeg`, `armorLeftLeg`, `armorRightBoot`, `armorLeftBoot` | 见下 4 件独立图标 |
| ├ **AS-EXFIL温蒂战术头盔**（模块化导轨挂点） | `.../pieces/` | `as_exfil_helmet.geo.json` | 同上 | `armorHead` → `headset_pos`（含可隐藏 `default_headset`）, `nvg_pos`, `visor_pos` | `as_exfil_helmet_{64,128}.png` |
| ├ **AS-IOTV重型防弹衣**（美重样式） | `.../pieces/` | `as_iotv_armor.geo.json` | 同上 | `armorBody`, `armorRightArm`, `armorLeftArm` | `as_iotv_armor_{64,128}.png` |
| ├ **AS-Crye战术防弹护腿** | `.../pieces/` | `as_crye_leggings.geo.json` | 同上 | `armorRightLeg`, `armorLeftLeg` | `as_crye_leggings_{64,128}.png` |
| └ **AS-Lowa长筒作训靴** | `.../pieces/` | `as_lowa_boots.geo.json` | 同上 | `armorRightBoot`, `armorLeftBoot` | `as_lowa_boots_{64,128}.png` |

---

## 三、给 Codex 的 NeoForge 接入建议（彻底解决小格子发糊）

### 1. 推荐方案：GUI 用模型直出 PNG 图标 + 世界/手持/穿戴用 3D 模型
为了避免 Minecraft GUI 实时渲染 3D 模型在小格子里锯齿发糊，同时 100% 保留 MC 体素美术风格：

- **方式 1（自定义塔科夫网格 GUI / 装备栏直接贴图，最简单高效）**：
  - 1×1 装备栏小格：使用 `icons/<id>_64.png`（开启线性过滤 / mipmap 或原生高分绘制，极度锐利不糊）。
  - 2×3 / 3×3 背包大格：使用 `icons/<id>_128.png`（放大后依然超清无锯齿）。
  - 穿戴 / 手持 / 掉落物：继续使用 `<id>.json`（对应 `256×256` 贴图 `<id>.png`）。
- **方式 2（原版物品栏 / JEI / 快捷栏统一替换 — NeoForge `neoforge:separate_transforms`）**：
  - 把 3D `.json` 放进 `models/item/3d/<id>.json`，把 `icons/<id>_64.png` 放进 `textures/item/icons/<id>.png` 并配 `item/generated` 2D 模型；
  - 主物品模型 `models/item/<id>.json` 用 `neoforge:separate_transforms`：`base` 指向 3D 模型，`perspectives.gui` 指向 2D 图标模型。

### 2. 兜底方案：纯 3D 模型 `display.gui` 已全部校准完毕
- 全部 28 份 `.json` 均已写入完整 `display` 区块：
  - `gui.rotation` 统一为 `[14, 158, 0]`（正面 `-Z` 朝向镜头、左向微侧 22°、不再背面朝前）；
  - `gui.scale` 与 `gui.translation` 已按每件模型精确包围盒计算居中并填满格子；
  - 同时附带了 `ground` / `fixed` / `firstperson_*` / `thirdperson_*` 变换。
- 导入时仅需把 `.json` 中 `"textures": { "0": "<id>", "particle": "<id>" }` 补上你的 Mod 命名空间前缀（例如 `"<modid>:item/<id>"`）即可直接运行。

---

## 四、视觉验收总览图

![全量 28 款图标总览](docs/images/all_28_icons_contact_sheet.png)

---

## 五、《深度作战》装备改装台配件与挂载契约（耳机可见 + 插板隐藏）

新增独立配件目录：`装备配件/`

| 配件 | 目录（相对根目录） | 模型 / 贴图 / 图标 | 改装台挂载与渲染规则 |
| :--- | :--- | :--- | :--- |
| **战术防弹插板 (SAPI)** (`25 cubes`, `java_block`) | `装备配件/战术防弹插板/` | `sapi_plate_{lv3_steel,lv4_ceramic,lv5_titanium,lv6_uhmwpe}.json`<br>`skins/sapi_plate_*.png` (`128×128`)<br>`icons/sapi_plate_*_{64,128}.png` | **可手持、可作为方块摆放在工作台/地面**；插进护甲 `front_plate` / `back_plate` / `side_plate` 数据槽位后，**在穿戴模型上不额外渲染**（零穿模，仅提供对应等级防弹/耐久属性）。 |
| **模块化战术拾音耳机** (`36 cubes`, `geckolib_model`) | `装备配件/战术拾音耳机/` | `tactical_headset.geo.json`<br>`skins/tactical_headset_{black,tan,snow}.png` (`128×128`)<br>`icons/tactical_headset_*_{64,128}.png` | **双形态骨骼对齐 `armorHead` `[0,24,0]`**：<br>1. **挂载到头盔 `headset_pos` 时**：隐藏头盔 `default_headset` 与耳机 **`headband_bare`**，显示 **`earcups_core` + `rail_mounts`**，耳机实时显示在头盔两侧导轨上！<br>2. **裸头佩戴或独立展示时**：隐藏 **`rail_mounts`**，显示 **`earcups_core` + `headband_bare`**。 |

> **头盔扩展挂点规范**：`AS-EXFIL` 已在 `armorHead` 下预置 `headset_pos` (`[0,24,0]`)、`nvg_pos` (`[0,30.95,-5.24]`)、`visor_pos` (`[0,29.60,-4.65]`)，后续所有战术头盔均沿用此三挂点命名即可直接复用同一套改装台与渲染器！
