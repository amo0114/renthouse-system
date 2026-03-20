package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatMessage;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatSession;
import com.snowvictor.renthousebackend.modules.chat.mapper.ChatMessageMapper;
import com.snowvictor.renthousebackend.modules.chat.mapper.ChatSessionMapper;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HomeStatsService;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HomeStatsVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * H5首页统计服务实现类
 * 优化：使用 Redis 缓存统计结果，避免 N+1 查询
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HomeStatsServiceImpl implements HomeStatsService {

    private final HouseService houseService;
    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final StringRedisTemplate stringRedisTemplate;

    private static final String CACHE_KEY_HOUSE_COUNT = "home:stats:house_count";
    private static final String CACHE_KEY_AVG_RESPONSE = "home:stats:avg_response";
    private static final String CACHE_KEY_HOT_AREAS = "home:stats:hot_areas";
    private static final long CACHE_TTL_HOURS = 1;

    @Override
    public HomeStatsVO getHomeStats() {
        HomeStatsVO vo = new HomeStatsVO();

        // 1. 统计房源数量（已发布的房源）- 使用缓存
        vo.setHouseCount(getCachedHouseCount());
        vo.setHouseCountText(formatHouseCount(vo.getHouseCount()));

        // 2. 好评率 - 由于评价数据为空，暂时保留mock数据
        vo.setGoodRateText("98%");

        // 3. 计算平均响应时间 - 使用缓存
        vo.setAvgResponseText(getCachedAvgResponseTime());

        // 4. 统计热门商圈 - 使用缓存
        vo.setHotAreas(getCachedHotAreas());

        return vo;
    }

    /**
     * 获取缓存的房源数量，不存在则计算并缓存
     */
    private long getCachedHouseCount() {
        try {
            String cached = stringRedisTemplate.opsForValue().get(CACHE_KEY_HOUSE_COUNT);
            if (cached != null) {
                return Long.parseLong(cached);
            }
            long count = houseService.count(Wrappers.<House>lambdaQuery()
                    .eq(House::getStatus, HouseStatusEnum.PUBLISHED));
            stringRedisTemplate.opsForValue().set(CACHE_KEY_HOUSE_COUNT, String.valueOf(count),
                    CACHE_TTL_HOURS, TimeUnit.HOURS);
            return count;
        } catch (Exception e) {
            log.warn("获取房源数量缓存失败，直接查询数据库", e);
            return houseService.count(Wrappers.<House>lambdaQuery()
                    .eq(House::getStatus, HouseStatusEnum.PUBLISHED));
        }
    }

    /**
     * 获取缓存的平均响应时间
     */
    private String getCachedAvgResponseTime() {
        try {
            String cached = stringRedisTemplate.opsForValue().get(CACHE_KEY_AVG_RESPONSE);
            if (cached != null) {
                return cached;
            }
            String avgResponse = calculateAvgResponseTime();
            stringRedisTemplate.opsForValue().set(CACHE_KEY_AVG_RESPONSE, avgResponse,
                    CACHE_TTL_HOURS, TimeUnit.HOURS);
            return avgResponse;
        } catch (Exception e) {
            log.warn("获取平均响应时间缓存失败，直接计算", e);
            return calculateAvgResponseTime();
        }
    }

    /**
     * 获取缓存的热门商圈
     */
    @SuppressWarnings("unchecked")
    private List<HomeStatsVO.HotAreaVO> getCachedHotAreas() {
        try {
            String cached = stringRedisTemplate.opsForValue().get(CACHE_KEY_HOT_AREAS);
            if (cached != null) {
                // 简单解析缓存
                return parseHotAreasFromCache(cached);
            }
            List<HomeStatsVO.HotAreaVO> areas = calculateHotAreas();
            stringRedisTemplate.opsForValue().set(CACHE_KEY_HOT_AREAS, serializeHotAreasToCache(areas),
                    CACHE_TTL_HOURS, TimeUnit.HOURS);
            return areas;
        } catch (Exception e) {
            log.warn("获取热门商圈缓存失败，直接查询数据库", e);
            return calculateHotAreas();
        }
    }

    /**
     * 计算房东平均响应时间（优化版：避免 N+1 查询）
     * 使用单次 JOIN 查询替代循环查询
     */
    private String calculateAvgResponseTime() {
        // 获取最近 7 天的会话和消息数据
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);

        // 一次性查询所有相关会话
        List<ChatSession> sessions = chatSessionMapper.selectList(
                Wrappers.<ChatSession>lambdaQuery()
                        .select(ChatSession::getId, ChatSession::getTenantId, ChatSession::getLandlordId)
                        .ge(ChatSession::getCreateTime, sevenDaysAgo)
        );

        if (sessions.isEmpty()) {
            return "24h";
        }

        // 批量获取所有会话的消息，按会话分组
        Set<Long> sessionIds = sessions.stream().map(ChatSession::getId).collect(Collectors.toSet());
        Map<Long, List<ChatMessage>> messagesBySession = new HashMap<>();

        List<ChatMessage> allMessages = chatMessageMapper.selectList(
                Wrappers.<ChatMessage>lambdaQuery()
                        .in(ChatMessage::getSessionId, sessionIds)
                        .orderByAsc(ChatMessage::getCreateTime)
        );

        for (ChatMessage msg : allMessages) {
            messagesBySession.computeIfAbsent(msg.getSessionId(), k -> new ArrayList<>()).add(msg);
        }

        // 构建会话ID到会话的映射
        Map<Long, ChatSession> sessionMap = sessions.stream()
                .collect(Collectors.toMap(ChatSession::getId, s -> s));

        List<Long> responseMinutes = new ArrayList<>();

        for (Map.Entry<Long, List<ChatMessage>> entry : messagesBySession.entrySet()) {
            Long sessionId = entry.getKey();
            List<ChatMessage> messages = entry.getValue();
            ChatSession session = sessionMap.get(sessionId);
            if (session == null || messages.size() < 2) {
                continue;
            }

            Long tenantId = session.getTenantId();
            Long landlordId = session.getLandlordId();

            LocalDateTime lastTenantMsgTime = null;
            for (ChatMessage msg : messages) {
                if (msg.getFromUserId().equals(tenantId)) {
                    lastTenantMsgTime = msg.getCreateTime();
                } else if (msg.getFromUserId().equals(landlordId) && lastTenantMsgTime != null) {
                    long minutes = Duration.between(lastTenantMsgTime, msg.getCreateTime()).toMinutes();
                    if (minutes >= 0) {
                        responseMinutes.add(minutes);
                    }
                    lastTenantMsgTime = null;
                }
            }
        }

        if (responseMinutes.isEmpty()) {
            return "24h";
        }

        double avgMinutes = responseMinutes.stream()
                .mapToLong(Long::longValue)
                .average()
                .orElse(0);

        return formatResponseTime(avgMinutes);
    }

    /**
     * 统计热门商圈（按房源区域分布）
     */
    private List<HomeStatsVO.HotAreaVO> calculateHotAreas() {
        List<House> houses = houseService.list(Wrappers.<House>lambdaQuery()
                .select(House::getDistrict)
                .eq(House::getStatus, HouseStatusEnum.PUBLISHED)
                .isNotNull(House::getDistrict));

        Map<String, Long> districtCount = houses.stream()
                .filter(h -> h.getDistrict() != null && !h.getDistrict().isEmpty())
                .collect(Collectors.groupingBy(House::getDistrict, Collectors.counting()));

        return districtCount.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(6)
                .map(entry -> {
                    HomeStatsVO.HotAreaVO area = new HomeStatsVO.HotAreaVO();
                    area.setName(entry.getKey());
                    area.setCount(entry.getValue().intValue());
                    return area;
                })
                .collect(Collectors.toList());
    }

    /**
     * 格式化房源数量显示
     */
    private String formatHouseCount(long count) {
        if (count >= 10000) {
            return (count / 10000) + "万+";
        } else if (count >= 1000) {
            return (count / 1000) + "k+";
        } else {
            return count + "+";
        }
    }

    /**
     * 格式化响应时间显示
     */
    private String formatResponseTime(double minutes) {
        if (minutes < 60) {
            return Math.max(1, (long) minutes) + "分钟";
        } else if (minutes < 24 * 60) {
            return (long) (minutes / 60) + "小时";
        } else {
            return (long) (minutes / (24 * 60)) + "天";
        }
    }

    /**
     * 解析缓存中的热门商圈数据
     */
    private List<HomeStatsVO.HotAreaVO> parseHotAreasFromCache(String cached) {
        if (cached == null || cached.isEmpty()) {
            return Collections.emptyList();
        }
        List<HomeStatsVO.HotAreaVO> result = new ArrayList<>();
        String[] items = cached.split("\\|");
        for (String item : items) {
            String[] parts = item.split(":");
            if (parts.length == 2) {
                HomeStatsVO.HotAreaVO area = new HomeStatsVO.HotAreaVO();
                area.setName(parts[0]);
                area.setCount(Integer.parseInt(parts[1]));
                result.add(area);
            }
        }
        return result;
    }

    /**
     * 序列化热门商圈数据到缓存
     */
    private String serializeHotAreasToCache(List<HomeStatsVO.HotAreaVO> areas) {
        return areas.stream()
                .map(a -> a.getName() + ":" + a.getCount())
                .collect(Collectors.joining("|"));
    }
}
