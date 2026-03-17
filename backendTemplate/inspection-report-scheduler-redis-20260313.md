# 后端专项审查报告：定时同步与 Redis 使用

## 1. 审查范围
本报告仅聚焦两块内容：
- 定时任务同步链路（用户统计、帖子统计、评论统计）
- Redis 键设计、写入清理一致性、缓存与增量同步模式

本次重点查看文件：
- src/main/java/com/yang/code/schedule/SyncUserStatTask.java
- src/main/java/com/yang/code/schedule/SyncPostStatTask.java
- src/main/java/com/yang/code/schedule/SyncCommentStatTask.java
- src/main/java/com/yang/code/common/constant/RedisKeyConstants.java
- src/main/java/com/yang/code/config/RedisConfig.java
- src/main/java/com/yang/code/service/impl/ArticleLikeServiceImpl.java
- src/main/java/com/yang/code/service/impl/FavoriteItemServiceImpl.java
- src/main/java/com/yang/code/service/impl/ArticleServiceImpl.java
- src/main/java/com/yang/code/service/impl/CommentServiceImpl.java
- src/main/java/com/yang/code/service/impl/UserFollowServiceImpl.java
- src/main/java/com/yang/code/service/impl/UserStatServiceImpl.java

---

## 2. 结论总览
整体设计思路是正确的：
- 用 delta 哈希记录增量
- 用 dirty 集合作为待同步索引
- 定时任务批量刷库
- 用分布式锁避免多节点重复执行同一个任务

但当前实现存在几个关键风险点，最核心问题是：
- 同步链路不是严格一次处理语义，出现故障时可能重复入账
- dirty 集合成员类型不统一（Long 和 String 混用），导致脏标记清理不稳定
- 个别业务流程先写 Redis 再校验，校验失败后可能留下脏状态

这些问题短期会表现为：
- 统计偶发偏大或偏小
- 定时任务空跑比例上升
- 线上排查困难（看起来任务在跑，但 backlog 下降不明显）

---

## 3. 详细问题清单（按严重级别）

### P0 严重：落库成功后如果进程异常，可能重复入账

涉及文件：
- src/main/java/com/yang/code/schedule/SyncPostStatTask.java
- src/main/java/com/yang/code/schedule/SyncUserStatTask.java
- src/main/java/com/yang/code/schedule/SyncCommentStatTask.java

现状流程是：
1. 从 deltaKey 读取增量
2. update MySQL
3. 再去 Redis 扣减 delta

风险点：
- 第 2 步成功后，第 3 步前如果进程崩溃，delta 仍在 Redis
- 下一轮任务会再次把同一批增量写入 MySQL
- 结果是统计重复累加

为什么这是严重问题：
- 它不是偶发读缓存误差，而是落库数据级别偏差
- 偏差会被后续查询当作真实值持续传播

建议修复方向：
- 采用两阶段搬运语义：
  - 先用 Lua 将 delta 原子搬到 processingKey 并打处理标记
  - 只对 processingKey 落库
  - 落库成功后删除 processingKey
  - 落库失败则可回滚或保留 processingKey 重试
- 或升级为 Redis Stream / MQ 消费确认模式，保证可追踪与幂等

---

### P1 高：dirty 集合成员类型不统一，导致清理不彻底

涉及文件：
- src/main/java/com/yang/code/service/impl/ArticleServiceImpl.java
- src/main/java/com/yang/code/service/impl/CommentServiceImpl.java
- src/main/java/com/yang/code/service/impl/UserFollowServiceImpl.java
- src/main/java/com/yang/code/service/impl/ArticleLikeServiceImpl.java
- src/main/java/com/yang/code/service/impl/FavoriteItemServiceImpl.java
- src/main/java/com/yang/code/schedule/SyncPostStatTask.java
- src/main/java/com/yang/code/schedule/SyncUserStatTask.java

现象：
- 一些地方 add 传 Long
- 一些地方 add 传 String
- 但 SyncPostStatTask 和 SyncUserStatTask 在 remove 时主要用 String

后果：
- 集合里会残留另一种类型成员
- 任务下一轮 randomMembers 还能抽到它
- 由于 delta 可能已空，产生大量空跑
- 长期会拖慢真实增量同步

为什么评论任务相对好一些：
- SyncCommentStatTask 已经在 remove 时同时删 String 与 Long，说明团队已碰到该类问题

建议修复方向：
- 全链路统一 ID 类型为 String
- 所有 add/remove/randomMembers 后处理都按 String 规范
- 发布前做一次离线清理：把 dirty 集合中的历史非规范成员清除或重写

---

### P1 高：收藏逻辑先写 Redis 再校验归属，失败会留下幽灵状态

涉及文件：
- src/main/java/com/yang/code/service/impl/FavoriteItemServiceImpl.java

问题行为：
- action=1 时先 SADD 收藏集合
- 随后才 validateFolderOwnership
- 如果校验失败会抛异常，数据库事务回滚，但 Redis 已经写入

