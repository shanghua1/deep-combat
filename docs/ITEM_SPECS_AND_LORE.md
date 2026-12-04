# 《深度作战 · Deep Combat》全物品型号命名、重量、负面效果与世界观设定总表

> **适用范围**：当前已合并并实装进《深度作战》（`fieldkit`）的全部装备、护甲、配件、医疗道具、储物箱与工作站（**暂未入游戏的 4 款医疗箱/手术包暂不列入**）。  
> **负重体系基准**（对齐 `CarryRules.java`）：绿轻载 `< 20.0 kg`（自由疾跑）｜黄负重 `20.0–35.0 kg`（禁止疾跑）｜红超载 `35.0–45.0 kg`（仅步行、禁跳跃）｜满载 `≥ 45.0 kg`（无法移动）。

---

## 一、核心阵营与品牌世界观设定

### 1. Codex 集团（Codex Group）× FX 特勤小队（FX Squad）
- **Codex 集团**：掌控多条前沿隔离区补给干线、能源节点与生物实验室的跨国科技安保财团。
- **FX 小队（Field eXecution Squad）**：Codex 集团直属私人武装特勤队，编制精干，奉行「低轮廓、快机动、高出勤率」的轻装突击原则。FX 制式装具强调轻量化与贴身取用，是干员踏入危险区最可靠的中坚标准配备。

### 2. AS 防务重工（Aegis Stratagem / 阿吉斯战略防务，简称 AS）
- **定位**：发源于极寒试验场的高端跨国军工复合体与重装特勤承包商，在前沿隔离区既向 Codex 集团供应顶级单兵重甲与特种复合材料，又在绝密高危任务中派出直属重装分队与之暗中竞合。
- **品牌基因**：所有制式装备均经过 `-40°C` 极寒与强风沙测试，以标志性的 **AS 数码雪地/沙地迷彩**、重型模块化弹道护甲（`AS-EXFIL` / `AS-IOTV Gen4` / `AS-Crye G3` / `AS-Lowa`）与超轻复合插板闻名；旗下 **AS Bespoke 高定工坊** 更为高净值老兵提供航空铝与奢华皮具定制据点箱。

### 3. 战区民用与第三方军规体系
- **旧式军需（M38 / M42 系列）**：战备仓库流出的粗帆布单兵装具，便宜轻便、无穿戴负担，是新人白手起家的过渡选择。
- **K-Runner（疾行者）**：战前流行于都市的机能运动品牌，剪裁轻快、色彩鲜明，在轻装跑图与快速搜刮中颇受欢迎。
- **第三方军规与战地医疗**：`3M Peltor`（主动拾音通信）、`AR500 / ESAPI / Ti-6Al4V`（各等级标准防弹插板）、战地急救体系（`IFAK-Mk2`、`Analgin-6`、`ETD-4`、`EpiPen-0.3`、`Morphine-10`、`HemoSynth-O`）。

---

## 二、全物品规范型号、重量、负面效果与文案总表

> **说明**：同一型号的不同配色共享重量、负面效果与主描述，仅在副标签区分涂装配色。

### A. 背包与胸挂（携行装备）

| 注册 ID (`fieldkit:...`) | 规范型号名称 | 品质 | 占格 / 容积 | 自重 (`kg` / `g`) | 装备负面效果（常驻） | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `simple_satchel` (+3色) | **M38 帆布单肩挎包** | 白 | 2×1 / 4格 | **0.25 kg** (`250g`) | 无（`0%`） | 上世纪战备仓库流出的双层粗帆布旧挎包，虽装不了多少东西，但背在胸前几乎感觉不到重量。 |
| `canvas_sack` (+3色) | **M42 复古军用帆布包** | 白 | 2×2 / 6格 | **0.40 kg** (`400g`) | 无（`0%`） | 仅靠粗麻绳收口的单仓老式行军袋，结构简陋耐造，是无数新人踏入战区的第一只背包。 |
| `sport_sling` (+2色) | **K-Runner S6 运动斜挎包** | 绿 | 2×2 / 6格 | **0.35 kg** (`350g`) | 无（`0%`） | K-Runner 都市机能系列斜挎包，贴身不晃动，底部横袋刚好塞进随身急救品或杂物。 |
| `sport_backpack` (+2色) | **K-Runner B20 运动双肩包** | 绿 | 3×3 / 12格 | **0.65 kg** (`650g`) | 移速 **`-1%`** | 轻量化防泼水尼龙双肩包，规整的 3×4 主仓兼顾日常容量与跑动灵活性。 |
| `basic_rig` | **FX-CR2 便携式战术胸挂** | 绿 | 2×3 / 10格 | **0.60 kg** (`600g`) | 移速 **`-2%`** | Codex 集团为旗下私人武装 FX 小队配发的标准轻型胸挂，短袋快拔、长袋贴身，专为高机动交火优化。 |
| `field_pack` | **FX-BP18 轻量突击背包** | 蓝 | 3×3 / 16格 | **1.10 kg** (`1100g`) | 移速 **`-3%`** | Codex 集团 FX 小队制式 18 升突击包，背负系统贴合肩背，在充足容量与敏捷移动间取得绝佳平衡。 |
| `as_medical_rig` (+5色) | **AS-MR04 重型医疗胸挂** | 金 | 3×3 / 20格 | **1.45 kg** (`1450g`) | 移速 **`-4%`** | AS 阿吉斯防务为战地急救官打造的重型分仓胸挂，两侧长袋与中央快取仓可有序容纳整套急救与弹药补给。 |
| `as_elite_backpack` (+5色) | **AS-EBP45 精英单兵作战背包** | 金 | 4×4 / 68格 | **2.40 kg** (`2400g`) | 移速 **`-5%`** | AS 阿吉斯战略防务旗舰 45 升长途突击背囊，配外置睡垫与多组侧底附包，塞满后足以支撑整支小队跨区撤离。 |

