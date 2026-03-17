# 开发笔记

## 1. Redis 序列化原则：用啥存就用啥取

| Template | Key 序列化 | Value 序列化 | 适用场景 |
|---|---|---|---|
| `StringRedisTemplate` | String | String | 验证码、简单字符串 |
| `RedisTemplate<String, Object>` | String | JSON (Jackson) | Java 对象（如 LoginUser） |

**核心规则：存和取必须用同一个 Template。**

反例：用 `StringRedisTemplate` 存 `"123456"`，用 `RedisTemplate` 取 → Jackson 把它解析成 `Long` 类型 → `(String) correctCode` 强转报 `ClassCastException`。

---

## 2. 类型转换：尽量用 String.valueOf() 而不是 (String) 强转

```java
// ❌ 危险：如果 obj 实际类型不是 String，直接 ClassCastException
String s = (String) obj;

// ✅ 安全：调用对象的 .toString()，任何类型都能转
String s = String.valueOf(obj);

// ✅ 更好：如果你能保证 obj 是 String（比如从 StringRedisTemplate 取出）
String s = stringRedisTemplate.opsForValue().get(key); // 直接就是 String，不用转
```

**原则：** 不确定运行时类型时，用 `String.valueOf()` 而不是强转。

---

## 3. 跨表排序的两种方案

**场景：** 主表没有排序字段，排序字段在另一张统计表里（如 `article` 按 `article_stat.hot_score` 排序）。

### 方案 A：多表联查（JOIN）
```sql
SELECT a.*, s.hot_score
FROM article a
LEFT JOIN article_stat s ON a.id = s.article_id
ORDER BY s.hot_score DESC
LIMIT 20
```
- 优点：数据实时准确
- 缺点：查询涉及多表，随数据量增大性能下降

### 方案 B：冗余字段（推荐用于博客）
```sql
ALTER TABLE article ADD COLUMN score DECIMAL(10,2) DEFAULT 0;
```
```sql
-- 定时任务：只同步实际发生变化的行
UPDATE article a
JOIN article_stat s ON a.id = s.article_id
SET a.score = s.hot_score
WHERE a.score != s.hot_score AND a.deleted = 0
```
- 优点：单表查询，性能最优；`WHERE a.score != s.hot_score` 只更新变化的行
- 缺点：热度有定时任务的延迟（5~10分钟），数据有轻微冗余

**表数量更多时（5+ 表 / 复杂搜索）** → 上 Elasticsearch，把多表数据打成宽索引，彻底解决跨表排序问题。

---

## 4. 双游标设计（无限滚动分页）

传统分页（`LIMIT offset, size`）在数据量大时性能差（需扫描前 N 行）。游标分页直接从上次结束的位置继续，性能稳定。

### 单游标（按 ID 降序）
```sql
WHERE id < #{cursorId}
ORDER BY id DESC
LIMIT #{size}
```
适用于按时间倒序展示，简单稳定。

### 双游标（按热度 + ID）
热度会相同，仅靠 `hotScore < cursorScore` 会丢数据。需要第二个游标 `cursorId` 来打破平局：

```sql
WHERE (hot_score < #{cursorScore})
   OR (hot_score = #{cursorScore} AND id < #{cursorId})
ORDER BY hot_score DESC, id DESC
LIMIT #{size}
```

**前端无限滚动实现：**
- 后端每次返回数据 + 最后一条的 `(hotScore, id)` 作为下次请求的游标
- 前端滚动到底时，带上游标请求下一批
- 返回空列表时，前端显示"没有更多了"

```json
// 响应体格式
{
  "list": [...],
  "nextCursorScore": 95.5,
  "nextCursorId": 1023,
  "hasMore": true
}
```

---

## 5. SQL 多表连接（JOIN）

### LEFT JOIN vs WHERE 连接

```sql
-- ❌ 老写法（WHERE 连接，SQL-89，只能做内连接）
SELECT * FROM article a, article_stat s
WHERE a.id = s.article_id   -- 连接条件和过滤条件混在一起，可读性差

-- ✅ 现代写法（JOIN ON，SQL-92，推荐）
SELECT * FROM article a
LEFT JOIN article_stat s ON a.id = s.article_id
WHERE a.status = 1          -- 过滤条件单独放 WHERE，清晰
```

**最关键的区别：**

| | WHERE 连接 | LEFT JOIN |
|---|---|---|
| 本质 | 只能内连接（两边都有才出现） | 外连接（左表全保留，右边没匹配补 NULL） |
| 场景 | 两表数据都完整时 | 有可能右表缺行时（如新文章没有 stat） |