后果：
- 用户会被判定为已收藏（Redis 视角）
- 但数据库可能没有对应收藏记录
- 同步层与业务层状态出现分叉

建议修复方向：
- 顺序改成：先校验，再写 Redis，再写 DB
- 或在异常分支执行 Redis 补偿回滚（SREM）

---

### P2 中：用户统计缓存初始化采用递归重试，极端竞争下有栈风险

涉及文件：
- src/main/java/com/yang/code/service/impl/UserStatServiceImpl.java

现象：
- 未拿到锁时 Thread.sleep 后递归调用 ensureUserStatsInRedis

风险：
- 高并发时递归深度不可控
- 可能带来线程栈膨胀风险

建议修复方向：
- 改为有限次数循环重试
- 每次重试带退避
- 超上限后降级 DB 查询

---

### P2 中：单轮同步吞吐上限固定，积压场景处理延迟会放大

涉及文件：
- 三个 Sync*Task 文件

现状：
- 每轮最多 5 次，每次 batchSize=200
- 理论上每 5 分钟最多处理约 1000 个脏 ID

风险：
- 峰值写入超过处理速度时，backlog 会不断堆高
- 统计最终一致时间明显拉长

建议修复方向：
- 改为按时间片处理（例如单次任务最多执行 60 秒）
- 或按 backlog 动态调整 batchSize
- 加监控指标驱动自适应阈值

---

### P2 中：Redis 序列化配置默认多态过宽，安全面偏大

涉及文件：
- src/main/java/com/yang/code/config/RedisConfig.java

现状：
- ObjectMapper 启用了默认多态
- 使用 LaissezFaireSubTypeValidator

风险：
- 如果 Redis 数据被污染，反序列化安全面扩大

建议修复方向：
- 缩窄可反序列化类型
- 尽量使用明确 DTO 序列化
- 避免过宽的默认多态

---

### P3 低：部分 key 命名缺少分隔符，可读性和一致性差

涉及文件：
- src/main/java/com/yang/code/common/constant/RedisKeyConstants.java

现状：
- userLikeComment 生成 key 形如 user:like:comment1

建议修复方向：
- 改为 user:like:comment:1
- 新旧 key 过渡期可双读一段时间后下线旧 key

---

## 4. 正向评价（当前实现做得好的地方）
- 三个同步任务都使用了 Redisson 分布式锁，避免多节点重复执行同任务
- 同步前读取 dirty 集合，具备分批处理意识
- 更新 SQL 使用字段原子表达式（例如 count = count + delta）
- 对 rows=0（DB 不存在）有兜底清理逻辑
- 评论任务已对 String/Long 双类型做 remove 兼容，说明排障经验已沉淀到代码

---

## 5. 推荐落地方案（按优先级）

### 第一阶段（建议 1 天内完成）
- 统一 dirty 集合成员为 String
- 同步任务 remove 时临时兼容双类型（过渡期）
- 修复 FavoriteItemServiceImpl 顺序：先校验后写 Redis
- 将 UserStatServiceImpl 递归重试改为有限循环

预期收益：
- 立即降低空跑与脏标记残留
- 减少业务状态分叉
- 提升稳定性

### 第二阶段（建议 3-5 天）
- 为同步链路增加处理中 key（processing）+ 原子搬运
- 为每个同步项增加幂等标识或批次号
- 补齐同步监控指标

预期收益：
- 显著降低重复入账概率
- 明确可观测性，提高线上可运维性

### 第三阶段（建议 1-2 周）
- 评估是否迁移到 Stream/MQ 驱动同步
- 规范 Redis 序列化策略与 key 生命周期治理

---

## 6. 建议新增监控指标
为了让定时同步真正可运维，建议至少新增以下指标：
- dirty 集合大小：post:dirty, user:dirty, comment:dirty
- 每轮任务处理成功数、失败数、空跑数
- 每轮任务耗时
- delta key 总量与平均字段数
- rows=0 清理次数
- 重试次数与失败告警

---

## 7. 可执行修复清单（可直接转 Jira）
- 任务 A：统一 dirty set 的成员类型为 String
- 任务 B：修复收藏逻辑写入顺序，避免 Redis 幽灵收藏
- 任务 C：将用户统计初始化递归改为有限循环重试
- 任务 D：实现 delta 原子搬运到 processing key
- 任务 E：补充同步链路监控与告警
- 任务 F：收敛 Redis 反序列化类型白名单

---

## 8. 最终建议
当前架构可以继续使用，不需要推倒重来。
但建议尽快完成第一阶段修复，否则在业务量上来后，统计一致性和同步延迟会越来越难控。

如果需要，我可以在下一步直接提交一版最小改动补丁，先完成这三项：
- dirty set 类型统一
- 收藏流程顺序修复
- UserStat 初始化重试逻辑改造
