# 《深度医疗 × TaCZ 1.2.0》IFAK 与止痛片第一人称视角、悬停命中与动画交接规范（回复 Codex）

> 配套标注图：**`assets_src/tarkov-medical-models/docs/codex_ifak_tacz_handoff_guide.png`**  
> 演示视频参考：**`assets_src/tarkov-medical-models/docs/videos/ifak_modular_full_demo.mp4`**

---

## 一、回答 Codex 的 3 个核心问题

### 1. 开包后玩家从哪一面看进去？相机参数 & TaCZ `idle_view` 对应方式
- **观察方向**：玩家从 IFAK **正面（Blockbench `-Z`）向包内（`+Z`）看进去**。打开时前盖 `case_lid` 沿下铰链向前向下翻开 `96°`，直接露出内部 2×2 的四个挂载槽位：
  - **1 号槽（左上）**：`slot_1_pos` — Blockbench `[+1.48, 5.15, 0.55]`（Bedrock X 镜像后 `[-1.48, 5.15, 0.55]`）
  - **2 号槽（右上）**：`slot_2_pos` — Blockbench `[-1.48, 5.15, 0.55]`（Bedrock X 镜像后 `[+1.48, 5.15, 0.55]`）
  - **3 号槽（左下）**：`slot_3_pos` — Blockbench `[+1.48, 2.35, 0.55]`（Bedrock X 镜像后 `[-1.48, 2.35, 0.55]`）
  - **4 号槽（右下）**：`slot_4_pos` — Blockbench `[-1.48, 2.35, 0.55]`（Bedrock X 镜像后 `[+1.48, 2.35, 0.55]`）
- **制作动画时调好的精确镜头参数（全部相对于 `root [0, 0, 0]`）**：
  - `open_select_idle` / `grab_slot_1..4` / `return_slot_1..4`：
    - 相机位置 **`pos = [0.0, 8.8, -14.8]`**，朝向目标 **`target = [0.0, 3.8, -0.4]`**（**向下俯角 `-19.15°`**，直视包内 4 格中央），**`FOV = 50°`**。
  - `draw_strap` / `draw_direct` / `idle_closed`：`pos = [0.0, 9.2, -16.8]` → `target = [0.0, 3.8, -0.5]`，`FOV = 52°`。
  - 止痛片单品手部镜头（`use_*` / `discard_empty`）：`pos = [0.0, 7.6, -13.6]` → `target = [0.0, 3.6, -0.6]`，`FOV = 50°`。
- **与 TaCZ `idle_view` + `camera` 的对应关系**：
  - **`idle_view`**（置于最外层 `parent = None`）：负责静态基础机位。在当前 `tools/export_medical.py` 中，`idle_view` 放到了 `[0, 5, -17]`、`rotation: [0, 180, 0]`（平视 `pitch = 0°`），因此视线偏低且没向下俯看包内。建议调整为 **`pivot: [0, 8.8, -14.8]`，绕 Y 朝向 `+Z`（`180°`）并给约 `19°` 向下俯角**（实际运行确认 X 轴正负号使镜头俯视 `med_slots [0, 3.8, 0.55]` 即可）。
  - **`camera`**（位于 `root` 下）：仅承载**相对抖动/呼吸/仰头吞药时的镜头微偏转**，直接对应 TaCZ 原生 `camera` 骨骼动画，不要把基础机位写进 `camera`。

### 2. 鼠标悬浮命中用哪块几何？`hover_outline` 层级与亮起效果
- **父子骨骼层级**（见 `painkillers.geo.json`）：
  ```text
  root [0, 3.6, 0]
   └─ blister_pack [0, 3.6, 0]        # 药板本体（20 cubes，外框 5.6 × 6.6 × 0.7 px）
       ├─ pill_1 .. pill_6            # 6 颗独立红白胶囊（每颗 4 cubes，按余量实时隐藏）
       └─ hover_outline [0, 3.6, 0]   # 1 个原生负尺寸倒壳方块，size = [-6.2, -7.2, -1.2]
  ```
- **鼠标命中体积（Hit-test）**：
  - 始终对 **`blister_pack` 的正尺寸包围盒**做屏幕投影或射线检测：单品本地范围为 `[-2.8, 0.3, -0.35]` ~ `[+2.8, 6.9, +0.35]`；挂载到 IFAK 槽位并缩放 **`0.42`** 后，对应以 `slot_K_pos` 为中心、半尺寸 **`(±1.18, ±1.39, ±0.15)`** 的紧凑长方体（**不要用负尺寸 `hover_outline` 做碰撞检测**）。
  - 建议将 `slot_1_pos..slot_4_pos` 对应的 4 个正包围盒 8 个顶点经当前第一人称 MVP 投影到屏幕坐标作为鼠标命中框，即可和真实 3D 药板像素级贴合（包括视差倾斜时也能精准跟随！）。
