# 《深度作战 · Deep Combat》（基于 Field Kit 0.3.0）统一框架交接文档

> **GitHub 公开仓库**：`https://github.com/shanghua1/deep-combat`  
> **共享工作区**：`C:\Users\shanghua\Documents\Codex\2026-12-02\jie-jie-2\work\field-inventory`  
> **协作角色**：**Codex**（第一轮核心 Java 框架与底座）× **Antigravity**（Blockbench 3D 建模/贴图/COD 动画制作、资产同步、联调与后续小功能扩充）

---

## 一、双 Agent 共享目录接力规则（务必遵守）

1. **边界分工**：
   - `assets_src/`：由 **Antigravity** 维护全部 `.bbmodel` 源工程、导出的 `.geo.json` / `.json` / `.animation.json`、贴图、图标与演示视频。
   - `src/main/java/` & `build.gradle`：第一轮由 **Codex** 在完整保留 `Field Kit 0.3.0` 现有功能（占格、旋转、套包小窗、重量、体征圆环、地面摆放）的前提下搭好新框架底座，完成后 `git commit`；后续交由 **Antigravity** 扩充其余药品/装备与细节打磨。
2. **每次交接必做**：
   - 保持 `.gradle/`、`build/`、`run/` 不进 Git；确认 `gradlew.bat build` 通过后 `git commit`；
   - 更新本文档底部的「**最新交接状态**」，列出新增核心类与下一步待办。

---

## 二、核心玩法与系统需求总览（用户全部明确要求）

### 1. TACZ 原生框架核心思路（把医疗包做成「医疗类枪」，最大化复用 TACZ 原生能力！）
- **核心架构范式（非常重要，请 Codex 动工前先研读 TACZ 最新官方文档与枪包/Lua 状态机规范！）**：
  - **不要重造轮子，直接借助 TACZ 原生枪械框架**：把医疗容器（如 `IFAK`）和独立药品建模/注册为 TACZ 里的**「医疗类枪械」**（借助 TACZ 附属扩展或枪包+代码联动）：
    - **枪打完子弹自然不会消失** → 医疗包用光后天然保留空壳（可丢弃或保留）；
    - **换弹（`R`） = 装填医疗物资**；
    - **原生改装台（`Z` 键改装页 / 枪械工坊） = 医疗改装与配药台**：容器的 `slot_1_pos..slot_4_pos` 直接对应 TACZ 配件挂点逻辑，单品药品作为配件塞进槽位后由 TACZ 原生渲染到模型里（4 槽全塞止痛片一打开就全是 4 板止痛片！）；
    - **右下角 HUD（白色剪影 + 余量/百分比）、检视（`H`）、探头/趴下/瞄准兼容、Lua 动画状态机、暴雪粒子（Blizzard）**：全部直接复用 TACZ 原生体系（可仿社区「充能枪械」思路保留百分比余量机制，耐久条可并存）！
- **版本调研前置任务**：当前 `field-inventory` 基线为 **Minecraft 1.21.1 · NeoForge 21.1.265**，请 Codex **先核实 TACZ 在 1.21.1 NeoForge 的官方/社区兼容版本与最新文档**（以及枪包/附属扩展 API、自定义配件槽位与 `gun_type` 扩展方式），再据此敲定依赖与整合架构，绝不要绕开 TACZ 硬手写整套枪械/改装台轮子。

### 2. 塔科夫式模块化医疗系统（改装槽位 + 分段动画 + 技能熟练度）
- **改装台自由配药（彻底模块化）**：
  - 医疗容器（以 `IFAK` 为黄金模板）本身是**干净空壳 + 标准挂点槽位**（`slot_1_pos`..`slot_4_pos`），玩家可在改装台自由塞入任意**单品药品**——**想塞什么都行，4 格全塞止痛片一打开就真实渲染 4 板止痛片！**
- **用完真实消失 + 空壳保留**：
  - 某个槽位内的单品用光后，**模型里该槽位的物资真的消失**，露出内部弹力带；全部用光后容器变为空包，玩家可选择**丢弃或保留并回改装台重新装填**。
  - 单品止痛片自带 `pill_1`..`pill_6` 六颗独立胶囊骨骼，每吃一颗隐藏对应骨骼、留下真实深色空药泡洞。