```
左表（主表）每行都保留：
article:  [1, 2, 3, 4]
stat:     [1, 2,    4]   ← 文章3 还没有统计数据

LEFT JOIN 结果：
1  → stat正常
2  → stat正常
3  → stat全是 NULL   ← 文章不会丢失！
4  → stat正常

WHERE 结果：
1, 2, 4              ← 文章3 直接消失了！
```

> **规则：FROM 后面（LEFT JOIN 的左边）是主表，每一行都会保留。**

---

### 两表连接

```sql
-- 文章 + 统计（最常见）
SELECT a.id, a.title, s.view_count, s.hot_score
FROM article a
LEFT JOIN article_stat s ON a.id = s.article_id
WHERE a.deleted = 0
ORDER BY s.hot_score DESC
LIMIT 10;
```

---

### 三表连接（继续往后 LEFT JOIN）

```sql
-- 文章 + 统计 + 作者
SELECT
    a.id, a.title, a.summary,
    s.view_count, s.hot_score,
    u.username AS author_name,
    u.avatar   AS author_avatar
FROM article a
LEFT JOIN article_stat s ON a.id      = s.article_id
LEFT JOIN user         u ON a.author_id = u.id
WHERE a.deleted = 0
  AND a.status = 1
ORDER BY s.hot_score DESC
LIMIT 10;
```

四表就继续往后加 `LEFT JOIN xxx ON ...`，结构完全一样。

---

### 实际项目例子

```sql
-- 电商：商品 + 销量 + 库存
SELECT p.name, o.sales, k.stock
FROM product p
LEFT JOIN order_stat  o ON p.id = o.product_id
LEFT JOIN product_sku k ON p.id = k.product_id
WHERE k.stock > 0
ORDER BY o.sales DESC;

-- 博客：文章 + 分类名称（多对一）
SELECT a.title, c.name AS category_name
FROM article a
LEFT JOIN category c ON a.category_id = c.id
WHERE a.status = 1;

-- 社交：用户 + 粉丝数 + 发帖数
SELECT u.username, us.follower_count, us.article_count
FROM user u
LEFT JOIN user_stat us ON u.id = us.user_id
ORDER BY us.follower_count DESC;
```

---

### 性能原则

- JOIN 越多，查询越慢（每多一张表，MySQL 需要额外的匹配操作）
- 两三张表 JOIN：完全没问题
- 五张以上 / 数据量大：考虑**冗余字段**（方案B）或 **Elasticsearch 宽索引**



总结一句话：SecurityContextHolder 是请求级别的"临时储物柜"，每个请求开始都是空的，由 JwtAuthenticationFilter 在每次请求里主动填入，请求结束自动清空。这就是 JWT "无状态"的含义——服务器不存 Session，靠每次请求带 token 来重建认证信息。


文章详情接口永远是完整自包含的。





你的这段描述 **已经非常接近工程文档级别了**，整体是正确的。我帮你做一点**技术表述上的微调**，让它更严谨、也更像后端设计文档里的写法。

因为在 **Redis** 的语义里，ZSET 的元素严格来说叫 **member**，而不是泛化的“元素”，但你的表达其实问题不大。

下面是一个**更标准的版本**：

---

## ZSET 数据结构说明

在 **Redis** 中，**ZSET（Sorted Set）** 是一种 **有序集合数据结构**。

每个 **key** 对应一个 **有序集合**，集合中的每个成员（member）都会关联一个 **score（分数）**，Redis 会根据 score 自动维护集合的有序性。

通常结构可以表示为：

```
key -> {
    member1 : score1
    member2 : score2
    member3 : score3
    ...
    memberN : scoreN
}
```

在实际业务中，**member 通常存储对象的 ID（如 articleId、commentId、imageId 等）**。
这样当我们获取 **Top N 的 member** 后，可以直接根据这些 ID 去数据库查询完整的数据记录。

例如：

```
key = hot:articles

{
    article101 : 120
    article205 : 98
    article333 : 76
}
```

查询热门文章：

```
ZREVRANGE hot:articles 0 9
```

得到：

```
article101
article205
article333
...
```

随后使用这些 **articleId** 去数据库查询文章详情。

---

## ZSET 特点

1️⃣ **member 唯一**

同一个 ZSET 中，member 不能重复。
如果插入相同 member，只会 **更新 score**。

```
ZADD key 100 member1
ZADD key 120 member1
```

最终：

```
member1 : 120
```

