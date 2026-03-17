# 审查报告（2026-03-12）

## 1. 审查范围

本次仅做代码审查与方案设计，不改动业务逻辑。

- 后端：文章发布、草稿、首页信息流、文章详情、他人主页、我的主页、关注/取关、拉黑、文章点赞、文章收藏、评论、回复评论、统计同步、权限配置。
- 前端：文章列表、详情、发布页、主页页、评论抽屉、收藏夹、专栏、登录注册、私信入口。
- 联调：前后端接口路径、请求方法、字段命名、返回结构、页面实际调用情况。

## 2. 总体结论

当前项目已经具备内容社区的主体骨架，核心 CRUD 和 Redis 增量统计思路也已经搭起来了，但还存在三类明显问题：

1. 权限与可见性控制不完整，部分公开/私密/拉黑场景存在越权风险。
2. 前后端接口虽然大部分路径能对上，但在字段结构、页面接入完整度、评论回复链路上存在实际不匹配。
3. 现在的“互动”只有业务写入和 Redis 统计，没有事件总线、通知持久化、未读计数、在线推送链路，后续要做红点通知和私信，不能只靠当前 Redis 结构继续堆。

## 3. 已确认的高优先级问题

### 3.1 公开主页白名单配置与真实接口不一致

- 后端白名单：src/main/java/com/yang/code/config/SecurityConfig.java
- 实际接口：src/main/java/com/yang/code/controller/UserController.java

问题：

- 白名单写的是 `/user/profile/*`。
- 实际他人主页接口是 `POST /user/profile`，不是带路径参数的路由。
- 这会导致“理论上可匿名访问他人主页”的设计，与实际 Spring Security 放行规则不一致。

影响：

- 游客查看他人主页可能直接 401。
- 前端 `userApi.getProfile()` 的匿名访问能力不稳定。

### 3.2 文章详情缺少私密文章与拉黑关系校验

- 详情实现：src/main/java/com/yang/code/service/impl/ArticleServiceImpl.java

问题：

- `detail()` 只按文章 ID 读取文章，没有对 `isPublic`、作者关系、拉黑关系做完整校验。
- 如果私密文章 ID 可被猜到，当前实现存在被直接读取详情的风险。
- 拉黑关系没有拦截详情访问。

影响：

- 私密文章越权读取。
- 被拉黑用户仍可能查看详情页。

### 3.3 发布文章时没有校验专栏归属

- 发布实现：src/main/java/com/yang/code/service/impl/ArticleServiceImpl.java
- 专栏接口：src/main/java/com/yang/code/controller/WorkspaceController.java

问题：

- 发布时前端可传 `workspaceId`。
- 后端只做了可见性冲突处理和专栏文章数递增，没有确认该专栏是否属于当前用户。

影响：

- 理论上可以把文章挂到别人的专栏上。
- 别人的专栏 `article_count` 也可能被错误递增。

### 3.4 首页信息流登录后会刻意排除自己的文章

- SQL：src/main/resources/mapper/ArticleMapper.xml

问题：

- 当前查询里有：登录后 `AND a.author_id != #{currentUserId}`。
- 这会让已登录用户首页永远看不到自己的公开文章。

影响：

- 与常见社区产品行为不一致。
- 可能被误判为“发布成功但首页没显示”。

### 3.5 回复评论链路前后端字段不匹配

- 前端详情页：src/components/PostDetail.tsx
- 后端 DTO：src/main/java/com/yang/code/domain/dto/CommentPublishDTO.java
- 后端实现：src/main/java/com/yang/code/service/impl/CommentServiceImpl.java

问题：

- 后端回复设计需要区分：
  - `rootCommentId`：所属根评论
  - `replyCommentId`：当前直接回复的那条评论
  - `targetUserId`：被回复的人
- 前端当前回复时只传了 `rootCommentId` 和 `targetUserId`，没有传 `replyCommentId`。

影响：

- 后端会把 `parentId` 记成 0。
- 多级回复关系无法准确保留。
- 后续做“回复谁”“回复通知谁”“楼中楼展开”都会出错。

### 3.6 文章更新接口处于未完成状态

- 控制器：src/main/java/com/yang/code/controller/ArticleController.java
- 前端 API：src/api/article.ts

问题：

- 后端 `PUT /article/{id}` 只有部分字段 set，没有真正保存，注释里也明确标了 todo。
- 前端定义了 `articleApi.update()`，但没有页面接入。

影响：

- 编辑文章能力当前实际上不可用。
- 该接口如果被调用，可能返回成功但不落库。

