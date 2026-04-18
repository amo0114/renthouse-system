package com.snowvictor.renthousebackend.modules.ai.security;

import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * AI Tool 执行前的越权检查。
 * <p>
 * 所有涉及"某个具体资源"的 Tool 调用都必须经过本类，防止被越权访问：
 * <ul>
 *   <li>租客只能访问自己提交过预约/查看过的公开房源——这里采用白名单策略，详情查询暂不限制（所有上架房源均可浏览）</li>
 *   <li>房东只能访问自己的房源；非归属房源一律拒绝</li>
 *   <li>管理员不做资源归属限制，但仍受内容审核约束</li>
 * </ul>
 * 所有拒绝路径返回明确的 AccessDenied 原因，由 Tool 层拼装成面向模型的友好错误字符串。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolAccessChecker {

    private final HouseService houseService;

    /**
     * 检查是否允许访问房源详情。
     * <ul>
     *   <li>TENANT：允许访问所有上架房源（详情浏览为公开能力）</li>
     *   <li>LANDLORD：仅允许访问自己名下房源，否则拒绝</li>
     *   <li>ADMIN：无限制</li>
     * </ul>
     *
     * @return null 表示允许；非 null 为拒绝原因，可直接返回给模型
     */
    public String checkHouseAccess(UserRoleEnum role, Long userId, Long houseId) {
        if (houseId == null) return "房源ID不能为空。";
        if (role == UserRoleEnum.ADMIN || role == UserRoleEnum.TENANT) return null;
        // LANDLORD：校验归属
        try {
            HouseDetailVO detail = houseService.getDetail(houseId);
            if (detail == null) return "房源不存在。";
            if (detail.getLandlordId() == null || !detail.getLandlordId().equals(userId)) {
                log.warn("Tool access denied, role=LANDLORD, userId={}, houseId={}, ownerId={}",
                        userId, houseId, detail.getLandlordId());
                return "您无权访问该房源。";
            }
            return null;
        } catch (Exception e) {
            log.error("checkHouseAccess error, houseId={}", houseId, e);
            return "房源访问校验失败，请稍后再试。";
        }
    }

    /**
     * 租客范围内检查：未来 createAppointment 等写操作将调用此方法。
     * 当前仅提供接口占位，实际逻辑在二期写 Tool 时补齐。
     */
    public String checkAppointmentAccess(UserRoleEnum role, Long userId, Long appointmentId) {
        if (appointmentId == null) return "预约ID不能为空。";
        // 列表查询场景归属天然受限（仅查当前用户），此处无需额外校验
        return null;
    }
}
