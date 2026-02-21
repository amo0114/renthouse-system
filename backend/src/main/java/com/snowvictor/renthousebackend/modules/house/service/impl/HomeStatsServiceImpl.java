package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatMessage;
import com.snowvictor.renthousebackend.modules.chat.entity.ChatSession;
import com.snowvictor.renthousebackend.modules.chat.service.ChatMessageService;
import com.snowvictor.renthousebackend.modules.chat.service.ChatSessionService;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.service.HomeStatsService;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HomeStatsVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * H5首页统计服务实现类
 */
@Service
@RequiredArgsConstructor
public class HomeStatsServiceImpl implements HomeStatsService {

    private final HouseService houseService;
    private final ChatSessionService chatSessionService;
    private final ChatMessageService chatMessageService;

    @Override
    public HomeStatsVO getHomeStats() {
        HomeStatsVO vo = new HomeStatsVO();

        // 1. 统计房源数量（已发布的房源）
        long houseCount = houseService.count(Wrappers.<House>lambdaQuery()
                .eq(House::getStatus, HouseStatusEnum.PUBLISHED));
        vo.setHouseCount(houseCount);
        vo.setHouseCountText(formatHouseCount(houseCount));

        // 2. 好评率 - 由于评价数据为空，暂时保留mock数据
        vo.setGoodRateText("98%");

        // 3. 计算平均响应时间
        vo.setAvgResponseText(calculateAvgResponseTime());

        // 4. 统计热门商圈
        vo.setHotAreas(calculateHotAreas());

        return vo;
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
     * 计算房东平均响应时间
     * 逻辑：统计每个会话中，租客发消息后房东第一次回复的时间差，取平均值
     */
    private String calculateAvgResponseTime() {
        // 获取所有会话
        List<ChatSession> sessions = chatSessionService.list();
        if (sessions.isEmpty()) {
            return "24h";
        }

        List<Long> responseMinutes = new ArrayList<>();

        for (ChatSession session : sessions) {
            Long tenantId = session.getTenantId();
            Long landlordId = session.getLandlordId();

            // 获取该会话的所有消息，按时间排序
            List<ChatMessage> messages = chatMessageService.list(Wrappers.<ChatMessage>lambdaQuery()
                    .eq(ChatMessage::getSessionId, session.getId())
                    .orderByAsc(ChatMessage::getCreateTime));

            if (messages.size() < 2) {
                continue;
            }

            // 找出租客发消息后房东第一次回复的时间差
            LocalDateTime lastTenantMsgTime = null;
            for (ChatMessage msg : messages) {
                if (msg.getFromUserId().equals(tenantId)) {
                    // 租客发的消息
                    lastTenantMsgTime = msg.getCreateTime();
                } else if (msg.getFromUserId().equals(landlordId) && lastTenantMsgTime != null) {
                    // 房东回复的消息，计算时间差
                    long minutes = Duration.between(lastTenantMsgTime, msg.getCreateTime()).toMinutes();
                    if (minutes >= 0) {
                        responseMinutes.add(minutes);
                    }
                    lastTenantMsgTime = null; // 重置，寻找下一次租客消息
                }
            }
        }

        if (responseMinutes.isEmpty()) {
            return "24h";
        }

        // 计算平均响应时间（分钟）
        double avgMinutes = responseMinutes.stream()
                .mapToLong(Long::longValue)
                .average()
                .orElse(0);

        return formatResponseTime(avgMinutes);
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
     * 统计热门商圈（按房源区域分布）
     */
    private List<HomeStatsVO.HotAreaVO> calculateHotAreas() {
        // 获取所有已发布房源的区域分布
        List<House> houses = houseService.list(Wrappers.<House>lambdaQuery()
                .select(House::getDistrict)
                .eq(House::getStatus, HouseStatusEnum.PUBLISHED)
                .isNotNull(House::getDistrict));

        // 按区域分组统计
        Map<String, Long> districtCount = houses.stream()
                .filter(h -> h.getDistrict() != null && !h.getDistrict().isEmpty())
                .collect(Collectors.groupingBy(House::getDistrict, Collectors.counting()));

        // 按数量排序，取前6个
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
}
