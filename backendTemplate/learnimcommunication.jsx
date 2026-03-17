import {useState} from "react";

const phases = [
    {
        id: 1,
        title: "基础通信层",
        subtitle: "WebSocket 入门",
        color: "#00D4FF",
        accent: "#0066FF",
        duration: "第1-2周",
        icon: "⚡",
        topics: [
            {
                name: "WebSocket 原理",
                tag: "必学",
                desc: "HTTP 升级协议、全双工通信、握手过程",
                code: `// Spring Boot WebSocket 配置
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
@Override
public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
registry.addHandler(new ChatHandler(), "/ws/chat")
.setAllowedOrigins("*");
}
}

// 消息处理器
@Component
public class ChatHandler extends TextWebSocketHandler {
// 存储所有在线连接
private final Map<String, WebSocketSession> sessions =
new ConcurrentHashMap<>();

@Override
public void afterConnectionEstablished(WebSocketSession session) {
String userId = getUserId(session);
sessions.put(userId, session);
System.out.println("用户 " + userId + " 上线了");
}

@Override
protected void handleTextMessage(WebSocketSession session,
TextMessage message) throws Exception {
// 解析消息，转发给目标用户
MessageDTO msg = JSON.parse(message.getPayload());
WebSocketSession target = sessions.get(msg.getToUserId());
if (target != null && target.isOpen()) {
target.sendMessage(new TextMessage(message.getPayload()));
}
}

@Override
public void afterConnectionClosed(WebSocketSession session,
CloseStatus status) {
sessions.remove(getUserId(session));
}
}`,
            },
            {
                name: "用户认证与连接管理",
                tag: "必学",
                desc: "JWT token 携带、用户上下线状态管理",
                code: `// 连接时携带 token 认证
// 前端连接方式：
// ws://localhost:8080/ws/chat?token=eyJhbGc...

// 握手拦截器 - 验证 token
@Component
public class AuthHandshakeInterceptor implements HandshakeInterceptor {
@Override
public boolean beforeHandshake(ServerHttpRequest request,
ServerHttpResponse response,
WebSocketHandler wsHandler,
Map<String, Object> attributes) {
String token = getTokenFromRequest(request);
Long userId = jwtUtils.getUserId(token);
if (userId == null) return false; // 拒绝连接

attributes.put("userId", userId); // 存入 session 属性
return true;
}
}

// Redis 维护在线状态
@Service
public class OnlineStatusService {
@Autowired RedisTemplate<String, Object> redis;

public void setOnline(Long userId) {
redis.opsForValue().set("online:" + userId, "1",
30, TimeUnit.MINUTES);
}

public boolean isOnline(Long userId) {
return redis.hasKey("online:" + userId);
}

public void setOffline(Long userId) {
redis.delete("online:" + userId);
}
}`,
            },
            {
                name: "消息协议设计",
                tag: "必学",
                desc: "统一消息格式、消息类型枚举设计",
                code: `// 统一消息协议
@Data
public class IMMessage {
private String msgId;        // 消息唯一ID (UUID)
private Integer type;        // 消息类型
private Long fromUserId;     // 发送者
private Long toUserId;       // 接收者 (单聊)
private Long groupId;        // 群ID (群聊)
private String content;      // 消息内容
private Integer contentType; // 内容类型 1文字 2图片 3文件
private Long sendTime;       // 发送时间戳
}

// 消息类型常量
public interface MsgType {
int CHAT = 1;          // 聊天消息
int ACK = 2;           // 消息确认
int READ = 3;          // 已读回执
int RECALL = 4;        // 撤回消息
int FRIEND_APPLY = 5;  // 好友申请
int SYSTEM = 6;        // 系统通知
int HEARTBEAT = 9;     // 心跳包
}`,
            },
        ],
    },
    {
        id: 2,
        title: "好友系统",
        subtitle: "关系链管理",
        color: "#FF6B6B",
        accent: "#FF0055",
        duration: "第3周",
        icon: "👥",
        topics: [
            {
                name: "数据库设计",
                tag: "必学",
                desc: "好友关系表、申请记录表设计",
                code: `-- 用户表
CREATE TABLE t_user (
id BIGINT PRIMARY KEY AUTO_INCREMENT,
username VARCHAR(50) UNIQUE NOT NULL,
nickname VARCHAR(50),
avatar VARCHAR(200),
status TINYINT DEFAULT 1  -- 1正常 0注销
);

-- 好友关系表 (双向存储，方便查询)
CREATE TABLE t_friendship (
id BIGINT PRIMARY KEY AUTO_INCREMENT,
user_id BIGINT NOT NULL,       -- 用户A
friend_id BIGINT NOT NULL,     -- 用户B
status TINYINT DEFAULT 1,      -- 1正常 2拉黑
create_time DATETIME,
UNIQUE KEY uk_friendship (user_id, friend_id)
);

-- 好友申请表
CREATE TABLE t_friend_apply (
id BIGINT PRIMARY KEY AUTO_INCREMENT,
from_user_id BIGINT NOT NULL,  -- 申请人
to_user_id BIGINT NOT NULL,    -- 被申请人
apply_msg VARCHAR(200),        -- 申请留言
status TINYINT DEFAULT 0,      -- 0待处理 1同意 2拒绝
create_time DATETIME,
handle_time DATETIME
);`,
            },
            {
                name: "好友申请 + 实时通知",
                tag: "必学",
                desc: "申请时推送通知，好友同意后双方感知",
                code: `@Service
public class FriendService {

// 发送好友申请
public void applyFriend(Long fromId, Long toId, String msg) {
// 1. 检查是否已经是好友
if (isFriend(fromId, toId)) throw new BizException("已是好友");

// 2. 检查是否已有待处理申请
FriendApply exist = applyMapper.findPending(fromId, toId);
if (exist != null) throw new BizException("申请已发送，等待对方处理");

// 3. 保存申请记录
FriendApply apply = new FriendApply();
apply.setFromUserId(fromId);
apply.setToUserId(toId);
apply.setApplyMsg(msg);
applyMapper.insert(apply);

// 4. 实时推送通知给对方 (如果在线)
IMMessage notify = new IMMessage();
notify.setType(MsgType.FRIEND_APPLY);
notify.setToUserId(toId);
notify.setContent("收到好友申请");
wsSessionManager.sendToUser(toId, notify);

// 5. Redis 记录未读通知数 +1
redisTemplate.opsForValue().increment("notify:unread:" + toId);
}

// 同意好友申请
@Transactional
public void acceptApply(Long applyId, Long currentUserId) {
FriendApply apply = applyMapper.selectById(applyId);

// 双向插入好友关系
friendshipMapper.insert(apply.getFromUserId(), currentUserId);
friendshipMapper.insert(currentUserId, apply.getFromUserId());

// 更新申请状态
applyMapper.updateStatus(applyId, 1);

// 通知申请方"已同意"
wsSessionManager.sendToUser(apply.getFromUserId(),
buildAcceptNotify(currentUserId));
}
}`,
            },
        ],
    },
    {
        id: 3,
        title: "消息系统核心",
        subtitle: "存储、收发、状态",
        color: "#A78BFA",
        accent: "#7C3AED",
        duration: "第4-5周",
        icon: "💬",
        topics: [
            {
                name: "消息存储设计",
                tag: "核心",
                desc: "消息表设计 + 会话表设计",
                code: `-- 消息表
CREATE TABLE t_message (
id BIGINT PRIMARY KEY AUTO_INCREMENT,
msg_id VARCHAR(64) UNIQUE NOT NULL,   -- 客户端生成的唯一ID (防重)
from_user_id BIGINT NOT NULL,
to_user_id BIGINT,                    -- 单聊目标
group_id BIGINT,                      -- 群聊目标
content TEXT,
content_type TINYINT DEFAULT 1,       -- 1文字 2图片 3文件 4语音
status TINYINT DEFAULT 1,             -- 1正常 2已撤回
is_read TINYINT DEFAULT 0,            -- 0未读 1已读
send_time DATETIME(3),               -- 精确到毫秒
recall_time DATETIME(3),
INDEX idx_session (from_user_id, to_user_id, send_time)
);

-- 会话表 (存储最近会话信息，用于首页展示)
CREATE TABLE t_conversation (
id BIGINT PRIMARY KEY AUTO_INCREMENT,
user_id BIGINT NOT NULL,             -- 会话属于哪个用户
target_id BIGINT NOT NULL,           -- 对方用户ID
last_msg_id BIGINT,                  -- 最后一条消息ID
last_msg_content VARCHAR(200),       -- 最后消息预览
last_msg_time DATETIME(3),
unread_count INT DEFAULT 0,          -- 未读消息数 (红点)
UNIQUE KEY uk_conv (user_id, target_id)
);`,
            },
            {
                name: "消息收发完整流程",
                tag: "核心",
                desc: "发送→存储→ACK确认→离线消息补偿",
                code: `@Service
public class MessageService {

// 发送消息完整流程
public void sendMessage(IMMessage msg) {
// 1. 幂等校验：防止重复发送
if (messageMapper.existsByMsgId(msg.getMsgId())) return;

// 2. 持久化消息
Message entity = convertToEntity(msg);
messageMapper.insert(entity);

// 3. 更新双方会话表
updateConversation(msg.getFromUserId(), msg.getToUserId(), entity);

// 4. 接收方未读数 +1 (Redis 计数)
String unreadKey = "unread:" + msg.getToUserId()
+ ":" + msg.getFromUserId();
redisTemplate.opsForValue().increment(unreadKey);

// 5. 尝试实时推送
boolean online = wsSessionManager.sendToUser(msg.getToUserId(), msg);

// 6. 如果对方不在线，写入离线消息队列
if (!online) {
String offlineKey = "offline:msg:" + msg.getToUserId();
redisTemplate.opsForList().rightPush(offlineKey, msg.getMsgId());
}

// 7. 回 ACK 给发送方 (确认服务端已收到)
IMMessage ack = buildAck(msg.getMsgId());
wsSessionManager.sendToUser(msg.getFromUserId(), ack);
}

// 用户上线：拉取离线消息
public void pullOfflineMessages(Long userId) {
String offlineKey = "offline:msg:" + userId;
List<String> msgIds = redisTemplate.opsForList()
    .range(offlineKey, 0, -1);
    if (msgIds == null || msgIds.isEmpty()) return;

    List<Message> messages = messageMapper.selectByIds(msgIds);
        messages.forEach(msg -> wsSessionManager.sendToUser(userId, msg));

        redisTemplate.delete(offlineKey); // 清空离线队列
        }
        }`,
            },
            {
                name: "已读/未读 + 消息撤回",
                tag: "核心",
                desc: "读取回执、3分钟撤回、红点清零",
                code: `@Service
        public class MessageStatusService {

        // 已读处理：打开聊天窗口时触发
        public void markAsRead(Long userId, Long friendId) {
        // 1. 批量更新消息状态
        messageMapper.batchMarkRead(userId, friendId);

        // 2. 清空 Redis 未读计数
        String unreadKey = "unread:" + userId + ":" + friendId;
        redisTemplate.delete(unreadKey);

        // 3. 更新会话表未读数为0
        conversationMapper.clearUnread(userId, friendId);

        // 4. 推送已读回执给对方（对方消息变成"已读"状态）
        IMMessage receipt = new IMMessage();
        receipt.setType(MsgType.READ);
        receipt.setFromUserId(userId);
        receipt.setToUserId(friendId);
        wsSessionManager.sendToUser(friendId, receipt);
        }

        // 消息撤回（3分钟内有效）
        public void recallMessage(Long userId, String msgId) {
        Message msg = messageMapper.findByMsgId(msgId);

        // 校验是否是自己发的
        if (!msg.getFromUserId().equals(userId)) {
        throw new BizException("只能撤回自己的消息");
        }

        // 校验时间：3分钟 = 180秒
        long seconds = Duration.between(
        msg.getSendTime().toInstant(), Instant.now()
        ).getSeconds();
        if (seconds > 180) {
        throw new BizException("超过3分钟，无法撤回");
        }

        // 更新消息状态为撤回
        messageMapper.updateStatus(msgId, 2);

        // 通知双方更新UI
        IMMessage recall = buildRecallNotify(msgId, userId);
        wsSessionManager.sendToUser(msg.getToUserId(), recall);
        wsSessionManager.sendToUser(userId, recall);
        }

        // 获取会话列表（含红点数）
        public List<ConversationVO> getConversations(Long userId) {
            List<Conversation> list = conversationMapper.listByUser(userId);
                return list.stream().map(conv -> {
                ConversationVO vo = new ConversationVO();
                vo.setTargetId(conv.getTargetId());
                vo.setLastMsg(conv.getLastMsgContent());

                // 从 Redis 读取实时未读数
                String key = "unread:" + userId + ":" + conv.getTargetId();
                String count = (String) redisTemplate.opsForValue().get(key);
                vo.setUnreadCount(count == null ? 0 : Integer.parseInt(count));

                return vo;
                }).collect(Collectors.toList());
                }
                }`,
            },
        ],
    },
    {
        id: 4,
        title: "Netty 进阶",
        subtitle: "高性能网络框架",
        color: "#34D399",
        accent: "#059669",
        duration: "第6-7周",
        icon: "🚀",
        topics: [
            {
                name: "为什么要用 Netty",
                tag: "进阶",
                desc: "Spring WebSocket vs Netty 对比，万级连接的挑战",
                code: `/*
                Spring WebSocket 的问题：
                - 每个连接占用一个线程 (Tomcat 线程池 200个)
                - 最多支持 ~200 并发连接
                - 适合：小项目、学习

                Netty 的优势：
                - NIO 非阻塞 + Reactor 模型
                - 一个线程处理数千个连接
                - 单机轻松支持 10万+ 并发连接
                - 适合：生产级 IM 系统
                */

                // Netty 服务器启动
                public class NettyServer {
                public void start(int port) throws Exception {
                // Boss 线程组：接受新连接 (通常1个线程)
                EventLoopGroup bossGroup = new NioEventLoopGroup(1);
                // Worker 线程组：处理 IO 读写
                EventLoopGroup workerGroup = new NioEventLoopGroup();

                try {
                ServerBootstrap bootstrap = new ServerBootstrap();
                bootstrap.group(bossGroup, workerGroup)
                .channel(NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel ch) {
                    ChannelPipeline pipeline = ch.pipeline();
                    // WebSocket 协议处理
                    pipeline.addLast(new HttpServerCodec());
                    pipeline.addLast(new HttpObjectAggregator(65536));
                    pipeline.addLast(new WebSocketServerProtocolHandler("/ws"));
                    // 心跳检测：60秒无读写则触发
                    pipeline.addLast(new IdleStateHandler(60, 0, 0));
                    // 自定义业务 Handler
                    pipeline.addLast(new IMMessageHandler());
                    }
                    });

                    ChannelFuture future = bootstrap.bind(port).sync();
                    System.out.println("Netty IM Server 启动，端口：" + port);
                    future.channel().closeFuture().sync();
                    } finally {
                    bossGroup.shutdownGracefully();
                    workerGroup.shutdownGracefully();
                    }
                    }
                    }`,
            },
            {
                name: "心跳 + 断线重连",
                tag: "进阶",
                desc: "服务端心跳检测、客户端自动重连策略",
                code: `// 自定义心跳处理 Handler
                    @ChannelHandler.Sharable
                    public class HeartbeatHandler extends ChannelInboundHandlerAdapter {

                    @Override
                    public void userEventTriggered(ChannelHandlerContext ctx, Object evt) {
                    if (evt instanceof IdleStateEvent) {
                    IdleStateEvent event = (IdleStateEvent) evt;
                    if (event.state() == IdleState.READER_IDLE) {
                    // 超过60秒没收到消息，关闭连接
                    System.out.println("心跳超时，关闭连接: " + ctx.channel());
                    ctx.close();
                    }
                    }
                    }
                    }

                    // 客户端 JS 心跳 + 断线重连
                    class IMClient {
                    constructor(url) {
                    this.url = url;
                    this.ws = null;
                    this.heartbeatTimer = null;
                    this.reconnectTimer = null;
                    this.reconnectCount = 0;
                    }

                    connect() {
                    this.ws = new WebSocket(this.url + '?token=' + getToken());

                    this.ws.onopen = () => {
                    console.log('连接成功');
                    this.reconnectCount = 0;
                    this.startHeartbeat();
                    };

                    this.ws.onclose = () => {
                    this.stopHeartbeat();
                    this.reconnect(); // 断线重连
                    };

                    this.ws.onmessage = (e) => this.handleMessage(JSON.parse(e.data));
                    }

                    startHeartbeat() {
                    this.heartbeatTimer = setInterval(() => {
                    if (this.ws.readyState === WebSocket.OPEN) {
                    this.ws.send(JSON.stringify({ type: 9 })); // type 9 = 心跳
                    }
                    }, 30000); // 每30秒发一次
                    }

                    reconnect() {
                    if (this.reconnectCount > 5) return; // 最多重连5次
                    const delay = Math.min(1000 * 2 ** this.reconnectCount, 30000);
                    this.reconnectTimer = setTimeout(() => {
                    this.reconnectCount++;
                    this.connect();
                    }, delay); // 指数退避：1s, 2s, 4s, 8s...
                    }
                    }`,
            },
        ],
    },
    {
        id: 5,
        title: "系统优化与扩展",
        subtitle: "生产级架构",
        color: "#FBBF24",
        accent: "#D97706",
        duration: "第8-10周",
        icon: "🏗️",
        topics: [
            {
                name: "消息可靠性保障",
                tag: "高级",
                desc: "消息ACK确认、消息补偿、幂等处理",
                code: `/*
                    消息可靠性三要素：
                    1. At Most Once  - 最多一次 (可能丢失)    ❌
                    2. At Least Once - 至少一次 (可能重复)    ⚠️
                    3. Exactly Once  - 恰好一次 (我们的目标)  ✅

                    实现方案：客户端生成 msgId + 服务端幂等
                    */

                    // 客户端：带 ACK 确认的可靠发送
                    class ReliableMessageSender {
                    pendingAcks = new Map(); // 待确认的消息

                    send(message) {
                    message.msgId = generateUUID();
                    this.ws.send(JSON.stringify(message));

                    // 5秒内未收到 ACK，重试
                    const timer = setTimeout(() => {
                    if (this.pendingAcks.has(message.msgId)) {
                    console.warn('消息超时，重试:', message.msgId);
                    this.send(message); // 重发
                    }
                    }, 5000);

                    this.pendingAcks.set(message.msgId, { message, timer });
                    }

                    onAckReceived(msgId) {
                    const pending = this.pendingAcks.get(msgId);
                    if (pending) {
                    clearTimeout(pending.timer);
                    this.pendingAcks.delete(msgId);
                    }
                    }
                    }

                    // 服务端：Redis 幂等去重
                    @Service
                    public class MessageIdempotent {
                    public boolean isDuplicate(String msgId) {
                    String key = "msg:dedup:" + msgId;
                    // setnx：不存在才设置，存在返回false
                    Boolean isNew = redisTemplate.opsForValue()
                    .setIfAbsent(key, "1",
                    Duration.ofDays(1));
                    return !Boolean.TRUE.equals(isNew);
                    }
                    }`,
            },
            {
                name: "多端同步 + 分布式部署",
                tag: "高级",
                desc: "同账号多设备同步、多服务节点间消息路由",
                code: `/*
                    单服务节点问题：
                    用户A 连接在 Server1
                    用户B 连接在 Server2
                    Server1 无法直接推送消息给 Server2 上的用户B

                    解决方案：Redis Pub/Sub 作为消息总线
                    */

                    @Service
                    public class ClusterMessageRouter {

                    // 发消息时：先查用户在哪个节点，再通过 Redis 广播
                    public void routeMessage(IMMessage msg) {
                    // 查询目标用户的 WebSocket 连接在哪台服务器
                    String serverNode = redisTemplate.opsForValue()
                    .get("user:node:" + msg.getToUserId());

                    if (serverNode == null) {
                    // 用户不在线，走离线消息
                    offlineMessageService.save(msg);
                    return;
                    }

                    if (serverNode.equals(localServerIp)) {
                    // 在本机，直接推送
                    wsSessionManager.sendToUser(msg.getToUserId(), msg);
                    } else {
                    // 在其他节点，通过 Redis Pub/Sub 广播
                    redisTemplate.convertAndSend("im:channel:" + serverNode,
                    JSON.toJSONString(msg));
                    }
                    }
                    }

                    // 每台服务器订阅自己的频道
                    @Component
                    public class MessageSubscriber implements MessageListener {

                    @PostConstruct
                    public void subscribe() {
                    String channel = "im:channel:" + localServerIp;
                    redisMessageListenerContainer.addMessageListener(this,
                    new PatternTopic(channel));
                    }

                    @Override
                    public void onMessage(Message message, byte[] pattern) {
                    IMMessage msg = JSON.parseObject(message.getBody(), IMMessage.class);
                    wsSessionManager.sendToUser(msg.getToUserId(), msg); // 推送给本机用户
                    }
                    }`,
            },
        ],
    },
];

