package com.snowvictor.renthousebackend.modules.ai.tools;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.modules.ai.observability.AiMetrics;
import com.snowvictor.renthousebackend.modules.ai.observability.MetricsToolCallback;
import com.snowvictor.renthousebackend.modules.ai.security.ToolAccessChecker;
import com.snowvictor.renthousebackend.modules.ai.tools.confirm.ConfirmTokenService;
import com.snowvictor.renthousebackend.modules.ai.tools.confirm.PendingAction;
import com.snowvictor.renthousebackend.modules.ai.tools.confirm.PendingActionRenderer;
import com.snowvictor.renthousebackend.modules.ai.tools.request.AppointmentListRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.CancelAppointmentRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.CreateAppointmentRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.IncomeOverviewRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseDetailRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.request.HouseSearchRequest;
import com.snowvictor.renthousebackend.modules.ai.tools.result.AppointmentListResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.IncomeOverviewResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseDetailResult;
import com.snowvictor.renthousebackend.modules.ai.tools.result.HouseSearchResult;
import com.snowvictor.renthousebackend.modules.appointment.dto.AppointmentCreateDTO;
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
    private final ToolAccessChecker toolAccessChecker;
    private final AiMetrics aiMetrics;
    private final ConfirmTokenService confirmTokenService;
    private final ObjectMapper objectMapper;

    /** AI 搜索结果最大返回条数 */
    private static final int AI_SEARCH_LIMIT = 5;
    /** AI 预约查询默认分页条数 */
    private static final int AI_APPOINTMENT_PAGE_SIZE = 5;
    /** AI 预约查询最大分页条数 */
    private static final int AI_APPOINTMENT_MAX_PAGE_SIZE = 10;

    /**
     * Tool 构建结果：包含 ToolCallback 列表 + 结构化卡片收集器
     */
    public record ToolBundle(List<ToolCallback> tools, List<Map<String, Object>> houseCards) {}

    /**
     * 用于 Prompt 注入的能力摘要。
     */
    public record PromptCapability(String title, String summary) {}

    private record ToolRegistration(ToolCallback tool, PromptCapability capability) {}

    /**
     * 根据用户角色返回 Tool 列表 + 结构化结果收集器（用于 v2 流式协议）
     */
    public ToolBundle getToolBundle(UserRoleEnum role, Long userId) {
        List<Map<String, Object>> houseCards = new ArrayList<>();
        List<ToolCallback> tools = buildRegistrations(role, userId, houseCards).stream()
                .map(ToolRegistration::tool)
                .map(this::wrapWithMetrics)
                .toList();
        return new ToolBundle(tools, houseCards);
    }

    private ToolCallback wrapWithMetrics(ToolCallback raw) {
        return new MetricsToolCallback(raw, aiMetrics);
    }

    /**
     * 根据用户角色返回可用的 Tool 列表（不含收集器，用于非结构化场景）
     */
    public List<ToolCallback> getTools(UserRoleEnum role, Long userId) {
        return getToolBundle(role, userId).tools();
    }

    /**
     * 返回可注入到 Prompt 的能力摘要，确保提示词能力与真实工具集合一致。
     */
    public List<PromptCapability> getPromptCapabilities(UserRoleEnum role, Long userId) {
        return buildRegistrations(role, userId, new ArrayList<>()).stream()
                .map(ToolRegistration::capability)
                .toList();
    }

    private List<ToolRegistration> buildRegistrations(UserRoleEnum role, Long userId,
                                                      List<Map<String, Object>> houseCards) {
        return switch (role) {
            case TENANT -> buildTenantTools(userId, houseCards);
            case LANDLORD -> buildLandlordTools(userId, houseCards);
            case ADMIN -> buildAdminTools();
        };
    }

    // ==================== 租客 Tools ====================

    private List<ToolRegistration> buildTenantTools(Long userId, List<Map<String, Object>> houseCards) {
        return List.of(
                buildSearchHousesTool(houseCards),
                buildGetHouseDetailTool(UserRoleEnum.TENANT, userId, houseCards),
                listMyAppointments(userId, UserRoleEnum.TENANT),
                buildCreateAppointmentTool(userId),
                buildCancelAppointmentTool(userId)
                // TODO 二期：listMyBills, listMyAgreements
        );
    }



    // ==================== 房东 Tools ====================

    private List<ToolRegistration> buildLandlordTools(Long userId, List<Map<String, Object>> houseCards) {
        return List.of(
                buildSearchHousesTool(houseCards),
                buildGetHouseDetailTool(UserRoleEnum.LANDLORD, userId, houseCards),
                buildGetIncomeOverviewTool(userId),
                listMyAppointments(userId, UserRoleEnum.LANDLORD)
                // TODO 二期：listMyHouses, getHouseStats, listMyAppointments, listMyAgreements, getIncomeOverview
        );
    }

    // ==================== 管理员 Tools ====================

    private List<ToolRegistration> buildAdminTools() {
        return List.of(
                buildGetPlatformIncomeOverviewTool()
                // TODO 二期：平台房源、预约、合同、报修等多维运营分析
        );
    }

    // ==================== 具体 Tool 构建 ====================

    /**
     * 搜索房源
     */
    private ToolRegistration buildSearchHousesTool(List<Map<String, Object>> houseCards) {
        ToolCallback callback = FunctionToolCallback.builder("searchHouses", (HouseSearchRequest req) -> {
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

                        // 收集结构化卡片数据
                        houses.forEach(h -> houseCards.add(toHouseCard(
                                h.getId(),
                                h.getTitle(),
                                h.getDistrict(),
                                buildRoomType(h.getRoomNum(), h.getHallNum(), h.getToiletNum()),
                                h.getRent(),
                                h.getCoverUrl(),
                                h.getArea()
                        )));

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
        return register(
                callback,
                "房源搜索",
                "可根据城市、区县、预算、户型、整租/合租和关键词搜索可租房源，最多返回 5 条结果。"
        );
    }

    /**
     * 获取房源详情（受 {@link ToolAccessChecker#checkHouseAccess} 约束）
     */
    private ToolRegistration buildGetHouseDetailTool(UserRoleEnum role, Long userId,
                                                     List<Map<String, Object>> houseCards) {
        ToolCallback callback = FunctionToolCallback.builder("getHouseDetail", (HouseDetailRequest req) -> {
                    try {
                        if (req.houseId() == null) {
                            return "请提供房源ID。";
                        }
                        String denyReason = toolAccessChecker.checkHouseAccess(role, userId, req.houseId());
                        if (denyReason != null) {
                            return denyReason;
                        }
                        HouseDetailVO detail = houseService.getDetail(req.houseId());
                        if (detail == null) {
                            return "未找到该房源，可能已下架或不存在。";
                        }

                        // 收集结构化卡片数据
                        houseCards.add(toHouseCard(
                                detail.getId(),
                                detail.getTitle(),
                                detail.getDistrict(),
                                detail.getRoomTypeStr(),
                                detail.getMonthlyRent(),
                                detail.getCoverUrl(),
                                detail.getArea()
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
        return register(
                callback,
                "房源详情",
                "可在已知房源 ID 时查看房源完整详情，包括租金、押金、付款方式、面积、朝向和配套信息。"
        );
    }

    /**
     * 获取房东收入概览
     */
    private ToolRegistration buildGetIncomeOverviewTool(Long landlordId) {
        ToolCallback callback = FunctionToolCallback.builder("getIncomeOverview", (IncomeOverviewRequest req) -> {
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
        return register(
                callback,
                "收入概览",
                "可查询当前房东的累计收入、本月收入、待收款和今日收入等经营指标。"
        );
    }

    /**
     * 获取平台收入概览（管理员）
     */
    private ToolRegistration buildGetPlatformIncomeOverviewTool() {
        ToolCallback callback = FunctionToolCallback.builder("getPlatformIncomeOverview", (IncomeOverviewRequest req) -> {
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
        return register(
                callback,
                "平台收入概览",
                "可查询平台整体的累计收入、本月收入、待收款和今日收入等关键运营指标。"
        );
    }

    /**
     * 获取我的预约（只读）
     */
    private ToolRegistration listMyAppointments(Long userId, UserRoleEnum role) {
        ToolCallback callback = FunctionToolCallback.builder("listMyAppointments", (AppointmentListRequest req) -> {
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
        return register(
                callback,
                "预约记录查询",
                "可查询当前角色下的预约记录，支持按状态过滤并分页查看。"
        );
    }

    private ToolRegistration register(ToolCallback tool, String capabilityTitle, String capabilitySummary) {
        return new ToolRegistration(tool, new PromptCapability(capabilityTitle, capabilitySummary));
    }

    /**
     * 租客创建预约（双阶段：dry-run → confirm）。
     */
    private ToolRegistration buildCreateAppointmentTool(Long userId) {
        ToolCallback callback = FunctionToolCallback.builder("createAppointment", (CreateAppointmentRequest req) -> {
                    if (req == null) {
                        throw new ToolExecutionException("INVALID_INPUT", "参数不能为空。");
                    }

                    // ========== 阶段 2：用户已确认，携带 token 执行真实创建 ==========
                    if (req.confirmToken() != null && !req.confirmToken().isEmpty()) {
                        PendingAction pending = confirmTokenService.consume(userId, req.confirmToken());
                        if (pending == null || !"createAppointment".equals(pending.action())) {
                            throw new ToolExecutionException("CONFIRM_TOKEN_INVALID",
                                    "确认令牌无效或已过期，请重新发起预约。");
                        }
                        AppointmentCreateDTO dto = toCreateDto(pending.params());
                        try {
                            Long id = appointmentService.create(userId, dto);
                            return PendingActionRenderer.renderOk(objectMapper, "createAppointment",
                                    Map.of("appointmentId", id, "status", "WAIT_CONFIRM"));
                        } catch (RuntimeException e) {
                            log.warn("createAppointment execute failed, userId={}", userId, e);
                            throw new ToolExecutionException("EXECUTION_FAILED",
                                    friendlyErrorMessage(e, "创建预约失败，请稍后再试。"), e);
                        }
                    }

                    // ========== 阶段 1：dry-run，校验参数，签发 token ==========
                    validateCreateRequest(req);
                    if (req.houseId() != null) {
                        String denyReason = toolAccessChecker.checkHouseAccess(UserRoleEnum.TENANT, userId, req.houseId());
                        if (denyReason != null) {
                            throw new ToolExecutionException("ACCESS_DENIED", denyReason);
                        }
                    }
                    Map<String, Object> params = new LinkedHashMap<>();
                    params.put("houseId", req.houseId());
                    params.put("appointDate", req.appointDate());
                    params.put("appointStart", req.appointStart());
                    params.put("appointEnd", req.appointEnd());
                    params.put("timeSlotCode", req.timeSlotCode());
                    params.put("timeSlotText", req.timeSlotText());
                    params.put("contactName", req.contactName());
                    params.put("contactPhone", req.contactPhone());
                    params.put("message", req.message());
                    String token = confirmTokenService.issue(userId, "createAppointment", params);
                    return PendingActionRenderer.renderPending(objectMapper, "createAppointment",
                            params, token,
                            "请向用户展示预约参数并获取确认；确认后以相同参数 + confirmToken 再次调用本工具。");
                })
                .description("租客创建看房预约。调用两次：" +
                        "①无 confirmToken 时，仅校验参数并返回 pending + confirmToken，供前端向用户展示确认卡片；" +
                        "②带 confirmToken（用户确认后由前端回传）时才真正落库创建预约。" +
                        "禁止在未拿到用户确认前直接带 confirmToken 调用。")
                .inputType(CreateAppointmentRequest.class)
                .build();
        return register(callback, "创建预约",
                "可为租客创建看房预约，需用户确认后才会真正落库。");
    }

    /**
     * 租客取消自己的预约（双阶段）。
     */
    private ToolRegistration buildCancelAppointmentTool(Long userId) {
        ToolCallback callback = FunctionToolCallback.builder("cancelAppointment", (CancelAppointmentRequest req) -> {
                    if (req == null || req.appointmentId() == null) {
                        throw new ToolExecutionException("INVALID_INPUT", "appointmentId 不能为空。");
                    }
                    String denyReason = toolAccessChecker.checkAppointmentAccess(UserRoleEnum.TENANT, userId, req.appointmentId());
                    if (denyReason != null) {
                        throw new ToolExecutionException("ACCESS_DENIED", denyReason);
                    }

                    if (req.confirmToken() != null && !req.confirmToken().isEmpty()) {
                        PendingAction pending = confirmTokenService.consume(userId, req.confirmToken());
                        if (pending == null || !"cancelAppointment".equals(pending.action())) {
                            throw new ToolExecutionException("CONFIRM_TOKEN_INVALID",
                                    "确认令牌无效或已过期，请重新发起取消。");
                        }
                        Object idVal = pending.params().get("appointmentId");
                        Long storedId = idVal instanceof Number n ? n.longValue()
                                : (idVal == null ? null : Long.valueOf(idVal.toString()));
                        if (storedId == null || !storedId.equals(req.appointmentId())) {
                            throw new ToolExecutionException("CONFIRM_TOKEN_INVALID",
                                    "确认令牌与当前预约不匹配，请重新发起。");
                        }
                        String reason = req.reason() != null ? req.reason()
                                : String.valueOf(pending.params().getOrDefault("reason", ""));
                        try {
                            appointmentService.cancelByTenant(userId, req.appointmentId(), reason);
                            return PendingActionRenderer.renderOk(objectMapper, "cancelAppointment",
                                    Map.of("appointmentId", req.appointmentId(), "status", "CANCELLED"));
                        } catch (RuntimeException e) {
                            log.warn("cancelAppointment execute failed, userId={}", userId, e);
                            throw new ToolExecutionException("EXECUTION_FAILED",
                                    friendlyErrorMessage(e, "取消预约失败，请稍后再试。"), e);
                        }
                    }

                    Map<String, Object> params = new LinkedHashMap<>();
                    params.put("appointmentId", req.appointmentId());
                    params.put("reason", req.reason());
                    String token = confirmTokenService.issue(userId, "cancelAppointment", params);
                    return PendingActionRenderer.renderPending(objectMapper, "cancelAppointment",
                            params, token,
                            "请向用户展示取消详情并获取确认；确认后带 confirmToken 再次调用本工具完成取消。");
                })
                .description("租客取消自己的预约。调用两次：" +
                        "①无 confirmToken 时，仅返回 pending + confirmToken 供前端向用户确认；" +
                        "②带 confirmToken 时才真正更新预约为取消状态。" +
                        "必须先经过用户确认。")
                .inputType(CancelAppointmentRequest.class)
                .build();
        return register(callback, "取消预约",
                "可为租客取消自己的预约，需用户确认后才会真正执行。");
    }

    private static void validateCreateRequest(CreateAppointmentRequest req) {
        if (req.houseId() == null) throw new ToolExecutionException("INVALID_INPUT", "houseId 不能为空。");
        if (req.appointDate() == null || req.appointDate().isEmpty())
            throw new ToolExecutionException("INVALID_INPUT", "appointDate 不能为空。");
        if (req.appointStart() == null || req.appointStart().isEmpty())
            throw new ToolExecutionException("INVALID_INPUT", "appointStart 不能为空。");
        if (req.appointEnd() == null || req.appointEnd().isEmpty())
            throw new ToolExecutionException("INVALID_INPUT", "appointEnd 不能为空。");
        if (req.timeSlotCode() == null || req.timeSlotCode().isEmpty())
            throw new ToolExecutionException("INVALID_INPUT", "timeSlotCode 不能为空。");
        if (req.contactName() == null || req.contactName().isEmpty())
            throw new ToolExecutionException("INVALID_INPUT", "contactName 不能为空。");
        if (req.contactPhone() == null || req.contactPhone().isEmpty())
            throw new ToolExecutionException("INVALID_INPUT", "contactPhone 不能为空。");
    }

    private static AppointmentCreateDTO toCreateDto(Map<String, Object> params) {
        AppointmentCreateDTO dto = new AppointmentCreateDTO();
        Object houseIdVal = params.get("houseId");
        dto.setHouseId(houseIdVal instanceof Number n ? n.longValue()
                : (houseIdVal == null ? null : Long.valueOf(houseIdVal.toString())));
        dto.setAppointDate(asString(params.get("appointDate")));
        dto.setAppointStart(asString(params.get("appointStart")));
        dto.setAppointEnd(asString(params.get("appointEnd")));
        dto.setTimeSlotCode(asString(params.get("timeSlotCode")));
        dto.setTimeSlotText(asString(params.get("timeSlotText")));
        dto.setContactName(asString(params.get("contactName")));
        dto.setContactPhone(asString(params.get("contactPhone")));
        dto.setMessage(asString(params.get("message")));
        return dto;
    }

    private static String asString(Object obj) {
        return obj == null ? null : obj.toString();
    }

    private static String friendlyErrorMessage(RuntimeException e, String fallback) {
        String msg = e.getMessage();
        return msg == null || msg.isBlank() ? fallback : msg;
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
