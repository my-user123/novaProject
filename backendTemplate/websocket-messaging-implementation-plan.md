# WebSocket 消息系统完整实施方案（单机部署）

## 1. 目标与范围

目标：在当前项目中新增一套接近抖音私信体验的消息系统，支持以下能力：

1. 私信（单聊）
2. 群聊（建群、邀请入群）
3. 已读/未读（单聊与群聊）
4. 在线状态（Messages 页面头像绿点）
5. 未读红点与未读数（会话级 + 全局总数）
6. 离线消息持久化（用户重新上线可看到离线期间消息与未读数）
7. 聊天记录导出
8. 群邀请通知与回执（被邀请人可见邀请并可同意/拒绝，邀请方可收到结果）
9. 互动通知（例如“xxx 赞了你的文章”）实时可见且离线可见

约束：

1. 仅考虑单实例部署（不考虑多实例会话同步）
2. 先基于现有 JWT 登录体系
3. 前端先改现有 Messages 页面，替换本地 mock 数据

---

## 2. 当前现状评估（结合现有代码）

1. 前端 Messages 页面目前是本地 mock，不走后端真实接口。
2. 后端已有 JWT + Spring Security + RabbitMQ + Redis 基础设施。
3. 后端目前无消息域实体、Mapper、Service、Controller，也无消息相关表。
4. 已有 user_follow 与 user_block 表，可复用做私信权限判断（互关、拉黑）。
5. 项目已有 WebSocket 依赖，可直接实现 STOMP/WebSocket。

结论：基础设施可复用，但消息域需要从 0 到 1 建模。

---

## 3. 产品规则先定（重点）

### 3.1 关于“未互关只能发一句”的规则

你提到的疑问非常关键。建议采用以下规则（贴近主流平台）：

规则 A（推荐）：

1. 双方互关：可无限互发。
2. 未互关：A 只能向 B 发送 1 条“陌生人招呼消息”（pending 状态）。
3. B 若回复 1 次，则该会话解锁为 normal，后续双方都可无限发送。
4. B 若不回复，A 不能继续发第二条。
5. 任一方拉黑后，会话立即禁止发送。

这正好对应你说的“对面回了一句后就可以一直说”的行为。建议保留这个机制，因为体验更自然，且能控制骚扰。

### 3.2 群聊规则

1. 群成员才可发消息。
2. 邀请入群：
   - 方案 1（简单）：被邀请人自动入群。
   - 方案 2（推荐）：创建“邀请事件”，被邀请人同意后入群。
3. 被邀请人需要在消息页明显看到“xxx 邀请你加入群聊”的通知（可在会话列表系统通知区或单独邀请列表显示，不强制弹窗）。
4. 被邀请人可点击同意/拒绝：
   - 同意：群内自动插入系统消息“xxx 加入群聊”，并更新所有群成员会话。
   - 拒绝：邀请发起人收到“xxx 拒绝加入群聊”的通知回执。

### 3.3 已读规则

1. 单聊：以会话维度维护 last_read_message_id。
2. 群聊：按“用户-会话”维护 last_read_message_id，可计算每条消息已读人数/未读人数。

### 3.4 互动通知规则（新增）

1. 当有人点赞你的文章时，你会收到一条通知，例如“张三赞了你的文章”。
2. 如果你在线：通知实时推送到前端通知列表（可同时更新红点数）。
3. 如果你离线：通知写入通知收件箱，用户下次上线可见。
4. 通知区分三种状态：
   - delivered（已入收件箱）
   - read（用户已读）
   - archived（可选，用户手动归档）
5. 不需要给“每条消息”存在线/离线状态；在线状态是“用户级瞬时状态”，通知是否可追溯取决于收件箱持久化与已读状态。

---

## 4. 总体技术方案

### 4.1 协议与通道

使用 STOMP over WebSocket：

