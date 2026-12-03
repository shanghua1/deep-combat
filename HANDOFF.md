# 《深度作战 · Deep Combat》（基于 Field Kit 0.3.0）统一协作与交接文档

> **GitHub 公开仓库**：`https://github.com/shanghua1/deep-combat`  
> **共享工作区**：`C:\Users\shanghua\Documents\Codex\2026-12-02\jie-jie-2\work\field-inventory`  
> **协作角色**：**Codex**（核心框架与底座实现）× **Antigravity**（Blockbench 3D 建模/贴图/COD 动画制作、资产同步、联调与细节功能扩展）

---

## 一、双 Agent 共享文件夹接力规范（请务必遵守）

1. **只改各自负责的边界，轮流接力不撞车**：
   - `assets_src/`：由 **Antigravity** 维护全部 `.bbmodel` 源工程、导出模型（`.geo.json`/`.json`）、贴图、动画、图标与演示视频；必要时同步进 `src/main/resources/assets/...`。
   - `src/main/java/`：第一轮由 **Codex** 搭完核心框架并 `git commit`；之后 **Antigravity** 接手扩展更多单品药/装备注册、数值细节与联调。
2. **每次干完一轮必做两件事**：
   - 执行 `git status` 确认无脏临时文件后做一次语义清晰的 `git commit`（可选 `git push`）；
   - 更新本文档底部的「**最新交接状态**」，写明已完成项、关键类名和下一步待办。

---

## 二、当前基线（Field Kit `0.3.0`）

- 平台：**Minecraft 1.21.1 · NeoForge 21.1.265 · Java 21**（当前 `modid: fieldkit`）。
- 已完成底座：塔科夫真实占格背包/胸挂（`GridShape` / `SlotFrame` / `LoadoutLayout`）、R 旋转、套包多窗口、地面摆放、重量负重移速惩罚、`PlayerVitals` 体征与圆环 HUD。
- 现有两件装备：`fieldkit:basic_rig`（FX便携式胸挂）、`fieldkit:field_pack`（FX轻量背包）。

---

## 三、统一 Mod 合并演进目标（装备 + 护甲改装 + 模块化医疗 + TACZ 联动）

所有装备与医疗物资已合并规划至本工程，按**统一模块化改装台 + 槽位 DataComponent + 挂点渲染器**架构实现：

### 1. TACZ 生态对接目标
- 希望尽可能复用 **TACZ** 现成体验：手持医疗品/装备时右下角**白色剪影与余量/百分比信息 HUD**、探头/趴下/瞄准兼容、检视（Inspect）、改装台（Workbench）与配件挂点体系。
- 本仓库所有第一人称动画模型均已按 **TACZ 1.1.4+ 手臂替换规范** 配置 `camera`、`left_hand -> lefthand_pos`、`right_hand -> righthand_pos`，同时为标准 **GeckoLib 4（`1.12.0`）** 格式——无论直接联动 1.21.1 版 TACZ 还是用 GeckoLib 4 自研兼容渲染器都可无缝复用。

### 2. 《深度作战》装备与护甲改装模块（资产位于 `assets_src/tarkov-gear-models/`）
- **8 款胸挂/背包 × 28 套皮肤 + 22° 模型直出 `64/128` 图标**（含 `AS精英系列`、`FX轻装系列`、`运动系列`、`帆布包`、`简易挎包`），详见：`assets_src/tarkov-gear-models/Codex接入清单_模型与图标.md`。
- **AS 雪地重装套装（GeckoLib 4 四件套）**：`as_snow_armor.geo.json` + 4 独立件；其中 `AS-EXFIL` 头盔 `armorHead` 已内置模块化挂点：
  - `headset_pos` (`[0,24,0]`，原装耳机收纳在可隐藏子骨骼 `default_headset`)
  - `nvg_pos` (`[0,30.95,-5.24]`)、`visor_pos` (`[0,29.60,-4.65]`)
