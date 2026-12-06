# 《深度作战 · Deep Combat》全物品型号命名、重量、负面效果与世界观设定总表

> **适用范围**：当前已合并并实装进《深度作战》（`fieldkit`）的全部装备、护甲、配件、医疗道具、野战口粮、储物箱与工作站（**暂未入游戏的 4 款医疗箱/手术包暂不列入**）。  
> **六阶品质体系**：**白（普通）→ 绿（精良）→ 蓝（稀有）→ 紫（史诗）→ 金（传说）→ 红（终极/神话）**。  
> **负重体系基准**（对齐 `CarryRules.java`）：绿轻载 `< 40.0 kg`（全速疾跑）｜黄负重 `40.0–70.0 kg`（缓速奔跑 `-8%→-25%`）｜红超载 `70.0–90.0 kg`（仅步行、禁跳跃 `-28%→-45%`）｜满载 `≥ 90.0 kg`（无法移动）。  
> **体征体系基准**（对齐 `PlayerVitals.java` / `FoodDataMixin.java`）：基础生命上限 **`100`**、饱食度上限 **`100`**、**关闭饱食度自然回血**（回血完全依赖医疗道具）；全模组物品均支持藏身处桌面/地面 3D 实体陈列与右键无损拾取。

---

## 一、核心阵营、品牌世界观与型号命名规则

### 1. 阵营与品牌体系
- **Codex 集团（Codex Group）× FX 特勤小队（Field eXecution Squad）**：掌控多条前沿隔离区物流干线与生物/能源设施的跨国科技安保财团；**FX 小队**是其直属私人武装，奉行「轻量化、低轮廓、高机动」战术原则。
- **AS 防务重工（Aegis Stratagem / 阿吉斯战略防务，简称 AS）**：发源于 `-40°C` 极寒试验场的跨国重装军工与特勤承包商，与 Codex 集团在战区既互为高端供应链伙伴又在高危任务中暗中竞合；以 **AS 数码雪地/沙地迷彩**、模块化弹道重甲、超轻复合插板及旗下 **AS Bespoke 高定工坊**闻名。
- **民用与三方品牌**：战区遗留帆布旧品（无编号）、都市机能潮牌 **`K-Runner`**、以及 `3M Peltor` / `AR500` / `ESAPI` 等军规三方体系。

### 2. 全模组统一型号命名规则（每个编号皆有明确含义！）
- **民用入门装具**：保持自然朴实名称（如 `简易帆布挎包`、`复古军用帆布包`），不硬凑编号。
- **民用运动品牌**：标注品牌名即可（如 `K-Runner 运动斜挎包`、`K-Runner 运动双肩包`）。
- **集团制式与军规装备**：采用 **`[阵营/厂商]-[大类代码][规格/容量/代数]`**：
  - `CR<格数>` = Chest Rig 胸挂（`FX-CR10` = FX 10 格轻量胸挂）
  - `BP<格数>` / `EBP<格数>` = Backpack 背包（`FX-BP16` = FX 16 格突击包；`AS-EBP68` = AS 68 格精英背囊）
  - `MR<格数>` = Medical Rig 医疗胸挂（`AS-MR20` = AS 20 格重型医疗胸挂）
  - `TC<格数>` = Tactical Case 储物硬箱（`AS-TC63` = AS 63 格双格杂物箱，对应 `9×7`）
  - `WS<序号>` = WorkStation 工作站（`DC-WS01` = 深度作战 01 号整备站）
  - 防弹插板：`[材质/标准]-[防护等级]`（`AR500-III` 硬化钢3级 / `ESAPI-IV` 陶瓷4级 / `Ti64-V` 钛复合5级 / `AS-XSAPI-VI` 超轻聚乙烯6级）
  - 医疗道具：`[制式/成分]-[槽数/粒数/剂量/英寸]`（`IFAK-4S` 4槽 / `Analgin-6` 6粒 / `ETD-4` 4英寸 / `EpiPen-0.3` 0.3mg / `Morphine-10` 10mg / `HemoSynth-O` O型阴性）
  - 野战口粮：`MRE-<品类首字母><克重>`（`MRE-B340` 340g 军用炖牛肉罐头）
  - 真实军规穿戴沿用原厂准确型号（`3M Peltor ComTac VIII`、`AS-EXFIL Ballistic SL`、`AS-IOTV Gen4`、`AS-Crye G3`、`AS-Lowa Zephyr GTX`）。

