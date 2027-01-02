# 更新历史 — 我的时间 (My Time)（ai助力开发）

本文件记录各版本发布历史概要；每个版本的完整独立说明见 `versions/vX.Y.Z.md`，构建产物见对应 GitHub Release。

| 版本 | 发布时间 | 概要 | 完整说明 | GitHub Release |
|---|---|---|---|---|
| v1.6.12 | 2027-01-03 | 导管界面内右键分配卡槽可直接打开分配设置；导管界面仅可从输入面打开（输出/无面不打开并提示）；49 项 GameTest 通过 | [v1.6.12.md](versions/v1.6.12.md) | [v1.6.12](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.12) |
| v1.6.11 | 2027-01-03 | 新增导管分配卡：潜行+右键空气打开 GUI 设置 随机分配/最近优先/最远优先/轮询调度，装入导管独立卡槽后对全网能量/物品/液体/化学品输出生效；旧 5 槽导管存档自动迁移；48 项 GameTest 通过 | [v1.6.11.md](versions/v1.6.11.md) | [v1.6.11](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.11) |
| v1.6.10 | 2027-01-03 | 导管连接面视觉分离：输出橙红、输入蓝青、无为隐藏留空且保留可点击空隙（潜行+右键空隙可连回），导管间保持中性原色；压缩方块状态至每导管 4096 状态避免启动卡顿；42 项 GameTest 通过 | [v1.6.10.md](versions/v1.6.10.md) | [v1.6.10](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.10) |
| v1.6.9 | 2027-01-02 | 风力发电机改为只检测正上方 1 格，不再扫描顶部整列遮挡；头顶有 1 格空位即可发电；42 项 GameTest 通过 | [v1.6.9.md](versions/v1.6.9.md) | [v1.6.9](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.9) |
| v1.6.8 | 2027-01-02 | 导管默认面模式改为输出，扳手切面循环顺序改为 输出→输入→无；明确无速度插件时按 1× 基础速度正常工作；42 项 GameTest 通过 | [v1.6.8.md](versions/v1.6.8.md) | [v1.6.8](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.8) |
| v1.6.7 | 2027-01-02 | 修正导管扳手操作：管臂切换该侧输入/输出/无，管芯拆卸；修复拿扳手右键导管时闪退（移除切模式时的方块实体同步包、规范化提示/界面文本并移除重复 tooltip 渲染）；42 项 GameTest 通过 | [v1.6.7.md](versions/v1.6.7.md) | [v1.6.7](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.7) |
| v1.6.6 | 2027-01-01 | 修复发电机副产物回退溢出时可能丢失物品的问题（改为掉落在发电机处）；核对源码审查项，确认 T5 物品类/太阳能 LIT/导管主动传输设计均正常；42 项 GameTest 通过 | [v1.6.6.md](versions/v1.6.6.md) | [v1.6.6](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.6) |
| v1.6.5 | 2026-12-31 | 导管连接臂可连向相邻机器（能量/物品/液体/化学品能力方块）；修复单根导管难拆卸：点管臂拆卸、无任何连接臂时点管芯直接拆卸，管芯仍切换面模式；42 项 GameTest 通过 | [v1.6.5.md](versions/v1.6.5.md) | [v1.6.5](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.5) |
| v1.6.4 | 2026-12-31 | 扳手拆卸改为直接给普通方块物品到背包（不再保存 NBT/面模式/电量/液体），升级插件、燃料、充电槽物品、过滤卡等内部物品一并回收到背包；41 项 GameTest 通过 | [v1.6.4.md](versions/v1.6.4.md) | [v1.6.4](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.4) |
| v1.6.3 | 2026-12-31 | 修复扳手潜行+右键失效（WrenchItem 未覆写 doesSneakBypassUse，客户端跳过方块交互导致导管无法切换输出面/无法连接机器/无法拆卸）；细化孤立导管拆卸判定；41 项 GameTest 通过 | [v1.6.3.md](versions/v1.6.3.md) | [v1.6.3](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.3) |
| v1.6.2 | 2026-12-31 | 精简物品提示：拆卸扳手只保留一行操作说明，升阶核心只保留升级目标与使用方式；41 项 GameTest 全部通过 | [v1.6.2.md](versions/v1.6.2.md) | [v1.6.2](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.2) |
| v1.6.1 | 2026-12-31 | 导管升阶改为有序合成（8 根同级导管围 1 个升阶核心 → 8 根下一级导管）；已放置导管可用升阶核心右键批量升阶（同级连通最多 8 根，保留面模式/插件/过滤卡）；41 项 GameTest 通过 | [v1.6.1.md](versions/v1.6.1.md) | [v1.6.1](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.1) |
| v1.6.0 | 2026-12-31 | 新增五级多通道导管（能量/物品/液体/化学品，T5 达上限）、过滤卡（5×8 物品/标签标记）、导管速度插件与 GUI；扳手统一改为潜行+右键（导管面模式 输入/输出/无、管臂拆卸）；40 项 GameTest 通过 | [v1.6.0.md](versions/v1.6.0.md) | [v1.6.0](https://github.com/chrono-mytime/mytime/releases/tag/v1.6.0) |
| v1.5.1 | 2026-12-30 | 修复发电机输出倍率只改显示不改实际发电（并接入每 tick 硬上限）、修复太阳能板推电邻居排除列表、补齐四类方块实体更新数据同步；37 项 GameTest 通过 | [v1.5.1.md](versions/v1.5.1.md) | [v1.5.1](https://github.com/chrono-mytime/mytime/releases/tag/v1.5.1) |
| v1.5.0 | 2026-12-30 | 扳手识别排除 Mekanism Configurator、2^60 倍速饱和防溢出、BLOCK_ENTITY_DATA 加载校验与持久字段隔离、储电器本台电量显示、新增配置项；35 项 GameTest 通过 | [v1.5.0.md](versions/v1.5.0.md) | [v1.5.0](https://github.com/chrono-mytime/mytime/releases/tag/v1.5.0) |
| v1.4.0 | 2026-12-30 | 新增拆卸扳手（保留机器数据）及各类机器扳手拆卸/放置还原；33 项 GameTest 通过 | [v1.4.0.md](versions/v1.4.0.md) | [v1.4.0](https://github.com/chrono-mytime/mytime/releases/tag/v1.4.0) |
| v1.3.1 | 2026-12-30 | 修复风力发电机非整格模型导致相邻方块面被剔除（不可见）的问题；31 项 GameTest 通过 | [v1.3.1.md](versions/v1.3.1.md) | [v1.3.1](https://github.com/chrono-mytime/mytime/releases/tag/v1.3.1) |
| v1.3.0 | 2026-12-29 | 性能与兼容加固：露天判定缓存与白名单、插件统计缓存、储电器并网缓存、64 位内部能量能力、自动 I/O 限流、配置项等；30 项 GameTest 通过 | [v1.3.0.md](versions/v1.3.0.md) | [v1.3.0](https://github.com/chrono-mytime/mytime/releases/tag/v1.3.0) |
| v1.2.0 | 2026-12-29 | 取消全机 32 插件上限（32 槽×32）、风力发电机改为带旋转扇叶造型、新增五级太阳能板 | [v1.2.0.md](versions/v1.2.0.md) | [v1.2.0](https://github.com/chrono-mytime/mytime/releases/tag/v1.2.0) |
| v1.1.0 | 2026-12-29 | 新增五级风力发电机、合成升阶、插件可堆叠（每装 1 个插件速度 ×2）、六面输入输出配置、五级储电器与并网扩容 | [v1.1.0.md](versions/v1.1.0.md) | [v1.1.0](https://github.com/chrono-mytime/mytime/releases/tag/v1.1.0) |
| v1.0.0 | 2026-12-28 | 首个版本：五级燃料发电机、插件、固/液体燃料、六面 FE 能力、储电器 | [v1.0.0.md](versions/v1.0.0.md) | [v1.0.0](https://github.com/chrono-mytime/mytime/releases/tag/v1.0.0) |
