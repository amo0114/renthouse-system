package com.snowvictor.renthousebackend.modules.house.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.lock.DistributedLockTemplate;
import com.snowvictor.renthousebackend.common.notification.NotificationAppService;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.appointment.publisher.AppointmentMessagePublisher;
import com.snowvictor.renthousebackend.modules.house.dto.HouseAuditDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HousePublishDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseUpdateDTO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseImageMapper;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseMapper;
import com.snowvictor.renthousebackend.modules.house.service.HouseCommandService;
import com.snowvictor.renthousebackend.modules.house.service.HouseImageService;
import com.snowvictor.renthousebackend.modules.house.support.HouseMediaUrlResolver;
import com.snowvictor.renthousebackend.modules.map.service.MapService;
import com.snowvictor.renthousebackend.modules.map.vo.MapGeocodeVO;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * 房源命令服务实现类
 *
 * <p>重构说明：
 * <ul>
 *   <li>从 HouseServiceImpl 中提取所有命令操作</li>
 *   <li>遵循 CQRS 模式，仅处理写操作</li>
 *   <li>所有命令操作需要事务保证</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Service
@Primary
@RequiredArgsConstructor
@Slf4j
public class HouseCommandServiceImpl extends ServiceImpl<HouseMapper, House> implements HouseCommandService {

    private static final String BIZ_TYPE_HOUSE_AUDIT_APPROVED = "HOUSE_AUDIT_APPROVED";
    private static final String BIZ_TYPE_HOUSE_AUDIT_REJECTED = "HOUSE_AUDIT_REJECTED";
    private static final String BIZ_TYPE_HOUSE_OFFLINE = "HOUSE_OFFLINE";

    private final HouseImageService houseImageService;
    private final HouseImageMapper houseImageMapper;
    private final FileUploadService fileUploadService;
    private final FileDetailService fileDetailService;
    private final StringRedisTemplate stringRedisTemplate;
    private final NotificationAppService notificationAppService;
    private final AppointmentMessagePublisher appointmentMessagePublisher;
    private final DistributedLockTemplate lockTemplate;
    private final PlatformTransactionManager transactionManager;
    private final HouseMediaUrlResolver houseMediaUrlResolver;
    private final MapService mapService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditHouse(Long id, HouseAuditDTO auditDTO) {
        // 1. 查询房源（使用继承自 ServiceImpl 的方法）
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }

        // 2. 校验状态 - 只有审核中的房源才能审核
        if (house.getStatus() != HouseStatusEnum.AUDITING) {
            throw new BusinessException("当前房源状态不允许审核");
        }

        // 3. 解析审核结果
        HouseStatusEnum newStatus = HouseStatusEnum.fromCode(auditDTO.getStatus().intValue());

        // 4. 校验审核拒绝必须填写原因
        boolean isRejected = (newStatus == HouseStatusEnum.OFF_SHELF);
        if (isRejected && StrUtil.isBlank(auditDTO.getAuditRemark())) {
            throw new BusinessException("审核拒绝必须填写原因");
        }

        // 5. 更新状态
        house.setStatus(newStatus);
        house.setAuditRemark(auditDTO.getAuditRemark());
        this.updateById(house);

        // 6. 发送消息通知房东
        sendAuditNotification(house, newStatus, auditDTO.getAuditRemark());

        // 7. 延迟到事务提交后清除缓存，避免并发读回填脏缓存
        deferClearHouseCache(id);

        log.info("房源审核完成: houseId={}, status={}, landlordId={}", id, newStatus, house.getLandlordId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offlineHouse(Long id, String offlineReason) {
        // 1. 查询房源（使用继承自 ServiceImpl 的方法）
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException("房源不存在");
        }

        // 2. 校验状态 - 审核中的房源不能下架(应该走审核拒绝流程)
        if (house.getStatus() == HouseStatusEnum.AUDITING) {
            throw new BusinessException("审核中的房源不能下架，请使用审核拒绝功能");
        }

        // 3. 已下架的房源不能重复下架
        if (house.getStatus() == HouseStatusEnum.OFF_SHELF) {
            throw new BusinessException("房源已下架，无需重复操作");
        }

        // 4. 仅允许已发布和已租出状态的房源下架
        if (house.getStatus() != HouseStatusEnum.PUBLISHED && house.getStatus() != HouseStatusEnum.RENTED) {
            throw new BusinessException("当前房源状态不允许下架");
        }

        // 5. 更新状态为已下架
        house.setStatus(HouseStatusEnum.OFF_SHELF);
        house.setOfflineReason(offlineReason);
        boolean success = this.updateById(house);
        if (!success) {
            throw new BusinessException("下架失败，请重试");
        }

        // 6. 发送消息通知房东
        sendOfflineNotification(house, offlineReason);

        // 7. 延迟到事务提交后清除缓存，避免并发读回填脏缓存
        deferClearHouseCache(id);

        log.info("管理员下架房源成功: houseId={}, reason={}, landlordId={}", id, offlineReason, house.getLandlordId());
    }