### 3. 负面效果设计原则（按物理合理性按需配置，绝不强行全加！）
- 轻便民用包、运动包、轻型马甲、战术靴、主动耳机等轻装穿戴**不强行附加移速惩罚（`0%`）**；
- 仅在重型防弹衣、防弹盔、大容量重装背囊/胸挂、重钢插板等客观存在体积或沉重负载的装备上设置合理的移速/负重权衡。

---

## 二、全物品规范型号、重量、负面效果与文案总表

### A. 背包与胸挂（携行装备）

| 注册 ID (`fieldkit:...`) | 规范名称（编号含义） | 品质 | 占格 / 容积 | 自重 (`kg` / `g`) | 装备负面效果 | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `simple_satchel` (+3色) | **简易帆布挎包**（民用无编号） | 白 | 2×1 / 4格 | **0.25 kg** (`250g`) | 无（`0%`） | 战区随处可见的双层粗帆布旧挎包，虽装不了多少东西，但背在胸前几乎感觉不到负担。 |
| `canvas_sack` (+3色) | **复古军用帆布包**（民用无编号） | 白 | 2×2 / 6格 | **0.40 kg** (`400g`) | 无（`0%`） | 仅靠粗麻绳收口的单仓老式帆布袋，结构简陋耐造，是无数新人踏入战区的第一只背包。 |
| `sport_sling` (+2色) | **K-Runner 运动斜挎包**（品牌名） | 绿 | 2×2 / 6格 | **0.35 kg** (`350g`) | 无（`0%`） | K-Runner 都市机能系列斜挎包，轻盈贴身不晃动，底部横袋刚好塞进随身急救品或小件。 |
| `sport_backpack` (+2色) | **K-Runner 运动双肩包**（品牌名） | 绿 | 3×3 / 12格 | **0.65 kg** (`650g`) | 无（`0%`） | K-Runner 轻量化防泼水尼龙双肩包，规整的 3×4 主仓兼顾日常收纳与轻快跑动。 |
| `basic_rig` | **FX-CR6 便携式战术胸挂**<br/>（FX·胸挂·6格） | 绿 | 2×3 / 6格 | **0.60 kg** (`600g`) | 移速 **`-2%`** | Codex 集团为旗下私人武装 FX 小队配发的 6 格轻量胸挂，短袋快拔、长袋贴身，专为高机动交火优化。 |
| `field_pack` | **FX-BP28 轻量突击背包**<br/>（FX·背包·28格） | 蓝 | 3×3 / 28格 | **1.10 kg** (`1100g`) | 移速 **`-3%`** | Codex 集团 FX 小队制式 28 格突击包，背负系统贴合肩背，在充足容量与敏捷移动间取得绝佳平衡。 |
| `as_medical_rig` (+5色) | **AS-MR20 重型医疗胸挂**<br/>（AS·医疗胸挂·20格） | 金 | 3×3 / 20格 | **1.45 kg** (`1450g`) | 移速 **`-4%`** | AS 阿吉斯防务为战地急救官打造的 20 格重型分仓胸挂，两侧长袋与中央快取仓可有序容纳整套急救与弹药补给。 |
| `as_elite_backpack` (+5色) | **AS-EBP68 精英单兵作战背包**<br/>（AS·精英背包·68格） | 金 | 4×4 / 68格 | **2.40 kg** (`2400g`) | 移速 **`-5%`** | AS 阿吉斯战略防务旗舰 68 格长途突击背囊，配外置睡垫与多组侧底附包，塞满后足以支撑整支小队跨区撤离。 |

---

### B. 战术护甲、防弹插板与头盔配件