> **Codex 平衡备注**：目前 `FieldKit.java` 中 `basic_rig` 为 `500g / -5%`、`field_pack` 为 `1000g / -3%`，建议统一调整为上表更平滑的阶梯（`FX-CR2: 600g / -2%`，`FX-BP18: 1100g / -3%`，`AS-MR04: 1450g / -4%`，`AS-EBP45: 2400g / -5%`），体现 FX 轻快机动 vs AS 重装大容量的鲜明定位！

---

### B. 战术护甲、防弹插板与头盔配件

| 注册 ID (`fieldkit:...`) | 规范型号名称 | 品质 | 占格 | 自重 (`kg` / `g`) | 装备负面效果（常驻） | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `as_exfil_helmet` | **AS-EXFIL Ballistic SL 防弹头盔** | 金 | 2×2 | **1.45 kg** (`1450g`) | 移速 **`-2%`** | AS 防务定制的高切超高分子量聚乙烯防弹盔，配备前部夜视仪底座与双侧 ARC 导轨，可直装战术拾音耳机。 |
| `as_iotv_armor` | **AS-IOTV Gen4 重型防弹衣** | 金 | 3×4 | **4.20 kg** (`4200g`) | 移速 **`-6%`**<br/>（满插板负重叠加显著） | AS 防务旗舰级四代重型模块化防弹衣，内置凯夫拉软质内衬与前后双 SAPI 插板仓，穿戴沉重但防护固若金汤。 |
| `as_crye_leggings` | **AS-Crye G3 战术作战护腿** | 金 | 2×3 | **1.60 kg** (`1600g`) | 移速 **`-2%`** | AS 防务与极地作战部门联合改良的 G3 防割作战裤，集成高密度耐磨护膝与弹性裆部褶皱，兼顾下肢防护与战术蹲姿。 |
| `as_lowa_boots` | **AS-Lowa Zephyr GTX 作战靴** | 金 | 2×2 | **1.15 kg** (`1150g`) | 无（`0%`） | 高帮防滑防水全地形战术靴，强化脚踝支撑与缓震鞋底，长时间重装行军亦不拖累步伐。 |
| `sapi_plate_lv3_steel` | **AR500-III 三级钢制防弹插板** | 蓝 | 2×2 | **3.60 kg** (`3600g`) | 插入后增加 **`+3.60 kg`** 负重<br/>（最沉、耐久高） | 覆有防崩裂聚脲涂层的硬化防弹钢板，结实耐打且维修成本低，缺点是分量沉重，对机动性负担较大。 |
| `sapi_plate_lv4_ceramic` | **ESAPI-IV 四级碳化硼陶瓷插板** | 紫 | 2×2 | **2.50 kg** (`2500g`) | 插入后增加 **`+2.50 kg`** 负重<br/>（脆性受击掉耐久较快） | 军规四级复合陶瓷防弹插板，能可靠阻挡常见步枪穿甲弹，重量适中，是高烈度交火的性价比主力。 |
| `sapi_plate_lv5_titanium` | **Ti-6Al4V 五级钛复合防弹插板** | 紫 | 2×2 | **2.15 kg** (`2150g`) | 插入后增加 **`+2.15 kg`** 负重 | 航空级钛合金背板与特种陶瓷复合压制而成，结构耐久出众，可在多发连射下维持高等级弹道防护。 |
| `sapi_plate_lv6_uhmwpe` | **AS-XSAPI VI 六级超轻聚乙烯插板** | 金 | 2×2 | **1.60 kg** (`1600g`) | 插入后仅增 **`+1.60 kg`** 负重 | AS 阿吉斯防务尖端超轻复合材料插板，以最轻自重换取顶格六级防弹性能，专为极地重装突击手限量配发。 |
| `comtac8_*` (4色) | **3M Peltor ComTac VIII 战术耳机** | 金 | 2×2 | **0.38 kg** (`380g`) | 无（`0%`） | 第八代主动降噪拾音战术耳机，自动压制枪爆冲击波并放大微弱脚步声；支持裸戴头梁与头盔 ARC 导轨双形态切换。 |