    @Override
    public void toggleStatus(Long id) {
        // 分布式锁在事务外获取，避免锁释放后事务未提交导致的幻读问题
        String lockKey = "lock:house:status:" + id;
        lockTemplate.executeWithLock(lockKey, Duration.ofSeconds(5), Duration.ofSeconds(30),
                () -> executeInTransaction(() -> toggleStatusInTransaction(id)));
    }

    /**
     * 房源状态切换的内部事务方法
     */
    private void toggleStatusInTransaction(Long id) {
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }

        // 权限校验：仅房东可操作
        if (!UserContext.getRequiredUserId().equals(house.getLandlordId())) {
            throw new BusinessException(ResultCode.HOUSE_NO_PERMISSION);
        }

        // 根据当前状态切换
        if (house.getStatus() == HouseStatusEnum.PUBLISHED) {
            // 已发布 → 下架
            house.setStatus(HouseStatusEnum.OFF_SHELF);
            this.updateById(house);
        } else if (house.getStatus() == HouseStatusEnum.OFF_SHELF) {
            // 已下架 → 申请上架(状态变为审核中,需要管理员重新审核)
            house.setStatus(HouseStatusEnum.AUDITING);
            house.setAuditRemark(null);
            this.updateById(house);
        } else {
            // 其他状态不允许操作
            throw new BusinessException("当前房源状态不允许上下架操作");
        }

        // 延迟到事务提交后清除缓存，避免并发读回填脏缓存
        deferClearHouseCache(id);

