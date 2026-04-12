package com.snowvictor.renthousebackend.modules.repair.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.entity.PageQuery;
import com.snowvictor.renthousebackend.common.enums.FileStatusEnum;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.notification.NotificationAppService;
import com.snowvictor.renthousebackend.modules.repair.event.RepairCompletedEvent;
import com.snowvictor.renthousebackend.modules.repair.publisher.RepairMessagePublisher;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.agreement.entity.Agreement;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.agreement.service.AgreementService;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairCompleteDTO;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairOrderDTO;
import com.snowvictor.renthousebackend.modules.repair.dto.RepairRejectDTO;
import com.snowvictor.renthousebackend.modules.repair.entity.RepairOrder;
import com.snowvictor.renthousebackend.modules.repair.enums.RepairStatusEnum;
import com.snowvictor.renthousebackend.modules.repair.mapper.RepairOrderMapper;
import com.snowvictor.renthousebackend.modules.repair.service.RepairOrderService;
import com.snowvictor.renthousebackend.modules.repair.vo.RepairOrderVO;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import com.snowvictor.renthousebackend.modules.system.service.SysDictService;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.DictItemVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

/**
 * <p>
 * 报修工单表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RepairOrderServiceImpl extends ServiceImpl<RepairOrderMapper, RepairOrder> implements RepairOrderService {

    private final AgreementService agreementService;
    private final HouseService houseService;
    private final SysUserService sysUserService;
    private final FileUploadService fileUploadService;
    private final FileDetailService fileDetailService;
    private final SysDictService sysDictService;
    private final NotificationAppService notificationAppService;
    private final RepairMessagePublisher repairMessagePublisher;
    private final ApplicationEventPublisher eventPublisher;
    @Qualifier("bizAsyncExecutor")
    private final Executor bizAsyncExecutor;

    private static final String BIZ_TYPE_REPAIR_SUBMITTED = "REPAIR_SUBMITTED";
    private static final String BIZ_TYPE_REPAIR_HANDLED = "REPAIR_HANDLED";
    private static final String BIZ_TYPE_REPAIR_COMPLETED = "REPAIR_COMPLETED";
    private static final String BIZ_TYPE_REPAIR_REJECTED = "REPAIR_REJECTED";
    private static final String BIZ_TYPE_REPAIR_CANCELLED = "REPAIR_CANCELLED";
    private static final String BIZ_TYPE_REPAIR_SCORED = "REPAIR_SCORED";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(RepairOrderDTO dto) {
        Long userId = UserContext.getRequiredUserId();

        // 1. 取合同并校验归属与状态
        Agreement agreement = agreementService.getById(dto.getAgreementId());

        if (agreement == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "合同不存在或已失效");
        }
        if (!userId.equals(agreement.getTenantId())) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }
        if (agreement.getStatus() != AgreementStatusEnum.EFFECTIVE) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "合同未生效，无法发起报修");
        }
        if (!isValidRepairType(dto.getType())) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "报修类型无效或已停用");
        }

        // 2. 构建报修工单
        RepairOrder order = new RepairOrder();
        order.setId(IdUtil.getSnowflakeNextId());
        order.setOrderNo("RP" + IdUtil.getSnowflakeNextIdStr());
        order.setHouseId(agreement.getHouseId());
        order.setAgreementId(agreement.getId());
        order.setUserId(userId);
        order.setLandlordId(agreement.getLandlordId());
        
        order.setTitle(dto.getTitle());
        order.setType(dto.getType());
        order.setContent(dto.getContent());
        order.setImages(dto.getImages());
        order.setContactPhone(dto.getContactPhone());
        order.setAvailableTime(dto.getAvailableTime());
        order.setStatus(RepairStatusEnum.WAIT_HANDLE); // 初始状态: 待处理
        
        this.save(order);

        // 仅在报修提交成功后，异步绑定上传文件，避免事务回滚导致脏绑定
        bindRepairImagesAfterCommit(order.getId(), dto);

        sendRepairMessage(
                order.getLandlordId(),
                BIZ_TYPE_REPAIR_SUBMITTED,
                "新的报修申请",
                String.format("您有新的报修工单待处理：%s", order.getTitle()),
                order.getId()
        );
    }

    private void bindRepairImagesAfterCommit(Long repairOrderId, RepairOrderDTO dto) {
        if (repairOrderId == null || dto == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                bizAsyncExecutor.execute(() -> {
                    try {
                        List<String> fileIds = collectRepairImageFileIds(dto);
                        if (fileIds.isEmpty()) {
                            return;
                        }
                        fileUploadService.bindFiles(fileIds, String.valueOf(repairOrderId), "REPAIR_ORDER");
                    } catch (Exception e) {
                        log.error("绑定报修图片失败: repairOrderId={}, images={}", repairOrderId, dto.getImages(), e);
                    }
                });
            }
        });
    }

    private List<String> collectRepairImageFileIds(RepairOrderDTO dto) {
        List<String> ids = new ArrayList<>();
        if (dto.getImageFileIds() != null && !dto.getImageFileIds().isEmpty()) {
            ids.addAll(dto.getImageFileIds().stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .distinct()
                    .toList());
        }
        if (!ids.isEmpty()) {
            if (ids.size() > 3) {
                throw new BusinessException(ResultCode.REPAIR_IMAGE_LIMIT);
            }
            return ids;
        }
        if (dto.getImages() == null || dto.getImages().isBlank()) {
            return ids;
        }
        String[] urls = dto.getImages().split(",");
        for (String raw : urls) {
            String url = raw == null ? "" : raw.trim();
            if (url.isEmpty()) {
                continue;
            }
            FileDetail file = fileDetailService.getFileDetailByUrl(url);
            if (file != null && file.getId() != null && !file.getId().isBlank()) {
                ids.add(file.getId());
            }
        }
        List<String> distinctIds = ids.stream().distinct().toList();
        if (distinctIds.size() > 3) {
            throw new BusinessException(ResultCode.REPAIR_IMAGE_LIMIT);
        }
        return distinctIds;
    }

    @Override
    public IPage<RepairOrderVO> queryMyPage(PageQuery pageQuery, Integer status) {
        Long userId = UserContext.getRequiredUserId();
        Page<RepairOrder> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());
        
        LambdaQueryWrapper<RepairOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RepairOrder::getUserId, userId)
               .eq(status != null, RepairOrder::getStatus, status)
               .orderByDesc(RepairOrder::getCreateTime);

        Page<RepairOrder> resultPage = this.page(page, wrapper);
        return convertToVO(resultPage);
    }

    @Override
    public IPage<RepairOrderVO> queryLandlordPage(PageQuery pageQuery, Integer status) {
        Long userId = UserContext.getRequiredUserId();
        Page<RepairOrder> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());

        LambdaQueryWrapper<RepairOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RepairOrder::getLandlordId, userId)
               .eq(status != null, RepairOrder::getStatus, status)
               .orderByDesc(RepairOrder::getCreateTime);

        Page<RepairOrder> resultPage = this.page(page, wrapper);
        return convertToVO(resultPage);
    }

    private IPage<RepairOrderVO> convertToVO(Page<RepairOrder> page) {
        List<RepairOrder> orders = page == null || page.getRecords() == null
                ? List.of()
                : page.getRecords().stream().filter(Objects::nonNull).toList();

        List<Long> houseIds = orders.stream()
                .map(RepairOrder::getHouseId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Long> landlordIds = orders.stream()
                .map(RepairOrder::getLandlordId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        List<Long> tenantIds = orders.stream()
                .map(RepairOrder::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<String, String> repairTypeMap = new java.util.HashMap<>();
        for (DictItemVO item : sysDictService.listByCode("repair_type")) {
            if (item == null || item.getValue() == null) {
                continue;
            }
            String key = String.valueOf(item.getValue());
            String label = item.getLabel();
            if (label != null && !label.isBlank()) {
                repairTypeMap.putIfAbsent(key, label);
            }
        }

        Map<Long, House> houseMap = houseIds.isEmpty() ? Map.of() :
                houseService.listByIds(houseIds).stream()
                        .filter(Objects::nonNull)
                        .filter(h -> h.getId() != null)
                        .collect(Collectors.toMap(House::getId, h -> h, (a, b) -> a));
        
        Map<Long, SysUser> landlordUserMap = landlordIds.isEmpty() ? Map.of() :
                sysUserService.listByIds(landlordIds).stream()
                        .filter(Objects::nonNull)
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(SysUser::getId, u -> u, (a, b) -> a));

        Map<Long, SysUser> tenantUserMap = tenantIds.isEmpty() ? Map.of() :
                sysUserService.listByIds(tenantIds).stream()
                        .filter(Objects::nonNull)
                        .filter(u -> u.getId() != null)
                        .collect(Collectors.toMap(SysUser::getId, u -> u, (a, b) -> a));

        List<RepairOrderVO> voRecords = orders.stream().map(order -> {
            RepairOrderVO vo = BeanUtil.copyProperties(order, RepairOrderVO.class);
            House house = houseMap.get(order.getHouseId());
            if (house != null) {
                vo.setHouseTitle(house.getTitle());
                vo.setHouseName(house.getTitle());
                vo.setHouseAddress(house.getAddress());
                vo.setRoomNum(house.getRoomNum());
            } else {
                vo.setHouseTitle("未知房源");
                vo.setHouseName("未知房源");
            }

            SysUser landlord = landlordUserMap.get(order.getLandlordId());
            vo.setLandlordName(resolveDisplayName(landlord, "未知房东"));

            SysUser tenant = tenantUserMap.get(order.getUserId());
            String tenantDisplayName = resolveDisplayName(tenant, "未知租客");
            vo.setTenantName(tenantDisplayName);
            vo.setUserName(tenantDisplayName);
            vo.setUserUsername(tenant != null ? tenant.getUsername() : null);
            vo.setTypeName(repairTypeMap.getOrDefault(String.valueOf(order.getType()), "未知类型"));
            return vo;
        }).toList();

        Page<RepairOrderVO> voPage = new Page<>();
        voPage.setCurrent(page == null ? 1 : page.getCurrent());
        voPage.setSize(page == null ? 10 : page.getSize());
        voPage.setTotal(page == null ? 0 : page.getTotal());
        voPage.setRecords(voRecords);
        return voPage;
    }

    private String resolveDisplayName(SysUser user, String fallback) {
        if (user == null) {
            return fallback;
        }
        if (user.getRealName() != null && !user.getRealName().isBlank()) {
            return user.getRealName();
        }
        if (user.getNickname() != null && !user.getNickname().isBlank()) {
            return user.getNickname();
        }
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            return user.getUsername();
        }
        return fallback;
    }

    private boolean isValidRepairType(Byte type) {
        if (type == null) {
            return false;
        }
        String target = String.valueOf(type);
        return sysDictService.listByCode("repair_type").stream()
                .map(item -> String.valueOf(item.getValue()))
                .anyMatch(target::equals);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleOrder(Long id) {
        RepairOrder order = this.getById(id);
        if (order == null) throw new BusinessException(ResultCode.REPAIR_NOT_FOUND);
        
        Long userId = UserContext.getRequiredUserId();
        if (!order.getLandlordId().equals(userId)) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }

        if (order.getStatus() != RepairStatusEnum.WAIT_HANDLE) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "当前状态无法受理");
        }

        // 使用 CAS 条件更新，防止并发覆盖
        boolean updated = this.lambdaUpdate()
                .eq(RepairOrder::getId, id)
                .eq(RepairOrder::getStatus, RepairStatusEnum.WAIT_HANDLE)
                .set(RepairOrder::getStatus, RepairStatusEnum.HANDLING)
                .set(RepairOrder::getHandleTime, LocalDateTime.now())
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "工单状态已变更，请刷新后重试");
        }

        sendRepairMessage(
                order.getUserId(),
                BIZ_TYPE_REPAIR_HANDLED,
                "报修已受理",
                String.format("您的报修工单【%s】已被房东受理", order.getTitle()),
                order.getId()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completeOrder(Long id, RepairCompleteDTO dto) {
        RepairOrder order = this.getById(id);
        if (order == null) throw new BusinessException(ResultCode.REPAIR_NOT_FOUND);

        Long userId = UserContext.getRequiredUserId();
        if (!order.getLandlordId().equals(userId)) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }
        
        if (order.getStatus() != RepairStatusEnum.HANDLING) {
             throw new BusinessException(ResultCode.PARAM_ERROR, "工单未在处理中，无法完成");
        }

        // 使用 CAS 条件更新，防止并发覆盖
        boolean updated = this.lambdaUpdate()
                .eq(RepairOrder::getId, id)
                .eq(RepairOrder::getStatus, RepairStatusEnum.HANDLING)
                .set(RepairOrder::getStatus, RepairStatusEnum.COMPLETED)
                .set(RepairOrder::getCompleteTime, LocalDateTime.now())
                .set(RepairOrder::getCost, dto.getCost())
                .set(RepairOrder::getCostBearer, dto.getCostBearer())
                .set(RepairOrder::getHandleRemark, dto.getHandleRemark())
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "工单状态已变更，请刷新后重试");
        }

        // 核心闭环：如果费用由租客承担(2)或共同承担(3)，发布事件创建账单
        // 解耦 RepairOrderService 与 RentBillService 的直接依赖
        // 注意：使用 dto.getCost() 而不是 order.getCost()，因为 order 对象是更新前的旧值
        BigDecimal cost = dto.getCost();
        BigDecimal tenantAmount = null;
        if (dto.getCostBearer() != null && cost != null && cost.compareTo(BigDecimal.ZERO) > 0) {
            if (dto.getCostBearer() == 2) {
                // 租客承担全额
                tenantAmount = cost;
            } else if (dto.getCostBearer() == 3) {
                // 共同承担，租客承担一半
                tenantAmount = cost.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
            }
            // costBearer == 1 (房东承担) 则 tenantAmount 保持 null，不创建账单
        }

        if (tenantAmount != null && tenantAmount.compareTo(BigDecimal.ZERO) > 0) {
            eventPublisher.publishEvent(new RepairCompletedEvent(
                    this,
                    order.getId(),
                    order.getAgreementId(),
                    order.getHouseId(),
                    order.getUserId(),
                    order.getLandlordId(),
                    tenantAmount,
                    order.getTitle()
            ));
        }

        sendRepairMessage(
                order.getUserId(),
                BIZ_TYPE_REPAIR_COMPLETED,
                "报修已完成",
                String.format("您的报修工单【%s】已完成，请及时查看并评价", order.getTitle()),
                order.getId()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejectOrder(Long id, RepairRejectDTO dto) {
        RepairOrder order = this.getById(id);
        if (order == null) throw new BusinessException(ResultCode.REPAIR_NOT_FOUND);

        Long userId = UserContext.getRequiredUserId();
        if (!order.getLandlordId().equals(userId)) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }
        if (order.getStatus() != RepairStatusEnum.WAIT_HANDLE) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "当前状态无法拒绝");
        }

        // 先标记关联图片为待删除，再清空工单中的图片字段，避免后续继续展示无效资源
        markOrderImagesToDelete(order.getImages());

        // 使用 CAS 条件更新，防止并发覆盖
        boolean updated = this.lambdaUpdate()
                .eq(RepairOrder::getId, id)
                .eq(RepairOrder::getStatus, RepairStatusEnum.WAIT_HANDLE)
                .set(RepairOrder::getStatus, RepairStatusEnum.REJECTED)
                .set(RepairOrder::getHandleTime, LocalDateTime.now())
                .set(RepairOrder::getHandleRemark, dto.getRejectReason())
                .set(RepairOrder::getImages, null)
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "工单状态已变更，请刷新后重试");
        }

        sendRepairMessage(
                order.getUserId(),
                BIZ_TYPE_REPAIR_REJECTED,
                "报修被拒绝",
                String.format("您的报修工单【%s】已被房东拒绝，原因：%s", order.getTitle(), dto.getRejectReason()),
                order.getId()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long id) {
        RepairOrder order = this.getById(id);
        if (order == null) throw new BusinessException(ResultCode.REPAIR_NOT_FOUND);

        Long userId = UserContext.getRequiredUserId();
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }

        if (order.getStatus() == RepairStatusEnum.COMPLETED
                || order.getStatus() == RepairStatusEnum.CANCELLED
                || order.getStatus() == RepairStatusEnum.REJECTED) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "当前状态不可取消");
        }

        markOrderImagesToDelete(order.getImages());

        // 使用 CAS 条件更新，防止并发覆盖（允许待处理或处理中的状态取消）
        boolean updated = this.lambdaUpdate()
                .eq(RepairOrder::getId, id)
                .in(RepairOrder::getStatus, RepairStatusEnum.WAIT_HANDLE, RepairStatusEnum.HANDLING)
                .set(RepairOrder::getStatus, RepairStatusEnum.CANCELLED)
                .set(RepairOrder::getImages, null)
                .update();

        if (!updated) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "工单状态已变更，请刷新后重试");
        }

        sendRepairMessage(
                order.getLandlordId(),
                BIZ_TYPE_REPAIR_CANCELLED,
                "报修已取消",
                String.format("租客已取消报修工单【%s】", order.getTitle()),
                order.getId()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rateOrder(Long id, Byte score) {
        RepairOrder order = this.getById(id);
        if (order == null) throw new BusinessException(ResultCode.REPAIR_NOT_FOUND);

        Long userId = UserContext.getRequiredUserId();
        if (!order.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NO_PERMISSION);
        }

        if (order.getStatus() != RepairStatusEnum.COMPLETED) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "只能评价已完成的工单");
        }
        if (order.getScore() != null) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "该工单已评价");
        }
        if (score == null || score < 1 || score > 5) {
            throw new BusinessException(ResultCode.PARAM_RANGE_ERROR, "评分范围为1-5");
        }

        order.setScore(score);
        this.updateById(order);

        sendRepairMessage(
                order.getLandlordId(),
                BIZ_TYPE_REPAIR_SCORED,
                "收到报修评价",
                String.format("您的报修工单【%s】收到租客评分：%s星", order.getTitle(), score),
                order.getId()
        );
    }

    @Override
    public IPage<RepairOrderVO> queryAdminPage(PageQuery pageQuery, Integer status, Byte type, String orderNo) {
        Page<RepairOrder> page = new Page<>(pageQuery.getPageNo(), pageQuery.getPageSize());
        String trimmedOrderNo = orderNo == null ? null : orderNo.trim();
        boolean hasOrderNo = trimmedOrderNo != null && !trimmedOrderNo.isBlank();
        LambdaQueryWrapper<RepairOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, RepairOrder::getStatus, status)
               .eq(type != null, RepairOrder::getType, type)
               .like(hasOrderNo, RepairOrder::getOrderNo, trimmedOrderNo)
               .orderByDesc(RepairOrder::getCreateTime);

        Page<RepairOrder> resultPage = this.page(page, wrapper);
        return convertToVO(resultPage);
    }

    /**
     * 同预约模块模式：消息先入库，事务提交后发 MQ，再由监听器做 WS 推送。
     */
    private void sendRepairMessage(Long receiverId, String bizType, String title, String content, Long repairOrderId) {
        notificationAppService.sendRepairMessage(receiverId, bizType, repairOrderId, title, content,
                messageId -> repairMessagePublisher.publishCreated(messageId));
    }

    private void markOrderImagesToDelete(String images) {
        if (images == null || images.isBlank()) {
            return;
        }
        List<String> fileIds = new ArrayList<>();
        String[] urls = images.split(",");
        for (String raw : urls) {
            String url = raw == null ? "" : raw.trim();
            if (url.isEmpty()) {
                continue;
            }
            FileDetail file = fileDetailService.getFileDetailByUrl(url);
            if (file != null && file.getId() != null && !file.getId().isBlank()) {
                fileIds.add(file.getId());
            }
        }
        if (fileIds.isEmpty()) {
            return;
        }
        List<String> distinctIds = fileIds.stream().distinct().toList();
        fileDetailService.lambdaUpdate()
                .in(FileDetail::getId, distinctIds)
                .set(FileDetail::getStatus, FileStatusEnum.TO_DELETE.getValue())
                .update();
    }
}
