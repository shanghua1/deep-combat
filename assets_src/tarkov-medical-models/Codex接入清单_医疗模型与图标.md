# Codex 接入清单 — 塔科夫医疗物资模型（可开盖动画 + 全内构 + 图标）

> 独立医疗物资根目录：`C:\Users\shanghua\.gemini\antigravity\scratch\tarkov-medical-models\`
> 目录分类：
> - `血包/`（4 款已全部建模验收，GeckoLib `.geo.json` + 贴图 + `icons/*_{64,128}.png`）
> - `手术包/`（空目录，预留给后续硬核医疗附属 Mod）

---

## 一、4 款血包模型与动画骨骼总览

所有模型均为 **GeckoLib 4 Animated Model（`format_version: "1.12.0"`，全逐面 UV 零重叠）**，默认保存为闭合状态，所有铰链轴心均已精准对齐，可直接用于第一人称/第三人称打药开盖动画：

| 装备名 | 目录 | Geo / 贴图 / 图标 | 铰链盖子骨骼 & 开盖旋转 | 内置可动画药品骨骼（独立子骨骼） |
| :--- | :--- | :--- | :--- | :--- |
| **简易急救包** (`72 cubes`) | `血包/简易急救包/` | `simple_medkit.geo.json`<br>`simple_medkit.png`<br>`icons/simple_medkit_{64,128}.png` | `case_lid`（后铰链，绕 X 轴 `+104°` 掀开） | `bandage_roll`, `gauze_pack`, `antiseptic_vial`, `bandaid_strips`, `mini_tweezers` |
| **单兵急救包** (`87 cubes` 模块化空壳) | `血包/单兵急救包/` | `ifak_medkit.geo.json`<br>`ifak_medkit.png`<br>`ifak_medkit.animation.json` (`71 KB`)<br>`icons/ifak_medkit_{64,128}.png` | `strap_pivot`（顶部红织带单摆枢轴 `[0,8.28,0.75]`）<br>`zipper_pull_l` / `zipper_pull_r`（沿轨滑动双红拉链头）<br>`case_lid`（前翻 `-96°`）+ `camera` + `left_hand/right_hand` | **4 个标准改装挂载槽位**（无写死内置药，可任意挂载单品模型，哪怕全塞 4× 止痛片！建议槽位缩放 `0.42`，以单品中心 `[0,3.6,0]` 对齐 `slot_K_pos`）：<br>`slot_1 -> slot_1_pos` (`[1.48,5.15,0.55]`), `slot_2 -> slot_2_pos` (`[-1.48,5.15,0.55]`), `slot_3 -> slot_3_pos` (`[1.48,2.35,0.55]`), `slot_4 -> slot_4_pos` (`[-1.48,2.35,0.55]`)<br>**13 套分段动画**：`draw_strap` / `draw_direct`（随机掏包）, `idle_closed`, `open_unzip_novice` / `open_unzip_veteran`, `open_select_idle`（鼠标自由点选循环）, `grab_slot_1..4`（槽位抽出交接）, `close_zip`, `put_away`, `inspect_open` |
| **家庭医疗箱** (`105 cubes`) | `血包/家庭医疗箱/` | `family_medbox.geo.json`<br>`family_medbox.png`<br>`icons/family_medbox_{64,128}.png` | `case_lid`（后铰链 `+102°`）、`lid_handle`（提手）、`inner_tray`（可上提分层托盘） | 上层：`pill_bottle_orange`, `blister_pack`, `bandaid_box`, `thermometer`<br>下层：`alcohol_bottle`, `bandage_rolls`, `syringe_large`, `ointment_tube` |
| **金属重型医疗箱** (`121 cubes`) | `血包/金属重型医疗箱/` | `heavy_metal_medbox.geo.json`<br>`heavy_metal_medbox.png`<br>`icons/heavy_metal_medbox_{64,128}.png` | `case_lid`（后铰链 `+98°`）、`lid_handle`（提手）、`inner_tray`（金属分层托盘） | 上层：`auto_injector_1`, `auto_injector_2`, `serum_vials`, `surgical_shears`<br>下层：`iv_saline_bag`, `trauma_dressing`, `med_glass_bottle` |

---

## 一点五、独立单品药品与 TACZ 双手臂 COD 动画模板（已打磨完成）

| 药品名 | 目录 | 模型 / 贴图 / 动画 / 图标 | TACZ 手臂与镜头骨骼 | 独立动态消耗骨骼 & 动画列表 |
| :--- | :--- | :--- | :--- | :--- |
| **止痛片（铝塑药板）** (`48 cubes`) | `单品药品/止痛片/` | `painkillers.geo.json`<br>`painkillers.png`<br>`painkillers.animation.json` (`63 KB`)<br>`icons/painkillers_{64,128}.png` | `camera`<br>`left_hand -> lefthand_pos`<br>`right_hand -> righthand_pos` | 6 颗独立胶囊骨骼：`pill_1`..`pill_6`（可随消耗逐颗隐藏留空泡！挂载至容器槽位时以中心 `[0,3.6,0]` 对齐 `slot_K_pos`、统一缩放 `0.42`）<br>**9 套 COD 动画（全覆盖独立 + 容器衔接 × 新手/老兵分级）**：`draw`, `put_away`, `idle`, `inspect`, `use_standalone` (`5.40s` 新手级), `use_veteran` (`2.55s` 熟练级), `use_from_container_novice` (`2.65s` 容器抽出新手确认版), `use_from_container_veteran` (`1.55s` 容器抽出老兵秒吞版), `use_from_container` |

- **TACZ 手臂规范提示**：`单兵急救包` 与 `止痛片` 均已按 TACZ 1.1.4+ 规范配置 **`left_hand -> lefthand_pos`** 与 **`right_hand -> righthand_pos`**（所有关键帧均作用于父级 `left_hand` / `right_hand` 控制器，绝不直接 K 帧在 `*_pos` 替换锚点上），且均包含 `camera` 震动/仰头骨骼，直接兼容 TACZ 玩家皮肤手臂替换与 Lua 状态机衔接播放！

---

## 二、重要渲染提示（务必告知 Codex）

1. **`家庭医疗箱` 半透明水蓝盖渲染**：
   - `family_medbox.png` 中的水蓝色顶盖像素带有真实半透明 Alpha（主体约 `138/255`，折边约 `215/255`）。
   - 在 GeckoLib `GeoItemRenderer` / `GeoBlockRenderer` 中请重写 `getRenderType(...)` 返回 **`RenderType.entityTranslucent(texture)`**，即可在游戏中完美呈现「下白上水蓝半透明塑料盖，透过盖子直接看到盒内药品」的质感！
2. **GUI / 轮盘图标**：
   - 4 款均已按与装备包完全统一的**左向微侧 22°** 生成 `icons/<stem>_64.png`（小格/医疗轮盘用）和 `icons/<stem>_128.png`（大格用），风格 100% 统一不糊。
