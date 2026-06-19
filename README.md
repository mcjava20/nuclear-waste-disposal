# nuclear waste disposal - 核废料处理

一个 Minecraft 1.21.1 NeoForge 科技模组，提供化学品/流体的虚空销毁功能。专为大型 Mekanism 整合包设计，解决工业副产物处理痛点。

---

## 基本信息

| 属性 | 值 |
|---|---|
| **模组名称** | nuclear waste disposal |
| **Mod ID** | `nuclearwastedisposal` |
| **版本** | 1.0.0 |
| **Minecraft** | 1.21.1 |
| **平台** | NeoForge 21.1.215+ |
| **作者** | mcjava20 |
| **许可证** | All Rights Reserved |

---

## 依赖

| 依赖 | 类型 | 说明 |
|---|---|---|
| NeoForge | 必须 | 模组运行平台 |
| Mekanism | 可选（软依赖） | 启用化学品销毁功能；不安装也能运行，仅流体能力生效 |

---

## 新增内容

### 方块

#### 钻孔机 `drilling_machine`

- 2 格高的多方块结构机器
- 放置时可根据朝向旋转（FACING 属性）
- 需要使用镐挖掘，掉落需精准采集附魔

#### 钻杆 `drilling_machine_top_empty`

- 由钻孔机自动在下方生成，不可手动放置
- 无掉落物，破坏后消失

### 物品

- **钻孔机物品**：创造模式物品栏 > 材料 (INGREDIENTS) 标签页

---

## 合成配方

钻孔机的有序合成配方（需 Mekanism）：

| 格位 | 材料 |
|---|---|
| 上 | 铁块 (`minecraft:iron_block`) |
| 中 | Mekanism 终极加压管道 (`mekanism:ultimate_pressurized_tube`) |
| 下 | 黄色混凝土 (`minecraft:yellow_concrete`) |

```
 I
 P
 C
```

---

## 核心机制

### 1. 钻孔系统

- **右键点击**钻孔机触发：
  1. 将钻孔机正下方坐标加入全局钻孔队列
  2. 将钻孔机标记为 `isDrilling = true`
- 每 **4 个服务端 tick** 处理队列中的一项：
  1. 在目标位置放置一根**钻杆**
  2. 自动将钻杆下方坐标加入队列，使钻杆持续向下延伸
- 每根新钻杆都会被标记为 `isDrillHole: true`

### 2. 虚空垃圾桶（核心功能）

#### 钻孔机

- **零容量**：`getTankCapacity()` 返回 0，无存储
- 从相邻方块吸入流体/化学品，速率 **256,000 mB/tick**
- **所有吸入的物质立即被销毁**（`fill()` 始终返回传入的完整数量）
- 跟踪统计：`totalProcessed`（已处理总量）、`chemicalType`（类型标识）

#### 钻杆

- 缓存容量 **1,024,000 mB**
- 吸入速率 **256,000 mB/tick**
- 每 **20 tick** 清除 **1,000 mB** 的内部缓存
- 综合效果：流体被吸入钻杆 → 逐步缓存 → 缓慢泄漏至虚空

### 3. Mekanism 集成

通过**反射 + 动态代理**实现，无需 Mekanism 在编译时即可运行：

- 运行时检测 `mekanism.common.capabilities.Capabilities`
- 自动注册 `IChemicalHandler` 能力到钻孔机和钻杆
- 若未安装 Mekanism，记录日志并跳过，模组正常运行

---

## 使用指南

### 放置与启动

1. 将**钻孔机**放置在地面上
2. 右键点击钻孔机即可启动钻探
3. 钻杆会自动向下延伸

### 连接管道销毁化学品

1. 使用 Mekanism 加压管道连接到钻孔机或钻杆
2. 不需要的化学品/流体将被自动吸入并销毁
3. 可通过钻孔机的统计信息查看已处理总量

### 适用场景

- 销毁不需要的工业副产物（如 Mekanism 5x 矿石处理的多余气体）
- 聚变堆 / 裂变堆的废料处理
- 任何需要"虚空垃圾桶"的自动化产线

---

## 项目结构

```
src/main/java/com/mcjava20/nuclear/
  nuclearwastedisposal.java        -- 主模组类 (@Mod)，管理全局钻孔队列
  nuclearwastedisposalClient.java  -- 客户端入口
  ModBlocks.java                   -- 方块注册
  ModItems.java                    -- 物品注册
  ModBlockEntities.java            -- BlockEntity 类型注册
  ModCapabilities.java             -- 能力注册（流体 + 化学品）
  block/
    DrillingMachineBlock.java          -- 钻孔机方块
    DrillingMachineBlockEntity.java    -- 钻孔机逻辑（虚空销毁）
    DrillPipeBlock.java                -- 钻杆方块
    DrillPipeBlockEntity.java          -- 钻杆逻辑（带缓冲清除）
  data/       -- 数据生成（预留）
  renderer/   -- 自定义渲染（预留）

src/main/resources/
  assets/nuclearwastedisposal/
    blockstates/   -- 方块状态 JSON
    lang/          -- 语言文件 (en_us / zh_cn)
    models/        -- 方块与物品模型
    textures/      -- 贴图
  data/nuclearwastedisposal/
    loot_tables/   -- 掉落表
    recipe/        -- 合成配方
    tags/          -- 方块标签
```

---

## 技术细节

### 能力注册

| 能力 | 目标 | 方向 |
|---|---|---|
| NeoForge `FluidHandler.BLOCK` | 钻杆 | 六面 |
| NeoForge `FluidHandler.BLOCK` | 钻孔机 | 六面 |
| Mekanism `CHEMICAL.block()` | 钻杆（运行时反射） | 六面 |
| Mekanism `CHEMICAL.block()` | 钻孔机（运行时反射） | 六面 |

### 钻孔队列

- 全局静态队列 `drillQueue`，由主模组类的服务器 tick 事件驱动
- 每 4 tick 处理一项，确保钻杆逐格延伸
- 钻杆会自动链接：每根新钻杆的 BlockEntity 被创建后，其下方坐标立即入队

### 线程安全

所有方块逻辑均运行于服务端主线程，队列操作无需额外同步。

---

## 常见问题

### Q: 不安装 Mekanism 能用吗？

可以。模组会自动检测 Mekanism 是否存在。缺失时仅流体能力生效，化学品销毁不可用。

### Q: 钻杆会一直延伸吗？

是的，直到碰到不可替换的方块（如基岩）或卸载区块。没有最大深度限制。

### Q: 如何回收放置的钻孔机？

使用带有**精准采集**附魔的镐挖掘。

### Q: 钻孔机有没有处理速度限制？

没有——`fill()` 直接返回传入数量，所有输入瞬间销毁，理论极限仅受管道传输速率限制。
