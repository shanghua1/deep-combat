# 《深度作战 · Deep Combat》AS 防务·警务特勤装备体系交接报告

> **交接日期**：2026-12-06  
> **目标仓库**：`C:\Users\shanghua\Documents\Codex\2026-12-02\jie-jie-2\work\field-inventory`  
> **交接用途**：供用户在原始会话中新建干净分支，**从零按高标准重新推进 AS 警务特勤三档装备体系与 AI 混搭系统**。  
> **当前状态**：已按用户要求**全面停止一切建模、改代码与提交任务**，仅整理需求、规范制作流程与仓库现场快照。

---

## 一、仓库现状与新建干净分支指引

### 1. 已提交的安全基线（`origin/main`）
- `71e86d4`：修复生存模式 NPC 开火 NPE（`IGunOperator` + `AttachmentCacheProperty`）并加固 AI/弹道模块。
- `458f7da`：在 `docs/MASTER_ACCEPTANCE_STANDARD.md` 写入 **模块 G（第 26–27 条）**——现代 MC `64×64` 基础皮肤 + 悬浮头发 + 全服装走真实 3D 装备体系。
- `db86475`（当前 `HEAD`）：
  - ✅ **保留价值高**：7 套干净的现代 MC `64×64` 基础皮肤（`src/main/resources/assets/fieldkit/textures/entity/npc/*.png`），已移除旧版 `256×256` 糊噪点皮肤和不可脱下的 `TacticalNpcOutfitLayer`；同时完成了 `TacticalArmor`（支持 `textureKey / quality / defaultGrams / wornSpeed`）、`TacticalArmorLayer`、`EquipmentItemRenderer`、`DisplayPropRenderer`、`TacticalRefitScreen` 等底层泛化重构。
  - ❌ **需要替换**：`db86475` 中附带的第一版 `as_police_*` 4 件套模型/贴图/图标是用 Python 脚本生成的，存在糊贴图、假弹匣袋、右向错图标、缺 `192×64` HUD 剪影等问题，已全部否决。

### 2. 当前工作区未提交改动处置建议（勿直接提交！）
当前工作区有大量未提交半成品，建议在新建分支前按如下分类处理：
- **唯一有参考价值的中间文件（建议先单独拷出备份，不要混入脏提交）**：
  - `models_source/armor/as_police_t3_set.bbmodel`（174 cubes，在 Blockbench 5.2.2 MCP 中实做，修复了肩带穿模高度、改为 `pixel` 像素风格；用户认可其**整体风格统一性**，但**胸甲/弹挂甲细节仍不够丰富，需在此风格基础上继续精修拉满**，而不是拿来做减法）。
- **必须彻底作废、严禁复用的文件**：
  - `models_source/armor/as_police_t3_backpack.bbmodel`（75 cubes，结构粗糙、侧带悬空、剪影丑陋，已被用户明确打回，必须对标 `AS-EBP68` 完全重做）。
  - `tools/build_as_police_lineup.py`（违规用 Python 批量生成模型/贴图的脚本，立即删除，以后严禁再用脚本造模型或图标）。
  - 所有未提交的 `as_police_t5_*`、`as_police_rig`、`as_police_backpack` 临时文件，以及未编译验证的 5 个 Java 改动（`ArmorCatalog.java`、`GearCatalog.java`、`BallisticProfile.java`、`TacticalNpcEntity.java`、`TacticalNpcRenderer.java`）。

### 3. 回到原始会话后的干净开分支命令（PowerShell）
```powershell
Set-Location 'C:\Users\shanghua\Documents\Codex\2026-12-02\jie-jie-2\work\field-inventory'

# 1. 如需保留当前 Blockbench MCP 蓝灰藏青三套护甲底稿作参考，先备份到仓库外：
Copy-Item 'models_source\armor\as_police_t3_set.bbmodel' 'C:\Users\shanghua\Desktop\as_police_t3_set_ref.bbmodel'

# 2. 基于 db86475（保留 64x64 MC 皮肤和底层护甲泛化代码）新建干净分支并清空脏工作区：
git checkout -b feat/as-police-tactical-lineup db86475
git checkout -- .
git clean -fd -e start_client.bat
```
> 若想连 `db86475` 里旧版 `as_police_*` 一起干净清理，可在新分支第一笔提交专门删除旧版占位 `as_police_*` 资产，保留 `64×64` 皮肤与通用框架。

