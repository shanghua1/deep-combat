# 《深度作战 · Deep Combat》AS 警务特勤全三档装备体系 — 资产定稿与统一接入交接文档

> **生成日期**：2026-12-06  
> **Git 分支**：`feat/as-police-tactical-lineup`（基于 `db86475` 干净检出，当前所有 Java / `src/main/resources/` 代码均未改动，全部定稿 3D 源资产均保存在 `assets_src/tarkov-gear-models/` 与对话预览目录中）  
> **验收状态**：**三档共 9 个 Blockbench `.bbmodel` 工程 + 全套多色换皮 + 全套分材质 LabPBR 1.3 (`_n/_s`) + 左向 `64/128px` 透明图标 + `192×64` 白色 HUD 剪影**均已 100% 走 Blockbench 5.2.2 MCP 完成且通过用户实机视觉验收（全员 `remaining Z-fight: 0`）。

---

## 一、永久固化的美学与建模铁律（后续任何新装备必须遵守！）

1. **AS 梯形高拱肩带默认规范**：凡战术弹挂、弹挂甲与中高阶战术背心，**默认采用 5 段梯形高拱肩带**（`+22.5°` 前斜坡 + 同倾角 5 块镂空金属扣 → `+45°` 倒角 → 越肩缓冲平顶 → `-45°` 后倒角 → `-22.5°` 后斜坡），除非明确指定轻便/民用/运动包款。
2. **反同色糊成一团原则**：非迷彩系列严禁大片深暗同色糊在一起；善用**浅中灰透气网布内衬**、中灰/石板灰 MOLLE 织带与金属/警示点缀拉开明暗与材质层次。
3. **非弹挂甲 0 假弹匣袋红线**：仅「弹挂甲」胸前内置立体弹匣包；常规重甲/防暴甲/外骨骼甲严禁粘假弹匣袋，改用立体拉链、徽章、口袋、护肩、外骨骼连杆与 EDC 道具拉满细节，确保与独立 3D 胸挂完美叠穿。
4. **真掏空中空快拆弹匣包**：高阶独立胸挂（四套、五套）的弹匣包采用真 4 面壁掏空中空结构，露出立体步枪弹匣（配快拔拉环）或 12G 破门霰弹及外挂 EDC 道具。
5. **无缝纯透明 PBR 防弹面罩**：护目镜/防暴面罩/全包头盔目镜使用无缝纯透明材质（`alpha≈42–44%`、关闭贴合内壁面、无黑边、无假绘白色斜高光条），交由 LabPBR 1.3 光学玻璃通道（`R=242–244, G=46`）在光影下呈现真实反射。
6. **纯 AS 世界观命名与文案红线**：游戏内严禁出现任何现实国家名称；Tooltip/描述严禁任何括号内机制解释；`AS` 标志推荐采用**拼色字体**（如银白 `A` + 琥珀/冰青/猩红 `S`）。

---

## 二、全三档源资产总清单（均已就位，可直接接入）

> 所有 `192×64` 纯白 HUD 剪影当前位于 `C:\Users\shanghua\.gemini\antigravity\brain\8c5a8d2c-f3e7-48f4-8254-0bee563c5841\preview_renders\*_hud.png`，接入时复制到 `src/main/resources/assets/fieldkit/textures/medical/<id>_hud.png`（同系列各配色共用同一张 HUD 剪影）。

### 1. 第一阶段：蓝色三级 · AS 警务执勤弹挂甲 5 件套 + 配套双形态耳机（3 色）