1. 连接端点：/ws
2. 客户端订阅：
   - /user/queue/messages（私信）
   - /user/queue/notifications（系统通知：邀请、未读变更）
   - /topic/conversation/{conversationId}（群聊会话广播）
3. 客户端发送：
   - /app/chat.send
   - /app/chat.read
   - /app/group.invite

说明：单机场景下，直接内存会话管理即可；在线状态与未读计数建议仍写 Redis 以便快速读写。

### 4.2 鉴权

1. WebSocket 握手时携带 JWT（Header Authorization 或 query token）。
2. 握手拦截器解析 JWT，构建 Principal(userId)。
3. STOMP 入站消息根据 Principal 获取当前登录用户，不信任前端传来的 senderId。

### 4.3 存储策略

1. MySQL：消息内容、会话、成员、已读游标、邀请记录、导出任务。
2. Redis：在线状态、短期未读缓存、会话列表热点缓存（可选）。

### 4.4 MQ 集成策略（新增）

互动通知建议接入 MQ（可复用现有 RabbitMQ 体系）：

1. 业务事件生产：点赞成功后发布事件（如 ARTICLE_LIKED）。
2. 通知消费者：消费事件并写入 notification_inbox。
3. 推送分发：
   - 目标用户在线：写库后立即 WebSocket 推送。
   - 目标用户离线：仅写库，等待其上线拉取或补推。
4. 好处：点赞主链路更轻、通知异步削峰、失败可重试、可做幂等去重。

---

## 5. 数据库设计（建议新增表）

以下是建议的最小可用表集合（MVP + 可扩展）。

### 5.1 conversation 会话表

用途：统一单聊与群聊。

关键字段：

1. id
2. type（1=single, 2=group）
3. title（群聊名称，单聊可空）
4. owner_id（群主，单聊可空）
5. last_message_id
6. last_message_time
7. status（0=normal,1=archived,2=closed）

索引：

1. idx_type_last_time(type, last_message_time)
2. idx_last_message_time(last_message_time)

### 5.2 conversation_member 会话成员表

用途：会话参与关系 + 每人已读游标 + 未读统计。

关键字段：

1. id
2. conversation_id
3. user_id
4. role（1=owner,2=admin,3=member）
5. join_time
6. mute（0/1）
7. last_read_message_id
8. unread_count（可冗余，提升列表查询性能）
9. unread_mention_count（群聊 @ 未读，可后续）

唯一键：uk_conv_user(conversation_id, user_id)
索引：idx_user_time(user_id, update_time)

### 5.3 chat_message 消息表

用途：消息主体。

关键字段：

1. id
2. conversation_id
3. sender_id
4. message_type（text/image/file/system）
5. content（文本或 JSON）
6. client_msg_id（客户端幂等ID）
7. send_time
8. status（0=normal,1=recalled,2=deleted）

唯一键：uk_client_msg(sender_id, client_msg_id)
索引：idx_conv_id_id(conversation_id, id)

### 5.4 conversation_invite 邀请表

用途：群邀请流程。

关键字段：

1. id
2. conversation_id
3. inviter_id
4. invitee_id
5. status（0=pending,1=accepted,2=rejected,3=expired）
6. expire_time

唯一键（可选）：uk_pending(conversation_id, invitee_id, status)

### 5.5 single_chat_rule 单聊规则表（重点）

用途：表达“未互关只能发一句，回复后解锁”。

关键字段：

1. id
2. user_a
3. user_b（约定 user_a < user_b）
4. state
   - 0=normal（已解锁）
   - 1=limited（未互关受限）
   - 2=blocked（任一方拉黑）
5. first_sender_id（limited 时记录是谁发了首条）
6. first_message_id（limited 时记录首条消息）
7. unlocked_by_reply（0/1）
8. update_time

唯一键：uk_pair(user_a, user_b)

### 5.6 message_read_receipt 可选表（若需要“每条已读明细”）

若只需要“已读人数/未读人数”，不一定要这张表，用 last_read_message_id 即可实时计算。