> **满配重量校验**：全套 AS 重甲 + 2 块 `AS-XSAPI VI` + `ComTac VIII` + `AS-MR04` + `AS-EBP45` 空载自重合计 **`15.83 kg`**（仍处于 `< 20 kg` 绿轻载可疾跑区间，常驻移速合计 **`-19%`**）；若换装 2 块沉重的 `AR500-III` 钢板则飙升至 **`19.83 kg`**（几乎逼近黄负重临界点！），完美体现插板材质的真实取舍！

---

### C. 医疗容器与单品药品（当前已入游戏 6 件）

| 注册 ID (`fieldkit:...`) | 规范型号名称 | 品质 | 占格 | 自重 (`kg` / `g`) | 负面效果 / 使用说明 | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :--- | :--- |
| `ifak_medkit` | **IFAK-Mk2 单兵模块化急救包** | 紫 | 2×2 | **0.28 kg** (`280g`)<br/>（空包自重，加内部药重） | 无常驻惩罚；开包选药时需保持低速戒备 | 遵循北约单兵急救规范的快开式模块化医疗包，内置 4 个独立弹力改装槽（每槽占 25% 储备），拉开双头红拉链即可直取急救品。 |
| `painkillers` | **Analgin-6 复方止痛片** | 绿 | 1×1 | **0.06 kg** (`60g`)<br/>（按剩余粒数递减） | 短期轻微脱水/口渴感（后续可接代谢系统） | 铝塑泡罩封装的 6 粒装野战镇痛片，每颗独立封存、余量一目了然，能在剧痛中维持干员短暂的战斗行动力。 |
| `tactical_bandage` | **ETD-4 战术加压绷带** | 绿 | 1×1 | **0.12 kg** (`120g`) | 无 | 4 英寸高弹无菌纯棉加压纱布卷，带魔术贴快速封口，缠绕前臂即可稳固压迫止血（每卷可用 2 次）。 |
| `adrenaline_injector` | **EpiPen-0.3 肾上腺素自动注射笔** | 蓝 | 1×1 | **0.10 kg** (`100g`) | 药效过后伴随短暂疲劳/耐力消耗 | 0.3mg 预充式野战肾上腺素自动注射器，拔帽按压即刻注入，短时间内大幅提振体能、冲刺与抗痛阈。 |
| `morphine_injector` | **Morphine-10 盐酸吗啡自动注射笔** | 蓝 | 1×1 | **0.10 kg** (`100g`) | 高剂量可能引发轻度代谢负担 | 10mg 军用级强效镇痛自动注射笔，透明药窗清晰可见淡青色药液，专为重伤撤离时的快速强效止痛设计。 |
| `artificial_blood_injector` | **HemoSynth-O 人造血浆注射笔** | 紫 | 1×1 | **0.14 kg** (`140g`) | 注射后短暂降低极限爆发力 | Codex 生物部与 AS 医疗线联合研制的 O 型阴性全氟碳合成血浆注射笔，可在严重失血时迅速补回循环血量与生命体征。 |

---

### D. 据点储物容器与专属工作站