| 源资产目录 (`assets_src/tarkov-gear-models/...`) | 型号 / 注册 ID | 品质 | 占格 / 分仓 | 自重 / 移速 | 防护 / 声学 / 槽位 | 配色 |
| :--- | :--- | :---: | :--- | :---: | :--- | :--- |
| `AS警务系列/AS三级警务弹挂甲套装/`<br>(`as_police_t3_armor.geo.json`, `pieces/*.geo.json`, `as_police_t3_armor{,_n,_s}.png`, `icons/*`) | `as_pasgt_helmet`<br>**AS-PASGT 警务防弹头盔** | 蓝 | `2×2` | `1.25 kg` / `-1%` | **Lv.3 头部 (`0.68`)** · MC `6/2` · **含 `HEADSET` ARC 导轨槽** | 警务藏青（基准） |
| 同上 | `as_ar12_rig_armor`<br>**AS-AR12 警务弹挂甲** | 蓝 | `3×4` / **内置 12 格弹挂**<br>上排 `1×2`×3；下排 `1×1`+`2×2`(装 `IFAK-4S`)+`1×1` | `2.65 kg` / `-3%` | **Lv.3 仅上胸软衬 (`0.68`, 不护腹/臂)** · MC `8/3` · `FRONT`/`BACK` 双插板槽 · 穿戴接管弹挂位（与独立胸挂互斥） | 警务藏青（基准） |
| 同上 | `as_bdu_leggings`<br>**AS-BDU 警务作训裤** | 蓝 | `2×3` | `1.15 kg` / `0%` | **Lv.1 (`0.72`)** · MC `4/1` | 警务藏青 |
| 同上 | `as_tx_boots`<br>**AS-TX 警务高帮战术靴** | 蓝 | `2×2` | `0.95 kg` / `0%` | **Lv.1 (`0.72`)** · MC `3/2` | 哑光黑灰 |
| `AS警务系列/AS警务突击背包/`<br>(`as_bp24_backpack.json`, `as_bp24_backpack{,_n,_s}.png`, `icons/*`) | `as_bp24_backpack`<br>**AS-BP24 警务突击背包** | 蓝 | `3×3` / **24 格**<br>中仓 `4×4` + 左 `1×3` + 右 `1×3` + 前底 `2×1` | `1.05 kg` / `-2%` | 独立 3D 背包 | 警务藏青 |
| `装备配件/AS特警主动拾音耳机/`<br>(`as_sordin_headset.geo.json`, `skins/as_sordin_*{,_n,_s}.png`, `icons/*`) | `as_sordin_night_black`<br>`as_sordin_police_blue`<br>`as_sordin_wolf_gray`<br>**AS-Sordin 特警主动拾音耳机** | 蓝 | `2×2` | `0.36 kg` / `0%` | 绑定 `AcousticProfile.SORDIN_WARM` (`58m/40m`, `60% ANC`, `0.26s`) · 严格互斥骨骼 `earcups_core` / `headband_bare` / `rail_mounts` | 3 色：夜影黑 / 警务蓝 / 狼灰（共用显示名，悬浮次行显示配色） |

---

### 2. 第二阶段：紫色四级 · AS 都市重型防暴 6 件套（全 4 款配色换皮！）

> **4 款完整配色**（同系列各配色共用显示名，悬浮次行显示配色）：
> - **基准款**：`风暴灰`（根目录主贴图与主 `.json`）
> - **3 款换皮**（位于各自 `skins/` 与 `icons/` 目录，全含 `_n.png` + `_s.png` LabPBR 1.3）：`夜影红` (`_night_crimson`)、`沙暴棕` (`_desert_sand`)、`极地蓝` (`_arctic_cobalt`)