只有在你要看“具体某条消息是谁已读”时再建。

### 5.7 chat_export_task 导出任务表

用途：导出聊天记录（异步）。

关键字段：

1. id
2. user_id
3. conversation_id
4. format（json/csv/txt）
5. status（pending/running/success/failed/expired）
6. file_url
7. progress
8. expire_time

### 5.8 notification_inbox 通知收件箱表（新增）

用途：承载互动通知与系统通知的离线可见能力。

关键字段：

1. id
2. user_id（通知接收人）
3. actor_id（触发人，例如点赞人）
4. type（article_like/group_invite/group_invite_result/comment_like 等）
5. biz_id（业务主键，例如 articleId 或 inviteId）
6. title（例如“张三赞了你的文章”）
7. content（扩展文案，可空）
8. ext_json（扩展信息）
9. is_read（0/1）
10. read_time
11. create_time

索引建议：

1. idx_user_read_time(user_id, is_read, create_time)
2. idx_user_time(user_id, create_time)
3. uk_dedup(user_id, type, biz_id, actor_id)（可选，防重复刷通知）

---

## 6. 核心业务流程

### 6.1 私信发送流程（单聊）

1. 客户端发送 chat.send（仅传 conversationId 或 targetUserId + content + clientMsgId）。
2. 服务端鉴权，得到 senderId。
3. 校验会话权限：
   - 拉黑检查（user_block）
   - 互关检查（user_follow 双向）
   - single_chat_rule 状态机检查
4. 合法则落库 chat_message。
5. 更新 conversation.last_message_*。
6. 更新接收方 unread_count + 全局未读计数。
7. 推送给接收方（在线就实时；离线仅持久化）。
8. ack 给发送方（含 messageId、serverTime）。

### 6.2 “一句话限制”状态机

初始：limited（未互关）

1. 若 A 未发过首条，可发 1 条，记录 first_sender_id=A。
2. A 再发第 2 条：拒绝（错误码 CHAT_LIMIT_REACHED）。
3. B 回复任意 1 条：切换 state=normal（解锁）。
4. 解锁后双方无限发送。
5. 互关形成后，也可直接置为 normal（定时或事件驱动更新）。

### 6.3 已读与未读

1. 用户打开会话后发送 chat.read，携带 readMessageId。
2. 服务端更新 conversation_member.last_read_message_id。
3. 重算该用户在该会话 unread_count。
4. 推送未读变化到前端（红点实时变更）。
5. 群聊已读人数：按成员表 last_read_message_id >= 当前消息id 统计。

### 6.4 在线状态

单机方案：

1. 用户 WS 建连：写 user:online:{userId}=1，带 TTL（如 90s）。
2. 心跳续期（每 30s）。
3. 断连：删除 key 或等 TTL 过期。
4. Messages 会话列表查询时返回对端 online 状态。

### 6.5 邀请通知与处理流程（新增）

1. 邀请方发送 group.invite（或 REST 邀请接口）后，服务端创建 conversation_invite(status=pending)。
2. 服务端向被邀请人推送通知：内容形如“xxx 邀请你加入群聊 yyy”。
3. 被邀请人点击同意：
   - 写入 conversation_member；
   - 向群聊广播系统消息“xxx 加入群聊”；
   - 向邀请方推送“xxx 已同意邀请”。
4. 被邀请人点击拒绝：
   - conversation_invite 状态改为 rejected；
   - 向邀请方推送“xxx 已拒绝邀请”。
5. 若被邀请人离线，通知先持久化为未读，用户上线进入消息页后可见并可处理。

### 6.6 点赞通知流程（新增）

1. 用户 A 点赞文章成功。
2. 业务层发布 MQ 事件 ARTICLE_LIKED（包含 actorId、articleId、ownerId、eventId）。
3. 通知消费者校验幂等后写入 notification_inbox（ownerId 为 user_id）。
4. 如果文章作者在线，额外推送 WebSocket 事件 INTERACTION_NOTIFICATION。
5. 作者离线时不丢消息：下次上线从通知列表接口拉取未读并显示红点。

