package com.snowvictor.renthousebackend.modules.ai.tools;

import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseDetailRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseSearchRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseDetailResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseSearchResult;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUserCursorQueryDTO;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.ai.model.function.FunctionCallbackWrapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

/**
 * AI Tool 工厂
 * <p>
 * 根据用户角色返回该角色可用的 FunctionCallback 列表，
 * 通过 ChatClient.functions() 动态注入到每次对话请求中。
 * </p>
 *
 * @Author: MoYuan
 * @Date: 2026/2/26
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiToolProvider {

    private final HouseService houseService;

    /** AI 搜索结果最大返回条数 */
    private static final int AI_SEARCH_LIMIT = 5;

    /**
     * Tool 构建结果：包含 FunctionCallback 列表 + 结构化卡片收集器
     */
    public record ToolBundle(List<FunctionCallback> tools, List<Map<String, Object>> houseCards) {}

    /**
     * 根据用户角色返回 Tool 列表 + 结构化结果收集器（用于 v2 流式协议）
     */
    public ToolBundle getToolBundle(UserRoleEnum role, Long userId) {
        List<Map<String, Object>> houseCards = new ArrayList<>();
        List<FunctionCallback> tools = switch (role) {
            case TENANT -> buildTenantTools(userId, houseCards);
            case LANDLORD -> buildLandlordTools(userId, houseCards);
            case ADMIN -> buildAdminTools();
        };
        return new ToolBundle(tools, houseCards);
    }

    /**
     * 根据用户角色返回可用的 Tool 列表（不含收集器，用于非结构化场景）
     */
    public List<FunctionCallback> getTools(UserRoleEnum role, Long userId) {
        return getToolBundle(role, userId).tools();
    }

    // ==================== 租客 Tools ====================

    private List<FunctionCallback> buildTenantTools(Long userId, List<Map<String, Object>> houseCards) {
        return List.of(
                buildSearchHousesTool(houseCards),
                buildGetHouseDetailTool(houseCards)
                // TODO 二期：createAppointment, listMyAppointments, listMyBills, listMyAgreements
        );
    }

    // ==================== 房东 Tools ====================

    private List<FunctionCallback> buildLandlordTools(Long userId, List<Map<String, Object>> houseCards) {
        return List.of(
                buildSearchHousesTool(houseCards),
                buildGetHouseDetailTool(houseCards)
                // TODO 二期：listMyHouses, getHouseStats, listMyAppointments, listMyAgreements, getIncomeOverview
        );
    }

    // ==================== 管理员 Tools ====================

    private List<FunctionCallback> buildAdminTools() {
        // TODO 二期实现
        return Collections.emptyList();
    }

    // ==================== 具体 Tool 构建 ====================

    /**
     * 搜索房源
     */
    private FunctionCallback buildSearchHousesTool(List<Map<String, Object>> houseCards) {
        return FunctionCallbackWrapper.builder((HouseSearchRequest req) -> {
                    try {
                        HouseUserCursorQueryDTO dto = new HouseUserCursorQueryDTO();
                        dto.setCity(req.city());
                        dto.setDistrict(req.district());
                        dto.setMinRent(req.minRent());
                        dto.setMaxRent(req.maxRent());
                        dto.setRoomType(req.roomType());
                        dto.setKeyword(req.keyword());
                        dto.setPageSize(AI_SEARCH_LIMIT);

                        CursorPageResult<HousePageVO> result = houseService.pageForUserCursor(dto);
                        List<HouseSearchResult> list = result.getList().stream()
                                .map(HouseSearchResult::from)
                                .toList();

                        if (list.isEmpty()) {
                            return "未找到符合条件的房源，建议放宽搜索条件（如调高预算或不限制区域）。";
                        }

                        // 收集结构化卡片数据
                        list.forEach(h -> houseCards.add(toHouseCard(
                                h.houseId(), h.title(), h.district(),
                                h.roomType(), h.monthlyRent()
                        )));

                        return list;
                    } catch (Exception e) {
                        log.error("searchHouses tool error", e);
                        return "房源搜索暂时不可用，请稍后再试。";
                    }
                })
                .withName("searchHouses")
                .withDescription("根据城市、区县、租金范围、户型、关键词搜索可租房源。"
                        + "返回最多5条匹配结果，包含房源ID、标题、地址、户型、月租金等信息。"
                        + "租客找房时使用此工具。")
                .withInputType(HouseSearchRequest.class)
                .build();
    }

    /**
     * 获取房源详情
     */
    private FunctionCallback buildGetHouseDetailTool(List<Map<String, Object>> houseCards) {
        return FunctionCallbackWrapper.builder((HouseDetailRequest req) -> {
                    try {
                        if (req.houseId() == null) {
                            return "请提供房源ID。";
                        }
                        HouseDetailVO detail = houseService.getDetail(req.houseId());
                        if (detail == null) {
                            return "未找到该房源，可能已下架或不存在。";
                        }

                        // 收集结构化卡片数据
                        houseCards.add(toHouseCard(
                                detail.getId(), detail.getTitle(), detail.getDistrict(),
                                detail.getRoomTypeStr(), detail.getMonthlyRent()
                        ));

                        return HouseDetailResult.from(detail);
                    } catch (Exception e) {
                        log.error("getHouseDetail tool error, houseId={}", req.houseId(), e);
                        return "获取房源详情失败，请稍后再试。";
                    }
                })
                .withName("getHouseDetail")
                .withDescription("根据房源ID获取房源完整详情，包含地址、户型、租金、押金、付款方式、"
                        + "面积、楼层、朝向、装修、配套设施、房东信息等。"
                        + "用户想了解某套房源的详细信息时使用此工具。")
                .withInputType(HouseDetailRequest.class)
                .build();
    }

    private static Map<String, Object> toHouseCard(Long houseId, String title, String district,
                                                    String roomType, BigDecimal monthlyRent) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("houseId", houseId);
        card.put("title", title != null ? title : "");
        card.put("district", district != null ? district : "");
        card.put("roomType", roomType != null ? roomType : "");
        card.put("monthlyRent", monthlyRent != null ? monthlyRent : BigDecimal.ZERO);
        return card;
    }
}