---

2️⃣ **score 用于排序**

score 为 **double 类型**，决定元素的排序位置。

例如：

```
score = 点赞数 * 2 + 评论数 * 3
```

---

3️⃣ **自动按 score 排序**

Redis 会自动维护排序：

* 默认：**score 从小到大**
* 常用：**从大到小获取 TopN**

```
ZREVRANGE key 0 9
```

---

## 典型应用场景

ZSET 常用于实现：

* 热门文章排行榜
* 评论热度排序
* 用户积分榜
* 延迟任务队列

---

### 一个小补充（工程上很关键）

你写的这一句其实是 **非常正确的工程思路**：

> member 常常选用 xxxId 类型

原因是：

Redis 只负责 **排序和筛选 TopN**
数据库负责 **完整数据存储**

典型流程：

```
Redis(ZSET)
      ↓
拿到 TopN 的 id
      ↓
MySQL 批量查询详情
```

这就是 **缓存 + 数据库分层设计**。

---

如果你愿意，我可以再给你补充一个 **ZSET 在评论区热门排序里的完整工业级流程（Redis + MySQL + 时间衰减）**，其实就是你现在做的那一套，但我可以把它整理成 **面试能直接说的架构版本**。




原来：
  post:stats:{id}  → 既展示又同步（全量覆盖）
  post:dirty       → 脏数据桶

现在：
  post:stats:{id}  → 只展示（可以被LRU淘汰，无所谓）
  post:delta:{id}  → 只同步（增量，同步完主动删）
  post:dirty       → 脏数据桶（索引，加速扫描）


RedisKeyConstant 和 type的工具函数


定时任务同步：
两把锁【任务锁+行级锁】
桶隔离 
做增量 而不是赋值 



Spring Event 解决的是"一个动作触发多个后续操作"的扩展性问题。

com.yang.code
  ├── event
  │    ├── ArticleLikedEvent.java       ← 事件类（就是一个普通对象，携带数据）
  │    ├── UserFollowedEvent.java
  │    └── ArticlePublishedEvent.java
  │
  ├── listener
  │    ├── ArticleLikeEventListener.java  ← 监听类
  │    ├── UserFollowEventListener.java
  │    └── NotificationEventListener.java ← 统一处理消息通知
  // 默认：同步执行，和发布方在同一个线程，同一个事务


  // 2. 发布方（在业务代码里发布事件）
@Service
public class ArticleLikeServiceImpl {
    @Resource
    private ApplicationEventPublisher eventPublisher;  // Spring 提供，直接注入