### 3.7 分享链接接口仍是占位实现

- 后端实现：src/main/java/com/yang/code/service/impl/ArticleServiceImpl.java

问题：

- `getShareUrl()` 当前直接返回百度链接。

影响：

- 前端“分享文章”虽然能弹提示，但复制到剪贴板的是错误地址。

## 4. 中优先级逻辑与数据问题

### 4.1 评论只返回一级评论，前端也没有真正的楼中楼数据结构

- Mapper：src/main/resources/mapper/CommentMapper.xml
- VO：src/main/java/com/yang/code/domain/vo/CommentFeedVO.java

问题：

- 当前评论查询固定 `c.root_id = 0`，只查一级评论。
- 返回 VO 也没有 `rootId`、`parentId`、`replyToUserId`、`children` 等结构。
- 前端虽然有“回复”按钮，但展示层仍是单层评论列表。

影响：

- 现在只支持“伪回复输入”，并没有完整的多级评论浏览能力。
- 后期接入评论通知时，事件语义会比较混乱。

### 4.2 评论没有“加载更多”与游标续页接入

- 后端 DTO：src/main/java/com/yang/code/domain/dto/CommentCursorSearchDTO.java
- 前端调用：src/api/comment.ts、src/components/PostDetail.tsx

问题：

- 后端设计了 `cursorScore` 和 `cursorCreateTime`。
- 前端评论抽屉只拉取第一页 20 条，没有续页请求。

影响：

- 热门评论较多时，用户看不到后续评论。

### 4.3 收藏动作没有真正接入收藏夹选择

- 前端详情页：src/components/PostDetail.tsx
- 前端 API：src/api/article.ts
- 后端实现：src/main/java/com/yang/code/service/impl/FavoriteItemServiceImpl.java

问题：

- 详情页点击收藏时，前端调用 `articleApi.collect(id, action)`，没有传 `folderId`。
- 后端支持传收藏夹，但详情页未接入选择器。

影响：

- 当前收藏行为只能落到“无 folderId”的默认关系。
- 收藏夹体系没有真正用于详情页收藏。

### 4.4 收藏夹字段名存在前后端不一致

- 后端 VO：src/main/java/com/yang/code/domain/vo/FavoriteFolderVO.java
- 前端类型：src/types.ts

问题：

- 后端字段为 `articleCount`。
- 前端本地类型写的是 `itemCount`。

影响：

- 一旦页面展示收藏夹条目数，会直接出现显示异常或始终为空。

### 4.5 首页文章卡片与后端返回结构不完全匹配

- 后端列表 VO：src/main/java/com/yang/code/domain/vo/ArticleFeedVO.java
- 前端首页：src/components/Home.tsx
- 前端卡片：src/components/PostCard.tsx

问题：

- 后端 `ArticleFeedVO` 只有 `coverUrl`，没有前端类型里的 `coverImage`。
- 后端列表 VO 也没有 `stat` 对象。
- 前端首页当前没有做转换，直接把列表结果当 `BlogPost[]` 用。

影响：

- 首页卡片很可能不显示封面。
- 首页卡片统计数字可能始终缺失或为 0。

### 4.6 专栏创建的前后端字段约束不一致

- 后端 DTO：src/main/java/com/yang/code/domain/dto/WorkspaceDTO.java
- 前端 API：src/api/workspace.ts

问题：

- 前端把 `description` 定义为可选。
- 后端 `description` 使用了 `@NotBlank`，实际是必填。

影响：

- 一旦前端后续接入专栏创建页，若不填简介会直接 400。

### 4.7 私信页面仍是纯前端 mock

- 页面：src/pages/Messages.tsx

问题：

- 当前私信页面全部是本地模拟数据。
- 从文章详情和主页进入“私信作者”，只是跳到一个没有后端支持的页面。

影响：

- IM 功能目前只有入口，没有真实会话、消息存储、未读状态、在线状态。

## 5. Redis 与数据库一致性风险

### 5.1 点赞/收藏使用 Redis 先返回、异步线程落库，缺少可靠补偿

- 文章点赞：src/main/java/com/yang/code/service/impl/ArticleLikeServiceImpl.java
- 收藏：src/main/java/com/yang/code/service/impl/FavoriteItemServiceImpl.java

问题：

- 先改 Redis Set 和增量，再 `CompletableFuture.runAsync()` 落 MySQL。
- 如果异步线程失败，当前只有日志，没有重试、死信、补偿、事件持久化。

影响：

- Redis 与 DB 容易长期不一致。
- 定时同步任务只会同步统计值，不会补回“点赞明细”“收藏明细”这类关系数据。