| 源资产目录 (`assets_src/tarkov-gear-models/...`) | 型号 / 注册 ID 基名 | 品质 | 占格 / 分仓 | 自重 / 移速 | 防护 / 声学 / 槽位（★ 已更新声学规则！） |
| :--- | :--- | :---: | :--- | :---: | :--- |
| `AS警务系列/AS四级都市防暴套装/`<br>(`as_riot_t4_armor.geo.json`, `pieces/*.geo.json`, 主贴图 + `skins/*{,_n,_s}.png`, `icons/*`) | `as_rsh4_helmet` (+3色)<br>**AS-RSH4 重型防暴防弹头盔** | 紫 | `2×2` | `1.75 kg` / `-2%` | **Lv.4 头部 (`0.72`)** · MC `7/3` · **★ 禁止佩戴外部耳机** · **★ 听力衰减 `-10%`**（后续规划兼容独立「战术耳塞」槽位，当前暂不做） |
| 同上 | `as_rbav_armor` (+3色)<br>**AS-RBAV 都市重型防暴护甲** | 紫 | `3×4` | `3.60 kg` / `-5%` | **Lv.4 胸+腹+上臂软衬 (`0.72`)** · MC `10/4` · `FRONT`/`BACK` 双插板槽 · 无内置弹挂格（配独立胸挂） |
| 同上 | `as_rg4_leggings` (+3色)<br>**AS-RG4 重型防暴护腿** | 紫 | `2×3` | `1.45 kg` / `-1%` | **Lv.2 腿部 (`0.72`)** · MC `5/2` |
| 同上 | `as_rbx_boots` (+3色)<br>**AS-RBX 防暴防砸重型战靴** | 紫 | `2×2` | `1.10 kg` / `0%` | **Lv.2 足部 (`0.72`)** · MC `4/2` |
| `AS警务系列/AS都市防暴重型胸挂/`<br>(`as_cr16_riot_rig.json` + `skins/*.json`, 主贴图 + `skins/*{,_n,_s}.png`, `icons/*`) | `as_cr16_riot_rig` (+3色)<br>**AS-CR16 都市防暴重型胸挂** | 紫 | `3×3` / **16 格**<br>上排 `1×2`×4；下排 `1×2`+`2×2`+`1×2` | `1.15 kg` / `-3%` | 独立 3D 胸挂（真掏空中空快拆 + AS 梯形肩带 + 浅灰透气内衬） |
| `AS警务系列/AS都市防暴破门背包/`<br>(`as_bp36_riot_pack.json` + `skins/*.json`, 主贴图 + `skins/*{,_n,_s}.png`, `icons/*`) | `as_bp36_riot_pack` (+3色)<br>**AS-BP36 都市防暴破门背包** | 紫 | `3×4` / **36 格**<br>主仓 `4×5` + 顶 `4×1` + 左破门筒 `1×4` + 右电台 `1×4` + 前副仓 `2×2` | `1.65 kg` / `-3%` | 独立 3D 破门背包（3D 哈里根破门撬棍 + 无缝浅灰背负） |

---

### 3. 第三阶段：金色五级 · AS 旗舰全包外骨骼突击 6 件套（全 4 款配色换皮！）

> **4 款完整配色**（同系列各配色共用显示名，悬浮次行显示配色）：
> - **基准款**：`钛雾白`（根目录主贴图与主 `.json`）
> - **3 款换皮**（位于各自 `skins/` 与 `icons/` 目录，全含 `_n.png` + `_s.png` LabPBR 1.3）：`黑曜金` (`_obsidian_gold`)、`猩红刃` (`_crimson_titan`)、`苍穹青` (`_cobalt_aegis`)

| 源资产目录 (`assets_src/tarkov-gear-models/...`) | 型号 / 注册 ID 基名 | 品质 | 占格 / 分仓 | 自重 / 移速 | 防护 / 声学 / 槽位（★ 已更新声学规则！） |
| :--- | :--- | :---: | :--- | :---: | :--- |
| `AS警务系列/AS五级外骨骼突击套装/`<br>(`as_exo5_armor.geo.json`, `pieces/*.geo.json`, 主贴图 + `skins/*{,_n,_s}.png`, `icons/*`) | `as_exo5_helmet` (+3色)<br>**AS-EXO5 外骨骼全包防弹头盔** | 金 | `2×2` | `1.95 kg` / `-2%` | **Lv.5 头部 (`0.78`)** · MC `9/4` · **★ 禁止佩戴外部耳机** · **★ 内置声学传感自带 `+10%` 听力增强**（后续规划兼容独立「战术耳塞」槽位，当前暂不做） |
| 同上 | `as_exo5_armor` (+3色)<br>**AS-EXO5 动力外骨骼重型护甲** | 金 | `3×4` | `4.40 kg` / `-5%` | **Lv.5 胸+腹+上臂软衬 (`0.78`)** · MC `12/5` · `FRONT`/`BACK` 双插板槽 · 无内置弹挂格（外骨骼助力移速优于非外骨骼重甲） |
| 同上 | `as_exo5_leggings` (+3色)<br>**AS-EXO5 外骨骼动力护腿** | 金 | `2×3` | `1.70 kg` / `-1%` | **Lv.3 腿部 (`0.78`)** · MC `6/3` |
| 同上 | `as_exo5_boots` (+3色)<br>**AS-EXO5 外骨骼减震战靴** | 金 | `2×2` | `1.20 kg` / `0%` | **Lv.3 足部 (`0.78`)** · MC `5/3` |
| `AS警务系列/AS旗舰外骨骼重型胸挂/`<br>(`as_cr22_exo_rig.json` + `skins/*.json`, 主贴图 + `skins/*{,_n,_s}.png`, `icons/*`) | `as_cr22_exo_rig` (+3色)<br>**AS-CR22 旗舰模块化外骨骼胸挂** | 金 | `3×3` / **22 格**<br>上排 `1×2`×4；下排 `1×2`+`2×2`+`2×2`+`1×2` | `1.35 kg` / `-3%` | 独立 3D 外骨骼胸挂（真掏空中空快拆 + AS 梯形肩带 + 浅灰透气内衬） |
| `AS警务系列/AS旗舰外骨骼重装背囊/`<br>(`as_bp48_exo_pack.json` + `skins/*.json`, 主贴图 + `skins/*{,_n,_s}.png`, `icons/*`) | `as_bp48_exo_pack` (+3色)<br>**AS-BP48 旗舰外骨骼重装背囊** | 金 | `4×4` / **48 格**<br>主仓 `5×6` + 顶 `4×1` + 左能量筒 `1×5` + 右电台 `1×5` + 前副仓 `2×2` | `2.05 kg` / `-4%` | 独立 3D 外骨骼背囊（香槟金/钛银外骨骼框 + 能量筒 + 双天线 + 无缝浅灰背负） |