- **第一人称分段状态机 + 鼠标自由选药**：
  1. **随机掏包**：50% 随机触发 `draw_strap`（拎顶部红织带单摆甩出，左手接稳）或 `draw_direct`（直接干脆抄出）。
  2. **拉拉链开包（按医疗技能分级）**：新手 Lv.1 播 `open_unzip_novice`（分边拉、拐角微卡顿），老兵播 `open_unzip_veteran`（双手同步抓双红拉链头一口气拉到底掀盖）。
  3. **展开待选循环（`open_select_idle`）— 拟真 3D 视差 + 克制悬停高亮**：
     - 前盖全开 `-96°`，解锁鼠标光标供玩家直接点选 4 个槽位内的 3D 药品；
     - **微微视差移动（Parallax）**：鼠标在屏幕内移动时，持包视角与 `root` 随光标位置做柔和阻尼微倾（如 yaw/pitch ±3°~5° + 轻微位移），营造真实持物审视的立体视差感；
     - **克制且高级的悬停高亮（拒绝突兀的大色块框，模型已原生内置负尺寸描边骨骼！）**：
       - 所有标准单品药品（已以 `止痛片` 为范本）均在本体下内置名为 **`hover_outline`** 的独立子骨骼（**原生负尺寸 Inverted-Hull 方块**，如 `size: [-6.2, -7.2, -1.2]`，法线朝内、自动剔除正面仅显轮廓边）；
       - 平时默认隐藏 `hover_outline`，鼠标悬停在某槽位药品上时直接显示该单品的 **`hover_outline`** 骨骼（并可叠加柔和呼吸脉冲自发光 / `RenderType.eyes` 或高亮 lightmap）——**无需写复杂描边 Shader**，正面贴图零遮挡、360° 贴合且绝不突兀！
  4. **按槽位抽出交接（`grab_slot_1..4`）**：抽出对应槽位挂载的任意单品并下沉容器，**无缝衔接至该单品的容器使用动画**。
  5. **单独使用 vs 容器内使用有区分**：
     - 单独拿止痛片：`use_standalone`（新手 `5.40s`：正面端详 → 翻背从上看到下读说明 → 两次按压破箔 → 吞服）/ `use_veteran`（老兵 `2.55s`：免翻背一按破箔）；
     - 从 IFAK 内拿出使用：**衔接流畅且略微加快速度**——`use_from_container_novice`（`3.65s`）/ `use_from_container_veteran`（`2.08s`）。
  6. **收尾与检视**：用完/取消播 `close_zip`（拍盖 + 拉回双红拉链头）→ `put_away`；支持单独药品检视（`inspect`）与展开态容器检视（`inspect_open`）。
- **塔科夫医疗技能升级系统**：
  - 玩家通过打药积累医疗熟练度等级（前期新手动作谨慎不熟练，后期升级解锁老兵动作）。

### 3. 装备与护甲改装台（耳机可见 + 插板隐藏）
- **护甲防弹插板槽（穿戴不显示，可摆放）**：
  - 护甲（如 `AS-IOTV重型防弹衣`）配置 `front_plate` / `back_plate` / `side_plate` 数据槽位；
  - `战术防弹插板 (SAPI)` 共 1 套 `java_block` 精模 × 4 防护等级贴图（3~6 级），**支持手持、支持直接摆放在地面/桌面展示**，但**插入护甲后在玩家穿戴模型上不额外渲染**（零穿模，仅提供防弹等级与独立耐久）。
- **头盔战术耳机槽（挂载实时显示 + 可裸戴）**：
  - 头盔（如 `AS-EXFIL`）在 `armorHead` 下提供标准挂点 `headset_pos`（`[0,24,0]`，原装耳机收纳在可隐藏子骨骼 `default_headset`），并预留 `nvg_pos`（`[0,30.95,-5.24]`）与 `visor_pos`（`[0,29.60,-4.65]`）。
  - `3M Peltor ComTac VIII v3 旗舰战术拾音耳机`（`tactical_headset.geo.json`，`91 cubes` 零缝隙样条 + `512×512` 16 区精绘，4 配色 `comtac8_{snow_camo,desert_camo,wolf_gray,olive_drab}` + LabPBR 1.3）内置双形态骨骼：
    - **挂载到头盔 `headset_pos` 时**：隐藏头盔 `default_headset` 与耳机 **`headband_bare`**，渲染 **`earcups_core + rail_mounts`**（耳机实时卡在头盔两侧导轨上显示！）；
    - **无头盔裸戴或独立展示时**：隐藏 **`rail_mounts`**，渲染 **`earcups_core + headband_bare`**。

---

## 三、资产目录索引与关键技术契约（防踩坑清单）

> 完整建模、负尺寸描边（`hover_outline`）、TACZ 挂点与沉稳动画节奏铁律已固化至：**`docs/MODELING_STANDARDS.md`**（后续所有新模型统一严格遵循）。

所有已验收的 3D 模型、贴图、动画与图标均已放入本仓库 **`assets_src/`**：