- **装备改装台配件（`assets_src/tarkov-gear-models/装备配件/`）**：
  - **战术防弹插板（SAPI，`java_block`，4 防护等级皮肤 `lv3_steel` / `lv4_ceramic` / `lv5_titanium` / `lv6_uhmwpe`）**：可手持、可放置于地面/桌面；插入护甲 `front_plate`/`back_plate`/`side_plate` 数据槽后**不在穿戴模型上显示**（零穿模）。
  - **模块化战术拾音耳机（`geckolib_model`，3 配色 `black`/`tan`/`snow`）**：双形态骨骼对齐 `armorHead` `[0,24,0]`——**挂入头盔 `headset_pos` 时实时可见**（隐藏 `headband_bare` 与头盔 `default_headset`，显示 `earcups_core + rail_mounts`）；裸戴时隐藏 `rail_mounts`、显示 `headband_bare`。

### 3. 模块化医疗系统（资产位于 `assets_src/tarkov-medical-models/`）
- 详见：`assets_src/tarkov-medical-models/深度医疗_Codex框架交接文档.md` 与 `assets_src/tarkov-medical-models/Codex接入清单_医疗模型与图标.md`。
- **黄金模板 1 — 单兵急救包 IFAK（`血包/单兵急救包/`）**：纯净 4 槽位空壳（`slot_1_pos..slot_4_pos`，单品统一按中心 `[0,3.6,0]`、缩放 `0.42` 挂载；支持 4 槽全塞止痛片！），内置 `strap_pivot` + 滑动双红拉链头 `zipper_pull_l/r` + **13 套沉稳节奏分段 COD 动画**：
  - 随机掏包：`draw_strap` (`1.42s`) / `draw_direct` (`0.86s`)
  - 技能分级开包：`open_unzip_novice` (`2.45s`) / `open_unzip_veteran` (`1.24s`)
  - 鼠标选药循环：`open_select_idle` (`3.40s` loop)
  - 槽位抽出交接：`grab_slot_1..4` (`1.22s`) → 无缝切换单品 `use_from_container_*`
  - 收尾与检视：`idle_closed` / `close_zip` (`1.52s`) / `put_away` (`0.70s`) / `inspect_open` (`4.10s`)
- **黄金模板 2 — 止痛片（`单品药品/止痛片/`）**：6 颗独立可隐藏胶囊骨骼 `pill_1..pill_6`（`RenderType.entityTranslucent`）+ **9 套技能分级 COD 动画**（`draw`, `put_away`, `idle`, `inspect`, `use_standalone`, `use_veteran`, `use_from_container_novice`, `use_from_container_veteran`, `use_from_container`）。
- 实机演示视频：`assets_src/tarkov-medical-models/docs/videos/ifak_modular_full_demo.mp4`
- 其余 3 款血包已建精模待后续补槽位动画：`简易急救包`、`家庭医疗箱`（半透明水蓝盖）、`金属重型医疗箱`；预留空目录 `手术包/`。

---

## 四、最新交接状态

- **2026-12-03（Antigravity）**：
  - 在 `field-inventory` 就地初始化 Git 仓库并推送至公开仓库 `shanghua1/deep-combat`（`main` 分支），零改动保留 `Field Kit 0.3.0` 基线代码；
  - 同步导入全部已验收的装备/护甲配件/医疗模型与动画至 `assets_src/`；
  - **建议 Codex 下一轮优先项**：
    1. 评估并接入 1.21.1 所需依赖（GeckoLib 4 + 如可用之 TACZ 1.21.1 联动或兼容 HUD 剪影/状态机底座）；
    2. 搭建通用模块化改装台与槽位 `DataComponent`（先跑通「AS-EXFIL 挂载沙色耳机」+「护甲插入 SAPI 插板」+「IFAK 4 槽自由塞止痛片 + 开包鼠标点选分段动画」最小闭环）；
    3. 完成后 commit 并更新本节，交由 Antigravity 接手扩充剩余单品药、头盔配件（夜视仪/面罩）与其余 3 款医疗容器！