---

## 二、用户完整需求总纲（逐条冻结）

### 1. 定位与三档差异化装备体系（严禁同模型加减法！）
AS 警务特勤小队并非清一色顶配精英，需要设计 **3 套彼此风格独立、定位清晰的完整套装**，按以下**严格施工顺序**逐套推进，**前一套未通过用户视觉验收，绝不开始下一套**：

| 施工顺序 | 品质与等级 | 套装编制 | 定位与外观风格硬要求 |
| :---: | :---: | :--- | :--- |
| **第 1 阶段（最优先）** | **蓝色 · 三级** | **5 件套 + 配套耳机**<br>（头盔 + **弹挂甲** + 裤 + 靴 + 背包 + 主动拾音耳机） | **低中端主力警务特勤装（弹挂甲体系）**：<br>1. **护甲即弹挂**：胸甲为「弹挂甲」，兼具 Lv.3 防护、插板槽与内置独立弹挂分仓，穿戴后直接接管弹挂位，**不配独立胸挂**。<br>2. **风格承接与升级（绝不做减法！）**：延用此前 Blockbench MCP 蓝灰藏青风格，但必须**精细化拉满细节**——把弹挂结构做立体饱满（厚实 3D 弹匣袋、翻盖、束带、侧包、执法记录仪、对讲机、EDC 小道具）、肩带抬高零穿模。<br>3. **配套警务背包**：独立精做，对标 `AS-EBP68` 工艺密度与剪影品质（紧凑警务突击/巡逻包造型，绝不做方盒子+悬空横条）。<br>4. **配套警务耳机**：双形态严格互斥（裸戴 `headband_bare` / 导轨挂载 `rail_mounts`），接入声学引擎。 |
| **第 2 阶段（三套验收后再做）** | **紫色 · 四级** | **6 件套**<br>（头盔 + 护甲 + 裤 + 靴 + 独立 3D 胸挂 + 独立 3D 背包） | **中坚主力 · 稍重型警务特勤装**：<br>1. **全新独立风格**（绝不是三套换色或简单增减零件！），轮廓更厚重硬朗。<br>2. **严守「衣服 vs 防弹衣」红线**：非弹挂甲的常规胸甲/上衣**严禁粘假弹匣袋/假弹挂**！要么做立体精致的战术作战服（翻领、口袋、拉链、臂章/胸章、执法记录仪、肩麦、手电、战术笔等 EDC 道具，饱满且与独立胸挂不打架），要么若设计防弹衣样式则必须做出真正多层厚度的防弹背心结构与材质层次（绝非薄薄一层假皮）。<br>3. 搭配独立 3D 胸挂（对标 `AS-MR20` 立体层次）与独立 3D 背包（对标 `AS-EBP68` 工艺）。 |
| **第 3 阶段（四套验收后再做）** | **金色 · 五级** | **6 件套**<br>（头盔 + 护甲 + 裤 + 靴 + 独立 3D 胸挂 + 独立 3D 背包） | **高端稀有 · 重装警务突击装**：<br>1. 独立重装特勤造型语言（如加强面罩/护颈/重型护肩/高规格载具与背囊），一眼可辨金色传说级压迫感与精致度。<br>2. 同样严守「非弹挂甲不粘假弹匣袋」红线，由独立高阶胸挂与背包承担携行层次。 |

> **关键重申**：每一套的**上衣/胸甲细节必须拉满**，宁可花时间精雕一个精品，绝不赶工敷衍。

### 2. AI 小队混搭与装备随机刷新规则
针对 **AS 警务特勤小队 AI** 的装备生成逻辑：
1. **当 AI 随机命中「AS 警务特勤本阵营装备池」时**：
   - **约 60% 为混搭**：
     - 其中**约一半（占总池 ~30%）仅混了背包或弹挂/弹挂甲**（例：紫四套穿蓝三套背包、紫四套混穿蓝三套弹挂甲、蓝三套背紫四套背包等）；
     - 其余 ~30% 为头/甲/腿/靴/耳机等跨档混搭。
   - **约 20%–30% 为成套紫色四级套装**（中坚主力）。
   - **约 10% 为金色五级装备**（稀有；通常倾向**成套出现**，尤其是局部成套如「头+甲」「甲+耳机」，极少刷出六件大全套）。
   - 蓝三套与紫四套总体出现频率最高、混搭最多。