| 注册 ID (`fieldkit:...`) | 规范型号名称 | 品质 | 占格 | 自重 (`kg` / `g`) | 负面效果 | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :--- | :--- |
| `junk_box_silver_alu` | **AS-TC64 航空铝杂物箱** | 紫 | 4×3 | **6.50 kg** (`6500g`)<br/>（空箱，不建议随身携带） | 仅作据点放置容器（携带极沉） | 占地两格的 63 格航空铝合金重型收纳硬箱，八角防摔包边配波浪鸡蛋棉内衬，稳妥存放各类高价值战利品与零件。 |
| `junk_box_luxury_*` (3色) | **AS-TC64 定制杂物箱**<br/>（黑金菱格 / 焦糖棕老花 / 象牙白玫瑰金） | 金 | 4×3 | **6.80 kg** (`6800g`) | 仅作据点放置容器（携带极沉） | AS Bespoke 高定工坊为顶级战区合同工打造的限量皮具硬箱，手缝斜纹小羊皮配丝绒内衬，在硝烟据点中彰显不凡身家。 |
| `deep_combat_workbench` | **DC-WS01 深度作战战术整备站** | 金 | 2×2 | **12.00 kg** (`12000g`) | 仅作据点放置工作站 | 集护甲插板改装、头盔配件装配、医疗配药与补给制作于一体的双格战术整备台，配备防静电蓝图垫、三防诊断终端与暖白 LED 顶灯。 |

---

## 三、可直接导入 `zh_cn.json` 的规范名称与文案对照块（供 Codex 一键接入）

