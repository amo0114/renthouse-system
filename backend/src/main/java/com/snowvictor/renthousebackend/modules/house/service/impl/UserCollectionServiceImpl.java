package com.snowvictor.renthousebackend.modules.house.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.modules.house.dto.FavoritePageDTO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.entity.UserCollection;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.house.mapper.UserCollectionMapper;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.snowvictor.renthousebackend.modules.house.service.UserCollectionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.house.vo.FavoriteHouseVO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 用户收藏表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserCollectionServiceImpl extends ServiceImpl<UserCollectionMapper, UserCollection> implements UserCollectionService {

    private final HouseService houseService;
    private final SysUserService sysUserService;
    private final UserCollectionMapper userCollectionMapper;
    private final StringRedisTemplate stringRedisTemplate;


    /**
     * 判断用户是否收藏某房源
     *
     * @param userId  用户ID
     * @param houseId 房源ID
     * @return true(已收藏)/false(未收藏)
     */
    @Override
    public boolean isFavorited(Long userId, Long houseId) {
        return this.lambdaQuery()
                .eq(UserCollection::getUserId, userId)
                .eq(UserCollection::getHouseId, houseId)
                .exists();
    }

    /**
     * 批量查询用户是否收藏多个房源
     *
     * @param userId   用户ID
     * @param houseIds 房源ID列表
     * @return Map<houseId, isFavorited>
     */
    @Override
    public Map<Long, Boolean> batchGetFavoriteStatus(Long userId, List<Long> houseIds) {
        if (houseIds == null || houseIds.isEmpty()) {
            return Collections.emptyMap();
        }
        if (userId == null) {
            // 未登录用户，所有房源都未收藏
            return houseIds.stream().collect(Collectors.toMap(id -> id, id -> false));
        }

        // 查询用户已收藏的房源ID
        List<Long> favoritedHouseIds = this.lambdaQuery()
                .select(UserCollection::getHouseId)
                .eq(UserCollection::getUserId, userId)
                .in(UserCollection::getHouseId, houseIds)
                .list()
                .stream()
                .map(UserCollection::getHouseId)
                .collect(Collectors.toList());

        // 构建结果Map
        return houseIds.stream()
                .collect(Collectors.toMap(
                        houseId -> houseId,
                        houseId -> favoritedHouseIds.contains(houseId)
                ));
    }

    /**
     * 用户收藏房源(幂等操作)
     * 依赖数据库唯一索引 uk_uc_user_house(user_id, house_id) 保证数据一致性
     *
     * @param userId  用户ID
     * @param houseId 房源ID
     * @throws BusinessException 房源不存在时抛出
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addFavorite(Long userId, Long houseId) {
        try {
            // 校验房源存在性
            validateHouseExists(houseId);

            // 2. 尝试插入收藏记录,返回是否新增成功
            int affected = userCollectionMapper.insertOrUpdate(userId, houseId);
            // affected > 0 表示新增成功(1)或逻辑删除恢复成功(2)
            if (affected > 0){
                // 同步更新房源收藏数字段
                houseService.update(Wrappers.<House>lambdaUpdate()
                        .eq(House::getId,houseId)
                        .setSql("collect_count = collect_count + 1"));
                log.info("用户[{}]收藏房源[{}]成功)", userId, houseId);
                // 提交事务后再更新缓存,避免脏数据
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        syncRedisCache(userId,houseId,1);
                    }
                });
            }else {
                log.debug("用户[{}]已收藏房源[{}],幂等操作", userId, houseId);
            }

        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("收藏操作异常,用户[{}]房源[{}]", userId, houseId, e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR);
        }
    }


    /**
     * 取消收藏房源
     *
     * @param userId  用户ID
     * @param houseId 房源ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeFavorite(Long userId, Long houseId) {
        try {
            boolean removed = this.lambdaUpdate()
                    .eq(UserCollection::getUserId, userId)
                    .eq(UserCollection::getHouseId, houseId)
                    .remove();
            if (removed) {
                //计数-1
                houseService.update(Wrappers.<House>lambdaUpdate()
                        .eq(House::getId,houseId)
                        //收藏数不允许小于0
                        .gt(House::getCollectCount,0)
                        .setSql("collect_count = collect_count - 1"));
                log.info("用户[{}]取消收藏房源[{}]成功", userId, houseId);
                // 3. 事务提交后再更新缓存
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                syncRedisCache(userId, houseId,-1);
                            }
                        });
            }else{
                log.debug("用户[{}]取消收藏房源[{}],记录不存在(幂等操作)", userId, houseId);
            }
        } catch (Exception e) {
            log.error("取消收藏操作异常,用户[{}]房源[{}]", userId, houseId, e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR);
        }

    }

    /**
     * 我的收藏分页查询
     *
     * @param userId 用户id
     * @param dto    分页查询参数
     * @return 收藏房源分页列表
     */
    @Override
    public IPage<FavoriteHouseVO> pageFavorite(Long userId, FavoritePageDTO dto) {

        // 构建基础查询条件
        Page<UserCollection> page = new Page<>(dto.getPageNo(), dto.getPageSize());

        // 调用自定义Mapper方法进行关联查询
        IPage<FavoriteHouseVO> resultPage = userCollectionMapper.selectFavoriteHousePage(
                page,
                userId,
                dto.getKeyword(),
                dto.getAvailableStatus()
        );

        return resultPage;
    }

    /**
     * 统一的缓存更新方法
     */
    private void syncRedisCache(Long userId, Long houseId, int delta) {
        try {
            String collectCntKey = RedisKeyConstants.HOUSE_COLLECT_COUNT + houseId;
            String userCollectKey = RedisKeyConstants.USER_COLLECT_LIST + userId;
            String houseDetailKey = RedisKeyConstants.HOUSE_DETAIL + houseId;

            // 更新计数
            if (delta > 0) {
                stringRedisTemplate.opsForValue().increment(collectCntKey, delta);
                stringRedisTemplate.opsForSet().add(userCollectKey, String.valueOf(houseId));
            } else if (delta < 0) {
                //取消收藏
                Long count = stringRedisTemplate.opsForValue().decrement(collectCntKey, Math.abs(delta));
                if (count != null && count < 0) {
                    stringRedisTemplate.opsForValue().set(collectCntKey, "0");
                }
                stringRedisTemplate.opsForSet().remove(userCollectKey, String.valueOf(houseId));
            }

            // 删除详情缓存
            stringRedisTemplate.delete(houseDetailKey);

        } catch (Exception e) {
            log.error("同步Redis缓存失败, userId={}, houseId={}, delta={}", userId, houseId, delta, e);
        }
    }



    /**
     * House 实体转换为 FavoriteHouseVO
     */
    private FavoriteHouseVO convertToFavoriteVO(House house, LocalDateTime collectedTime, Map<Long, SysUser> landlordMap) {
        // 获取房东姓名
        String landlordName = null;
        if (house.getLandlordId() != null && landlordMap.containsKey(house.getLandlordId())) {
            SysUser landlord = landlordMap.get(house.getLandlordId());
            landlordName = landlord.getRealName() != null ? landlord.getRealName() : landlord.getNickname();
        }

        // 判断房源是否可用
        boolean available = house.getStatus() == HouseStatusEnum.PUBLISHED;

        // 获取状态描述
        String statusDesc = house.getStatus() != null ? house.getStatus().getName() : "未知";

        // 获取不可用原因
        String unavailableReason = null;
        if (!available) {
            if (house.getStatus() == HouseStatusEnum.OFF_SHELF) {
                unavailableReason = StrUtil.isNotBlank(house.getOfflineReason())
                        ? house.getOfflineReason()
                        : "房源已下架";
            } else if (house.getStatus() == HouseStatusEnum.AUDITING) {
                unavailableReason = StrUtil.isNotBlank(house.getAuditRemark())
                        ? house.getAuditRemark()
                        : "房源审核中";
            } else if (house.getStatus() == HouseStatusEnum.RENTED) {
                unavailableReason = "房源已出租";
            }
        }

        return FavoriteHouseVO.builder()
                .id(house.getId())
                .title(house.getTitle())
                .province(house.getProvince())
                .city(house.getCity())
                .district(house.getDistrict())
                .address(house.getAddress())
                .area(house.getArea())
                .rent(house.getRent())
                .coverUrl(house.getCoverUrl())
                .roomNum(house.getRoomNum())
                .hallNum(house.getHallNum())
                .toiletNum(house.getToiletNum())
                .collectedTime(collectedTime)
                .status(house.getStatus() != null ? house.getStatus().getCode().byteValue() : null)
                .statusDesc(statusDesc)
                .available(available)
                .unavailableReason(unavailableReason)
                .landlordName(landlordName)
                .build();
    }

    /**
     * 校验房源是否存在
     */
    private void validateHouseExists(Long houseId) {
        boolean exists = houseService.lambdaQuery()
                .eq(House::getId, houseId)
                .eq(House::getIsDeleted, 0)
                .exists();
        if (!exists) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }
    }
}