---

## 7. API 与 WebSocket 事件设计

### 7.1 REST API（建议）

1. GET /chat/conversations
   - 返回会话列表（最后一条消息、未读数、对端在线）
2. GET /chat/conversations/{id}/messages?cursorId=&size=
   - 拉取历史消息（倒序游标分页）
3. POST /chat/conversations/single
   - 按 targetUserId 获取/创建单聊会话
4. POST /chat/groups
   - 创建群聊
5. POST /chat/groups/{id}/invite
   - 发起邀请
6. POST /chat/invitations/{inviteId}/accept|reject
   - 处理邀请
7. POST /chat/conversations/{id}/read
   - 设置已读游标
8. GET /chat/unread/total
   - 获取总未读数
9. GET /chat/notifications
   - 获取通知列表（支持 isRead 筛选与分页）
10. POST /chat/notifications/read
   - 批量或单条已读
11. GET /chat/notifications/unread-total
   - 获取通知总未读数（用于红点）
12. POST /chat/export
   - 创建导出任务
13. GET /chat/export/{taskId}
   - 查询导出任务进度与下载地址

### 7.2 WebSocket STOMP（建议）

客户端发送：

1. /app/chat.send
2. /app/chat.read
3. /app/group.invite
4. /app/chat.typing（可选）

服务端推送：

1. /user/queue/messages（新消息）
2. /user/queue/conversation-updates（会话列表刷新事件）
3. /user/queue/unread-updates（总未读变更）
4. /topic/conversation/{id}（群消息广播）
5. /user/queue/invitations（邀请通知与邀请处理结果）
6. /user/queue/invitation-receipts（给邀请发起人的同意/拒绝回执）
7. /user/queue/interaction-notifications（点赞/收藏/评论等互动通知）

### 7.3 WebSocket 事件 JSON 规范（定稿）

为避免前后端字段不一致，所有 WebSocket 消息统一使用同一事件包结构。

统一事件包（Envelope）：

```json
{
   "eventType": "CHAT_MESSAGE_NEW",
   "eventId": "01HQXYZ...",
   "serverTime": "2026-03-14T20:30:00+08:00",
   "traceId": "c6f4b6f2-9dd4-4bbf-a0fe-0b9a4f585001",
   "conversationId": 10001,
   "payload": {}
}
```

字段约定：

1. eventType：事件类型（必填，字符串）
2. eventId：服务端事件唯一 ID（必填，字符串）
3. serverTime：服务端事件时间（必填，ISO8601）
4. traceId：链路追踪 ID（可选）
5. conversationId：会话 ID（部分事件可为空）
6. payload：事件体（必填，对象）

客户端发送到 /app/chat.send：

```json
{
   "conversationId": 10001,
   "targetUserId": null,
   "clientMsgId": "c_1741965000123_abc123",
   "messageType": "text",
   "content": "你好",
   "ext": {}
}
```

说明：

1. conversationId 与 targetUserId 二选一。
2. clientMsgId 必填，用于幂等去重。
3. senderId 不允许前端传，后端从 JWT Principal 取。

服务端推送 /user/queue/messages（新消息）：

eventType：CHAT_MESSAGE_NEW

```json
{
   "eventType": "CHAT_MESSAGE_NEW",
   "conversationId": 10001,
   "payload": {
      "messageId": 900001,
      "clientMsgId": "c_1741965000123_abc123",
      "senderId": 101,
      "messageType": "text",
      "content": "你好",
      "sendTime": "2026-03-14T20:30:01+08:00",
      "status": "normal"
   }
}
```

发送结果回执（可走 /user/queue/messages，eventType 区分）：

eventType：CHAT_MESSAGE_ACK

```json
{
   "eventType": "CHAT_MESSAGE_ACK",
   "conversationId": 10001,
   "payload": {
      "clientMsgId": "c_1741965000123_abc123",
      "messageId": 900001,
      "ack": true
   }
}
```

