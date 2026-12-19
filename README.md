<div align="center">

# 深度作战 · Deep Combat

**面向 Minecraft 1.21.1（NeoForge × TaCZ）的硬核战术行装、模块化护甲与战地医疗模组**

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-52A535?style=flat-square)
![NeoForge](https://img.shields.io/badge/NeoForge-21.1.265-E06C2D?style=flat-square)
![TaCZ](https://img.shields.io/badge/TaCZ-1.2.0--hotfix-3B82F6?style=flat-square)
![Version](https://img.shields.io/badge/Version-0.5.16-8B5CF6?style=flat-square)

<img src="docs/showcase/faction-hardcases.jpg" alt="深度作战：五款阵营装备箱渲染展示" width="100%"/>

</div>

---

## 实机画面

<table>
  <tr>
    <th align="center" width="72%">实机行装界面与重装穿戴</th>
    <th align="center" width="28%">68 格空间背包分仓展示</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/showcase/ingame_loadout.jpg" alt="实机行装与穿戴画面" width="100%"/></td>
    <td align="center"><img src="docs/showcase/ingame_backpack_grid.png" alt="68格空间背包分仓展示" width="100%"/></td>
  </tr>
  <tr>
    <td align="center"><sub>AS 雪地重装 + 导轨耳机、TaCZ 枪械多格占格与品质底色、胸挂 3D 网格预览、负重/护甲/吸收生命状态条</sub></td>
    <td align="center"><sub>AS-EBP68 精英背包展开实拍（主仓 + 两侧长袋 + 三组底袋，移速 -5% / 自重 2.4 kg）</sub></td>
  </tr>
</table>

<div align="center">

**第一人称模块化医疗包演示**

<img src="docs/showcase/ingame_modular_medkit.jpg" alt="模块化医疗包实机演示" width="760"/>

<sub>四槽模块化医疗包展开实拍，支持自由装填并单手抽用各类急救药品</sub>

</div>

---

## 已完成内容

### 1. 空间行装与负重系统
- **网格占格与旋转**：原版道具、工具、枪械弹药及携行装具均具备真实格数与重量，支持 `R` 键旋转、3D 实体网格预览。
- **自由套包与悬浮视窗**：支持多级嵌套背包、双击弹出可拖动独立小窗、右键放置地面容器、开启储物箱时自动弹出随身胸挂与背包。
- **自动拾取入包**：快捷栏满时自动叠放并旋转塞入已穿戴胸挂与背包，不再丢失或无法拾取。
- **真实负重与状态 HUD**：按重量自动划分轻载 / 负重 / 超载 / 满载四档移动限制，角色面板实时显示生命、护甲、韧性、移速与饱食度。

### 2. 模块化护甲与主动声学耳机
- **AS 雪地重装四件套**：含头盔、重型防弹衣、作战护腿与作训靴；采用 **0 耐久保留机制**（耐久耗尽不碎、保留内含插板与配件，可在铁砧使用补给组件修复）。
- **四级防弹插板体系**：3 级硬化钢 / 4 级陶瓷 / 5 级钛合金 / 6 级超轻聚乙烯插板，支持自由装卸与地面摆件。
- **主动拾音耳机与战术空间声学引擎**：`3M Peltor ComTac VIII` 支持头盔导轨直装（自动隐藏头梁）与 4 款配色；内置服务端米制扩距（突破原版 16m 限制）、塔科夫式前方 150° 扇区拾音、纯 Java 6 段参量 Biquad EQ、动态开枪压限恢复、OpenAL Soft 双耳 HRTF，以及彩虹六号式体素门洞绕射 + 材质穿墙遮挡 + 上下楼音色区分（自动兼容 `Sound Physics Remastered`）。

### 3. 第一人称战地医疗系统
- **模块化医疗包 + 5 款单品药品**：支持自由装填止痛片、战术加压绷带、肾上腺素、吗啡与人造血浆注射笔。
- **完整第一人称动画与极简 HUD**：全药品实装掏出、检视、使用/抽液/绕臂包扎动画与极简剪影状态 HUD。

### 4. 整备工作站、容器、品质与获取循环
- **DC-WS01 战术整备工作站**：内置 6 大制作分页（插板 / 护甲 / 容器 / 背包 / 胸挂 / 医疗），共 52 条完整配方；原版工作台即可制作入门包与整备站。
- **AS-TC63 大容量杂物箱**：63 格双格硬箱，含航空铝合金与 3 款奢华高定皮革涂装。
- **全物品六阶品质与战区补给**：为全游戏原版与枪械物品分配 `白 / 绿 / 蓝 / 紫 / 金 / 红` 六阶品质，原版宝箱注入战区补给包掉落。

---

## 全量物品图鉴（按稀有度分级）

![全量 53 件已实装物品按稀有度分级图鉴](docs/showcase/showcase_all_items_by_rarity.png)

> **模型已完工 · 待接入游戏（4 款）**：简易急救包、家庭医疗箱、金属重型医疗箱、手术包。详细参数与背景文案见 [全物品型号与世界观设定表](docs/ITEM_SPECS_AND_LORE.md)。

---

## 重点资产细节展示

### 携行背包与胸挂（8 款主力型号 · 28 款涂装）
![携行背包与胸挂全系列](docs/showcase/showcase_carry_gear.png)

### AS 重装护甲、防弹插板与主动耳机
![AS 雪地重装四件套](docs/showcase/showcase_armor_set.png)

![SAPI 3-6级战术防弹插板](docs/showcase/showcase_sapi_plates.png)

![3M Peltor ComTac VIII 战术耳机](docs/showcase/showcase_headset.png)

### 战术整备工作站与据点储物容器
![DC-WS01 深度作战战术整备站](docs/showcase/showcase_workbench.png)

![AS-TC63 杂物箱四款涂装](docs/showcase/showcase_junk_boxes.png)

### 战地医疗道具与医疗容器
![自动注射笔三联](docs/showcase/showcase_injectors.png)

![战术加压绷带](docs/showcase/showcase_bandage.png)

![医疗包与医疗容器资产](docs/showcase/showcase_medical_kits.png)

---

## 未完成与后续规划

- [ ] **拟音音效系统**：接入连贯、高质量的真实材质拟音（开包、拉链、吃药、包扎、穿甲与工作站交互）。
- [ ] **4 款大型医疗容器接入**：简易急救包、家庭医疗箱、金属重型医疗箱、手术包（模型已完工，待接入逻辑与掉落）。
- [ ] **战地食物与工作台新分页**：新增工作站食物分页与首批战地口粮（军用牛肉罐头等全套第一人称食用动画）；拓展白/绿/蓝/紫多型号战术耳机梯队；预留枪械分页。
- [ ] **专有战区容器「搜索」系统**：新增军需箱、医疗柜、工具箱、保险箱等容器方块，支持逐格读条揭晓、搜索技能联动与 Mod 专属高价值战利品。
- [ ] **经济定价、多阵营商人与交易行**：建立防通胀的专属战利品定价、多阵营商人好感度/解锁机制与联机玩家交易行。
- [ ] **可插拔附属生态（远期蓝图）**：独立自研生理硬核附属（水分 / 体力 / 多部位独立血量）、任务线附属，以及凭通行证/船票进入的箱庭搜打撤战区地图。

---

## 环境与文档

- **运行依赖**：Minecraft `1.21.1` + NeoForge `21.1.265` + [TaCZ `1.2.0-hotfix`](https://modrinth.com/mod/timeless-and-classics-zero/version/tJiZL0He)（双端）+ [Presence Footsteps (NeoForge)](https://modrinth.com/mod/pf-neoforge)（客户端硬前置，提供全材质脚步与灌木拟音，并自动对接本模组 72m+ 战术耳机拾音与彩六门洞绕射）。
- **本地构建**：执行 `gradlew.bat build` 生成模组至 `build/libs/`，执行 `gradlew.bat runClient` 启动开发客户端。
- **延伸文档**：[全物品型号与世界观设定表](docs/ITEM_SPECS_AND_LORE.md) · [详细开发路线图](docs/ROADMAP_TODO.md) · [装备配色与分仓](docs/装备配色与分仓.md)