2. **当 AI 随机命中「全游戏通用装备池」时**：
   - 无固定搭配规律，游戏内任意已实装装备均可能随机到；
   - 高级装备概率低，且高阶装备随机到时也倾向局部成套（如头+甲、甲+耳机），很少大全套。
3. **跨阵营极小概率（约 3%–5%）**：
   - 偶尔刷新出穿着其他阵营（如 FX、赛格等）套装的个体。
4. **外观与掉落 100% 一致**：
   - AI 身上穿戴的 4 件护甲 + 3D 胸挂 + 3D 背包必须全部在实体上真实 3D 渲染，且击杀后掉落对应实物（含组件数据），玩家可直接扒下穿戴。

### 3. 数值、分仓与 TTK 平衡要求
- 严格对齐 `docs/BALLISTICS_AND_AI_SPEC.md` 的 **100 HP / `~2.0s` 实战 TTK** 曲线与六甲六头弹道模型；
- 合理拉开 **蓝三套（Lv.3 弹挂甲） / 紫四套（Lv.4 护甲 + 胸挂） / 金五套（Lv.5 重甲 + 胸挂）** 的防护等级、软质内衬、耐久、分仓容量、自重与移速惩罚梯度（遵循 `docs/ITEM_SPECS_AND_LORE.md §1.3`：靴子/耳机等轻装不强行扣移速）。

### 4. 命名规范与文案红线（每次动工前必查！）
- **强制查阅**：`docs/ITEM_SPECS_AND_LORE.md §1.2`（严禁拍脑袋编造 `AS-P3`、`AS-B3` 等无意义代号！）。
- **命名公式**：
  - 携行具：`[阵营]-[大类代码][格数]`，如 `AS-CR<格数>`（胸挂）、`AS-BP<格数>`（背包）、`AS-AR<格数>`（若扩展弹挂甲代码须先在 `ITEM_SPECS_AND_LORE.md §1.2` 正式登记说明）或真实军规型号；
  - 护甲与耳机：使用真实/贴合世界观的规范型号（如 `AS-PASGT`、`AS-ACH`、`AS-SPC`、`AS-AVS`、`MSA Sordin Supreme Pro-X` 等，每段字符皆有清晰含义）；
  - 配色名：直白顺口，不乱加「战术/警用/战地」等冗余前缀；
  - **Tooltip 绝对红线**：禁止任何括号里的机制解释/开发注释废话。

### 5. 美术标杆对照表（精品工艺下限，绝非照抄！）
动工前必须在 Blockbench 中直接打开以下**本仓库既有精品 `.bbmodel`**，逐项核对体素密度、块面厚度、色彩对比与结构语言：

| 品类 | 仓库内标杆源文件（绝对路径相对仓库根） | 必须学到位的核心工艺特征 |
| :--- | :--- | :--- |
| **穿戴护甲** | `assets_src/tarkov-gear-models/AS精英系列/AS雪地重装套装/AS雪地重装套装.bbmodel` | 正统 MC 清晰体素像素感（非高分模糊画）、干净无杂色的迷彩/布料四阶明暗、角落清晰像素风 `AS` 徽章、非弹挂甲保持干净 MOLLE 不贴假弹匣袋、规范 8 骨骼零穿模 |
| **胸挂 / 弹挂结构** | `assets_src/tarkov-gear-models/AS精英系列/AS重型医疗胸挂/AS重型医疗胸挂.bbmodel` | `151 elements` 密度；厚实拱起多层肩带 + **5 块 3D 镂空快拆扣**；2.5–3.5px 饱满立体附包 + 过顶翻盖 + 竖向束带 + 立体红/金属拉链头 + 高对比四阶配色 |
| **战术背包** | `assets_src/tarkov-gear-models/AS精英系列/AS精英单兵作战背包/AS精英单兵作战背包.bbmodel` | `149 elements` 密度；修长协调的竖向整体剪影；顶部睡垫/附件卷带螺旋端面；细长贴合的侧无线电包 + 完整多节天线；**紧贴箱体不悬空**的侧束紧带 + 镂空扣；贴合人体工学的背负肩带 + 腰带；正面多层附包由连续竖向织带自顶到底收束 |
| **双形态耳机** | `assets_src/tarkov-gear-models/装备配件/战术拾音耳机/战术拾音耳机.bbmodel`<br>`assets_src/tarkov-gear-models/装备配件/GSSh-01主动拾音耳机/GSSh-01主动拾音耳机.bbmodel` | 多段曲面弧梁、内凹耳罩腔体、旋钮/麦克风弯曲杆/线缆细节；**`headband_bare` 与 `rail_mounts` 严格互斥零叠加** |