---

## 三、后续 Java 接入关键要点（供新会话直接执行）

1. **声学引擎扩展（`AcousticEngine` / `HeadsetAcoustics`）**：
   - 蓝三套头盔 `as_pasgt_helmet` 沿用 `HEADSET` 改装槽，挂载 `AS-Sordin`（绑定 `AcousticProfile.SORDIN_WARM`）时自动切换 `rail_mounts`。
   - 紫四套头盔 `as_rsh4_helmet` **不声明 `HEADSET` 槽**（且阻断独立耳机与该头盔混戴），在声学听觉倍率中施加 **`0.90x`（`-10%` 听力衰减）**。
   - 金五套头盔 `as_exo5_helmet` **不声明 `HEADSET` 槽**（阻断外部耳机混戴），在声学听觉倍率中施加 **`1.10x`（`+10%` 听力增强）**。
   - **未来预留（本阶段不写死 UI，仅文档留档）**：后续若加入「战术耳塞」，可为重型/全包头盔开放专属 `EARPLUG` 槽位。
2. **渲染透明通道注意（`TacticalArmorLayer`）**：
   - `as_rsh4_helmet` 与 `as_exo5_helmet` 的面罩/目镜使用了**真半透明像素（`alpha≈42–44%`）**，接入渲染时确保护甲图层使用支持半透明的 `RenderType.entityTranslucent(texture)`（而非丢弃半透明像素的 `entityCutoutNoCull`），以便无缝透明玻璃与 LabPBR 光影反射完美生效！
3. **弹挂甲机制（`as_ar12_rig_armor`）**：
   - `TacticalArmor` 声明 12 格 `SlotGroup` 储物分仓 + `FRONT`/`BACK` 双插板槽，穿戴时接管弹挂位且与独立胸挂互斥（符合 `docs/装备改装槽位.md` 规范）。
4. **AI 小队混搭刷新规则（对齐 `HANDOFF_AS_POLICE_TACTICAL.md §2.2`）**：
   - 命中 AS 警务池：~60% 混搭（约一半仅混背囊/胸挂/弹挂甲，其余跨档混搭头/甲/腿/靴/耳机，且部分头盔/裸头混搭）、~20–30% 紫四套成套（随机 4 色）、~10% 金五套稀有局部成套（随机 4 色）；跨阵营 3–5%；穿戴与掉落 100% 实时一致。
5. **文档同步与双门禁验收**：
   - 在 `docs/ITEM_SPECS_AND_LORE.md §1.2` 正式登记 `AR<格数>` 弹挂甲代码，同步更新 §2 总表与 §3 `zh_cn.json`；同步 `docs/装备配色与分仓.md`、`docs/装备改装槽位.md`、`docs/ACOUSTICS_AND_HEADSET_GUIDE.md`、`docs/BALLISTICS_AND_AI_SPEC.md` 及 `tools/audit_asset.py`。
   - 清理 `db86475` 遗留的旧版占位 `as_police_*` 资产（保留现代 MC `64×64` 基础皮肤与泛化代码）。
   - 跑通双门禁：`python tools/audit_asset.py --all` 100% PASS + `.\gradlew.bat build -x createMinecraftArtifacts --console=plain` `BUILD SUCCESSFUL`。