1. **装备与配件（`assets_src/tarkov-gear-models/`）**
   - 详单：`assets_src/tarkov-gear-models/Codex接入清单_模型与图标.md`
   - 包含：8 款胸挂/背包 × 28 套皮肤 + `AS雪地重装套装` 四件套 + `装备配件/战术防弹插板/`（4 级）+ `装备配件/战术拾音耳机/`（ComTac VIII v3 · 4 配色）。
2. **医疗容器与单品（`assets_src/tarkov-medical-models/`）**
   - 详单：`assets_src/tarkov-medical-models/深度医疗_Codex框架交接文档.md`、`Codex接入清单_医疗模型与图标.md`
   - 包含：`血包/单兵急救包/`（模块化 4 槽空壳 + 13 套动画）、`单品药品/止痛片/`（6 独立胶囊 + 负尺寸 `hover_outline` + 9 套动画）、`简易急救包`、`家庭医疗箱`、`金属重型医疗箱`、预留空目录 `手术包/`，以及实机演示视频 `docs/videos/ifak_modular_full_demo.mp4`。
3. **基地大容量储物容器（`assets_src/tarkov-storage-models/`）**
   - **`杂物箱/`（v3 终极精修版，占地 2 格双格长箱，`geckolib_model`，`240 cubes` 零闪烁）**：内凹直角倒角棱边 + 八角平齐内收多层防摔角（外包边凸起、内块下沉、平齐橡胶防撞鼻、3D 铆钉，零内壁穿模）+ 顶盖细腻手绘立体鸡蛋棉/丝绒内衬 + 双层滑轨托盘内构；含 `junk_box.geo.json`、`junk_box.animation.json`（4 套动画：`idle_closed`、`open`、`idle_open`、`close`）及 **4 套等比像素密度零摩尔纹 `512×512` 换皮贴图与 `64/128` 图标**（默认 `silver_alu` 银白航空铝合金 + `luxury_quilted_black` 黑金 45° 斜向菱格小羊皮红绒内衬 + `luxury_monogram_cognac` 焦糖棕斜向菱花老花硬箱 + `luxury_ivory_gold` 象牙白玫瑰金菱格高定）。

### 必看防踩坑 5 条：
- **槽位挂点变换**：挂载单品到 `IFAK` 的 `slot_1_pos`..`slot_4_pos` 时，统一缩放 **`0.42f`** 并以单品中心 `[0, 3.6, 0]` 对齐挂点枢轴，同时跳过单品自带的 `left_hand` / `right_hand` 骨骼。
- **半透明材质**：`painkillers.png`（铝塑药泡）与 `family_medbox.png`（水蓝半透明顶盖）含 RGBA 半透明 Alpha，渲染器务必返回 **`RenderType.entityTranslucent(texture)`**。
- **GUI 图标防发糊**：背包 1×1 小格优先用 `icons/*_64.png`，多格大件优先用 `icons/*_128.png`（均为统一左向微侧 22° 模型直出高清 PNG）；手持/穿戴/地面摆放用 3D 模型。
- **全仓库 LabPBR 1.3 光影材质直连**：本仓库内**所有模型与皮肤**（全部 28 款背包/胸挂、AS 雪地重装、4 级 SAPI 插板、4 配色 ComTac VIII 耳机、4 款血包、止痛片、4 皮肤杂物箱）均已配齐 **`<name>_s.png`** 与 **`<name>_n.png`**。导入 `src/main/resources/assets/<modid>/textures/.../` 时，**务必把 `_s.png` 和 `_n.png` 原样放在对应主贴图同目录下**，开启 Iris / Complementary / Photon / BSL 光影的 LabPBR 后即可自动呈现真金属/真黄金/玻璃/铝箔/荧光棒微光与皮革法线立体光影！
- **不要直接 K 帧/改写 `*_pos` 锚点**：所有手臂与槽位动画均作用于父级 `left_hand` / `right_hand` / `slot_K`，`*_pos` 仅作纯替换/挂载点；另 `杂物箱`（`junk_box.geo.json`）宽 `30.4 px` 占 2 格横向空间，注册方块实体时请按 2 格多方块/双格箱体占位处理，并接入 `idle_closed` / `open` / `idle_open` / `close` 动画。

---

## 四、建议 Codex 第一轮框架范围（把额度花在刀刃上）