---

## 三、强制标准制作流程 SOP（严禁跳步与偷懒！）

> **铁律 0**：**100% 建模、UV 展开、像素绘制、Z-Fighting 修复、多视角质检、图标拍摄与模型导出，全部必须通过 Blockbench MCP（`mcp__blockbench__*`）完成！严禁使用 Python 脚本凭空拼凑 `.geo.json`、`.json` 或假渲染图标！**

### 阶段 0：开工前必读文档与标杆拆解（每次必做！）
1. 通读 `docs/MASTER_ACCEPTANCE_STANDARD.md`（全部 27 条门禁）与 `docs/ITEM_SPECS_AND_LORE.md §1.2`（命名规范）。
2. 按品类查阅关联规范：
   - 背包/胸挂：`docs/装备配色与分仓.md`、`assets_src/tarkov-gear-models/塔科夫装备建模规范与案例参考.md`；
   - 护甲/弹挂甲/插板/头盔：`docs/装备改装槽位.md`、`docs/BALLISTICS_AND_AI_SPEC.md`；
   - 耳机：`docs/ACOUSTICS_AND_HEADSET_GUIDE.md`。
3. 用 Blockbench MCP 的 `load_project` 打开对应标杆 `.bbmodel`（如 `AS精英单兵作战背包.bbmodel`、`AS重型医疗胸挂.bbmodel`、`AS雪地重装套装.bbmodel`），核对包围盒尺寸、零件数量预算（`audit_complexity: high_detail`）、色板阶梯与挂点坐标。

### 阶段 1：单套方案设计定稿（先确认、再动手）
- 列出当前这一套（先只做蓝三套！）所有物品的：
  - 注册 ID、规范中英文型号名（核对 `ITEM_SPECS_AND_LORE.md §1.2`）、品质、占格、分仓布局、自重、移速修正、防护等级、PBR 材质分区清单（哪些是金属/玻璃/LED 自发光/哑光布料）；
  - 外观结构亮点草图（胸甲/弹挂/头盔/背包/耳机各有哪些特色立体细节）。
- 给用户快速确认后再开模，避免方向跑偏白做工。

### 阶段 2：Blockbench MCP 精细立体建模
1. **建立规范工程**：
   - 穿戴护甲：`geckolib_model`（标准 8 骨骼 + 史蒂夫枢轴，头盔带 `headset_pos / nvg_pos / visor_pos / default_headset`）；
   - 背包/胸挂：`java_block`（正面 `-Z`、居中 `(8, 8)`、底部 `y=0`、`[0..16]` 包络、单轴旋转 `0°/±22.5°/±45°`、`display.gui: [14, 158, 0]`）；
   - 耳机：`geckolib_model`（严格分离 `earcups_core`、`headband_bare`、`rail_mounts`）。
   - 工程名用规范中文，保存至 `assets_src/tarkov-gear-models/...` 或 `models_source/...`，保证 `saved: true`。
2. **立体堆料与结构法则**：
   - 使用 `add_cubes`（善用 `attach` / `mirror`）、`add_pipe`、`add_cylinder`、`mirror_element` 构建多层次厚度；
   - 胸挂/背包肩带必须**平顶 + 45° 梯形贴合**，扣具做 **5 块 3D 镂空快拆扣**；
   - 严禁任何悬空横条、与主体脱节的突兀块、穿入躯干的过低肩带；
   - 完成后运行 `fix_z_fighting`（确保 **`remaining == 0`**）与 `audit_complexity`（达到 `high_detail` 工艺密度）；
   - 使用 `screenshot_views` + `inspect_model` 多角度（前/后/左/右/顶/透视/特写）自查轮廓与穿模。