    public boolean toggleLike(...) {
        // DB 操作...
        // 发布事件，不关心谁处理
        eventPublisher.publishEvent(new ArticleLikedEvent(articleId, authorId, currentUserId, delta));
        return action == 1;
    }
}




        // 用 setIfAbsent 代替 set：只有 Key 不存在时才写入
        // 防止多个线程同时回填时重复写，但不阻塞
        if (!StringUtils.hasText(searchText)) {
            redisTemplate.opsForValue().setIfAbsent(redisKey, result, 5, TimeUnit.MINUTES);
        }

        



          // 对list 和 map  进行 foreach遍历

          1. redis中 pipeline的使用

          2.stream()的使用 包括 map、distinct、filter、sorted、limit、skip、reduce、collect和 list--->map!!

          3.sql多表联查练习


          4. redis使用pipeline的用法 


          5.N+1 查询问题


          6.     //todo 学习
    public Map<Long, String> getCategoryNamesByIds2(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Collections.emptyMap();
        }

        // 1. 去重并保持顺序
        List<Long> ids = categoryIds.stream().distinct().toList();

        // 2. 组织 Redis key 列表
        List<String> redisKeys = ids.stream().map(RedisKeyConstants::categoryInfo).toList();
        List<String> emptyKeys = ids.stream().map(id -> RedisKeyConstants.categoryInfo(id) + ":null:").toList();

        // 3. 极速批量获取缓存与空值标记 (使用原生的 MGET，性能碾压 Pipeline 读)
        List<Object> cachedList = redisTemplate.opsForValue().multiGet(redisKeys);
        List<Object> emptyFlagList = redisTemplate.opsForValue().multiGet(emptyKeys);

        Map<Long, String> result = new LinkedHashMap<>(); // 保持输入顺序
        List<Long> needLoadFromDb = new ArrayList<>();

        // 4. 游刃有余地处理命中与未命中
        for (int i = 0; i < ids.size(); i++) {
            Long id = ids.get(i);
            Object cached = (cachedList != null && i < cachedList.size()) ? cachedList.get(i) : null;
            Object emptyFlag = (emptyFlagList != null && i < emptyFlagList.size()) ? emptyFlagList.get(i) : null;

            if (cached instanceof Category c) {
                result.put(id, c.getName());
            } else if (emptyFlag != null) {
                // 命中防穿透的空标记，直接跳过，既不查库也不报错
                result.put(id, null);
            } else {
                // 真正需要去 MySQL 捞取的数据
                needLoadFromDb.add(id);
            }
        }

        // 5. 如果全从 Redis 拿到了，直接优雅返回
        if (needLoadFromDb.isEmpty()) {
            return result;
        }

        // 6. 只有一次数据库网络 IO：批量 IN 查询
        List<Category> dbList = categoryMapper.selectBatchIds(needLoadFromDb);
        Map<Long, Category> dbMap = dbList != null ?
                dbList.stream().collect(Collectors.toMap(Category::getId, Function.identity())) :
                new HashMap<>();

        // 7. 只有一次 Redis 写入网络 IO：用 Pipeline 批量回写缓存与空标记
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public Object execute(@NonNull RedisOperations operations) throws DataAccessException {
                for (Long id : needLoadFromDb) {
                    Category cat = dbMap.get(id);
                    if (cat == null) {
                        // 数据库里真没有：打上空标记，短 TTL 防穿透
                        operations.opsForValue().set(RedisKeyConstants.categoryInfo(id) + ":null:", "1", 1, TimeUnit.MINUTES);
                        result.put(id, null);
                    } else {
                        // 数据库里有：正常写入缓存，长 TTL
                        operations.opsForValue().set(RedisKeyConstants.categoryInfo(id), cat, 7, TimeUnit.DAYS);
                        result.put(id, cat.getName());
                    }
                }
                return null;
            }
        });
        return result;
    }
    


    multiGet 和  pipeline对比：

    1. 都是批量操作
    2. pipeline 是一次网络IO，multiGet 是多次网络IO
    3. pipeline 可以执行任意命令，multiGet 只能执行get命令
    4. pipeline 返回的是一个list，multiGet 返回的是一个list
    5. 批量get的时候 multiGet 比 pipeline 快
    6. pipeline适合的场景是： 或者在一次的IO中，要执行多种命令的场景
        1. 批量写入
        2. 批量删除
        3. 批量过期
        4. 批量更新


    Function.identity() 确实最常搭配 Stream 的聚合操作使用，尤其是在 Collectors.toMap() 中。

它是什么？
简单来说，Function.identity() 就是一个返回输入参数本身的函数。它等价于 Lambda 表达式 x -> x。

它用在哪里？
当你使用 Stream 把一个 List 转换成 Map，并且你希望 Map 的 Value 就是 List 中的对象本身 时，就可以用到它。

举个例子：
假设你批量查询出了一批 ArticleStat（文章统计信息）对象列表 List<ArticleStat> statList。你想把它转成 Map<文章ID, 文章统计对象> 以便后续通过 O(1) 的时间复杂度去匹配。
// 使用 Lambda 表达式的写法：
Map<Long, ArticleStat> statMap = statList.stream()
    .collect(Collectors.toMap(ArticleStat::getArticleId, stat -> stat));

// 使用 Function.identity() 的优雅写法（效果完全等同于上面）：
Map<Long, ArticleStat> statMap = statList.stream()
    .collect(Collectors.toMap(ArticleStat::getArticleId, Function.identity()));



    Gemini 说
你的直觉非常敏锐，这两个问题都问到了最核心的点子上！针对批量处理和 Java 8 的 Optional，我们来逐一拆解，还原它们真实的运行机制。

一、关于 multiGet 的返回值：你的猜测完全正确！
当你传入 100 个 key 给 redisTemplate.opsForValue().multiGet(redisKeys) 时，它一定会返回一个长度严格为 100 的 List。

Redis 的 MGET 命令（也就是 multiGet 的底层实现）有一个极其重要且好用的特性：输入与输出的索引（位置）绝对一一对应。

如果第 1 个 key 命中了，List 的第 0 个元素就是那个对象。

如果第 2 个 key 没有命中（或者过期了），List 的第 1 个元素就是 null。

所以返回的 cachedList 的确就是你说的这种形态：[命中对象, 命中对象, null, null, 命中对象, ...]


使用 Pipeline（流水线）去批量 GET 的时候，它的返回值规律和 multiGet 是完全一样的：绝对保证顺序对应，没有命中也会有占位符！