| 注册 ID (`fieldkit:...`) | 规范型号名称（编号含义） | 品质 | 占格 | 自重 (`kg` / `g`) | 装备负面效果 | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `as_exfil_helmet` | **AS-EXFIL Ballistic SL 防弹头盔**<br/>（AS·高切轻量弹道盔） | 金 | 2×2 | **1.45 kg** (`1450g`) | 移速 **`-2%`** | AS 防务定制的高切超高分子量聚乙烯防弹盔，配备前部夜视仪底座与双侧 ARC 导轨，可直装战术耳机。 |
| `as_iotv_armor` | **AS-IOTV Gen4 重型防弹衣**<br/>（AS·第四代模块化重甲） | 金 | 3×4 | **4.20 kg** (`4200g`) | 移速 **`-6%`** | AS 防务旗舰级四代重型模块化防弹衣，内置凯夫拉软质内衬与前后双插板仓，穿戴沉重但防护固若金汤。 |
| `as_crye_leggings` | **AS-Crye G3 战术作战护腿**<br/>（AS·三代防割作战裤） | 金 | 2×3 | **1.60 kg** (`1600g`) | 移速 **`-2%`** | AS 防务与极地作战部门联合改良的 G3 防割作战裤，集成高密度耐磨护膝与弹性裆部褶皱，兼顾下肢防护与战术蹲姿。 |
| `as_lowa_boots` | **AS-Lowa Zephyr GTX 作战靴**<br/>（AS·防水高帮战术靴） | 金 | 2×2 | **1.15 kg** (`1150g`) | 无（`0%`） | 高帮防滑防水全地形战术靴，强化脚踝支撑与缓震鞋底，长时间重装行军亦不拖累步伐。 |
| `as_police_helmet` | **AS-PASGT 警务防弹头盔**<br/>（AS·警务特勤防弹盔） | 紫 | 2×2 | **1.35 kg** (`1350g`) | 移速 **`-1%`** | AS 防务警务特勤制式防弹盔，配备额前防风护目镜、双侧 ARC 导轨与后脑配重包，可直装战术耳机。 |
| `as_police_vest` | **AS-SPC 警务勤务防弹衣**<br/>（AS·警务快拆携行防弹衣） | 紫 | 3×4 | **3.10 kg** (`3100g`) | 移速 **`-4%`** | 藏青警务作训服搭配轻量化黑色快拆携行防弹背心，集成执法记录仪、肩麦、前后插板仓与勤务腰带。 |
| `as_police_leggings` | **AS-BDU 警务战术作训裤**<br/>（AS·警务特勤护膝作训裤） | 紫 | 2×3 | **1.30 kg** (`1300g`) | 移速 **`-1%`** | 藏青高耐磨警务特勤裤，外置双绑带硬壳护膝与右侧腿挂手枪快拔套，兼顾城市突入机动与防护。 |
| `as_police_boots` | **AS-TX 警务高帮战术靴**<br/>（AS·特警高帮作战靴） | 紫 | 2×2 | **1.05 kg** (`1050g`) | 无（`0%`） | 哑光全黑真皮拼接防弹尼龙特警靴，配备锯齿防滑厚底、加固防砸靴头与金属快系鞋带扣。 |
| `sapi_plate_lv3_steel` | **AR500-III 三级钢制防弹插板**<br/>（AR500硬化钢·III级） | 蓝 | 2×2 | **3.60 kg** (`3600g`) | 插入增加 **`+3.60 kg`** 负重 | 覆有防崩裂聚脲涂层的硬化防弹钢板，结实耐打且维修成本低，缺点是分量沉重，对机动性负担较大。 |
| `sapi_plate_lv4_ceramic` | **ESAPI-IV 四级碳化硼陶瓷插板**<br/>（军规陶瓷板·IV级） | 紫 | 2×2 | **2.50 kg** (`2500g`) | 插入增加 **`+2.50 kg`** 负重 | 军规四级复合陶瓷防弹插板，能可靠阻挡常见步枪穿甲弹，重量适中，是高烈度交火的性价比主力。 |
| `sapi_plate_lv5_titanium` | **Ti64-V 五级钛复合防弹插板**<br/>（Ti-6Al-4V钛合金·V级） | 紫 | 2×2 | **2.15 kg** (`2150g`) | 插入增加 **`+2.15 kg`** 负重 | 航空级 Ti-6Al-4V 钛合金背板与特种陶瓷复合压制而成，结构耐久出众，可在多发连射下维持高等级防护。 |
| `sapi_plate_lv6_uhmwpe` | **AS-XSAPI-VI 六级超轻聚乙烯插板**<br/>（AS特种超轻板·VI级） | 金 | 2×2 | **1.60 kg** (`1600g`) | 插入仅增 **`+1.60 kg`** 负重 | AS 阿吉斯防务尖端超轻复合材料插板，以最轻自重换取顶格六级防弹性能，专为极地重装突击手限量配发。 |
| `comtac8_*` (4色) | **3M Peltor ComTac VIII 战术耳机**<br/>（3M·第八代主动耳机） | 金 | 2×2 | **0.38 kg** (`380g`) | 无（`0%`）· 旗舰主动降噪 (`72m / 82% ANC / 0.18s`) | 第八代主动降噪拾音战术耳机，自动压制枪爆冲击波并放大微弱脚步声；支持裸戴头梁与头盔 ARC 导轨双形态切换。 |
| `gssh01_*` (3色) | **GSSh-01 (6M2) 俄军主动拾音耳机**<br/>（橄榄绿 / 黑色 / 沙黄） | 绿 | 2×2 | **0.42 kg** (`420g`) | 无（`0%`）· “恐惧放大器”全拾音无降噪 (`56m / 0% ANC / 0.46s`) | 俄军 Ratnik 体系制式 6M2 主动拾音耳机，双弹簧钢丝弓梁配粗犷阶梯耳罩。不做环境降噪，把风声、蹭草与远距脚步声一并放大——战区老兵戏称它为“恐惧放大器”。 |