const roadmapSummary = [
    {week: "1-2周", task: "WebSocket 基础 + Spring Boot 集成", done: false},
    {week: "3周", task: "好友系统 (申请/同意/拒绝) + 实时通知", done: false},
    {week: "4-5周", task: "消息收发 + 已读未读 + 撤回 + 红点", done: false},
    {week: "6-7周", task: "Netty 重构 + 心跳 + 断线重连", done: false},
    {week: "8-10周", task: "消息可靠性 + 分布式部署 + 性能优化", done: false},
];

export default function IMRoadmap() {
    const [activePhase, setActivePhase] = useState(0);
    const [activeTopic, setActiveTopic] = useState(0);
    const [checklist, setChecklist] = useState(roadmapSummary.map(() => false));
    const [copied, setCopied] = useState(false);

    const phase = phases[activePhase];
    const topic = phase.topics[activeTopic];

    const handleCopy = () => {
        navigator.clipboard.writeText(topic.code);
        setCopied(true);
        setTimeout(() => setCopied(false), 1500);
    };

    const toggleCheck = (i) => {
        const next = [...checklist];
        next[i] = !next[i];
        setChecklist(next);
    };

    const progress = checklist.filter(Boolean).length;

    return (
        <div style={{
            minHeight: "100vh",
            background: "#0A0A0F",
            color: "#E2E8F0",
            fontFamily: "'JetBrains Mono', 'Fira Code', 'Courier New', monospace",
            display: "flex",
            flexDirection: "column",
        }}>
            {/* Header */}
            <div style={{
                borderBottom: "1px solid #1E1E2E",
                padding: "20px 32px",
                display: "flex",
                alignItems: "center",
                justifyContent: "space-between",
                background: "rgba(10,10,20,0.95)",
                position: "sticky",
                top: 0,
                zIndex: 100,
            }}>
                <div style={{display: "flex", alignItems: "center", gap: 12}}>
                    <span style={{fontSize: 22}}>📡</span>
                    <div>
                        <div style={{fontSize: 16, fontWeight: 700, letterSpacing: "0.05em", color: "#00D4FF"}}>
                            IM 通讯系统 · 学习路线
                        </div>
                        <div style={{fontSize: 11, color: "#64748B", marginTop: 2}}>
                            FROM ZERO TO PRODUCTION-GRADE IM SYSTEM
                        </div>
                    </div>
                </div>
                <div style={{
                    display: "flex",
                    alignItems: "center",
                    gap: 10,
                    background: "#0F0F1A",
                    border: "1px solid #1E1E2E",
                    borderRadius: 8,
                    padding: "8px 16px",
                }}>
                    <div style={{fontSize: 12, color: "#64748B"}}>学习进度</div>
                    <div style={{
                        width: 80,
                        height: 4,
                        background: "#1E1E2E",
                        borderRadius: 2,
                        overflow: "hidden",
                    }}>
                        <div style={{
                            height: "100%",
                            width: `${(progress / roadmapSummary.length) * 100}%`,
                            background: "linear-gradient(90deg, #00D4FF, #7C3AED)",
                            transition: "width 0.3s ease",
                            borderRadius: 2,
                        }}/>
                    </div>
                    <div style={{fontSize: 13, color: "#00D4FF", fontWeight: 700}}>
                        {progress}/{roadmapSummary.length}
                    </div>
                </div>
            </div>

            <div style={{display: "flex", flex: 1}}>
                {/* Left Sidebar - Phase Nav */}
                <div style={{
                    width: 220,
                    borderRight: "1px solid #1E1E2E",
                    padding: "20px 0",
                    flexShrink: 0,
                    background: "#070710",
                }}>
                    <div style={{padding: "0 16px 12px", fontSize: 10, color: "#475569", letterSpacing: "0.1em"}}>
                        LEARNING PHASES
                    </div>
                    {phases.map((p, i) => (
                        <button key={p.id} onClick={() => {
                            setActivePhase(i);
                            setActiveTopic(0);
                        }}
                                style={{
                                    width: "100%",
                                    textAlign: "left",
                                    padding: "12px 16px",
                                    background: activePhase === i ? `${p.color}10` : "transparent",
                                    border: "none",
                                    borderLeft: activePhase === i ? `3px solid ${p.color}` : "3px solid transparent",
                                    cursor: "pointer",
                                    transition: "all 0.15s",
                                }}>
                            <div style={{display: "flex", alignItems: "center", gap: 8}}>
                                <span style={{fontSize: 16}}>{p.icon}</span>
                                <div>
                                    <div style={{
                                        fontSize: 12,
                                        fontWeight: 600,
                                        color: activePhase === i ? p.color : "#94A3B8"
                                    }}>
                                        {p.title}
                                    </div>
                                    <div style={{fontSize: 10, color: "#475569", marginTop: 2}}>{p.duration}</div>
                                </div>
                            </div>
                        </button>
                    ))}

                    <div style={{borderTop: "1px solid #1E1E2E", margin: "20px 0 12px"}}/>
                    <div style={{padding: "0 16px 12px", fontSize: 10, color: "#475569", letterSpacing: "0.1em"}}>
                        PROGRESS TRACKER
                    </div>
                    {roadmapSummary.map((item, i) => (
                        <div key={i} onClick={() => toggleCheck(i)}
                             style={{
                                 display: "flex",
                                 alignItems: "flex-start",
                                 gap: 8,
                                 padding: "8px 16px",
                                 cursor: "pointer",
                             }}>
                            <div style={{
                                width: 14,
                                height: 14,
                                borderRadius: 3,
                                border: `2px solid ${checklist[i] ? "#00D4FF" : "#2D3748"}`,
                                background: checklist[i] ? "#00D4FF20" : "transparent",
                                flexShrink: 0,
                                marginTop: 1,
                                display: "flex",
                                alignItems: "center",
                                justifyContent: "center",
                                transition: "all 0.15s",
                            }}>
                                {checklist[i] &&
                                    <div style={{width: 6, height: 6, background: "#00D4FF", borderRadius: 1}}/>}
                            </div>
                            <div style={{fontSize: 10, color: checklist[i] ? "#00D4FF" : "#64748B", lineHeight: 1.4}}>
                                {item.task}
                            </div>
                        </div>
                    ))}
                </div>

                {/* Main Content */}
                <div style={{flex: 1, display: "flex", flexDirection: "column", overflow: "hidden"}}>
                    {/* Phase Header */}
                    <div style={{
                        padding: "24px 32px 20px",
                        borderBottom: "1px solid #1E1E2E",
                        background: `radial-gradient(ellipse at top left, ${phase.color}08, transparent 60%)`,
                    }}>
                        <div style={{display: "flex", alignItems: "center", gap: 10, marginBottom: 6}}>
                            <span style={{fontSize: 24}}>{phase.icon}</span>
                            <div>
                                <span style={{fontSize: 20, fontWeight: 700, color: phase.color}}>{phase.title}</span>
                                <span style={{fontSize: 14, color: "#64748B", marginLeft: 12}}>{phase.subtitle}</span>
                            </div>
                            <span style={{
                                marginLeft: "auto",
                                fontSize: 11,
                                padding: "4px 10px",
                                border: `1px solid ${phase.color}40`,
                                borderRadius: 20,
                                color: phase.color,
                                background: `${phase.color}10`,
                            }}>{phase.duration}</span>
                        </div>
                        {/* Topic tabs */}
                        <div style={{display: "flex", gap: 8, marginTop: 16, flexWrap: "wrap"}}>
                            {phase.topics.map((t, i) => (
                                <button key={i} onClick={() => setActiveTopic(i)} style={{
                                    padding: "6px 14px",
                                    borderRadius: 6,
                                    border: activeTopic === i ? `1px solid ${phase.color}` : "1px solid #1E1E2E",
                                    background: activeTopic === i ? `${phase.color}15` : "#0F0F1A",
                                    color: activeTopic === i ? phase.color : "#64748B",
                                    fontSize: 12,
                                    cursor: "pointer",
                                    display: "flex",
                                    alignItems: "center",
                                    gap: 6,
                                    fontFamily: "inherit",
                                    transition: "all 0.15s",
                                }}>
                    <span style={{
                        fontSize: 9,
                        padding: "2px 6px",
                        borderRadius: 4,
                        background: t.tag === "核心" ? "#7C3AED30" : t.tag === "进阶" ? "#059669_30" : t.tag === "高级" ? "#D9770630" : "#0066FF30",
                        color: t.tag === "核心" ? "#A78BFA" : t.tag === "进阶" ? "#34D399" : t.tag === "高级" ? "#FBBF24" : "#60A5FA",
                        border: "none",
                    }}>{t.tag}</span>
                                    {t.name}
                                </button>
                            ))}
                        </div>
                    </div>

                    {/* Topic Content */}
                    <div style={{flex: 1, overflow: "auto", padding: "24px 32px"}}>
                        <div style={{marginBottom: 16}}>
                            <div style={{fontSize: 16, fontWeight: 700, color: "#F1F5F9", marginBottom: 6}}>
                                {topic.name}
                            </div>
                            <div style={{fontSize: 13, color: "#64748B", lineHeight: 1.6}}>
                                📌 {topic.desc}
                            </div>
                        </div>

                        {/* Code Block */}
                        <div style={{
                            background: "#050508",
                            border: "1px solid #1E1E2E",
                            borderRadius: 10,
                            overflow: "hidden",
                        }}>
                            <div style={{
                                display: "flex",
                                alignItems: "center",
                                justifyContent: "space-between",
                                padding: "10px 16px",
                                borderBottom: "1px solid #1E1E2E",
                                background: "#0A0A12",
                            }}>
                                <div style={{display: "flex", gap: 6}}>
                                    {["#FF5F57", "#FFBD2E", "#28C840"].map((c, i) => (
                                        <div key={i}
                                             style={{width: 10, height: 10, borderRadius: "50%", background: c}}/>
                                    ))}
                                    <span style={{fontSize: 11, color: "#475569", marginLeft: 8}}>
                    {topic.name}.java
                    </span>
                                </div>
                                <button onClick={handleCopy} style={{
                                    padding: "4px 10px",
                                    background: copied ? "#00D4FF20" : "#1E1E2E",
                                    border: `1px solid ${copied ? "#00D4FF" : "#2D3748"}`,
                                    borderRadius: 4,
                                    color: copied ? "#00D4FF" : "#64748B",
                                    fontSize: 11,
                                    cursor: "pointer",
                                    fontFamily: "inherit",
                                    transition: "all 0.15s",
                                }}>
                                    {copied ? "✓ 已复制" : "复制代码"}
                                </button>
                            </div>
                            <pre style={{
                                margin: 0,
                                padding: "20px",
                                fontSize: 12,
                                lineHeight: 1.7,
                                overflowX: "auto",
                                color: "#CBD5E1",
                                whiteSpace: "pre",
                            }}>
                    <code>{syntaxHighlight(topic.code)}</code>
                    </pre>
                        </div>
                    </div>
                </div>

                {/* Right Panel - Architecture Overview */}
                <div style={{
                    width: 240,
                    borderLeft: "1px solid #1E1E2E",
                    padding: 20,
                    flexShrink: 0,
                    background: "#070710",
                    overflow: "auto",
                }}>
                    <div style={{fontSize: 10, color: "#475569", letterSpacing: "0.1em", marginBottom: 14}}>
                        SYSTEM ARCHITECTURE
                    </div>
                    {[
                        {label: "客户端", items: ["Web / App / H5"], color: "#00D4FF"},
                        {label: "接入层", items: ["Netty WebSocket Server", "JWT 认证 + 心跳检测"], color: "#A78BFA"},
                        {label: "业务层", items: ["消息路由", "好友服务", "会话管理", "消息撤回"], color: "#34D399"},
                        {
                            label: "存储层",
                            items: ["MySQL (消息/好友)", "Redis (在线状态/未读数)", "Redis Pub/Sub (集群)"],
                            color: "#FBBF24"
                        },
                    ].map((layer, i) => (
                        <div key={i} style={{marginBottom: 14}}>
                            <div style={{
                                fontSize: 10,
                                color: layer.color,
                                fontWeight: 600,
                                padding: "4px 8px",
                                background: `${layer.color}12`,
                                borderLeft: `2px solid ${layer.color}`,
                                marginBottom: 6,
                                letterSpacing: "0.05em",
                            }}>
                                {layer.label}
                            </div>
                            {layer.items.map((item, j) => (
                                <div key={j} style={{
                                    fontSize: 11,
                                    color: "#64748B",
                                    padding: "3px 8px",
                                    lineHeight: 1.5,
                                }}>
                                    ▸ {item}
                                </div>
                            ))}
                        </div>
                    ))}

                    <div style={{borderTop: "1px solid #1E1E2E", paddingTop: 14, marginTop: 6}}>
                        <div style={{fontSize: 10, color: "#475569", letterSpacing: "0.1em", marginBottom: 12}}>
                            KEY FEATURES
                        </div>
                        {[
                            ["✅", "添加/删除好友"],
                            ["✅", "实时聊天"],
                            ["✅", "消息已读/未读"],
                            ["✅", "3分钟消息撤回"],
                            ["✅", "红点未读提醒"],
                            ["✅", "一键全部已读"],
                            ["✅", "离线消息补偿"],
                            ["✅", "心跳断线重连"],
                            ["✅", "分布式多节点"],
                        ].map(([icon, feat], i) => (
                            <div key={i}
                                 style={{display: "flex", gap: 8, fontSize: 11, color: "#94A3B8", marginBottom: 6}}>
                                <span>{icon}</span>
                                <span>{feat}</span>
                            </div>
                        ))}
                    </div>

                    <div style={{borderTop: "1px solid #1E1E2E", paddingTop: 14, marginTop: 6}}>
                        <div style={{fontSize: 10, color: "#475569", letterSpacing: "0.1em", marginBottom: 10}}>
                            TECH STACK
                        </div>
                        {[
                            ["后端框架", "Spring Boot"],
                            ["网络框架", "Netty"],
                            ["数据库", "MySQL"],
                            ["缓存", "Redis"],
                            ["认证", "JWT"],
                            ["协议", "WebSocket"],
                        ].map(([k, v], i) => (
                            <div key={i} style={{
                                display: "flex",
                                justifyContent: "space-between",
                                fontSize: 11,
                                marginBottom: 5
                            }}>
                                <span style={{color: "#475569"}}>{k}</span>
                                <span style={{color: "#60A5FA"}}>{v}</span>
                            </div>
                        ))}
                    </div>
                </div>
            </div>
        </div>
    );
}