这就好比你在流水线上放了 100 个空盒子（发送了 100 条 Redis 命令），Redis 处理完后，会把这 100 个盒子按原顺序依次退给你。盒子里要么装着查到的数据，要么就是空的。

multiGet 一般用来 就是 String-Value这种数据结构的情况是吗？？
MGET 严格限定只能用于获取 String 类型的值（包括普通的字符串、数字字符串，以及序列化后的 JSON 字符串）。

如果你尝试用 multiGet 去查一个 Hash、List 或者 Set 类型的 key，Redis 底层会毫不客气地直接抛出类型错误（WRONGTYPE Operation against a key holding the wrong kind of value）。场景 1：批量查 N 个独立的 String/JSON 对象（比如你之前的 Category 分类信息）。

最优解：redisTemplate.opsForValue().multiGet(keys)

优势：一行代码搞定，原生命令支持，性能拉满。

场景 2：查 1 个 Hash 里面的 N 个指定字段（比如只查某一篇文章的浏览量和点赞量，不查其他）。

最优解：redisTemplate.opsForHash().multiGet(key, fields) (底层对应 HMGET)

优势：精准提取，不浪费带宽。

场景 3：批量查 N 个 Hash 的全部数据（也就是我们刚才一直在讨论的，批量查 N 篇文章的全部统计数据 ArticleStat）。

最优解：必须使用 Pipeline 流水线 + opsForHash().entries(key)。

原因：Redis 原生没有提供跨多个 key 批量查全量 Hash 的单条命令，只有用 Pipeline 打包发送才能解决网络 I/O 瓶颈。


配合 Spring Boot 默认的 Jackson 序列化配置（或者你在类上加注解 @JsonInclude(JsonInclude.Include.NON_NULL)），如果值为 null，这个字段压根就不会出现在返回给前端的 JSON 里！



JWT Payload 携带 uuid + Redis 存 user:{userId}:{uuid} (我们讨论的最佳实践)
+ 维护一个 额外维护一个"用户→Token列表"的索引
redis.sAdd("user_sessions:" + userId, token);  // Set结构 这里面记录了所有属于这个用户的token
//登出的时候 redis里面的要删  这个也删 

单点登录SSO OATH2


“以业务的原子单位（帖子）为核心边界构建对象模型，让用户（附属动作）成为其中的元素。” 






// 死信队列：
// 不是全局的！
// 每个队列单独配置自己失败了去哪里
// A队列失败 → 去A的死信队列
// B队列失败 → 去B的死信队列
// 或者多个队列共用一个死信队列


死信策略是队列级别配置，不是应用全局自动生效。

你可以有两种落地方式：

每个业务队列绑定自己的死信交换机和死信队列
优点：隔离好，排障清晰
多个业务队列共用一个死信队列
优点：配置简单
缺点：排障时要靠消息头区分来源



既然你只想要个 true 或 false，MyBatis-Plus 提供了一个极其优雅且性能炸裂的方法——exists()。它底层会转换成 SELECT 1 FROM ... LIMIT 1，数据库只要找到哪怕一条匹配的数据，就立刻返回，速度极快！

你可以直接把那个啰嗦的 isCollected2 删掉，用一行代码搞定：

Java
@Override
public boolean isFavorited(Long articleId, Long userId) {
    // 链式调用，底层执行 SELECT 1，性能极其拉满
    return this.lambdaQuery()
               .eq(FavoriteItem::getUserId, userId)
               .eq(FavoriteItem::getArticleId, articleId)
               .exists();
}




// 生成一个针对该用户和该文章的专属防抖 Key
String lockKey = "lock:collect:" + currentUserId + ":" + articleId;

// 尝试获取锁，设置极其短暂的过期时间（比如 3 秒）
// setIfAbsent 底层就是 Redis 的 SETNX
Boolean isFirstClick = redisTemplate.opsForValue().setIfAbsent(lockKey, "1", 3, TimeUnit.SECONDS);

if (Boolean.FALSE.equals(isFirstClick)) {
    // 说明 3 秒内这个用户已经点过收藏了，后续的连点全部当作废操作拦截掉
    log.warn("检测到高频连点，请求被拦截: userId={}, articleId={}", currentUserId, articleId);
    return; // 直接结束，不给 Redis 增加计数值，也不发 MQ！
}

// 锁获取成功，才允许往下走：
// 1. Redis increment +1 
// 2. 发送 MQ (带上你之前设计的 eventId)