---

### C. 医疗容器与单品药品（当前已入游戏 6 件）

| 注册 ID (`fieldkit:...`) | 规范型号名称（编号含义） | 品质 | 占格 | 自重 (`kg` / `g`) | 负面效果 / 使用说明 | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `ifak_medkit` | **IFAK-4S 单兵模块化急救包**<br/>（4-Slot 四槽急救包） | 紫 | 2×2 | **0.28 kg** (`280g`)<br/>（空包自重） | 无常驻惩罚 | 遵循北约单兵急救规范的快开式模块化医疗包，内置 4 个独立弹力改装槽（每槽占 25% 储备），拉开双头红拉链即可直取急救品。 |
| `painkillers` | **Analgin-6 复方止痛片**<br/>（安乃近复方·6粒装） | 绿 | 1×1 | **0.06 kg** (`60g`) | 抗性 I (5m) · 持续恢复 20 生命 · 可桌面混合散放（最多5件） | 铝塑泡罩封装的 6 粒装野战镇痛片，每颗独立封存、余量一目了然，能在剧痛中维持干员短暂的战斗行动力。 |
| `tactical_bandage` | **ETD-4 战术加压绷带**<br/>（4英寸急救加压纱布） | 绿 | 1×1 | **0.12 kg** (`120g`) | 立即恢复 35 生命（每卷 3 次）· 可随机立/躺/斜摆放（最多5件） | 4 英寸高弹无菌纯棉加压纱布卷，带魔术贴快速封口，缠绕前臂即可稳固压迫止血。 |
| `adrenaline_injector` | **EpiPen-0.3 肾上腺素自动注射笔**<br/>（肾上腺素·0.3mg） | 蓝 | 1×1 | **0.10 kg** (`100g`) | 迅捷 II (30s) · 持续恢复 40 生命 · 可随机立/躺/斜摆放 | 0.3mg 预充式野战肾上腺素自动注射器，拔帽按压即刻注入，短时间内大幅提振体能、冲刺与抗痛阈。 |
| `morphine_injector` | **Morphine-10 盐酸吗啡自动注射笔**<br/>（盐酸吗啡·10mg） | 蓝 | 1×1 | **0.10 kg** (`100g`) | 抗性 I + 吸收 III (3m) · 持续恢复 20 生命 · 可随机立/躺/斜摆放 | 10mg 军用级强效镇痛自动注射笔，透明药窗清晰可见淡青色药液，专为重伤撤离时的快速强效止痛设计。 |
| `artificial_blood_injector` | **HemoSynth-O 人造血浆注射笔**<br/>（合成血浆·O型阴性） | 紫 | 1×1 | **0.14 kg** (`140g`) | 立即 +30 生命 · 生命提升 II + 恢复 III · +25 吸收 · 可随机立/躺/斜摆放 | Codex 生物部与 AS 医疗线联合研制的 O 型阴性全氟碳合成血浆注射笔，可在严重失血时迅速补回循环血量与生命体征。 |

