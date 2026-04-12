package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminHousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.cache.HouseDetailCacheManager;
import com.snowvictor.renthousebackend.modules.house.dto.*;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseImageMapper;
import com.snowvictor.renthousebackend.modules.house.service.*;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysDictService;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.DictItemVO;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.ServletUtils;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;
import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 房源查询服务实现类
 *
 * <p>重构说明：
 * <ul>
 *   <li>从 HouseServiceImpl 中提取所有查询操作</li>
 *   <li>注入 HouseDetailCacheManager 管理缓存</li>
 *   <li>遵循 CQRS 模式，仅处理读操作</li>
 * </ul>
 *
 * @author MoYuan
 * @since 2026-03-25
 */
@Service
@Primary
@RequiredArgsConstructor
@Slf4j
public class HouseQueryServiceImpl implements HouseQueryService {

    private final HouseService houseService;
    private final SysUserService sysUserService;
    private final HouseImageMapper houseImageMapper;
    private final SysDictService sysDictService;
    private final HouseDetailCacheManager cacheManager;
    private final StringRedisTemplate stringRedisTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final BrowsingHistoryRecordService browsingHistoryRecordService;

    @Override
    public CursorPageResult<HousePageVO> pageForUserCursor(HouseUserCursorQueryDTO queryDTO) {
        return houseService.pageForUserCursor(queryDTO);
    }

    @Override
    public IPage<HousePageVO> pageForLandlord(HouseLandlordPageQueryDTO queryDTO) {
        return houseService.pageForLandlord(queryDTO);
    }

    @Override
    public IPage<HousePageVO> pageForAdmin(AdminHousePageQueryDTO queryDTO) {
        return houseService.pageForAdmin(queryDTO);
    }

    @Override
    public HouseDetailVO getDetail(Long id) {
        // 1. 尝试从缓存获取
        Optional<HouseDetailVO> cached = cacheManager.getFromCache(id);
        if (cached.isPresent()) {
            HouseDetailVO detail = cached.get();
            // 补丁缓存中可能缺失的新字段
            patchDetailFields(detail);
            // 合并浏览量增量
            mergeViewCountDelta(detail);
            // 异步记录浏览
            asyncRecordView(id);
            asyncRecordBrowsingHistory(id);
            return detail;
        }

        // 2. 查询数据库
        House house = houseService.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            cacheManager.cacheNullValue(id);
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }

        // 3. 构建详情
        HouseDetailVO vo = buildDetailFromDatabase(house);

        // 4. 保存到缓存
        cacheManager.saveToCache(id, vo);

        // 5. 异步记录浏览
        asyncRecordView(id);
        asyncRecordBrowsingHistory(id);