### 阶段 3：正统 MC 像素贴图 + 分材质 LabPBR 1.3
1. **基础漫反射纹理（Diffuse）**：
   - `box_uv: false`，执行 `pack_uv`（全模型逐面不重叠独立 UV，等比像素密度，推荐 `512×512` 呈现 2× 清晰 MC 体素像素感，或 `1024×1024` 但严格保持整像素块感，**严禁生成高分模糊写实噪点或“假皮”贴图**）；
   - 使用 Blockbench MCP 的 `detail_cubes`（`finish: "pixel"`）配合 `make_palette` 四阶色板分部件上色（主体织物、加强尼龙、硬壳护具、金属五金、徽章底板各自成体系、明暗对比利落）；
   - 使用 `tex.edit(canvas => ...)` 手绘清晰锐利的像素风 `AS` 魔术贴章、拉链齿、扣具缝隙、光学镜片高光、指示灯点阵等特征细节。
2. **光影专用分材质 LabPBR 1.3（`_n.png` + `_s.png`）**：
   - **禁止全图一刀切平铺同一种材质！**必须按部件材质分区精确生成同目录同前缀的 `<name>_n.png` 与 `<name>_s.png`：
     - **金属件**（金属扣、拉链头、天线、导轨螺丝、皮带扣）：`G = 230`（钢/铝）或 `231`（黄铜/金），`R = 175–215`，`B = 0`，`A = 255`；
     - **光学玻璃/护目镜/记录仪镜头**：`R = 230–245`，`G = 40–55`（非金属玻璃 F0），`B = 0`，`A = 255`；
     - **哑光布料/考杜拉尼龙**：`R = 20–38`，`G = 10–14`，`B = 160–200`（高孔隙率微粗糙），`A = 255`，配合清晰布纹/接缝凹凸法线；
     - **硬质聚合物/防弹盔壳/护膝/橡胶靴底**：`R = 55–95`，`G = 14–18`，`B = 20–60`，`A = 255`；
     - **战术指示灯 / IFF 频闪灯 / 执法记录仪绿红灯 / 荧光棒**：仅在这些极小发光像素上设置 LabPBR 自发光 `A = 165–195`（其余所有非发光区域严格 `A = 255`，禁止整片误发光！）。

### 阶段 4：Blockbench 实拍左向 22° 图标 + `192×64` 白色 HUD 剪影
1. **统一左向 22° 透明图标（严禁右向、严禁脚本假画！）**：
   - 在 Blockbench 视口中逐件隔离（注意：必须对 `Cube.all` 设置 `visibility`，不能只隐藏 `Group`！），按**正面朝左（对齐现有 `as_exfil_helmet.png` / `as_iotv_armor.png` 角度）**拍摄高清透明 PNG：
     - 输出 `icons/<stem>_64.png`、`icons/<stem>_128.png`、`src/main/resources/assets/fieldkit/textures/item/<id>.png`。
2. **`192×64` 白色 HUD 剪影（防紫黑块硬门禁！）**：
   - 每件可改装的头盔、防弹衣、弹挂甲**必须**同步生成标准 **`192×64` RGBA 纯白剪影**至 `src/main/resources/assets/fieldkit/textures/medical/<id>_hud.png`（`MedicalHudMixin.java:89` 强制读取此路径，缺失必出紫黑方块！）。

### 阶段 5：可视化预览报告 & 用户拍板（通过后再入代码！）
- 交付模型进入游戏前，**二选一（或同时提供）**请用户直观看图验收：
  1. 在 Blockbench MCP 调用 `request_review` 让用户在 Blockbench 里 360° 审阅；
  2. 输出一份**图文并茂的 Markdown 验收预览报告**（含正面/背面/双侧 3/4 视口截图、背包/胸挂特写、与标杆模型并排对比、左向 22° 图标图、HUD 剪影图、PBR 材质分区说明、型号命名与数值表）。
- **用户未拍板确认前，不推进下一档套装！**

### 阶段 6：Java 接入、文档同步与双门禁验收
1. 注册物品/护甲/弹挂甲分仓/携行具/头盔耳机槽位/弹道等级/AI 混搭概率/配方/战利品表/中英文 `zh_cn.json` & `en_us.json`。
2. 按 `docs/MASTER_ACCEPTANCE_STANDARD.md §2` 同步矩阵更新全部关联文档：
   - `docs/ITEM_SPECS_AND_LORE.md`（§2 总表 + §3 `zh_cn.json` 对照块）
   - `docs/装备配色与分仓.md`
   - `docs/装备改装槽位.md`
   - `docs/ACOUSTICS_AND_HEADSET_GUIDE.md`（若新增警务耳机声学预设）
   - `docs/BALLISTICS_AND_AI_SPEC.md`（新三档护甲 TTK 与 AI 混搭规则）