---

### D. 野战口粮（食物）

| 注册 ID (`fieldkit:...`) | 规范型号名称（编号含义） | 品质 | 占格 | 自重 (`kg` / `g`) | 补给效果与陈列规则 | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `canned_beef` | **MRE-B340 军用炖牛肉罐头**<br/>（MRE·牛肉·340g） | 绿 | 1×1 | **0.34 kg** (`340g`) | 饱食度 **`+50`** / 饱和度 **`0`**（不触发回血）· 潜行右键端正直立叠放（最多 4 罐金字塔） | Codex 战地野战口粮配发的 340g 高热量慢炖牛肉马口铁罐头，开罐即食，饱满肉块与浓香肉汁可迅速恢复 50 点饱食度。 |

---

### E. 据点储物容器与专属工作站

| 注册 ID (`fieldkit:...`) | 规范型号名称（编号含义） | 品质 | 占格 | 自重 (`kg` / `g`) | 负面效果 | 物品描述（游戏内文案） |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| `junk_box_silver_alu` | **AS-TC63 航空铝杂物箱**<br/>（AS·硬箱·63格） | 紫 | 4×3 | **6.50 kg** (`6500g`) | 极沉，仅宜据点放置 | 占地两格的 63 格航空铝合金重型收纳硬箱，八角防摔包边配波浪鸡蛋棉内衬，稳妥存放各类高价值战利品与零件。 |
| `junk_box_luxury_*` (3色) | **AS-TC63 定制杂物箱**<br/>（黑金菱格 / 焦糖棕老花 / 象牙白玫瑰金） | 金 | 4×3 | **6.80 kg** (`6800g`) | 极沉，仅宜据点放置 | AS Bespoke 高定工坊为顶级战区合同工打造的 63 格限量皮具硬箱，手缝斜纹小羊皮配丝绒内衬，在硝烟据点中彰显不凡身家。 |
| `deep_combat_workbench` | **DC-WS01 深度作战战术整备站**<br/>（Deep Combat·01号工作站） | 金 | 2×2 | **12.00 kg** (`12000g`) | 极沉，仅宜据点放置 | 集护甲插板改装、头盔配件装配、医疗配药与补给制作于一体的双格战术整备台，配备防静电蓝图垫、三防诊断终端与暖白 LED 顶灯。 |
| `fx_supply_pack` | **FX-SP1 战术补给包**<br/>（FX·1级军需补给包） | 蓝 | 1×1 | **0.85 kg** (`850g`) | 无 | Codex 集团预置的 FX 小队军需补给包，内含考杜拉尼龙、芳纶织带与军规快拆扣具；可在宝箱搜刮或整备站组装，用于升级中阶战术装备。 |
| `as_supply_pack` | **AS-SP2 极地军工补给箱**<br/>（AS·2级极地军工套件） | 紫 | 1×1 | **1.35 kg** (`1350g`) | 无 | AS 阿吉斯防务加密封条的尖端军工套件，内含防弹纤维、钛陶瓷背板毛坯与声学模块；高危宝箱稀有掉落，用于锻造旗舰重甲与大背囊。 |

---

## 三、可直接导入 `zh_cn.json` 的规范名称与文案对照块（供 Codex 一键接入）