### 5.2 评论点赞与文章点赞的读取来源不一致

- 评论点赞写入：src/main/java/com/yang/code/service/impl/CommentServiceImpl.java
- 评论点赞状态读取：同文件 `fillUserLikeStatus()`

问题：

- 评论点赞写入主要落在 Redis Set。
- 评论列表回填 `isLiked` 时又直接查 MySQL `comment_like`。
- 如果 Redis 已更新但 DB 尚未同步，用户会看到“刚点完赞又像没点”。

影响：

- 评论点赞状态存在短时错乱。

### 5.3 文章浏览量每次详情都直接自增，缺少去重策略

- 详情实现：src/main/java/com/yang/code/service/impl/ArticleServiceImpl.java

问题：

- 每次请求详情都直接给 `view_count +1`。
- 没有按用户、IP、设备、时间窗口去重。

影响：

- 浏览量容易被重复刷新放大。

## 6. 关注、拉黑与主页关系的审查结论

### 当前优点

- 关注关系支持“已删除关系恢复”。
- 用户统计采用 Redis 增量 + 定时刷库，方向是对的。
- 主页接口已经区分“自己看自己”和“别人看我”。

### 当前问题

- `follow()` 对重复关注直接抛错，不是幂等设计。
- 拉黑时会调用取关，但内容流、详情、评论区并没有做到全链路拦截。
- 他人主页虽然会返回 `iBlockU`、`uBlockI` 等字段，但前端基本没有把这些状态用于 UI/交互限制。

## 7. 前后端接口对照结论

### 已对上的接口

- 登录、注册、发送验证码
- 分类列表
- 首页文章列表
- 文章详情
- 发布文章
- 存草稿
- 我的主页 / 他人主页
- 关注 / 取关
- 文章点赞 / 收藏
- 评论列表 / 发布评论 / 评论点赞
- 我的收藏夹列表
- 我的专栏 / 他人公开专栏列表

### 已确认的错配或未闭环点

1. 他人主页匿名访问的白名单配置错误。
2. 回复评论漏传 `replyCommentId`。
3. 首页文章流结果没有统一映射成前端 `BlogPost`。
4. 收藏夹字段 `articleCount` 与 `itemCount` 不一致。
5. 专栏创建 DTO 的 `description` 前后端约束不一致。
6. 编辑文章、删除文章、删除评论、拉黑/取消拉黑、专栏管理、登出等，存在“API 已定义但页面未完整接入”现象。
7. 私信页面完全没有后端接口支撑。

## 8. 消息通知 + 消息队列 + 私信的技术方案

### 8.1 先给结论

你提到的“点赞、评论、关注、收藏、私信后出现红点、弹出提醒、未读数”的方案，不建议只靠当前 Redis 统计结构直接做。

建议拆成两条能力线：

1. 站内通知系统：负责点赞、评论、回复、关注、收藏、系统通知。
2. IM 私信系统：负责点对点聊天、会话列表、消息投递、已读未读、离线收件。

两者都建议使用：

- WebSocket：解决在线实时推送。
- 消息队列：解决异步解耦、失败重试、削峰、事件广播。
- MySQL：做通知/消息持久化，保证离线可追溯。
- Redis：做在线态、未读计数、最近会话缓存、热点状态缓存。

不是“WebSocket 或 MQ 二选一”，而是职责分层：

- WebSocket 负责“推给在线用户”。
- MQ 负责“把业务事件可靠地送到通知/IM消费者”。

### 8.2 推荐的站内通知架构

#### 业务事件源

这些行为产生通知事件：

- 点赞文章
- 收藏文章
- 评论文章
- 回复评论
- 关注用户
- 系统公告

#### 推荐链路

1. 业务服务先完成主事务。
2. 在同一事务内写一张 `event_outbox` 表。
3. Outbox 投递器把事件投递到 MQ。
4. Notification Consumer 消费后：
   - 写 `notification` 通知表
   - 更新 Redis 未读数
   - 如果目标用户在线，则通过 WebSocket 推送增量通知
5. 前端 Header / 消息中心通过 WebSocket 实时更新红点，通过接口拉历史列表。

#### 为什么要 Outbox

你现在很多互动是“Redis 改完后异步线程落库”，这对统计还勉强能用，但对通知不够可靠。

Outbox 可以避免两类经典问题：

- 业务成功了，但 MQ 没发出去。
- MQ 发出去了，但业务实际回滚了。

### 8.3 推荐的通知数据模型

建议新增：