        return vo;
    }

    @Override
    public List<HousePageVO> getNearbyHouses(NearbyHouseQueryDTO queryDTO) {
        return houseService.getNearbyHouses(queryDTO);
    }

    // ==================== 私有方法 ====================

    /**
     * 补丁详情中可能缺失的新字段
     */
    private void patchDetailFields(HouseDetailVO detail) {
        boolean patched = false;
        if (detail.getTags() == null) {
            detail.setTags(generateHouseTags(buildHouseFromDetail(detail)));
            patched = true;
        }
        if (detail.getHouseTypeLabel() == null) {
            detail.setHouseTypeLabel(resolveHouseTypeLabel(detail.getHouseType()));
            patched = true;
        }
        if (patched) {
            cacheManager.patchCache(detail.getId(), d -> {
                d.setTags(detail.getTags());
                d.setHouseTypeLabel(detail.getHouseTypeLabel());
            });
        }
    }

    /**
     * 合并 Redis 中的浏览量增量
     */
    private void mergeViewCountDelta(HouseDetailVO vo) {
        if (vo == null || vo.getId() == null) return;
        try {
            long pendingDelta = 0L;
            String deltaStr = stringRedisTemplate.opsForValue().get(RedisKeyConstants.HOUSE_VIEW_DELTA + vo.getId());
            if (StrUtil.isNotBlank(deltaStr)) {
                pendingDelta += Long.parseLong(deltaStr);
            }
            if (pendingDelta != 0L) {
                long currentCount = vo.getViewCount() != null ? vo.getViewCount() : 0L;
                vo.setViewCount((int) (currentCount + pendingDelta));
            }
        } catch (Exception e) {
            log.warn("合并浏览量增量失败: houseId={}", vo.getId(), e);
        }
    }

    /**
     * 从数据库构建详情
     */
    private HouseDetailVO buildDetailFromDatabase(House house) {
        // 查询房东信息
        SysUser landlord = sysUserService.getById(house.getLandlordId());

        // 查询房源图片
        LambdaQueryWrapper<HouseImage> imageWrapper = new LambdaQueryWrapper<>();
        imageWrapper.eq(HouseImage::getHouseId, house.getId())
                .orderByAsc(HouseImage::getSort);
        List<HouseImage> houseImages = houseImageMapper.selectList(imageWrapper);
        List<String> imageUrls = houseImages.stream()
                .map(HouseImage::getImgUrl)
                .toList();
        List<String> imageIds = houseImages.stream()
                .map(HouseImage::getFileId)
                .toList();

        // 构建详情 VO
        HouseDetailVO vo = BeanUtil.copyProperties(house, HouseDetailVO.class);
        vo.setMonthlyRent(house.getRent());
        vo.setStatus(house.getStatus() != null ? house.getStatus().getCode().byteValue() : null);

        // 字典翻译
        vo.setOrientationLabel(translateDict("orientation", house.getOrientation()));
        vo.setDecorationLabel(translateDict("decoration", house.getDecoration()));
        vo.setPayMethodLabel(translateDict("pay_method", house.getPayMethod()));
        vo.setRentTypeLabel(house.getRentType() != null ? (house.getRentType() == 1 ? "整租" : "合租") : null);
        vo.setHouseTypeLabel(resolveHouseTypeLabel(house.getHouseType()));
        vo.setFacilities(translateFacilities(house.getFacilities()));
        vo.setTags(generateHouseTags(house));

        // 地铁信息预留字段
        vo.setSubwayStation(null);
        vo.setSubwayDistance(null);

        // 设置房东信息
        if (landlord != null) {
            HouseDetailVO.LandlordInfo landlordInfo = new HouseDetailVO.LandlordInfo();
            landlordInfo.setName(landlord.getRealName() != null ? landlord.getRealName() : landlord.getNickname());
            landlordInfo.setMobile(landlord.getMobile());
            landlordInfo.setAvatar(landlord.getAvatar());
            vo.setLandlord(landlordInfo);
        }

        // 设置房源图片
        vo.setImages(imageUrls);
        vo.setImageIds(imageIds);

        // 回填 Redis 中的收藏计数
        String collectCntKey = RedisKeyConstants.HOUSE_COLLECT_COUNT + house.getId();
        stringRedisTemplate.opsForValue().setIfAbsent(collectCntKey, String.valueOf(house.getCollectCount()));

        // 合并浏览量增量
        mergeViewCountDelta(vo);

        return vo;
    }

    /**
     * 异步记录房源浏览量
     */
    private void asyncRecordView(Long houseId) {
        try {
            String visitorId;
            if (StpUtil.isLogin()) {
                visitorId = String.valueOf(StpUtil.getLoginIdAsLong());
            } else {
                String clientIp = ServletUtils.getClientIp();
                String userAgent = ServletUtils.getUserAgent();
                String rawIdentity = clientIp + "|" + (userAgent != null ? userAgent : "");
                visitorId = "anon:" + DigestUtil.md5Hex(rawIdentity);
            }

            Map<String, Object> msg = new HashMap<>();
            msg.put("houseId", houseId);
            msg.put("visitorId", visitorId);
            msg.put("isAnonymous", !StpUtil.isLogin());
            rabbitTemplate.convertAndSend(
                    MqConstants.HOUSE_EXCHANGE,
                    MqConstants.HOUSE_VIEW_ROUTING_KEY,
                    msg
            );
        } catch (Exception e) {
            log.error("异步记录房源浏览量失败: houseId={}", houseId, e);
        }
    }

    /**
     * 异步记录浏览历史
     */
    private void asyncRecordBrowsingHistory(Long houseId) {
        try {
            if (!StpUtil.isLogin()) return;
            Long userId = StpUtil.getLoginIdAsLong();
            browsingHistoryRecordService.record(userId, houseId);
        } catch (Exception e) {
            log.warn("记录浏览历史失败: houseId={}", houseId, e);
        }
    }

    /**
     * 字典 value 翻译为 label
     */
    private String translateDict(String dictCode, String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        List<DictItemVO> dictList = sysDictService.listByCode(dictCode);
        return dictList.stream()
                .filter(d -> value.equals(d.getValue()))
                .findFirst()
                .map(DictItemVO::getLabel)
                .orElse(value);
    }

    /**
     * 翻译配套设施列表
     */
    private List<String> translateFacilities(List<String> facilities) {
        if (facilities == null || facilities.isEmpty()) {
            return new ArrayList<>();
        }
        List<DictItemVO> facilityDict = sysDictService.listByCode("facility");
        Map<String, String> valueToLabelMap = facilityDict.stream()
                .collect(Collectors.toMap(d -> String.valueOf(d.getValue()), DictItemVO::getLabel));

        return facilities.stream()
                .map(v -> valueToLabelMap.getOrDefault(v, v))
                .collect(Collectors.toList());
    }

    /**
     * 生成房源标签
     */
    private List<String> generateHouseTags(House house) {
        List<String> tags = new ArrayList<>();

        String orientationLabel = translateDict("orientation", house.getOrientation());
        if (StrUtil.isNotBlank(orientationLabel)) {
            if (orientationLabel.contains("南")) {
                addTagIfAbsent(tags, "朝南");
            } else if (orientationLabel.contains("东")) {
                addTagIfAbsent(tags, "朝东");
            } else if (orientationLabel.contains("西")) {
                addTagIfAbsent(tags, "朝西");
            } else if (orientationLabel.contains("北")) {
                addTagIfAbsent(tags, "朝北");
            }
        }

        Integer floor = house.getFloor();
        Integer totalFloor = house.getTotalFloor();
        if (floor != null && totalFloor != null && totalFloor > 0) {
            double ratio = (double) floor / totalFloor;
            if (ratio >= 0.7) {
                addTagIfAbsent(tags, "高楼层");
            } else if (ratio <= 0.3) {
                addTagIfAbsent(tags, "低楼层");
            } else {
                addTagIfAbsent(tags, "中层");
            }
        }

        String decorationLabel = translateDict("decoration", house.getDecoration());
        if (StrUtil.isNotBlank(decorationLabel)) {
            if (decorationLabel.contains("精装") || decorationLabel.contains("豪装")) {
                addTagIfAbsent(tags, "精装修");
            } else if (decorationLabel.contains("简装")) {
                addTagIfAbsent(tags, "简装修");
            }
        }

        List<String> facilityLabels = translateFacilities(house.getFacilities());
        if (!facilityLabels.isEmpty()) {
            List<String> hotFacilities = List.of("空调", "冰箱", "洗衣机", "热水器", "宽带", "电梯");
            for (String facility : hotFacilities) {
                if (facilityLabels.contains(facility)) {
                    addTagIfAbsent(tags, facility);
                }
            }
        }

        return tags.size() > 3 ? tags.subList(0, 3) : tags;
    }

    private void addTagIfAbsent(List<String> tags, String tag) {
        if (tags.size() < 5 && !tags.contains(tag)) {
            tags.add(tag);
        }
    }

    /**
     * 解析房源类型标签
     */
    private String resolveHouseTypeLabel(Byte houseType) {
        if (houseType == null) return null;
        return switch (houseType) {
            case 1 -> "公寓";
            case 2 -> "住宅";
            case 3 -> "别墅";
            case 4 -> "商铺";
            default -> "其他";
        };
    }

    /**
     * 从详情构建房源实体（简化版）
     */
    private House buildHouseFromDetail(HouseDetailVO detail) {
        House house = new House();
        house.setId(detail.getId());
        house.setHouseType(detail.getHouseType());
        house.setRent(detail.getMonthlyRent());
        house.setOrientation(detail.getOrientation());
        house.setDecoration(detail.getDecoration());
        house.setPayMethod(detail.getPayMethod());
        house.setRentType(detail.getRentType());
        house.setFloor(detail.getFloor());
        house.setTotalFloor(detail.getTotalFloor());
        house.setFacilities(detail.getFacilities());
        return house;
    }
}