客户端发送到 /app/chat.read：

```json
{
   "conversationId": 10001,
   "readMessageId": 900001
}
```

服务端推送 /user/queue/unread-updates：

eventType：UNREAD_COUNT_CHANGED

```json
{
   "eventType": "UNREAD_COUNT_CHANGED",
   "conversationId": 10001,
   "payload": {
      "conversationUnread": 0,
      "totalUnread": 3
   }
}
```

服务端推送 /user/queue/conversation-updates：

eventType：CONVERSATION_UPDATED

```json
{
   "eventType": "CONVERSATION_UPDATED",
   "conversationId": 10001,
   "payload": {
      "lastMessage": "你好",
      "lastMessageTime": "2026-03-14T20:30:01+08:00",
      "unread": 2,
      "online": true
   }
}
```

客户端发送到 /app/group.invite：

```json
{
   "conversationId": 20001,
   "inviteeId": 102,
   "clientReqId": "inv_1741965000_x1"
}
```

服务端推送 /user/queue/invitations（给被邀请人）：

eventType：GROUP_INVITE_CREATED

```json
{
   "eventType": "GROUP_INVITE_CREATED",
   "conversationId": 20001,
   "payload": {
      "inviteId": 70001,
      "inviterId": 101,
      "inviterName": "张三",
      "groupName": "后端学习群",
      "expireTime": "2026-03-15T20:30:00+08:00"
   }
}
```

服务端推送 /user/queue/invitation-receipts（给邀请发起人）：

eventType：GROUP_INVITE_ACCEPTED 或 GROUP_INVITE_REJECTED

```json
{
   "eventType": "GROUP_INVITE_REJECTED",
   "conversationId": 20001,
   "payload": {
      "inviteId": 70001,
      "inviteeId": 102,
      "inviteeName": "李四",
      "reason": "manual_reject"
   }
}
```

群聊系统消息广播 /topic/conversation/{id}：

eventType：GROUP_SYSTEM_MESSAGE

```json
{
   "eventType": "GROUP_SYSTEM_MESSAGE",
   "conversationId": 20001,
   "payload": {
      "messageId": 910001,
      "systemType": "MEMBER_JOINED",
      "text": "李四加入群聊",
      "operatorId": 101,
      "targetUserId": 102
   }
}
```

错误事件（统一）：

eventType：ERROR

```json
{
   "eventType": "ERROR",
   "conversationId": 10001,
   "payload": {
      "code": "CHAT_LIMIT_REACHED",
      "message": "未互关状态下暂不能继续发送",
      "retryable": false
   }
}
```

建议保留的错误码：

1. CHAT_LIMIT_REACHED（未互关一条限制）
2. CHAT_BLOCKED（拉黑）
3. CHAT_NO_PERMISSION（非会话成员）
4. CHAT_DUPLICATE_CLIENT_MSG_ID（幂等冲突）
5. INVITE_ALREADY_PROCESSED（邀请已处理）
6. INVITE_EXPIRED（邀请过期）

互动通知事件示例（/user/queue/interaction-notifications）：

eventType：INTERACTION_NOTIFICATION

```json
{
   "eventType": "INTERACTION_NOTIFICATION",
   "conversationId": null,
   "payload": {
      "notificationId": 880001,
      "type": "article_like",
      "actorId": 101,
      "actorName": "张三",
      "bizId": 30001,
      "title": "张三赞了你的文章",
      "isRead": false,
      "createTime": "2026-03-14T21:05:00+08:00"
   }
}
```

---

## 8. 后端改造步骤（按阶段）

### 阶段 0：数据层先行

1. 新增上述表的 DDL（先在 database.sql 增量段落中追加）。
2. 新增实体、Mapper、Mapper XML。
3. 补充基础索引与唯一键。

### 阶段 1：先做“可用私信”