```json
{
  "item.fieldkit.simple_satchel": "M38 帆布单肩挎包",
  "description.fieldkit.simple_satchel": "上世纪战备仓库流出的双层粗帆布旧挎包，虽装不了多少东西，但背在胸前几乎感觉不到重量。",
  "item.fieldkit.canvas_sack": "M42 复古军用帆布包",
  "description.fieldkit.canvas_sack": "仅靠粗麻绳收口的单仓老式行军袋，结构简陋耐造，是无数新人踏入战区的第一只背包。",
  "item.fieldkit.sport_sling": "K-Runner S6 运动斜挎包",
  "description.fieldkit.sport_sling": "K-Runner 都市机能系列斜挎包，贴身不晃动，底部横袋刚好塞进随身急救品或杂物。",
  "item.fieldkit.sport_backpack": "K-Runner B20 运动双肩包",
  "description.fieldkit.sport_backpack": "轻量化防泼水尼龙双肩包，规整的 3×4 主仓兼顾日常容量与跑动灵活性。",
  "item.fieldkit.basic_rig": "FX-CR2 便携式战术胸挂",
  "tooltip.fieldkit.rig_desc": "Codex 集团为旗下私人武装 FX 小队配发的标准轻型胸挂，短袋快拔、长袋贴身，专为高机动交火优化。",
  "item.fieldkit.field_pack": "FX-BP18 轻量突击背包",
  "tooltip.fieldkit.pack_desc": "Codex 集团 FX 小队制式 18 升突击包，背负系统贴合肩背，在充足容量与敏捷移动间取得绝佳平衡。",
  "item.fieldkit.as_medical_rig": "AS-MR04 重型医疗胸挂",
  "description.fieldkit.as_medical_rig": "AS 阿吉斯防务为战地急救官打造的重型分仓胸挂，两侧长袋与中央快取仓可有序容纳整套急救与弹药补给。",
  "item.fieldkit.as_elite_backpack": "AS-EBP45 精英单兵作战背包",
  "description.fieldkit.as_elite_backpack": "AS 阿吉斯战略防务旗舰 45 升长途突击背囊，配外置睡垫与多组侧底附包，塞满后足以支撑整支小队跨区撤离。",
  "item.fieldkit.as_exfil_helmet": "AS-EXFIL Ballistic SL 防弹头盔",
  "description.fieldkit.as_exfil_helmet": "AS 防务定制的高切超高分子量聚乙烯防弹盔，配备前部夜视仪底座与双侧 ARC 导轨，可直装战术拾音耳机。",
  "item.fieldkit.as_iotv_armor": "AS-IOTV Gen4 重型防弹衣",
  "description.fieldkit.as_iotv_armor": "AS 防务旗舰级四代重型模块化防弹衣，内置凯夫拉软质内衬与前后双 SAPI 插板仓，穿戴沉重但防护固若金汤。",
  "item.fieldkit.as_crye_leggings": "AS-Crye G3 战术作战护腿",
  "description.fieldkit.as_crye_leggings": "AS 防务与极地作战部门联合改良的 G3 防割作战裤，集成高密度耐磨护膝与弹性裆部褶皱，兼顾下肢防护与战术蹲姿。",
  "item.fieldkit.as_lowa_boots": "AS-Lowa Zephyr GTX 作战靴",
  "description.fieldkit.as_lowa_boots": "高帮防滑防水全地形战术靴，强化脚踝支撑与缓震鞋底，长时间重装行军亦不拖累步伐。",
  "item.fieldkit.sapi_plate_lv3_steel": "AR500-III 三级钢制防弹插板",
  "description.fieldkit.sapi_plate_lv3_steel": "覆有防崩裂聚脲涂层的硬化防弹钢板，结实耐打且维修成本低，缺点是分量沉重，对机动性负担较大。",
  "item.fieldkit.sapi_plate_lv4_ceramic": "ESAPI-IV 四级碳化硼陶瓷插板",
  "description.fieldkit.sapi_plate_lv4_ceramic": "军规四级复合陶瓷防弹插板，能可靠阻挡常见步枪穿甲弹，重量适中，是高烈度交火的性价比主力。",
  "item.fieldkit.sapi_plate_lv5_titanium": "Ti-6Al4V 五级钛复合防弹插板",
  "description.fieldkit.sapi_plate_lv5_titanium": "航空级钛合金背板与特种陶瓷复合压制而成，结构耐久出众，可在多发连射下维持高等级弹道防护。",
  "item.fieldkit.sapi_plate_lv6_uhmwpe": "AS-XSAPI VI 六级超轻聚乙烯插板",
  "description.fieldkit.sapi_plate_lv6_uhmwpe": "AS 阿吉斯防务尖端超轻复合材料插板，以最轻自重换取顶格六级防弹性能，专为极地重装突击手限量配发。",
  "item.fieldkit.comtac8": "3M Peltor ComTac VIII 战术耳机",
  "description.fieldkit.comtac8": "第八代主动降噪拾音战术耳机，自动压制枪爆冲击波并放大微弱脚步声；支持裸戴头梁与头盔 ARC 导轨双形态切换。",
  "item.fieldkit.ifak_medkit": "IFAK-Mk2 单兵模块化急救包",
  "description.fieldkit.ifak_medkit": "遵循北约单兵急救规范的快开式模块化医疗包，内置 4 个独立弹力改装槽，拉开双头红拉链即可直取急救品。",
  "item.fieldkit.painkillers": "Analgin-6 复方止痛片",
  "description.fieldkit.painkillers": "铝塑泡罩封装的 6 粒装野战镇痛片，每颗独立封存、余量一目了然，能在剧痛中维持干员短暂的战斗行动力。",
  "item.fieldkit.tactical_bandage": "ETD-4 战术加压绷带",
  "description.fieldkit.tactical_bandage": "4 英寸高弹无菌纯棉加压纱布卷，带魔术贴快速封口，缠绕前臂即可稳固压迫止血。",
  "item.fieldkit.adrenaline_injector": "EpiPen-0.3 肾上腺素自动注射笔",
  "description.fieldkit.adrenaline_injector": "0.3mg 预充式野战肾上腺素自动注射器，拔帽按压即刻注入，短时间内大幅提振体能、冲刺与抗痛阈。",
  "item.fieldkit.morphine_injector": "Morphine-10 盐酸吗啡自动注射笔",
  "description.fieldkit.morphine_injector": "10mg 军用级强效镇痛自动注射笔，透明药窗清晰可见淡青色药液，专为重伤撤离时的快速强效止痛设计。",
  "item.fieldkit.artificial_blood_injector": "HemoSynth-O 人造血浆注射笔",
  "description.fieldkit.artificial_blood_injector": "Codex 生物部与 AS 医疗线联合研制的 O 型阴性全氟碳合成血浆注射笔，可在严重失血时迅速补回循环血量与生命体征。",
  "block.fieldkit.junk_box_silver_alu": "AS-TC64 航空铝杂物箱",
  "description.fieldkit.junk_box_silver_alu": "占地两格的 63 格航空铝合金重型收纳硬箱，八角防摔包边配波浪鸡蛋棉内衬，稳妥存放各类战利品与零件。",
  "block.fieldkit.junk_box_luxury_quilted_black": "AS-TC64 定制杂物箱",
  "block.fieldkit.junk_box_luxury_monogram_cognac": "AS-TC64 定制杂物箱",
  "block.fieldkit.junk_box_luxury_ivory_gold": "AS-TC64 定制杂物箱",
  "description.fieldkit.junk_box_luxury": "AS Bespoke 高定工坊为顶级战区合同工打造的限量皮具硬箱，手缝斜纹小羊皮配丝绒内衬，在硝烟据点中彰显不凡身家。",
  "block.fieldkit.deep_combat_workbench": "DC-WS01 深度作战战术整备站",
  "description.fieldkit.deep_combat_workbench": "集护甲插板改装、头盔配件装配、医疗配药与补给制作于一体的双格战术整备台，配备防静电蓝图垫、三防诊断终端与暖白 LED 顶灯。"
}
```