- **悬停亮起效果**：
  - 鼠标指到药板任意位置（含边缘）时，**仅显示该槽位 `s{K}_hover_outline` 并叠加新增的 `hover_pulse` 呼吸循环动画**（`1.10s`，scale `1.000 -> 1.038 -> 1.000`）。
  - 因为 `hover_outline` 是 `FrontSide` 背面剔除的负尺寸倒壳，**只会在药板 360° 轮廓外圈亮起一圈克制的亮青/冰白描边，正面胶囊与铝箔零遮挡**（见 `codex_ifak_tacz_handoff_guide.png` 右上角实景图；演示视频 `ifak_modular_full_demo.mp4` 中 **`00:03.87 – 00:05.87`** 为 `open_select_idle` 悬停选药片段）。

### 3. `grab_slot_2` 到 `use_from_container_novice` 的精确交接帧 + 急救包去向
- 以 **2 号槽（右上）** `grab_slot_2`（总长 `1.22s`）为例（4 个槽位节奏完全对称）：
  - `0.00s – 0.40s`：右手探入 2 号槽准备抓取，此时 `s2_mount` 仍在原位 `[0,0,0]`。
  - `0.40s – 0.85s`：右手将 2 号槽药板拉出弹力带，同时 `root`（急救包本体）从 `0.70s` 开始向画面下方下沉。
  - **`t = 1.22s`（精确交接帧！）**：`slot_2` 上提到屏幕中上方交接位，而 `bag_body` 已下沉到画面底部边缘处（见规范图第 2 行第 ③ 格）。
  - **在 `t = 1.22s` 执行切换**：
    1. 隐藏 `s2_mount` 与 `bag_body`（播放单品期间急救包不在主画面内，已在视野下方待命）；
    2. 显示 `dose_mount`（按该槽位剩余颗粒数套用 `dose_count_N`）；
    3. 立即从 `t = 0.00s` 开始播放 **`use_from_container_novice`**（`3.65s`）或 **`use_from_container_veteran`**（`2.08s`）。

---

## 二、本次同步补全的永久医疗动画标准（已导出并同步至 `assets_src/`）

1. **`单兵急救包`（现共 18 套动画 + 已修复重新导出标准 Bedrock 1.12.0 `ifak_medkit.geo.json`）**：
   - 新增 **`return_slot_1` / `return_slot_2` / `return_slot_3` / `return_slot_4`**（`1.05s`，`loop: hold_on_last_frame`）：
     - **当选中的药品用完 1 次后仍有余量（`remaining > 0`）**：藏 `dose_mount`，亮 `bag_body` + 更新后已少 1 颗药粒的 `s{K}_mount` → 播 `return_slot_K`（包升起、手把残余药板塞回原槽）→ 无缝衔接 `close_zip`（`1.52s`）→ `idle_closed` / `put_away`。
   - 新增 **`inspect_closed`**（`3.40s`）：闭合态按 `H` 检视时播放（左右翻转端详红十字章、织带与荧光棒），无需再用 `draw_direct` 替代。
2. **`止痛片`（现共 11 套动画，一板 6 颗 = TaCZ 6 发弹药，单品本身也是独立医疗道具）**：
   - 新增 **`discard_empty`**（`1.15s`，`loop: hold_on_last_frame`）：
     - **当吃掉最后一颗（`remaining == 0`，6 颗 `pill_1..6` 全隐藏露出空铝泡）**：无论是独立使用还是从 IFAK 抽出，均在服药结束时播 `discard_empty`（低头瞥一眼空铝板 → 左手脆落甩出画面左下角）。
     - 若来自 IFAK：`discard_empty` 播完后藏 `dose_mount`、亮 `bag_body`（此时该槽为空、**IFAK 总占比至此才扣除 `25%`**）→ 直接跳过 `return_slot_K` 播放 `close_zip`！
   - 新增 **`hover_pulse`**（`1.10s`，`loop: true`）：驱动 `hover_outline` 做柔和 `1.000 ↔ 1.038` 呼吸脉冲（在 IFAK 中可映射到 `s{K}_hover_outline`）。
   - 已有 **`inspect`**（`3.60s`）：单品止痛片手持检视动画已完整内置于 `painkillers.animation.json`。

---

## 三、附带发现的小提醒（`tools/export_medical.py` 贴图缩放）
- 顺手核查时注意到：`painkillers.geo.json` 的 UV 坐标系为 `texture_width: 128, texture_height: 128`，而贴图 `painkillers.png` 分辨率为 `256×256`（`ifak_medkit.png` 为 `512×512`，其 geo UV 为 `256×256`）。
- 合图拼成 `1024×512`（`desc: 512×256`）时，如果直接把 `256×256` 的 `painkillers.png` 贴到 `(512, 0)` 而未放大到 `512×512`（或未将止痛片 UV 按比例映射），会导致止痛片贴图下半区错位/偏小；建议把 `painkillers` 贴图用 `NEAREST` 放大至 `512×512`（或保持 `u += 256` 并把止痛片 UV 乘 `2`），就能和 IFAK 1:1 完美对齐！