- `notification`
  - `id`
  - `receiver_id`
  - `actor_id`
  - `type`：LIKE_ARTICLE / COLLECT_ARTICLE / COMMENT_ARTICLE / REPLY_COMMENT / FOLLOW_USER / SYSTEM
  - `target_type`：ARTICLE / COMMENT / USER / SYSTEM
  - `target_id`
  - `content_json`
  - `is_read`
  - `created_at`

- `notification_setting`
  - 用户的通知偏好开关

- `event_outbox`
  - 业务事件暂存，做可靠投递

Redis 里建议维护：

- `notify:unread:{userId}`：总未读数
- `notify:unread:type:{userId}`：按类型未读数
- `ws:online:{userId}`：在线会话标记

### 8.4 推荐的 IM 私信架构

#### 初期可行方案

如果前期量不大，可以先不拆独立 IM 服务，仍放在当前 Spring Boot 内：

- WebSocket 连接层：Spring WebSocket
- 消息投递：RabbitMQ
- 会话与消息存储：MySQL
- 在线用户与会话未读：Redis

#### 后期升级方案

如果后面消息量明显上来，再拆成独立 IM 网关服务：

- WebSocket Gateway：Netty 或 Spring WebFlux WebSocket
- Message Service：消息存储与会话管理
- MQ：RabbitMQ 或 RocketMQ
- Redis：在线路由、会话未读、最近消息缓存

#### IM 关键表建议

- `im_conversation`
  - `id`
  - `type`：single / group
  - `last_message_id`
  - `last_message_time`

- `im_conversation_user`
  - `conversation_id`
  - `user_id`
  - `unread_count`
  - `last_read_seq`

- `im_message`
  - `id`
  - `conversation_id`
  - `sender_id`
  - `client_msg_id`
  - `message_type`
  - `content_json`
  - `seq`
  - `send_time`
  - `status`

### 8.5 WebSocket 和 MQ 各自负责什么

#### WebSocket 负责

- 在线实时推送
- 红点即时刷新
- 私信即时送达
- 已读回执、输入中状态、在线状态

#### MQ 负责

- 行为事件异步化
- 解耦通知服务与主业务服务
- 削峰
- 失败重试
- 死信队列
- 审计与扩展订阅（以后接风控、推荐、AI 摘要都方便）

### 8.6 结合你当前项目的推荐选型

如果你现在是单体 Spring Boot，且用户量还不大，我建议：

- 第一步：RabbitMQ + Spring WebSocket + Redis + MySQL Outbox
- 第二步：先完成站内通知中心，再做私信
- 第三步：等私信活跃后，再评估是否拆独立 IM 网关

理由：

- RabbitMQ 上手快，和 Spring 生态整合成熟。
- 你的业务目前是典型的互动社区，不是超高吞吐日志系统，Kafka 不是第一优先。
- 先把可靠通知跑通，比一开始上重型 IM 架构更稳。

### 8.7 推荐的落地顺序

#### 第一阶段：通知中心

先做：

- 通知表
- Outbox 表
- MQ 生产消费
- 未读数 Redis
- Header 红点
- 通知列表页
- 点赞/评论/回复/关注通知

#### 第二阶段：私信 MVP

再做：

- 会话列表
- 单聊消息存储
- WebSocket 在线收发
- 未读数
- 已读接口
- 离线拉取历史消息

#### 第三阶段：高级能力

- 撤回
- 拉黑后消息隔离
- 敏感词审核
- 已送达/已读回执
- 图片/文件消息
- 多端同步

## 9. 与你后续规划的衔接建议

### 9.1 IM 通讯系统

当前适合做，但要先把账号体系、关系链、通知事件模型打稳。

### 9.2 消息队列 + 消息通知

这是现在最该优先补的基础设施，因为点赞、评论、关注、收藏都要用，而且还能顺带解决当前异步落库不可靠的问题。

### 9.3 OSS 和服务器

建议顺序：

1. 先买对象存储，用于头像、文章封面、后续聊天图片。
2. 再按阶段上服务器与 Redis、MQ。
3. 如果后面要做 WebSocket 常连，服务器与网关规划要比普通接口更早考虑。

### 9.4 接入 AI 大模型

建议放在通知和 IM 基础稳定之后。适合接入的点：

- AI 生成封面文案或摘要
- 评论内容审核
- 私信风控与敏感词辅助
- 文章标签推荐
- AI 问答助手

不要把大模型接入放在消息链路之前，否则会把主链路复杂度一下抬太高。

## 10. 本次额外处理

本次按你的要求只做了最小代码清理：删除了几处明确无用的 import，没有改业务逻辑。