1. Conversation + ConversationMember + ChatMessage 基础 CRUD。
2. 单聊创建/获取接口。
3. 历史消息分页接口。
4. 发送消息 REST 兜底接口（先不用 WS 也能跑通）。

### 阶段 2：接入 WebSocket 实时化

1. WebSocketConfig + STOMP 端点。
2. JWT 握手拦截器。
3. MessageMapping 发送/已读事件。
4. SimpMessagingTemplate 推送。

### 阶段 3：一句话限制 + 拉黑 + 互关联动

1. 实现 single_chat_rule 状态机。
2. 发送前统一走权限校验服务。
3. 互关后自动解锁逻辑。

### 阶段 4：群聊 + 邀请

1. 建群、邀请、同意/拒绝。
2. 群成员权限与消息广播。
3. 群会话未读统计。

### 阶段 5：已读细化 + 在线状态 + 红点联动

1. 会话级 unread_count 严格一致性。
2. 全局未读 total（可 Redis 缓存）。
3. 在线状态 key 与心跳机制。

### 阶段 6：聊天记录导出

1. 导出任务表 + 异步任务。
2. 生成 csv/json 并落文件存储。
3. 前端轮询任务状态后下载。

---

## 9. 前端改造步骤（Messages 页面）

1. 将本地 Conversation 与 Message mock 替换为后端接口数据。
2. 首屏加载会话列表 + 总未读数。
3. 进入会话后加载历史消息 + 发送已读事件。
4. 建立 WS 连接，订阅个人队列和当前会话 topic。
5. 新消息到达时：
   - 当前会话：追加消息并回传已读
   - 非当前会话：会话未读 +1，列表排序到顶部
6. 头像在线绿点：读取会话列表中的 online 字段展示。
7. 红点规则：
   - 会话红点显示该会话 unread_count
   - 页面/导航总红点显示 unread_total

---

## 10. 一致性与幂等（必须做）

1. 发送消息带 clientMsgId，服务端做幂等去重（避免重发双写）。
2. 已读事件使用 max(lastReadMessageId) 方式更新，防止回退。
3. 未读数优先由 last_read_message_id 反推，unread_count 仅作加速字段。
4. 导出任务按 taskId 幂等，重复请求不重复生成。

---

## 11. 安全与风控

1. 发送频控：每用户每分钟消息上限。
2. 内容长度限制与敏感词过滤。
3. 会话权限校验必须在后端，不信任前端。
4. 拉黑后：
   - 禁止发送
   - 会话可保留历史但不可继续互动
5. 导出下载链接带过期时间与权限校验。

---

## 12. 单机部署可行性说明

单机完全可实现上述需求，且开发复杂度最低。

1. WebSocket 长连接维持在单节点内存。
2. 在线状态可用本地内存或 Redis（推荐 Redis，便于后续平滑扩展）。
3. 未读与消息主数据全部持久化在 MySQL。
4. 后续若扩容到多实例，再引入消息总线/共享会话同步即可。

---

## 13. MVP 验收清单

1. 用户 A/B 私信实时可达。
2. 未互关时，A 对 B 最多只能发 1 条；B 回复后解锁。
3. 会话列表显示在线绿点、未读红点。
4. 总未读数正确（离线期间消息上线后可见）。
5. 群聊创建、邀请、发言正常。
6. 群聊可看到每条消息已读人数/未读人数。
7. 可导出单聊或群聊历史记录。
8. 邀请通知对被邀请人可见，且可同意/拒绝。
9. 被邀请人同意后群内出现“xxx 加入群聊”系统消息；拒绝后邀请方可收到回执。

---

## 14. 建议的第一轮开发顺序（最省风险）

1. 私信基础（会话 + 消息 + 未读）
2. WebSocket 实时发送/接收
3. 一句话限制状态机
4. 在线状态 + 红点
5. 群聊与邀请
6. 导出

按这个顺序，能快速看到效果，也最容易定位问题。
