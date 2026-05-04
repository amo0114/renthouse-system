package com.snowvictor.renthousebackend.modules.ai.tools;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.modules.ai.stream.SseEventSender;
import com.snowvictor.renthousebackend.modules.ai.tools.request.AppointmentListRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.IncomeOverviewRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseDetailRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseSearchRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.result.AppointmentListResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.IncomeOverviewResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseDetailResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseSearchResult;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.snowvictor.renthousebackend.modules.appointment.vo.AppointmentDetailVO;
import com.snowvictor.renthousebackend.modules.bill.service.IncomeService;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUserCursorQueryDTO;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeOverviewVO;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;

/**
 * AI Tool 工厂
 * <p>
 * 根据用户角色返回该角色可用的 ToolCallback 列表，
 * 通过 ChatClient.toolCallbacks() 动态注入到每次对话请求中。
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
    private final IncomeService incomeService;
    private final AppointmentService appointmentService;

    /** AI 搜索结果最大返回条数 */
    private static final int AI_SEARCH_LIMIT = 5;
    /** AI 预约查询默认分页条数 */
    private static final int AI_APPOINTMENT_PAGE_SIZE = 5;
    /** AI 预约查询最大分页条数 */
    private static final int AI_APPOINTMENT_MAX_PAGE_SIZE = 10;

    /** Tool 名称常量：CAPABILITY_MAP key、toolNamesFor、FunctionToolCallback.builder 三处共用的唯一字符串真源 */
    private static final String TOOL_SEARCH_HOUSES = "searchHouses";
    private static final String TOOL_GET_HOUSE_DETAIL = "getHouseDetail";
    private static final String TOOL_GET_INCOME_OVERVIEW = "getIncomeOverview";
    private static final String TOOL_GET_PLATFORM_INCOME_OVERVIEW = "getPlatformIncomeOverview";
    private static final String TOOL_LIST_MY_APPOINTMENTS = "listMyAppointments";

    /**
     * 用于 Prompt 注入的能力摘要。
     */
    public record PromptCapability(String title, String summary) {}

    /**
     * Tool 名称 → PromptCapability 静态映射，保持提示词能力描述与工具集合一致。
     */
    private static final Map<String, PromptCapability> CAPABILITY_MAP = Map.of(
            TOOL_SEARCH_HOUSES, new PromptCapability("房源搜索",
                    "可根据城市、区县、预算、户型、整租/合租和关键词搜索可租房源，最多返回 5 条结果。"),
            TOOL_GET_HOUSE_DETAIL, new PromptCapability("房源详情",
                    "可在已知房源 ID 时查看房源完整详情，包括租金、押金、付款方式、面积、朝向和配套信息。"),
            TOOL_GET_INCOME_OVERVIEW, new PromptCapability("收入概览",
                    "可查询当前房东的累计收入、本月收入、待收款和今日收入等经营指标。"),
            TOOL_GET_PLATFORM_INCOME_OVERVIEW, new PromptCapability("平台收入概览",
                    "可查询平台整体的累计收入、本月收入、待收款和今日收入等关键运营指标。"),
            TOOL_LIST_MY_APPOINTMENTS, new PromptCapability("预约记录查询",
                    "可查询当前角色下的预约记录，支持按状态过滤并分页查看。")
    );

    /** 同步入口：chat() 调用，无 SSE 通道 */
    public List<ToolCallback> getTools(UserRoleEnum role, Long userId) {
        return getTools(role, userId, SseEventSender.NOOP);
    }

    /** SSE 入口：chatStreamV2() 调用 */
    public List<ToolCallback> getTools(UserRoleEnum role, Long userId, SseEventSender sender) {
        return switch (role) {
            case TENANT   -> List.of(buildSearchHousesTool(sender),
                                     buildGetHouseDetailTool(sender),
                                     buildListMyAppointmentsTool(userId, role));
            case LANDLORD -> List.of(buildSearchHousesTool(sender),
                                     buildGetHouseDetailTool(sender),
                                     buildGetIncomeOverviewTool(userId),
                                     buildListMyAppointmentsTool(userId, role));
            case ADMIN    -> List.of(buildGetPlatformIncomeOverviewTool());
        };
    }

    /**
     * 角色 → 该角色可见的工具名称列表。
     * <p>
     * 该 switch 必须与 {@link #getTools(UserRoleEnum, Long, SseEventSender)} 的 switch 保持同步。
     * 当前为可读性优先，未抽统一派发表；任何工具增减必须同时改动这两个 switch。
     * </p>
     */
    private List<String> toolNamesFor(UserRoleEnum role) {
        return switch (role) {
            case TENANT   -> List.of(TOOL_SEARCH_HOUSES, TOOL_GET_HOUSE_DETAIL, TOOL_LIST_MY_APPOINTMENTS);
            case LANDLORD -> List.of(TOOL_SEARCH_HOUSES, TOOL_GET_HOUSE_DETAIL,
                                     TOOL_GET_INCOME_OVERVIEW, TOOL_LIST_MY_APPOINTMENTS);
            case ADMIN    -> List.of(TOOL_GET_PLATFORM_INCOME_OVERVIEW);
        };
    }

    /** 供 ToolCapabilityFormatter 使用（签名不变） */
    public List<PromptCapability> getPromptCapabilities(UserRoleEnum role, Long userId) {
        return toolNamesFor(role).stream()
                .map(name -> Objects.requireNonNull(CAPABILITY_MAP.get(name), name))
                .toList();
    }

    // ==================== 具体 Tool 构建 ====================

    /**
     * 搜索房源
     */
    private ToolCallback buildSearchHousesTool(SseEventSender sender) {
        return FunctionToolCallback.builder(TOOL_SEARCH_HOUSES, (HouseSearchRequest req) -> {
                    try {
                        HouseSearchRequest normalizedReq = HouseSearchInputNormalizer.normalize(req);
                        HouseUserCursorQueryDTO dto = new HouseUserCursorQueryDTO();
                        dto.setCity(normalizedReq.city());
                        dto.setCityAdcode(normalizedReq.cityAdcode());
                        dto.setDistrict(normalizedReq.district());
                        dto.setDistrictAdcode(normalizedReq.districtAdcode());
                        dto.setMinRent(normalizedReq.minRent());
                        dto.setMaxRent(normalizedReq.maxRent());
                        dto.setRoomType(normalizedReq.roomType());
                        dto.setRentType(normalizedReq.rentType());
                        dto.setKeyword(normalizedReq.keyword());
                        dto.setPageSize(AI_SEARCH_LIMIT);

                        CursorPageResult<HousePageVO> result = houseService.pageForUserCursor(dto);
                        List<HousePageVO> houses = result.getList() != null ? result.getList() : List.of();
                        List<HouseSearchResult> list = houses.stream()
                                .map(HouseSearchResult::from)
                                .toList();

                        if (list.isEmpty()) {
                            return "未找到符合条件的房源，建议放宽搜索条件（如调高预算或不限制区域）。";
                        }

                        // honor sender.card() short-circuit: stop emission as soon as client disconnects
                        for (HousePageVO h : houses) {
                            if (!sender.card(toHouseCard(
                                    h.getId(),
                                    h.getTitle(),
                                    h.getDistrict(),
                                    buildRoomType(h.getRoomNum(), h.getHallNum(), h.getToiletNum()),
                                    h.getRent(),
                                    h.getCoverUrl(),
                                    h.getArea()))) {
                                log.debug("client disconnected, abort card emission");
                                break;
                            }
                        }

                        return list;
                    } catch (Exception e) {
                        log.error("searchHouses tool error", e);
                        return "房源搜索暂时不可用，请稍后再试。";
                    }
                })
                .description("根据城市、区县、adcode、租金范围、户型、整租/合租、关键词搜索可租房源。"
                        + "返回最多5条匹配结果，包含房源ID、标题、地址、户型、月租金等信息。"
                        + "租客找房时使用此工具。")
                .inputType(HouseSearchRequest.class)
                .build();
    }

    /**
     * 获取房源详情
     */
    private ToolCallback buildGetHouseDetailTool(SseEventSender sender) {
        return FunctionToolCallback.builder(TOOL_GET_HOUSE_DETAIL, (HouseDetailRequest req) -> {
                    try {
                        if (req.houseId() == null) {
                            return "请提供房源ID。";
                        }
                        HouseDetailVO detail = houseService.getDetail(req.houseId());
                        if (detail == null) {
                            return "未找到该房源，可能已下架或不存在。";
                        }

                        // 单卡片：boolean 返回值此处可忽略，SseEventSender 内部 closed 标志会自动短路后续调用
                        sender.card(toHouseCard(
                                detail.getId(),
                                detail.getTitle(),
                                detail.getDistrict(),
                                detail.getRoomTypeStr(),
                                detail.getMonthlyRent(),
                                detail.getCoverUrl(),
                                detail.getArea()));

                        return HouseDetailResult.from(detail);
                    } catch (Exception e) {
                        log.error("getHouseDetail tool error, houseId={}", req.houseId(), e);
                        return "获取房源详情失败，请稍后再试。";
                    }
                })
                .description("根据房源ID获取房源完整详情，包含地址、户型、租金、押金、付款方式、"
                        + "面积、楼层、朝向、装修、配套设施、房东信息等。"
                        + "用户想了解某套房源的详细信息时使用此工具。")
                .inputType(HouseDetailRequest.class)
                .build();
    }

    /**
     * 获取房东收入概览
     */
    private ToolCallback buildGetIncomeOverviewTool(Long landlordId) {
        return FunctionToolCallback.builder(TOOL_GET_INCOME_OVERVIEW, (IncomeOverviewRequest req) -> {
                    try {
                        IncomeOverviewVO overview = incomeService.getLandlordOverview(landlordId);
                        return IncomeOverviewResult.from(overview);
                    } catch (Exception e) {
                        log.error("getIncomeOverview tool error, landlordId={}", landlordId, e);
                        return "收入概览暂时不可用，请稍后再试。";
                    }
                })
                .description("获取当前房东的收入概览，包含累计收入、本月收入、待收款、今日收入等关键指标。"
                        + "适用于房东咨询经营情况。")
                .inputType(IncomeOverviewRequest.class)
                .build();
    }

    /**
     * 获取平台收入概览（管理员）
     */
    private ToolCallback buildGetPlatformIncomeOverviewTool() {
        return FunctionToolCallback.builder(TOOL_GET_PLATFORM_INCOME_OVERVIEW, (IncomeOverviewRequest req) -> {
                    try {
                        IncomeOverviewVO overview = incomeService.getPlatformOverview();
                        return IncomeOverviewResult.from(overview);
                    } catch (Exception e) {
                        log.error("getPlatformIncomeOverview tool error", e);
                        return "平台收入概览暂时不可用，请稍后再试。";
                    }
                })
                .description("获取平台整体收入概览，包含累计收入、本月收入、待收款、今日收入等关键指标。"
                        + "仅管理员场景使用。")
                .inputType(IncomeOverviewRequest.class)
                .build();
    }

    /**
     * 获取我的预约（只读）
     */
    private ToolCallback buildListMyAppointmentsTool(Long userId, UserRoleEnum role) {
        return FunctionToolCallback.builder(TOOL_LIST_MY_APPOINTMENTS, (AppointmentListRequest req) -> {
                    try {
                        AppointmentQueryDTO dto = new AppointmentQueryDTO();
                        if (req != null) {
                            dto.setStatus(req.status());
                            dto.setPageNo(normalizePageNo(req.pageNo()));
                            dto.setPageSize(normalizePageSize(req.pageSize()));
                        } else {
                            dto.setPageNo(1);
                            dto.setPageSize(AI_APPOINTMENT_PAGE_SIZE);
                        }

                        Page<AppointmentDetailVO> page = role == UserRoleEnum.LANDLORD
                                ? appointmentService.landlordPageByUserId(userId, dto)
                                : appointmentService.myPageByUserId(userId, dto);

                        List<AppointmentDetailVO> records = page.getRecords() != null ? page.getRecords() : List.of();
                        List<AppointmentListResult.AppointmentItem> list = records.stream()
                                .map(AppointmentListResult::from)
                                .toList();
                        boolean hasMore = page.getCurrent() * page.getSize() < page.getTotal();
                        return new AppointmentListResult(
                                (int) page.getCurrent(),
                                (int) page.getSize(),
                                page.getTotal(),
                                hasMore,
                                list);
                    } catch (Exception e) {
                        log.error("listMyAppointments tool error, role={}, userId={}", role, userId, e);
                        return "预约记录暂时不可用，请稍后再试。";
                    }
                })
                .description("查询当前用户在当前角色下的预约记录。"
                        + "可按 status 过滤：0-待确认，1-已确认，2-已取消，3-已完成，4-已爽约。"
                        + "支持分页，默认第1页每页5条。")
                .inputType(AppointmentListRequest.class)
                .build();
    }

    private int normalizePageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private int normalizePageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return AI_APPOINTMENT_PAGE_SIZE;
        }
        return Math.min(pageSize, AI_APPOINTMENT_MAX_PAGE_SIZE);
    }

    private static String buildRoomType(Integer roomNum, Integer hallNum, Integer toiletNum) {
        int room = roomNum != null ? roomNum : 0;
        int hall = hallNum != null ? hallNum : 0;
        int toilet = toiletNum != null ? toiletNum : 0;
        return room + "室" + hall + "厅" + toilet + "卫";
    }

    private static Map<String, Object> toHouseCard(Long houseId, String title, String district,
                                                    String roomType, BigDecimal monthlyRent,
                                                    String coverUrl, BigDecimal area) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("houseId", houseId);
        card.put("title", title != null ? title : "");
        card.put("district", district != null ? district : "");
        card.put("roomType", roomType != null ? roomType : "");
        card.put("monthlyRent", monthlyRent != null ? monthlyRent : BigDecimal.ZERO);
        card.put("coverUrl", coverUrl != null ? coverUrl : "");
        card.put("area", area);
        return card;
    }
}
