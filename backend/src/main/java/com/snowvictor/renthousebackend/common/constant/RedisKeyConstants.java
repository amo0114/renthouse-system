package com.snowvictor.renthousebackend.common.constant;

/**
 * <p>
 * Redis Key 常量
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public class RedisKeyConstants {

    /**
     * 基础前缀
     */
    public static final String PREFIX = "rent:";

    // ================== 登录/安全相关 ==================

    /**
     * 登录失败次数 Key
     * 完整格式: rent:login:fail:{username}
     * 类型: String (Integer)
     * 过期时间: 推荐 5-15 分钟
     */
    public static final String LOGIN_FAIL_COUNT = PREFIX + "login:fail:";

    /**
     * 登录失败锁定 Key
     * 完整格式: rent:login:lock:{username}
     * 类型: String
     * 过期时间: 推荐 15-30 分钟
     */
    public static final String LOGIN_LOCK = PREFIX + "login:lock:";

    /**
     * 用户Session/Token Key
     * 完整格式: rent:user:session:{token} 或 {userId}
     * 类型: String (JSON/Token Value)
     */
    public static final String USER_SESSION = PREFIX + "user:session:";

    // ================== 房源模块相关 ==================

    /**
     * 房源详情缓存
     * 完整格式: rent:house:detail:{houseId}
     * 类型: String (JSON序列化的House对象)
     * 建议: 设置合理TTL (如30分钟-1小时)，避免数据不一致。更新/删除房源时需主动删除缓存。
     */
    public static final String HOUSE_DETAIL = PREFIX + "house:detail:";

    /**
     * 房源分页列表缓存
     * 完整格式: rent:house:page:user:{pageNo}:{pageSize}:{queryHash}
     * 类型: String (JSON序列化的IPage对象)
     */
    public static final String HOUSE_PAGE_LIST = PREFIX + "house:page:user:";

    /**
     * 房源浏览量 (高频写)
     * 完整格式: rent:house:view:{houseId}
     * 类型: String (Integer Increment)
     * 建议: 配合定时任务异步同步至数据库，避免频繁DB I/O。
     */
    public static final String HOUSE_VIEW_COUNT = PREFIX + "house:view:";

    /**
     * 房源收藏数 (高频写)
     * 完整格式: rent:house:collect_cnt:{houseId}
     * 类型: String (Integer Increment)
     */
    public static final String HOUSE_COLLECT_COUNT = PREFIX + "house:collect_cnt:";

    /**
     * 房源浏览去重 (防刷)
     * 格式: rent:house:view_limit:{houseId}:{visitorId}
     * visitorId: 登录用户为 userId，匿名用户为 IP+UA Hash
     * 过期时间: 24小时
     */
    public static final String HOUSE_VIEW_LIMIT = PREFIX + "house:view_limit:";

    /**
     * 房源浏览量增量计数
     * 格式: rent:house:view_delta:{houseId}
     */
    public static final String HOUSE_VIEW_DELTA = PREFIX + "house:view_delta:";

    /**
     * 房源浏览量同步处理中标记
     * 格式: rent:house:view_processing:{houseId}
     * 值: {timestamp}:{delta}
     * 用于处理中的增量确认与超时重试，语义为“宁可重复不可丢失”
     */
    public static final String HOUSE_VIEW_PROCESSING = PREFIX + "house:view_processing:";

    /**
     * 有变动的房源ID集合 (用于同步)
     * 类型: Set
     */
    public static final String HOUSE_SYNC_SET = PREFIX + "house:sync_set";

    // ================== 用户交互相关 ==================

    /**
     * 用户浏览历史
     * 完整格式: rent:user:history:{userId}
     * 类型: ZSet (Member: houseId, Score: Timestamp)
     * 建议: 限制长度 (如最近50条)，定期修剪(ZREMRANGEBYRANK)避免BigKey。
     */
    public static final String USER_BROWSING_HISTORY = PREFIX + "user:history:";

    /**
     * 用户收藏列表
     * 完整格式: rent:user:collect:{userId}
     * 类型: Set (Member: houseId)
     * 建议: 若用户收藏量极大，需考虑分片，但一般房产场景下单个用户收藏量有限，Set即可。
     */
    public static final String USER_COLLECT_LIST = PREFIX + "user:collect:";

    // ================== 系统基础相关 ==================

    /**
     * 数据字典缓存
     * 完整格式: rent:sys:dict:{dictCode}
     * 类型: String (JSON List<DictItem>) 或 Hash
     * 建议: 字典数据变动少，TTL可设置较长，后台修改字典时主动更新。
     */
    public static final String SYS_DICT_DATA = PREFIX + "sys:dict:";

    /**
     * 首页/热门房源缓存
     * 完整格式: rent:house:hot
     * 类型: String (JSON List)
     * 建议: 存储ID列表或简要信息，避免存储过大JSON。
     */
    public static final String HOUSE_HOT_LIST = PREFIX + "house:hot";
    public static final String HOUSE_LIST_FIRST_PAGE = PREFIX + "house:list:first";


    /**
     * 地图行政区查询缓存
     * 完整格式: rent:map:district:{queryHash}
     */
    public static final String MAP_DISTRICT_TREE = PREFIX + "map:district:";

    /**
     * 地图输入提示缓存
     * 完整格式: rent:map:tips:{queryHash}
     */
    public static final String MAP_TIPS = PREFIX + "map:tips:";

    // ================== AI 模块相关 ==================

    /**
     * AI 对话记忆（热数据，Redis List）
     * 完整格式: rent:ai:chat:memory:{userId}:{conversationId}
     * 类型: List (每条为 JSON 序列化的 Message)
     * 过期时间: 推荐 3-7 天（活跃会话每次交互刷新 TTL）
     * 建议: 限制长度（LTRIM 保留最近 N 条），避免 BigKey。
     */
    public static final String AI_CHAT_MEMORY = PREFIX + "ai:chat:memory:";

    /**
     * AI 对话长期摘要（由 RollingSummarizer 异步压缩生成）
     * 完整格式: rent:ai:chat:summary:{userId}:{conversationId}
     * 类型: String
     * 过期时间: 与 AI_CHAT_MEMORY 对齐（7d），随会话活跃刷新
     */
    public static final String AI_CHAT_SUMMARY = PREFIX + "ai:chat:summary:";

    /**
     * AI 压缩执行互斥锁（防止重复触发）
     * 完整格式: rent:ai:chat:summary:lock:{userId}:{conversationId}
     * 类型: String
     * 过期时间: 30s，压缩完成主动释放
     */
    public static final String AI_CHAT_SUMMARY_LOCK = PREFIX + "ai:chat:summary:lock:";

    /**
     * AI 会话标题生成互斥锁
     * 完整格式: rent:ai:chat:title:lock:{userId}:{sessionId}
     * 类型: String
     * 过期时间: 30s
     */
    public static final String AI_CHAT_TITLE_LOCK = PREFIX + "ai:chat:title:lock:";

    /**
     * AI 写操作二次确认 token
     * 完整格式: rent:ai:confirm:{userId}:{token}
     * 类型: String (JSON)
     * 过期时间: 5 分钟，消费后立即删除
     */
    public static final String AI_CONFIRM_TOKEN = PREFIX + "ai:confirm:";

    /**
     * AI 会话元信息（可选：标题、agentType、最近活跃时间等）
     * 完整格式: rent:ai:chat:session:{userId}:{conversationId}
     * 类型: String/Hash
     * 过期时间: 可与 memory 一致或更长（如 30 天）
     */
    public static final String AI_CHAT_SESSION = PREFIX + "ai:chat:session:";

    /**
     * AI 会话索引（按用户维度）
     * 完整格式: rent:ai:chat:sessions:{userId}
     * 类型: ZSet (member=sessionId, score=lastActiveAtEpochMs)
     */
    public static final String AI_CHAT_SESSION_INDEX = PREFIX + "ai:chat:sessions:";
}
