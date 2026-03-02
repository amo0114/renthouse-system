package com.snowvictor.renthousebackend.modules.ai.tools;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.modules.ai.tools.request.AppointmentListRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.BillListRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.IncomeOverviewRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseDetailRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseSearchRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.result.AppointmentListResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.BillListResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.IncomeOverviewResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseDetailResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseSearchResult;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentQueryDTO;
import com.snowvictor.renthousebackend.modules.appointment.service.AppointmentService;
import com.snowvictor.renthousebackend.modules.appointment.vo.AppointmentDetailVO;
import com.snowvictor.renthousebackend.modules.bill.service.IncomeService;
import com.snowvictor.renthousebackend.modules.bill.service.RentBillService;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUserCursorQueryDTO;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.bill.vo.IncomeOverviewVO;
import com.snowvictor.renthousebackend.modules.bill.vo.RentBillPageVO;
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
    private final RentBillService rentBillService;

    /** AI 搜索结果最大返回条数 */
    private static final int AI_SEARCH_LIMIT = 5;
    /** AI 预约查询默认分页条数 */
    private static final int AI_APPOINTMENT_PAGE_SIZE = 5;
    /** AI 预约查询最大分页条数 */
    private static final int AI_APPOINTMENT_MAX_PAGE_SIZE = 10;
    /** AI 账单查询默认分页条数 */
    private static final int AI_BILL_PAGE_SIZE = 5;
    /** AI 账单查询最大分页条数 */
    private static final int AI_BILL_MAX_PAGE_SIZE = 10;

    /**
     * Tool 构建结果：包含 ToolCallback 列表 + 结构化卡片收集器
     */
    public record ToolBundle(List<ToolCallback> tools, List<Map<String, Object>> houseCards) {}

    /**
     * 根据用户角色返回 Tool 列表 + 结构化结果收集器（用于 v2 流式协议）
     */
    public ToolBundle getToolBundle(UserRoleEnum role, Long userId) {
        List<Map<String, Object>> houseCards = new ArrayList<>();
        List<ToolCallback> tools = switch (role) {
            case TENANT -> buildTenantTools(userId, houseCards);
            case LANDLORD -> buildLandlordTools(userId, houseCards);
            case ADMIN -> buildAdminTools();
        };
        return new ToolBundle(tools, houseCards);
    }

    /**
     * 根据用户角色返回可用的 Tool 列表（不含收集器，用于非结构化场景）
     */
    public List<ToolCallback> getTools(UserRoleEnum role, Long userId) {
        return getToolBundle(role, userId).tools();
    }

    // ==================== 租客 Tools ====================

    private List<ToolCallback> buildTenantTools(Long userId, List<Map<String, Object>> houseCards) {
        return List.of(
                buildSearchHousesTool(houseCards),
                buildGetHouseDetailTool(houseCards),
                listMyBills(userId, UserRoleEnum.TENANT),
                listMyAppointments(userId, UserRoleEnum.TENANT)
                // TODO 二期：createAppointment, listMyAppointments, listMyBills, listMyAgreements
        );
    }



    // ==================== 房东 Tools ====================

    private List<ToolCallback> buildLandlordTools(Long userId, List<Map<String, Object>> houseCards) {
        return List.of(
                buildSearchHousesTool(houseCards),
                buildGetHouseDetailTool(houseCards),
                buildGetIncomeOverviewTool(userId),
                listMyBills(userId, UserRoleEnum.LANDLORD),
                listMyAppointments(userId, UserRoleEnum.LANDLORD)
                // TODO 二期：listMyHouses, getHouseStats, listMyAppointments, listMyAgreements, getIncomeOverview
        );
    }

    // ==================== 管理员 Tools ====================

    private List<ToolCallback> buildAdminTools() {
        return List.of(
                buildGetPlatformIncomeOverviewTool()
                // TODO 二期：平台房源、预约、合同、报修等多维运营分析
        );
    }

    // ==================== 具体 Tool 构建 ====================

    /**
     * 搜索房源
     */
    private ToolCallback buildSearchHousesTool(List<Map<String, Object>> houseCards) {
        return FunctionToolCallback.builder("searchHouses", (HouseSearchRequest req) -> {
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
                .description("根据城市、区县、租金范围、户型、关键词搜索可租房源。"
                        + "返回最多5条匹配结果，包含房源ID、标题、地址、户型、月租金等信息。"
                        + "租客找房时使用此工具。")
                .inputType(HouseSearchRequest.class)
                .build();
    }

    /**
     * 获取房源详情
     */
    private ToolCallback buildGetHouseDetailTool(List<Map<String, Object>> houseCards) {
        return FunctionToolCallback.builder("getHouseDetail", (HouseDetailRequest req) -> {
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
        return FunctionToolCallback.builder("getIncomeOverview", (IncomeOverviewRequest req) -> {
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
        return FunctionToolCallback.builder("getPlatformIncomeOverview", (IncomeOverviewRequest req) -> {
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
    private ToolCallback listMyAppointments(Long userId, UserRoleEnum role) {
        return FunctionToolCallback.builder("listMyAppointments", (AppointmentListRequest req) -> {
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
                                list
                        );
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

    /**
     * 获取我的账单（只读）
     */
    private ToolCallback listMyBills(Long userId, UserRoleEnum role) {
        return FunctionToolCallback.builder("listMyBills", (BillListRequest req) -> {
                    try {
                        Integer status = req != null ? req.status() : null;
                        Long agreementId = req != null ? req.agreementId() : null;
                        Long houseId = req != null ? req.houseId() : null;

                        PageQuery pageQuery = new PageQuery();
                        if (req != null) {
                            pageQuery.setPageNo(normalizeBillPageNo(req.pageNo()));
                            pageQuery.setPageSize(normalizeBillPageSize(req.pageSize()));
                        } else {
                            pageQuery.setPageNo(1);
                            pageQuery.setPageSize(AI_BILL_PAGE_SIZE);
                        }

                        IPage<RentBillPageVO> page = role == UserRoleEnum.LANDLORD
                                ? rentBillService.queryLandlordBillPageByUserId(userId, pageQuery, status, agreementId, houseId)
                                : rentBillService.queryBillPageByUserId(userId, pageQuery, status, agreementId, houseId);

                        List<RentBillPageVO> records = page.getRecords() != null ? page.getRecords() : List.of();
                        List<BillListResult.BillItem> list = records.stream()
                                .map(BillListResult::from)
                                .toList();
                        boolean hasMore = page.getCurrent() * page.getSize() < page.getTotal();
                        return new BillListResult(
                                (int) page.getCurrent(),
                                (int) page.getSize(),
                                page.getTotal(),
                                hasMore,
                                list
                        );
                    } catch (Exception e) {
                        log.error("listMyBills tool error, role={}, userId={}", role, userId, e);
                        return "账单记录暂时不可用，请稍后再试。";
                    }
                })
                .description("查询当前用户在当前角色下的账单列表。"
                        + "可按 status 过滤：0-待支付，1-已支付，2-已逾期，3-已作废，4-已退还。"
                        + "支持 agreementId、houseId 精确筛选及分页，默认第1页每页5条。")
                .inputType(BillListRequest.class)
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

    private int normalizeBillPageNo(Integer pageNo) {
        return pageNo == null || pageNo < 1 ? 1 : pageNo;
    }

    private int normalizeBillPageSize(Integer pageSize) {
        if (pageSize == null || pageSize < 1) {
            return AI_BILL_PAGE_SIZE;
        }
        return Math.min(pageSize, AI_BILL_MAX_PAGE_SIZE);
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