// Simple syntax-highlight via spans in a pre
function syntaxHighlight(code) {
    const lines = code.split("\n");
    return lines.map((line, li) => {
        const parts = [];
        let rest = line;
        // comments
        const commentIdx = rest.indexOf("//");
        const blockComment = rest.trimStart().startsWith("*") || rest.trimStart().startsWith("/*");
        if (blockComment) {
            return <span key={li} style={{color: "#4B5563"}}>{line + "\n"}</span>;
        }
        if (commentIdx !== -1) {
            const before = rest.slice(0, commentIdx);
            const comment = rest.slice(commentIdx);
            return (
                <span key={li}>
          <span>{colorLine(before)}</span>
          <span style={{color: "#4B5563"}}>{comment}</span>
                    {"\n"}
                    </span>
            );
        }
        return <span key={li}>{colorLine(line)}{"\n"}</span>;
    });
}

function colorLine(text) {
    const keywords = /\b(public|private|class|new|return|void|if|else|true|false|null|final|static|String|Long|Integer|List|Map|boolean|int|throws|import|extends|implements)\b/g;
    const annotations = /@\w+/g;
    const strings = /"[^"]*"/g;

    const parts = [];
    let last = 0;
    const all = [];
    let m;
    const re = /(\"[^\"]*\")|(@\w+)|(\b(public|private|class|new|return|void|if|else|true|false|null|final|static|String|Long|Integer|List|Map|boolean|int|throws|import|extends|implements)\b)/g;
    while ((m = re.exec(text)) !== null) {
        if (m.index > last) parts.push(<span key={last}>{text.slice(last, m.index)}</span>);
        if (m[1]) parts.push(<span key={m.index} style={{color: "#86EFAC"}}>{m[1]}</span>);
        else if (m[2]) parts.push(<span key={m.index} style={{color: "#FCA5A5"}}>{m[2]}</span>);
        else if (m[3]) parts.push(<span key={m.index} style={{color: "#93C5FD"}}>{m[3]}</span>);
        last = m.index + m[0].length;
    }
    if (last < text.length) parts.push(<span key={last}>{text.slice(last)}</span>);
    return parts;
}