        log.info("房东切换房源状态: houseId={}, newStatus={}", id, house.getStatus());
    }

    @Override
    public void deleteHouse(Long id) {
        // 分布式锁在事务外获取，避免锁释放后事务未提交导致的幻读问题
        String lockKey = "lock:house:delete:" + id;
        lockTemplate.executeWithLock(lockKey, Duration.ofSeconds(5), Duration.ofSeconds(30),
                () -> executeInTransaction(() -> deleteHouseInTransaction(id)));
    }

    /**
     * 删除房源的内部事务方法
     */
    private void deleteHouseInTransaction(Long id) {
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }

        // 权限校验：仅房东可删除
        if (!UserContext.getRequiredUserId().equals(house.getLandlordId())) {
            throw new BusinessException(ResultCode.HOUSE_NO_PERMISSION);
        }

        // A. 查询关联图片
        List<HouseImage> images = houseImageService.lambdaQuery()
                .eq(HouseImage::getHouseId, id)
                .list();

        // 逻辑删除房源
        this.removeById(id);

        // 逻辑删除关联的房源图片
        LambdaQueryWrapper<HouseImage> imageWrapper = new LambdaQueryWrapper<>();
        imageWrapper.eq(HouseImage::getHouseId, id);
        houseImageMapper.delete(imageWrapper);

        // B. 延迟到事务提交后发送文件删除消息，避免事务回滚后文件已被删除
        if (!images.isEmpty()) {
            List<String> fileIds = images.stream()
                    .map(img -> StrUtil.isNotBlank(img.getFileId()) ? img.getFileId() : img.getImgUrl())
                    .toList();

            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        for (String fileId : fileIds) {
                            try {
                                fileUploadService.removeFileAsync(fileId);
                            } catch (Exception e) {
                                log.error("删除文件失败: fileId={}", fileId, e);
                            }
                        }
                    }
                });
            } else {
                // 没有活跃事务，直接执行
                for (String fileId : fileIds) {
                    fileUploadService.removeFileAsync(fileId);
                }
            }
        }

        // 延迟到事务提交后清除缓存，避免并发读回填脏缓存
        deferClearHouseCache(id);

        log.info("删除房源成功: houseId={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishHouse(HousePublishDTO housePublishDTO) {
        log.info("接收到的信息为:{}", housePublishDTO);

        HouseMediaUrlResolver.PreparedHouseMedia preparedMedia = houseMediaUrlResolver.prepareForStorage(
                housePublishDTO.getImageUrls(),
                housePublishDTO.getImageIds(),
                housePublishDTO.getCoverUrl()
        );

        House house = BeanUtil.copyProperties(housePublishDTO, House.class);
        house.setCoverUrl(preparedMedia.coverUrl());
        // 补全基础属性,新增房源默认状态应为审核中
        house.setStatus(HouseStatusEnum.AUDITING);
        // 设置房东id
        house.setLandlordId(UserContext.getUserId());
        // 兜底地理编码：DTO 不携带坐标，根据地址转换为经纬度
        enrichGeocodeIfNeeded(house, null,
                housePublishDTO.getProvince(), housePublishDTO.getCity(),
                housePublishDTO.getDistrict(), housePublishDTO.getAddress());
        // 新增房源（使用继承自 ServiceImpl 的方法）
        this.save(house);
        Long houseId = house.getId();

        // 新增房源配套图片
        List<String> urls = preparedMedia.imageUrls();
        List<String> ids = preparedMedia.imageIds();
        boolean hasIds = (ids != null && ids.size() >= urls.size()); // 简单校验，假设前端按顺序传

        List<HouseImage> images = IntStream.range(0, urls.size())
                .mapToObj(i -> {
                    HouseImage img = new HouseImage();
                    img.setHouseId(houseId);
                    img.setImgUrl(urls.get(i));
                    if (hasIds) {
                        img.setFileId(ids.get(i));
                    }
                    img.setSort(i);
                    img.setImgType((byte) 1);
                    return img;
                })
                .toList();
        houseImageService.saveBatch(images);

        // 绑定图片文件
        if (hasIds) {
            // 过滤掉 null/empty 的 id
            List<String> validIds = ids.stream().filter(StrUtil::isNotBlank).toList();
            if (!validIds.isEmpty()) {
                fileUploadService.bindFiles(validIds, String.valueOf(houseId), "HOUSE");
            }
            if (validIds.size() < urls.size()) {
                bindHouseImages(houseId, urls);
            }
        } else {
            // 降级：使用 URL 反查 ID 绑定
            bindHouseImages(houseId, urls);
        }

        // 延迟到事务提交后清除缓存，避免并发读回填脏缓存
        deferClearHouseCache(houseId);

        log.info("发布房源成功: houseId={}, landlordId={}", houseId, UserContext.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateHouse(Long id, HouseUpdateDTO houseUpdateDTO) {
        // 1. 校验房源存在性和权限（使用继承自 ServiceImpl 的方法）
        House house = this.getById(id);
        if (house == null) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }
        // 使用 getRequiredUserId 避免未登录时 NPE
        if (!UserContext.getRequiredUserId().equals(house.getLandlordId())) {
            throw new BusinessException(ResultCode.HOUSE_NO_PERMISSION);
        }

        HouseMediaUrlResolver.PreparedHouseMedia preparedMedia = houseMediaUrlResolver.prepareForStorage(
                houseUpdateDTO.getImageUrls(),
                houseUpdateDTO.getImageIds(),
                houseUpdateDTO.getCoverUrl()
        );

        // 2. 全量更新房源信息
        House updateHouse = BeanUtil.copyProperties(houseUpdateDTO, House.class);
        updateHouse.setId(id);
        updateHouse.setLandlordId(house.getLandlordId()); // 保持不变
        updateHouse.setStatus(HouseStatusEnum.AUDITING);   // 重新审核
        updateHouse.setAuditRemark(null);                  // 清空审核备注
        updateHouse.setCoverUrl(preparedMedia.coverUrl());
        // 兜底地理编码：地址变更或旧坐标为空时重新拉取
        enrichGeocodeIfNeeded(updateHouse, house,
                houseUpdateDTO.getProvince(), houseUpdateDTO.getCity(),
                houseUpdateDTO.getDistrict(), houseUpdateDTO.getAddress());

        boolean success = this.updateById(updateHouse);
        if (!success) {
            throw new BusinessException("房源更新失败，请重试");
        }

        // 3. 全量更新房源图片（先删后增）
        updateHouseImages(id, preparedMedia.imageUrls(), preparedMedia.imageIds());

        // 4. 重新绑定新上传的图片
        if (preparedMedia.imageIds() != null && !preparedMedia.imageIds().isEmpty()) {
            List<String> validIds = preparedMedia.imageIds().stream().filter(StrUtil::isNotBlank).toList();
            if (!validIds.isEmpty()) {
                fileUploadService.bindFiles(validIds, String.valueOf(id), "HOUSE");
            }
            if (validIds.size() < preparedMedia.imageUrls().size()) {
                bindHouseImages(id, preparedMedia.imageUrls());
            }
        } else {
            bindHouseImages(id, preparedMedia.imageUrls());
        }

        // 延迟到事务提交后清除缓存，避免并发读回填脏缓存
        deferClearHouseCache(id);

        log.info("房东更新房源成功: houseId={}, landlordId={}", id, UserContext.getUserId());
    }

    // ==================== 私有方法 ====================

    /**
     * 兜底地理编码：将地址转换为经纬度并写入 target。
     *
     * <p>策略：
     * <ul>
     *   <li>发布场景（existing == null）：始终调用 geocode</li>
     *   <li>更新场景：地址未变且旧坐标完整时复用旧坐标，否则重新 geocode</li>
     *   <li>失败静默：记录日志但不抛异常，房源仍可保存（坐标留空）</li>
     * </ul>
     */
    private void enrichGeocodeIfNeeded(House target, House existing,
                                       String province, String city,
                                       String district, String address) {
        String newAddress = StrUtil.nullToEmpty(province)
                + StrUtil.nullToEmpty(city)
                + StrUtil.nullToEmpty(district)
                + StrUtil.nullToEmpty(address);
        if (StrUtil.isBlank(newAddress)) {
            return;
        }

        if (existing != null) {
            String oldAddress = StrUtil.nullToEmpty(existing.getProvince())
                    + StrUtil.nullToEmpty(existing.getCity())
                    + StrUtil.nullToEmpty(existing.getDistrict())
                    + StrUtil.nullToEmpty(existing.getAddress());
            boolean addressUnchanged = newAddress.equals(oldAddress);
            boolean hasOldCoords = existing.getLongitude() != null && existing.getLatitude() != null;
            if (addressUnchanged && hasOldCoords) {
                // 复用已有坐标，避免不必要的高德 API 调用
                target.setLongitude(existing.getLongitude());
                target.setLatitude(existing.getLatitude());
                return;
            }
        }

        try {
            MapGeocodeVO coord = mapService.geocode(newAddress);
            if (coord != null && coord.getLng() != null && coord.getLat() != null) {
                target.setLongitude(coord.getLng());
                target.setLatitude(coord.getLat());
                log.info("[HOUSE-GEOCODE] success address={} -> ({},{})",
                        newAddress, coord.getLng(), coord.getLat());
            } else {
                log.warn("[HOUSE-GEOCODE] no result address={}", newAddress);
            }
        } catch (Exception e) {
            log.warn("[HOUSE-GEOCODE] failure address={}", newAddress, e);
            // 不抛出：geocode 失败不应阻断发布/更新主流程
        }
    }

    /**
     * 绑定房源图片到业务对象
     */
    private void bindHouseImages(Long houseId, List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return;
        }

        // 1. 根据 URL 查找对应的 FileDetail ID
        List<String> fileIds = new ArrayList<>();
        for (String url : urls) {
            FileDetail fileDetail = fileDetailService.getFileDetailByUrl(url);
            if (fileDetail != null) {
                fileIds.add(fileDetail.getId());
            }
        }

        // 2. 调用绑定服务
        if (!fileIds.isEmpty()) {
            fileUploadService.bindFiles(fileIds, String.valueOf(houseId), "HOUSE");
        }
    }

    /**
     * 全量更新房源图片
     */
    private void updateHouseImages(Long houseId, List<String> imageUrls, List<String> imageIds) {
        // 1. 获取库中旧图片
        List<HouseImage> oldImages = houseImageService.lambdaQuery()
                .eq(HouseImage::getHouseId, houseId)
                .eq(HouseImage::getImgType, (byte) 1)
                .list();

        // 2. 构建旧图映射 Map<Url, HouseImage>
        Map<String, HouseImage> oldImageMap = oldImages.stream()
                .collect(Collectors.toMap(HouseImage::getImgUrl, img -> img, (v1, v2) -> v1));

        // 3. 准备新图片列表 (清洗重复)
        List<String> cleanUrls = (imageUrls == null) ? new ArrayList<>() : imageUrls.stream()
                .filter(StrUtil::isNotBlank)
                .map(String::trim)
                .distinct()
                .limit(20)
                .toList();

        // 4. 计算需要删除的图片
        List<HouseImage> toDeleteImages = oldImages.stream()
                .filter(oldImg -> !cleanUrls.contains(oldImg.getImgUrl()))
                .toList();

        // 5. 先执行数据库删除
        houseImageService.lambdaUpdate()
                .eq(HouseImage::getHouseId, houseId)
                .eq(HouseImage::getImgType, (byte) 1)
                .remove();

        // 6. 延迟到事务提交后发送文件删除消息，避免事务回滚后文件已被删除
        if (!toDeleteImages.isEmpty()) {
            List<String> fileIdsToDelete = toDeleteImages.stream()
                    .map(img -> StrUtil.isNotBlank(img.getFileId()) ? img.getFileId() : img.getImgUrl())
                    .toList();

            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        for (String fileId : fileIdsToDelete) {
                            try {
                                fileUploadService.removeFileAsync(fileId);
                            } catch (Exception e) {
                                log.error("删除文件失败: fileId={}", fileId, e);
                            }
                        }
                    }
                });
            } else {
                // 没有活跃事务，直接执行
                for (String fileId : fileIdsToDelete) {
                    fileUploadService.removeFileAsync(fileId);
                }
            }
        }

        // 7. 插入新记录
        if (!cleanUrls.isEmpty()) {
            boolean hasIds = (imageIds != null && imageIds.size() >= cleanUrls.size());

            List<HouseImage> newImages = IntStream.range(0, cleanUrls.size())
                    .mapToObj(i -> {
                        String url = cleanUrls.get(i);
                        HouseImage img = new HouseImage();
                        img.setHouseId(houseId);
                        img.setImgUrl(url);
                        img.setSort(i);
                        img.setImgType((byte) 1);

                        // 尝试设置 fileId
                        if (hasIds && StrUtil.isNotBlank(imageIds.get(i))) {
                            img.setFileId(imageIds.get(i));
                        } else if (oldImageMap.containsKey(url)) {
                            HouseImage oldImg = oldImageMap.get(url);
                            img.setFileId(oldImg.getFileId());
                        }

                        return img;
                    })
                    .toList();
            houseImageService.saveBatch(newImages);
        }
    }

    /**
     * 发送审核结果通知给房东
     */
    private void sendAuditNotification(House house, HouseStatusEnum auditStatus, String auditRemark) {
        String title;
        String content;

        if (auditStatus == HouseStatusEnum.PUBLISHED) {
            title = "房源审核通过";
            content = String.format("您的房源《%s》已通过审核，现已发布上线", house.getTitle());
            sendHouseMessage(house.getLandlordId(), BIZ_TYPE_HOUSE_AUDIT_APPROVED, title, content, house.getId());
        } else if (auditStatus == HouseStatusEnum.OFF_SHELF) {
            title = "房源审核未通过";
            content = String.format("很抱歉，您的房源《%s》审核未通过", house.getTitle());
            if (StrUtil.isNotBlank(auditRemark)) {
                content += "，原因：" + auditRemark;
            }
            sendHouseMessage(house.getLandlordId(), BIZ_TYPE_HOUSE_AUDIT_REJECTED, title, content, house.getId());
        } else {
            return;
        }
    }

    /**
     * 发送下架通知给房东
     */
    private void sendOfflineNotification(House house, String offlineReason) {
        String title = "房源已被下架";
        String content = String.format("您的房源《%s》已被管理员下架", house.getTitle());

        if (StrUtil.isNotBlank(offlineReason)) {
            content += "，原因：" + offlineReason;
        }

        sendHouseMessage(house.getLandlordId(), BIZ_TYPE_HOUSE_OFFLINE, title, content, house.getId());
    }

    /**
     * 发送房源相关消息
     */
    private void sendHouseMessage(Long receiverId, String bizType, String title, String content, Long houseId) {
        notificationAppService.sendHouseMessage(receiverId, bizType, houseId, title, content,
                messageId -> appointmentMessagePublisher.publishCreated(messageId));
    }

    /**
     * 清除房源详情缓存
     */
    private void clearHouseDetailCache(Long houseId) {
        if (houseId != null) {
            stringRedisTemplate.delete(RedisKeyConstants.HOUSE_DETAIL + houseId);
        }
    }

    /**
     * 清除房源列表第一页缓存
     */
    private void clearHouseListCache() {
        try {
            String pattern = RedisKeyConstants.HOUSE_LIST_FIRST_PAGE + "*";
            Set<String> keys = stringRedisTemplate.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
                log.debug("清除房源列表缓存: count={}", keys.size());
            }
        } catch (Exception e) {
            log.warn("清除房源列表缓存失败", e);
        }
    }

    /**
     * 清除房源相关所有缓存
     */
    private void clearHouseCache(Long houseId) {
        clearHouseDetailCache(houseId);
        clearHouseListCache();
    }

    /**
     * 延迟到事务提交后清除缓存，避免并发读在事务提交前读到旧值并回填缓存
     */
    private void deferClearHouseCache(Long houseId) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        clearHouseCache(houseId);
                    } catch (Exception e) {
                        log.warn("清除房源缓存失败: houseId={}", houseId, e);
                    }
                }
            });
        } else {
            // 没有活跃事务，直接执行
            clearHouseCache(houseId);
        }
    }

    /**
     * 在事务中执行操作
     */
    private void executeInTransaction(Runnable action) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> action.run());
    }
}