1. **先研读 TACZ 文档与 1.21.1 依赖调研**：确认 `1.21.1 NeoForge` 下 TACZ（及其枪包 / Lua 状态机 / 自定义改装槽位 / 附属扩展）的接入方式，并在不破坏 `Field Kit 0.3.0` 现有功能的前提下配好 `build.gradle` 依赖（TACZ + 护甲穿戴所需的 GeckoLib 4）。
2. **基于 TACZ 搭「医疗类枪」最小闭环**：
   - 将 `IFAK` 接入为医疗类「枪」（换弹 = 装药、用完保留空壳、原生右下角白剪影 + 百分比余量、原生检视/改装页面挂载 4 槽止痛片配件）；
   - 借助 TACZ 原生 **Lua 状态机** 跑通分段动作链（随机 `draw_strap/draw_direct` → `open_unzip_novice/veteran` → `open_select_idle` 鼠标选格 → `grab_slot_1..4` → `止痛片 use_from_container_novice/veteran` → `pill_1..6` 逐颗隐藏 & 空槽消失 → `close_zip`）以及医疗熟练度分级判定。
3. **装备改装台底座（头盔耳机 + 护甲插板）**：
   - 跑通 `AS-EXFIL` 挂载 `战术拾音耳机`（实时可见、自动隐藏 `headband_bare` 与 `default_headset`）以及护甲插入 `SAPI 防弹插板`（可放置于世界、穿戴时不显示）。
4. **交付方式**：编译通过并 `git commit` 后，更新下方状态交给 **Antigravity** 扩充其余单品药、头盔夜视仪/面罩、其余 3 款医疗箱模块化改造与细节调优。

---

## 五、最新交接状态

- **2026-12-03（Antigravity）**：
  - 完成 `Field Kit 0.3.0` Git 基线初始化并推送至 `https://github.com/shanghua1/deep-combat`（`main` 分支）；
  - 同步全套装备、AS 重甲、防弹插板、ComTac VIII v3 旗舰双形态战术耳机（`91 cubes` 零缝隙样条 + `512×512` 16 区精绘 4 配色 + LabPBR 1.3）、杂物箱 v3、IFAK（13 套沉稳节奏分段动画）、止痛片（9 套技能分级动画）及全仓库 100% LabPBR 1.3 材质至 `assets_src/`；
  - 核对并补全全部用户需求至本 `HANDOFF.md`，**现可交由 Codex 启动第一轮核心框架开发**。

- **2026-12-03（Codex，深度作战 0.3.1）**。本轮优先替换 FX 便携式胸挂与 FX 轻量背包，保留原物品、方块与容器注册 ID。小格使用 Gemini 的 64 px 固定侧视图标，多格使用新版实体模型自转和浮动。两组模型的原色、法线及高光纹理均已接入。
- 人物面板恢复原版配方驱动的 2×2 合成与结果槽。体征环移到合成区下方，窄屏使用紧凑布局。相关实现为 `FieldMenu`、`FieldScreen`、`LoadoutLayout` 和 `GearTooltip`。
- TaCZ 已声明为客户端及服务端必需依赖。开发与安装采用 [原团队发布的 1.21.1 NeoForge 正式版 1.2.0-hotfix](https://modrinth.com/mod/timeless-and-classics-zero/version/tJiZL0He)。FX 六格与九格预览、随身合成、Shift 批量取出与关闭归还材料均已用官方包实机复测通过。早期测试使用过社区版 1.1.8-hotfix-r7。医疗、改装及其动画接入属于后续工作。
- 后续配色按独立注册 ID、共用显示名处理，容量下方展示配色。分仓、色序与三张原始示意图已整理在 [装备配色与分仓](docs/装备配色与分仓.md)。运动系列自重待定。

- **0.3.2（Codex，装备）** 已接入 AS 胸挂和背包各六色、运动挎包和背包各三色、简易挎包和帆布包各四色。FX 注册名继续兼容。独立物品和地面方块共用同款分仓，穿戴同步具体款式。实机逐款核对图标、三维模型、穿戴槽、放置、带内容物掉落与末格保存，并测试 68 格 AS 背包滚动取物及地面容器同步。各款分仓、临时外部占格与称重规则见[装备配色与分仓](docs/装备配色与分仓.md)。医疗交互和盔甲留到后续版本。

- **0.4.0（Codex，IFAK 与止痛片）** 接入 c8500b7 的 Bedrock 几何与动画，TaCZ 原生第一人称状态机、检视、HUD 和四槽服务器容器。开包用作者机位，按当帧模型矩阵投射到四个正尺寸药板，悬浮激活单槽负尺寸描边。取用流程区分余药回槽与空板甩弃。主手 IFAK 右键 TaCZ 工作台装卸，按槽计百分比。游戏内已验证工作台、野外拒绝装药、四槽命中、两种回收分支与独立空板。操作和暂定平衡见 README。运行 `python tools/export_medical.py` 可从仓库内源资产重新生成模型、动画、贴图与 TaCZ 数据。