3. 逐条自检 `docs/MASTER_ACCEPTANCE_STANDARD.md` 全部 27 条门禁，并跑通双门禁：
   - `python tools/audit_asset.py --all` → **100% PASS**；
   - `.\gradlew.bat build -x createMinecraftArtifacts --console=plain` → **`BUILD SUCCESSFUL`**；
   - 确认 `git status` 无 `start_client.bat`、`tools/__pycache__/`、临时测试脚本等脏文件。

---

## 四、本次踩坑复盘 & Blockbench 5.2.2 MCP 技术备忘（防再犯！）

### 1. 本次踩过的 7 个致命坑（下一会话绝对禁区）
1. **绕开 Blockbench MCP 用 Python 糊模型/贴图/图标** → 产生糊噪点假皮、错误视角图标与低质几何。**禁令**：今后任何 3D 资产 100% 必须走 Blockbench MCP！
2. **忘记生成 `textures/medical/<id>_hud.png`（`192×64`）** → 游戏内手持头盔/护甲右下角出现紫黑缺失贴图。**禁令**：凡 `TacticalArmor` 可改装件必配 `192×64` 白色剪影！
3. **图标拍摄左右朝向颠倒** → 图标朝右，与仓库既有左向 22° 规范冲突。**禁令**：拍完图标第一时间肉眼对比 `as_exfil_helmet.png` 与 `as_iotv_armor.png` 朝向！
4. **在非弹挂甲上衣硬贴假弹匣袋** → 视觉假且穿独立胸挂必穿模。**禁令**：仅「弹挂甲」带内置立体弹匣袋；普通护甲/衣服用真实口袋、拉链、徽章、EDC 或多层防弹背心结构丰富层次！
5. **用一套模型做加减法敷衍三档装备** → 违背用户「三套不同风格」与「反同质化」铁律。**禁令**：三/四/五套各自独立设计轮廓与细节！
6. **背包粗制滥造出现悬空横条与丑陋贴块** → 没先打开 `AS精英单兵作战背包.bbmodel` 对照工艺下限就匆忙交货。**禁令**：做背包/胸挂前必先拆解标杆模型，并逐面 360° 质检零悬空！
7. **未先重读 `MASTER_ACCEPTANCE_STANDARD.md` 和 `ITEM_SPECS_AND_LORE.md` 就起名开工** → 出现不规范代号（如 `AS-P3`）与验收漏项。**禁令**：开工前必读、完工后必复查！

### 2. Blockbench 5.2.2 MCP 实测避坑备忘（省掉排查时间）
- **修改贴图像素**：在 `execute_script` 里改画布后必须用 `tex.edit(canvas => { ... })`，直接改 `tex.canvas` 不会提交到 Three.js 纹理！
- **单件隔离截图**：`Group.visibility = false` 在部分导出/视口刷新下不够彻底，隔离护甲单件拍摄图标时必须遍历 `Cube.all` 设置 `c.visibility`。
- **视口坐标系差异**：
  - `java_block` 在 Blockbench Three.js 视口中以 `(0, 7.5, 0)` 为居中中心（而非 JSON 里的 `(8, 7.5, 8)`）；
  - `geckolib_model` 编辑器里模型右侧在 `+X`、左侧在 `-X`（导出 Bedrock 时 X 轴镜像），**标准左向 22° 图标相机位于 `(-X, +Y, -Z)`，偏航 `yaw ≈ +28°`、俯仰 `pitch ≈ +16°`**（拍完仍须肉眼核对与 `as_exfil_helmet.png` 朝向一致）。

---

## 五、回到原始会话后的第一步建议

1. 按第一章命令切出干净分支 `feat/as-police-tactical-lineup`（可选备份 `as_police_t3_set.bbmodel` 作风格参考）。
2. 新会话第一句话直接指派：
   > 「先通读 `docs/HANDOFF_AS_POLICE_TACTICAL.md`、`docs/MASTER_ACCEPTANCE_STANDARD.md` 和 `docs/ITEM_SPECS_AND_LORE.md`，只做**第一阶段：蓝色三级警务弹挂甲 5 件套 + 配套双形态耳机**。先给我确认全部规范型号命名、分仓、TTK 数值与造型方案，再严格用 Blockbench MCP 逐件精雕，做完出预览报告等我验收后再进入四套。」