```json
{
  "item.fieldkit.simple_satchel": "简易帆布挎包",
  "description.fieldkit.simple_satchel": "战区随处可见的双层粗帆布旧挎包，虽装不了多少东西，但背在胸前几乎感觉不到负担。",
  "item.fieldkit.canvas_sack": "复古军用帆布包",
  "description.fieldkit.canvas_sack": "仅靠粗麻绳收口的单仓老式帆布袋，结构简陋耐造，是无数新人踏入战区的第一只背包。",
  "item.fieldkit.sport_sling": "K-Runner 运动斜挎包",
  "description.fieldkit.sport_sling": "K-Runner 都市机能系列斜挎包，轻盈贴身不晃动，底部横袋刚好塞进随身急救品或小件。",
  "item.fieldkit.sport_backpack": "K-Runner 运动双肩包",
  "description.fieldkit.sport_backpack": "K-Runner 轻量化防泼水尼龙双肩包，规整的 3×4 主仓兼顾日常收纳与轻快跑动。",
  "item.fieldkit.basic_rig": "FX-CR6 便携式战术胸挂",
  "tooltip.fieldkit.rig_desc": "Codex 集团为旗下私人武装 FX 小队配发的 6 格轻量胸挂，短袋快拔、长袋贴身，专为高机动交火优化。",
  "item.fieldkit.field_pack": "FX-BP28 轻量突击背包",
  "tooltip.fieldkit.pack_desc": "Codex 集团 FX 小队制式 28 格突击包，背负系统贴合肩背，在充足容量与敏捷移动间取得绝佳平衡。",
  "item.fieldkit.as_medical_rig": "AS-MR20 重型医疗胸挂",
  "description.fieldkit.as_medical_rig": "AS 阿吉斯防务为战地急救官打造的 20 格重型分仓胸挂，两侧长袋与中央快取仓可有序容纳整套急救与弹药补给。",
  "item.fieldkit.as_elite_backpack": "AS-EBP68 精英单兵作战背包",
  "description.fieldkit.as_elite_backpack": "AS 阿吉斯战略防务旗舰 68 格长途突击背囊，配外置睡垫与多组侧底附包，塞满后足以支撑整支小队跨区撤离。",
  "item.fieldkit.as_exfil_helmet": "AS-EXFIL Ballistic SL 防弹头盔",
  "description.fieldkit.as_exfil_helmet": "AS 防务定制的高切超高分子量聚乙烯防弹盔，配备前部夜视仪底座与双侧 ARC 导轨，可直装战术耳机。",
  "item.fieldkit.as_iotv_armor": "AS-IOTV Gen4 重型防弹衣",
  "description.fieldkit.as_iotv_armor": "AS 防务旗舰级四代重型模块化防弹衣，内置凯夫拉软质内衬与前后双插板仓，穿戴沉重但防护固若金汤。",
  "item.fieldkit.as_crye_leggings": "AS-Crye G3 战术作战护腿",
  "description.fieldkit.as_crye_leggings": "AS 防务与极地作战部门联合改良的 G3 防割作战裤，集成高密度耐磨护膝与弹性裆部褶皱，兼顾下肢防护与战术蹲姿。",
  "item.fieldkit.as_lowa_boots": "AS-Lowa Zephyr GTX 作战靴",
  "description.fieldkit.as_lowa_boots": "高帮防滑防水全地形战术靴，强化脚踝支撑与缓震鞋底，长时间重装行军亦不拖累步伐。",
  "item.fieldkit.as_police_helmet": "AS-PASGT 警务防弹头盔",
  "description.fieldkit.as_police_helmet": "AS 防务警务特勤制式防弹盔，配备额前防风护目镜、双侧 ARC 导轨与后脑配重包，可直装战术耳机。",
  "item.fieldkit.as_police_vest": "AS-SPC 警务勤务防弹衣",
  "description.fieldkit.as_police_vest": "藏青警务作训服搭配轻量化黑色快拆携行防弹背心，集成执法记录仪、肩麦、前后插板仓与勤务腰带。",
  "item.fieldkit.as_police_leggings": "AS-BDU 警务战术作训裤",
  "description.fieldkit.as_police_leggings": "藏青高耐磨警务特勤裤，外置双绑带硬壳护膝与右侧腿挂手枪快拔套，兼顾城市突入机动与防护。",
  "item.fieldkit.as_police_boots": "AS-TX 警务高帮战术靴",
  "description.fieldkit.as_police_boots": "哑光全黑真皮拼接防弹尼龙特警靴，配备锯齿防滑厚底、加固防砸靴头与金属快系鞋带扣。",
  "item.fieldkit.sapi_plate_lv3_steel": "AR500-III 三级钢制防弹插板",
  "description.fieldkit.sapi_plate_lv3_steel": "覆有防崩裂聚脲涂层的硬化防弹钢板，结实耐打且维修成本低，缺点是分量沉重，对机动性负担较大。",
  "item.fieldkit.sapi_plate_lv4_ceramic": "ESAPI-IV 四级碳化硼陶瓷插板",
  "description.fieldkit.sapi_plate_lv4_ceramic": "军规四级复合陶瓷防弹插板，能可靠阻挡常见步枪穿甲弹，重量适中，是高烈度交火的性价比主力。",
  "item.fieldkit.sapi_plate_lv5_titanium": "Ti64-V 五级钛复合防弹插板",
  "description.fieldkit.sapi_plate_lv5_titanium": "航空级 Ti-6Al-4V 钛合金背板与特种陶瓷复合压制而成，结构耐久出众，可在多发连射下维持高等级防护。",
  "item.fieldkit.sapi_plate_lv6_uhmwpe": "AS-XSAPI-VI 六级超轻聚乙烯插板",
  "description.fieldkit.sapi_plate_lv6_uhmwpe": "AS 阿吉斯防务尖端超轻复合材料插板，以最轻自重换取顶格六级防弹性能，专为极地重装突击手限量配发。",
  "item.fieldkit.comtac8": "3M Peltor ComTac VIII 战术耳机",
  "description.fieldkit.comtac8": "第八代主动降噪拾音战术耳机，自动压制枪爆冲击波并放大微弱脚步声；支持裸戴头梁与头盔 ARC 导轨双形态切换。",
  "item.fieldkit.gssh01": "GSSh-01 (6M2) 俄军主动拾音耳机",
  "description.fieldkit.gssh01": "俄军 Ratnik 体系制式 6M2 主动拾音耳机，双弹簧钢丝弓梁配粗犷阶梯耳罩。不做环境降噪，把风声、蹭草与远距脚步声一并放大——战区老兵戏称它为“恐惧放大器”。",
  "item.fieldkit.ifak_medkit": "IFAK-4S 单兵模块化急救包",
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
  "block.fieldkit.junk_box_silver_alu": "AS-TC63 航空铝杂物箱",
  "description.fieldkit.junk_box_silver_alu": "占地两格的 63 格航空铝合金重型收纳硬箱，八角防摔包边配波浪鸡蛋棉内衬，稳妥存放各类高价值战利品与零件。",
  "block.fieldkit.junk_box_luxury_quilted_black": "AS-TC63 定制杂物箱",
  "block.fieldkit.junk_box_luxury_monogram_cognac": "AS-TC63 定制杂物箱",
  "block.fieldkit.junk_box_luxury_ivory_gold": "AS-TC63 定制杂物箱",
  "description.fieldkit.junk_box_luxury": "AS Bespoke 高定工坊为顶级战区合同工打造的 63 格限量皮具硬箱，手缝斜纹小羊皮配丝绒内衬，在硝烟据点中彰显不凡身家。",
  "item.fieldkit.canned_beef": "MRE-B340 军用炖牛肉罐头",
  "description.fieldkit.canned_beef": "Codex 战地野战口粮配发的 340g 高热量慢炖牛肉马口铁罐头，开罐即食，饱满肉块与浓香肉汁可迅速恢复 50 点饱食度。",
  "block.fieldkit.deep_combat_workbench": "DC-WS01 深度作战战术整备站",
  "description.fieldkit.deep_combat_workbench": "集护甲插板改装、头盔配件装配、医疗配药与补给制作于一体的双格战术整备台，配备防静电蓝图垫、三防诊断终端与暖白 LED 顶灯。"
}
```
