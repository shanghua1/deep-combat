# 《深度作战 · Deep Combat》统一建模、贴图、负尺寸描边与动画标准

> 本文件固化本项目的 Blockbench 3D 建模与动画铁律，适用于后续所有**装备、护甲配件、医疗容器与独立单品药品**的制作与验收。

---

## 一、全局建模与贴图硬性标准

1. **格式与 UV**：
   - 穿戴护甲、可开盖医疗容器、独立第一人称动画药品：统一使用 **`geckolib_model`**（`format_version: "1.12.0"`），**必须 `box_uv: false`（全逐面 UV）**，防止薄片结构与精细标识糊掉。
   - 静态背包/胸挂/可摆放防弹插板：使用 **`java_block`**，并写入校准后的 `display` 变换（`gui.rotation: [14, 158, 0]`，正面 `-Z` 朝向镜头左侧偏 `22°`）。
2. **零闪烁验收**：所有新模型交付前必须通过 `fix_z_fighting` 检查且 **`remaining: 0`**，并逐视图肉眼截图验收。
3. **GUI 高清图标**：每款模型/皮肤均需以统一**左向微侧 `22°`** 模型直出透明 PNG 图标 `icons/<stem>_64.png`（小格）与 `icons/<stem>_128.png`（大格）。
4. **半透明材质**：含半透明 Alpha 的贴图（如 `painkillers.png`、`family_medbox.png`）在代码渲染层统一走 `RenderType.entityTranslucent`。

---

## 二、医疗单品负尺寸悬停描边标准（`hover_outline` 必做！）

凡是需要支持「展开医疗容器后鼠标悬停高亮选药」的**所有独立单品医疗模型**，必须按以下标准内置原生负尺寸描边骨骼：

1. **统一骨名与层级**：
   - 在单品主本体骨骼下（如 `blister_pack`）新建独立子骨骼 **`hover_outline`**，枢轴与主本体中心对齐（标准单品中心 `[0, 3.6, 0]`）。
2. **原生负尺寸 Inverted-Hull 写法**：
   - 在 `hover_outline` 内创建包裹单品外轮廓的负尺寸方块（`from > to`，导出到 Bedrock `.geo.json` 时 `size` 三轴均为负值，例如止痛片 `size: [-6.2, -7.2, -1.2]`）；
   - 外扩厚度控制在 **`0.20 ~ 0.28` 方块像素**（紧贴轮廓、轻薄克制，绝不笨重）；
   - 因为负尺寸法线天然朝内，开启背面剔除（`FrontSide`）后正面自动透明无遮挡，仅在 360° 轮廓边缘露出干净描边。
3. **专用微光色块（贴图留位）**：
   - 在单品贴图的未使用角落预留一块 `16×16` 专用描边色块（标准色：克制冰白微蓝 `RGB(218, 248, 255)`，Alpha `215~245`），`hover_outline` 全部 6 面 UV 映射至该色块。
4. **代码侧控制规范**：
   - 非悬停态隐藏 `hover_outline`；
   - 鼠标悬停在对应槽位上时显示 `hover_outline`，可按需叠加柔和正弦呼吸自发光（无需手写复杂屏幕描边 Shader）。

---

## 三、TACZ 第一人称手臂与模块化容器挂点标准

1. **手臂与镜头骨骼（兼容 TACZ 1.1.4+）**：
   - 必含 `camera`、`left_hand -> lefthand_pos`（视角左 `+X`）、`right_hand -> righthand_pos`（视角右 `-X`）。
   - 手臂自然外展呈 `/ \` V 型战术夹角（`lefthand_pos` 旋转 `[-24, -24, 0]`、`righthand_pos` 旋转 `[-24, +24, 0]`），严禁交叉挡镜头。
   - 所有关键帧严格 K 在父级 `left_hand` / `right_hand` 上，**严禁直接 K 帧在 `*_pos` 替换锚点上**。
2. **容器改装槽位标准**：
   - 采用双层包装 `slot_K -> slot_K_pos`（关键帧只作用在 `slot_K`），单品统一以中心 `[0, 3.6, 0]` 对齐 `slot_K_pos`，IFAK 标准槽位缩放 `0.42f`。
   - 单品内部逐颗消耗件分独立子骨骼（如 `pill_1..pill_6`），消耗后依次隐藏。
3. **头盔与护甲改装标准**：
   - 战术头盔 `armorHead` 统一预置 `headset_pos` (`[0,24,0]`)、`nvg_pos`、`visor_pos`；
   - 战术耳机对齐 `armorHead` `[0,24,0]`，分 `earcups_core`（常显）、`rail_mounts`（挂头盔显）、`headband_bare`（裸戴显，挂头盔隐藏）；
   - 防弹插板（SAPI）为 `java_block` 可摆放精模 × 多等级皮肤，插入护甲槽位后穿戴不渲染。

---

## 四、COD 风格真人沉稳动画节奏标准

- **禁止「急吼吼」的无停顿赶进度**：动作必须有重量感、微预备、弹性阻力感与自然回稳停顿（参考 `IFAK` 已校准的沉稳标杆：`draw_strap 1.42s`、`open_unzip_novice 2.45s`、`open_unzip_veteran 1.24s`、`grab_slot 1.22s`、`close_zip 1.52s`）。
- **塔科夫医疗技能阶梯**：核心医疗动作均需区分 **新手 Lv.1（`*_novice` / `use_standalone`：有辨认确认、读背板说明、卡顿/二次发力等细节）** 与 **熟练老兵（`*_veteran`：干脆利落但不慌乱）**，且区分**独立使用**与**容器抽出接管（`use_from_container_*`，略微加快衔接）**。
- **导出铁律**：Blockbench 导出 `.animation.json` 时必须逐条调用 `a.compileBedrockAnimation()` 组装 `format_version: "1.8.0"`，并在脚本结束后将 Blockbench 停留在 `Animate` 模式对应动作 `t=0` 便于直接空格预览。
