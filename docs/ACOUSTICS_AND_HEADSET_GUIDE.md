# 《深度作战 · Deep Combat》战术声学引擎、EQ 调音与耳机扩展指南

> 本文档完整说明本模组的声学架构、**6 段参量 Biquad EQ 调音方法**、**新增声学预设与耳机接入流程**、**声音打磨工作流**，以及客户端硬前置脚步声模组 **Presence Footsteps (NeoForge)** 的联动机制。

---

## 一、客户端必装声学伴生模组：Presence Footsteps (NeoForge)

本模组将 **[Presence Footsteps (NeoForge / `pf-neoforge`)](https://modrinth.com/mod/pf-neoforge)** 声明为**客户端硬前置**，原因与联动方式如下：

1. **为什么必须装它？**
   - 原版 Minecraft 的脚步声与环境交互极为单一（缺乏碎石、草丛、枯叶、金属格栅、积水、木板、装备碰撞等拟真细节）；
   - `Presence Footsteps` 为全材质地形脚步声与钻草丛/灌木摩擦声提供真实高频纹理，**只有有了这些丰富的高频声源，战术耳机的 EQ、前向拾音、门洞绕射和「恐惧放大器」才真正具有塔科夫级听声辨位价值**！
2. **本模组如何深度接管 Presence Footsteps？**
   - **`PresenceFootstepsRangeMixin`**：突破原版/PF 默认约 16m 的播音裁剪，将远距离脚步声与灌木摩擦声接入本模组战术耳机的 **`56–82m` 真实米制听距**；
   - **灌木/草丛蹭草专项强化（`DynamicAcousticEngine.java`）**：识别 `foliage` / `bush` / `grass` / `leaves` 等树叶草丛音效，给予自身 `2.15×`、远程 `2.45×` 的额外突出倍率与延伸传播距离，确保草丛埋伏「一动即暴露」；
   - **空间声学与彩六绕射联动**：所有 PF 脚步与蹭草声均经过本模组的 `VoxelSpatialSolver`（体素门洞/走廊绕射、墙体材质低通穿墙遮挡、上下楼音色区分与 EFX 矿洞/室内混响）；若玩家额外安装了 `Sound Physics Remastered (SPR)`，本模组会自动让渡折射计算并与之和平协同。

---

## 二、声学处理全链路（声音如何被「打磨」成形）

每一条进入耳机的声音都会按顺序经过以下 6 级 DSP 管线（均由 `AcousticProfile` 数据驱动，零硬编码）：

1. **服务端真实米制广播**（`ServerSoundRangeMixin` / `TaczSoundRangeMixin`）：按全服已注册耳机的最大听距（`AcousticProfile.maxBroadcastRange()`）放宽服务端发包距离，保证 72m 外的脚步/换弹/枪声真正传到客户端。
2. **塔科夫式前向扇区 + 反距离衰减**（`frontRange` / `rearRange` / `coneHalfAngleDeg` / `distanceFalloff`）：
   - 视线前方 `±coneHalfAngleDeg`（典型 `±75°` = `150°` 扇区）享有完整远距 `frontRange`，侧后方按 `rearRange` 衰减；
   - 距离衰减公式：$A(d) = \frac{1}{1 + k \cdot \max(0, d - 2)}$（`k = distanceFalloff`，越小则远处越清晰，如 `0.105` 通透远距 vs `0.26` 裸耳）。
3. **声源语义分级倍率**（`tacticalGain` / `ambientScale` / `selfStepScale`）：
   - **战术声源**（脚步、换弹、开关门、灌木、怪物、装备交互）：乘 `tacticalGain`；
   - **环境底噪**（风声、雨声、水流、岩浆、火焰、雷鸣）：乘 `ambientScale`（`环境降噪% = (1 - ambientScale) × 100%`；若 `ambientScale > 1.0` 如 `GSSh-01` 的 `1.18`，则为 `0%` 降噪并反向放大环境噪声！）；
   - **自身脚步与身体动作**：乘 `selfStepScale`（高端耳机压低自身脚步至 `0.72` 减少干扰，低端 `GSSh-01` 放大至 `1.18` 让人紧张感拉满）。
4. **纯 Java 6 段参量 Biquad EQ**（`SoundBufferMixin`）：在 PCM 音频缓冲层对声源做 6 段工作室级二阶 IIR 均衡整形（详见第三章）。
5. **动态枪爆压限器（Active Hearing Protection）**（`blastCeiling` / `duckFloor` / `releaseSeconds`）：
   - 遇到枪声/爆炸等高能量瞬态时，瞬时将其峰值压至 `blastCeiling`（如 ComTac VIII `0.26 ≈ -11.7 dB` 护耳；GSSh-01 `0.80` 几乎不压限）；
   - 同时短暂压低周围背景声至 `duckFloor`，再按 `releaseSeconds` 平滑恢复（旗舰 `0.18s` 极速回声，交火中依然听清侧翼摸近；廉价耳机 `0.46s` 恢复偏慢）。
6. **双耳空间定位（OpenAL Soft HRTF）+ EFX 室内/矿洞混响 + 彩六门洞绕射**：
   - `forceHrtf = true` 时自动启用 OpenAL Soft 双耳 HRTF，大幅强化前后与上下方位感；
   - `spatialClarity` 控制方向与门洞绕射解析度。

---

## 三、6 段参量 EQ 调音实战手册

每条 EQ 频段定义为 `new Band(FilterType, freqHz, gainDb, q)`，支持 5 种标准滤波器：
- `LOW_SHELF`（低频搁架：整体抬高或切掉某频率以下的低频）
- `PEAKING`（峰值钟形：精准提亮或挖空某一窄频带，**`Q` 值越大频带越窄越精准**）
- `HIGH_SHELF`（高频搁架：整体提亮空气感或滚降刺耳齿音）
- `HIGH_PASS` / `LOW_PASS`（高通/低通硬切）

### 各频段听感与战术作用速查表

| 频段区间 | 典型频率 | 在游戏里主要对应什么声音 | 调音经验（怎么调出不同耳机性格） |
| :--- | :---: | :--- | :--- |
| **超低频 / 风噪区** | `80–125 Hz` | 狂风、雷鸣、爆炸轰鸣、洞穴闷响 | **降噪/防风切 `-6 ~ -10 dB`**（ComTac VIII `-9.5 dB`）；若想做暖厚低音护耳（Sordin）则轻推 `+1.5 ~ +2 dB` |
| **低中频 / 闷糊区** | `250–420 Hz` | 脚步闷响、环境浑浊感、室内轰鸣 | 略减 **`-1.5 ~ -2.5 dB`** 可明显去闷提清晰；暖厚风格轻加 `+1.5 dB` |
| **中频 / 机械存在感** | `1000–1600 Hz` | 枪械拉栓、换弹、开关门、生物低吼 | 轻推 **`+0.8 ~ +2.2 dB`** 提升战术动作辨识度，不要过高以免发干像对讲机 |
| **中高核心 / 脚步主频** | **`2800–4000 Hz`** | **草地/石板/木板脚步、灌木蹭草、换弹脆声** | **听声辨位黄金频段！** 旗舰均衡推 `+3 ~ +4.2 dB (Q=1.2)`；恐惧放大器（GSSh-01）推至 **`+4.6 dB @ 3.8 kHz`** 制造极强警觉/尖锐感 |
| **高频细节 / 空气脆感** | `5000–6000 Hz` | 碎石摩擦、金属弹壳、树叶沙沙声 | 清脆型 `+1.8 ~ +3.4 dB`；耐听护耳型（Sordin）压 `-1.2 dB` 减少听觉疲劳 |
| **超高频 / 刺耳齿音区** | `7800–10500 Hz` | 金属尖啸、白噪嘶嘶声 | 旗舰/暖厚耳机用 `HIGH_SHELF` 滚降 **`-2.5 ~ -4.5 dB`** 久戴不累；通透/粗糙耳机保持 `+0.5 ~ +1.0 dB` |

### 游戏内实时调音与 A/B 盲听打磨流程
本模组内置了免重启实机监听指令 **`/dc_audio`**（详见 `AcousticCommands.java`）：
1. `/dc_audio status`：查看当前生效预设、米制前后听距、降噪率、压枪恢复、所在房间封闭度/混响衰减、HRTF/EFX 状态及最近声源遥测；
2. `/dc_audio preset <id>`：实时在 `comtac8` / `gssh_raw` / `delta_open` / `sordin_warm` / `razor_balanced` / `naked` 之间秒切对比听感（测试完输入 `/dc_audio preset auto` 恢复随穿戴耳机自动切换）；
3. `/dc_audio debug on`：开启屏幕实时空间与门洞绕射监控条，边走过门口、上下楼梯、穿草丛、开枪边观察衰减与压限曲线，逐参数迭代打磨！

---

## 四、新增声学预设 & 接入新款模块化耳机完整流程

### 第 1 步：注册新的 `AcousticProfile` 声学预设
打开 `src/main/java/dev/momo/fieldkit/acoustics/AcousticProfile.java`：
1. 新增常量（示例）：
   ```java
   public static final AcousticProfile MY_NEW_PRESET = new AcousticProfile(
       "my_preset_id", "型号名 (声学风格简述)",
       64.0f, 43.0f, 75.0f, 0.145f,   // frontRange, rearRange, coneHalfAngleDeg, distanceFalloff
       1.18f, 0.32f, 0.84f,           // tacticalGain, ambientScale, selfStepScale
       0.36f, 0.54f, 0.24f,           // blastCeiling, duckFloor, releaseSeconds
       0.97f, true,                   // spatialClarity, forceHrtf
       List.of( /* 6 条 Band EQ 曲线 */ )
   );
   ```
2. 在类底部的 `static { register(...); }` 中加入 `register(MY_NEW_PRESET);`——编译进游戏即可先用 `/dc_audio preset my_preset_id` 实机调音定稿！

### 第 2 步：按「头盔模块化双形态标准」制作耳机 3D 模型与贴图
所有耳机**必须**遵循 `armorHead [0, 24, 0]` 双形态互斥骨骼结构（**绝不是两套模型叠加！**）：
- `earcups_core`（常显）：左右耳罩、海绵耳垫、按键旋钮、连接线、麦克风；
- `headband_bare`（仅裸戴 / 手持 / 背包 3D 预览 / 桌面摆放时显示，挂上头盔时彻底隐藏）：头梁/弹簧钢丝弓梁与顶部托垫；
- `rail_mounts`（仅挂载到头盔 `headset_pos` ARC 导轨时显示，裸戴时彻底隐藏）：导轨快拆夹具与悬臂。
- 先出概念图 → 建完完整几何（`fix_z_fighting remaining: 0`）→ 独立不重叠 UV 整图打包 → 3D 世界空间统一烘焙各配色 + LabPBR 1.3 `_n.png` / `_s.png` → 生成 `64/128` 图标与展示图 → Blockbench 绑定中文名与 `save_path`。

### 第 3 步：接入物品、渲染、配方与文档（零遗漏清单）
1. **`HeadsetItem.java`**：新增工厂方法，指定 `modelId`、`nameKey`、`colorKey`、`descriptionKey`、`defaultGrams`、`AcousticProfile` 与 `GearQuality`（已自动实现 `Equipable` 裸戴 + 头盔 `ArmorRefit.Slot.HEADSET` 导轨改装 + `EquipmentItemRenderer` + `TacticalArmorLayer` + `DisplayPropRenderer` 全双形态自动切换！）；
2. **`ArmorCatalog.java`**：批量注册全部配色变体；
3. **`EquipmentItemRenderer.java`**：将新 `modelId` 加入 `centerY` 的 `28.6f` 分支；
4. **资源文件**：放置 `models/equipment/<modelId>.geo.json`、`textures/equipment/<item_id>{,_n,_s}.png`、`textures/item/<item_id>.png`、`models/item/<item_id>.json`（`neoforge:separate_transforms`）、`data/fieldkit/recipe/station/armor/<item_id>.json`、双语 `zh_cn.json` / `en_us.json`；
5. **总表与门禁**：登记至 `docs/ITEM_SPECS_AND_LORE.md`，接入 `tools/audit_asset.py` 并运行全项 `PASS` + Gradle 编译通过！

---

## 五、已实装头盔与耳机声学配置清单

- **`3M Peltor ComTac VIII`（金 · 4 色）**：`COMTAC_VIII`（`72m / 46m`, `82% ANC`, `0.18s` 压枪恢复），支持裸戴与头盔 ARC 导轨双形态。
- **`AS-Sordin 特警主动拾音耳机`（蓝 · 夜影黑/警务蓝/狼灰）**：`SORDIN_WARM`（`58m / 40m`, `60% ANC`, `0.26s` 压枪恢复，暖厚低音久戴不累），支持裸戴与 `AS-PASGT` / `AS-EXFIL` ARC 导轨双形态。
- **`GSSh-01 (6M2)`（绿 · 3 色）**：`GSSH_RAW`（`56m / 41m`, `0% ANC`, `0.46s`），双形态全拾音“恐惧放大器”。
- **封闭式/外骨骼头盔被动与内置声学（禁止佩戴外部耳机）**：
  - `AS-RSH4 重型防暴防弹头盔`（紫 · 4 色）：绑定 `HELMET_MUFFLED`（`27.0m / 23.4m`，**`-10%` 听力衰减** + 柔和高频闷听感）。
  - `AS-EXO5 外骨骼全包防弹头盔`（金 · 4 色）：绑定 `HELMET_EXO_ACTIVE`（`33.0m / 28.6m`，**`+10%` 内置传感听力增强** + 中度枪爆压限）。
  - 后续规划预留独立「战术耳塞」槽位供此类封闭头盔扩展（当前暂未实装）。
