# 《深度医疗》Mod — Codex 第一轮框架交接规范

> **定位**：与《深度作战》并列的独立 Minecraft NeoForge Mod（《深度医疗》）。  
> **协作分工**：本轮先由 Codex 搭好**数据驱动核心框架 + 通用渲染/状态机底座**；框架跑通后由后续会话接手扩充更多单品药品、容器模型、手感打磨与小功能。  
> **资产根目录**：`C:\Users\shanghua\.gemini\antigravity\scratch\tarkov-medical-models\`

---

## 一、核心设计目标（请按数据驱动搭底座，方便后续零代码扩展）

1. **改装台式模块化医疗容器（仿 TACZ 配件挂载思路）**
   - 医疗容器（如 `IFAK`）本身是带 N 个槽位的空壳，通过改装台/界面向槽位塞入任意**单品药品**（允许混搭或全塞同一种药，例如 4 槽全塞 `止痛片`）。
   - 容器的槽位内容使用 `DataComponent`（列表/Map 存 `ItemStack`）持久化。
   - **百分比 + 可视化逐件消耗**：容器总体显示剩余容量百分比（或合并总医疗量），同时每个槽位物品独立记录使用次数；单品药耗尽后从槽位移除（模型里真实消失），或单品自身逐颗隐藏（如止痛片 `pill_1`..`pill_6`）。
2. **第一人称分段状态机 + 开包后鼠标自由点选**
   - 彻底解耦 `容器` 与 `单品药品`，避免 `N × M` 组合爆炸：
     - **容器**只负责：`随机掏包` → `拉拉链展开` → `展开待选（鼠标选槽位）` → `按槽位抽出交接` → `拉回拉链合包/收起`
     - **单品药品**只负责：`独立掏出/检视/使用` 与 `从容器抽出后的接管使用`
3. **塔科夫式医疗熟练度分级（Skill Tier）**
   - 玩家附件/能力记录医疗技能等级（初期可简单按 `NOVICE` / `VETERAN` 两档，阈值可配置），控制播放 `*_novice`（动作更仔细/有确认读标签或拉链卡顿）还是 `*_veteran`（肌肉记忆快节奏）动画。

---

## 二、已就绪的黄金模板资产（可直接接入跑通完整闭环）

| 角色 | 目录 | 模型 / 贴图 / 动画 / 图标 |
| :--- | :--- | :--- |
| **容器黄金模板：单兵急救包 (IFAK)** | `血包/单兵急救包/` | `ifak_medkit.geo.json`<br>`ifak_medkit.png`<br>`ifak_medkit.animation.json` (`13 套动画`)<br>`icons/ifak_medkit_{64,128}.png` |
| **单品黄金模板：止痛片 (Painkillers)** | `单品药品/止痛片/` | `painkillers.geo.json`<br>`painkillers.png` (含半透明 Alpha)<br>`painkillers.animation.json` (`9 套动画`)<br>`icons/painkillers_{64,128}.png` |
| **其余容器模型（已建好可开盖精模，待后续补槽位动画）** | `血包/简易急救包/`<br>`血包/家庭医疗箱/`<br>`血包/金属重型医疗箱/` | 均含 `.geo.json`、`.png`、`icons/*_{64,128}.png`（其中 `family_medbox.png` 含半透明水蓝塑料盖 Alpha） |
| **预留扩展目录** | `手术包/` | 空目录，预留给后续硬核手术包附属内容 |

---

## 三、模型骨骼与渲染契约（严格按以下约定编写通用渲染器）

### 1. 第一人称手臂与镜头骨骼（兼容 TACZ 1.1.4+ 规范）
- 所有第一人称模型均包含：
  - `camera`：绑定第一人称视角旋转偏移（COD 镜头微震、仰头吞药反馈）。
  - `left_hand -> lefthand_pos`、`right_hand -> righthand_pos`：关键帧全部作用在父级 `left_hand` / `right_hand` 上；渲染时隐藏 `*_pos` 内的占位方块并替换为玩家当前皮肤的左右手臂。

### 2. 容器槽位挂点契约（`ModularMedContainerRenderer`）
- `ifak_medkit.geo.json` 内部挂点结构：
  - `root` → `strap_pivot` (`[0, 8.28, 0.75]`) → `med_slots` → `slot_1`..`slot_4` → **`slot_1_pos`..`slot_4_pos`**
  - 槽位空间排布（第一人称面向镜头）：
    - `slot_1_pos` (`[ 1.48, 5.15, 0.55]`)：左上
    - `slot_2_pos` (`[-1.48, 5.15, 0.55]`)：右上
    - `slot_3_pos` (`[ 1.48, 2.35, 0.55]`)：左下
    - `slot_4_pos` (`[-1.48, 2.35, 0.55]`)：右下
- **子模型挂载变换公式（所有标准单品通用）**：
  - 在渲染 `slot_K_pos` 骨骼回调时，读取容器第 `K` 槽位的 `ItemStack`；若非空，则在该骨骼矩阵下：
    1. 统一缩放 **`0.42f`**（可由容器槽位配置覆盖）；
    2. 平移抵消单品默认几何中心 `[0, -3.6/16, 0]`（即以单品中心 `[0, 3.6, 0]` 对齐 `slot_K_pos` 枢轴）；
    3. 渲染该单品模型的本体骨骼（跳过单品自带的 `left_hand`/`right_hand` 骨骼！），并按该 `ItemStack` 剩余次数隐藏已消耗子骨骼（例如止痛片 `pill_1`..`pill_6`）。

### 3. 逐颗/逐件可见性、负尺寸描边（`hover_outline`）与半透明渲染
- **止痛片 `pill_1`..`pill_6`**：总次数 6 次，已消耗 `k` 次时依次隐藏 `pill_1`..`pill_k`（留出真实深色空药泡洞）。
- **原生负尺寸悬停描边标准（`hover_outline`）**：所有独立单品药品（已以 `止痛片` 为范本）均在本体下内置负尺寸 Inverted-Hull 骨骼 **`hover_outline`**（`size` 三轴为负，外扩约 `0.20~0.28 px`，映射贴图专用冰白微光色块）；平时隐藏，鼠标悬停在对应槽位时直接显示 `hover_outline` 并可叠加柔和呼吸自发光。
- **半透明材质**：`painkillers.png` 与 `family_medbox.png` 含 RGBA 半透明像素，渲染器请返回 `RenderType.entityTranslucent(texture)`。

---

## 四、分段状态机契约（精确动画名对照表）

### A. 模块化容器（`ifak_medkit.animation.json`）

| 状态 / 事件 | 播放动画名 | 循环模式 | 说明 |
| :--- | :--- | :--- | :--- |
| 掏出（50% 随机 A） | `draw_strap` (`1.42s`) | `once` | 拎顶部红织带单摆甩出，左手托底接稳 |
| 掏出（50% 随机 B） | `draw_direct` (`0.86s`) | `once` | 双手直接利落抄出 |
| 闭合待机 | `idle_closed` (`3.20s`) | `loop` | 闭合持包呼吸 |
| 右键打开（新手） | `open_unzip_novice` (`2.45s`) | `hold` | 分边拉拉链、拐角微卡顿后掀开前盖 |
| 右键打开（老兵） | `open_unzip_veteran` (`1.24s`) | `hold` | 双手同步拉到底并弹开前盖 |
| **展开鼠标选药态** | `open_select_idle` (`3.40s`) | `loop` | **前盖全开 `-96°`，解锁光标/显示 2×2 槽位选框让玩家点击或滚轮选择** |
| 点击槽位 `K` (1~4) | `grab_slot_1` .. `grab_slot_4` (`1.22s`) | `hold` | 对应手伸入槽位 `K` 将挂点物资抽出至屏幕中央并下沉容器 → **结束后无缝切入该单品的 `use_from_container_*`** |
| 取消/用完合包 | `close_zip` (`1.52s`) | `once` | 拍盖 + 双红拉链头拉回顶部 |
| 收包切走 | `put_away` (`0.70s`) | `once` | 下沉收起 |
| 展开态检视 | `inspect_open` (`4.10s`) | `once` | 左右倾斜欣赏当前 DIY 塞入的 4 格定制物资 |

### B. 独立单品药品（`painkillers.animation.json`）

| 状态 / 事件 | 播放动画名 | 时长 | 说明 |
| :--- | :--- | :--- | :--- |
| 单独掏出 / 收起 / 待机 / 检视 | `draw` / `put_away` / `idle` / `inspect` | — | 标准第一人称交互 |
| 单独使用（新手 Lv.1） | `use_standalone` | `5.40s` | 掏出看正面 → 翻背从上到下读说明 → 两次按压破箔 → 吞服放下 |
| 单独使用（老兵） | `use_veteran` | `2.55s` | 免翻背，一按破箔秒吞 |
| **容器抽出接管（新手）** | `use_from_container_novice` | `3.65s` | 承接 `grab_slot_K` 结尾，从容翻背确认后两次按压破箔吞服 |
| **容器抽出接管（老兵）** | `use_from_container_veteran` | `2.08s` | 承接 `grab_slot_K` 结尾，老兵干脆破箔秒吞（另保留 `use_from_container` 兼容） |

---

## 五、建议 Codex 第一轮只专注完成的骨架范围（省额度）

1. **Mod 基础工程与注册**：`deep_medical`（深度医疗）NeoForge 工程骨架、物品注册（`IFAK` + `止痛片` 先跑通）、`DataComponent`（容器槽位列表 + 单品剩余使用次数）、玩家医疗熟练度 Attachment。
2. **改装配药界面 / 工作台**：支持打开 `IFAK` 的 4 格改装槽位自由塞入/取出单品药品（先验证全塞 4 板止痛片）。
3. **通用 GeckoLib 渲染器**：实现手臂替换（`lefthand_pos`/`righthand_pos`）、`camera` 骨骼视角联动、`slot_1_pos..slot_4_pos` 子模型动态嵌套挂载与 `pill_1..6` 逐颗隐藏。
4. **分段动画状态机 + 鼠标选槽交互**：跑通 `draw_strap/draw_direct` → `open_unzip_*` → `open_select_idle`（鼠标悬停点击 4 格）→ `grab_slot_K` → `止痛片 use_from_container_*` → 扣减次数与回血/止痛 Buff → `close_zip`。

> 其余单品药品（止血带/注射笔/以军绷带/止血纱布等）、其余容器的模块化改造、暴雪粒子/音效与细分医疗效果均可留到第二轮由后续会话基于此框架快速填充！
