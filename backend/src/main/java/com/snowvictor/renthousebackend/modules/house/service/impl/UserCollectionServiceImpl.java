package com.snowvictor.renthousebackend.modules.house.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

            userCollectionMapper.upsertFavorite(userId, houseId);
            log.info("用户[{}]收藏房源[{}]成功)", userId, houseId);

        } catch (DuplicateKeyException e) {
            // 重复收藏视为幂等操作,不抛出异常
            log.debug("用户[{}]重复收藏房源[{}],操作幂等", userId, houseId);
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
        boolean removed = this.lambdaUpdate()
                .eq(UserCollection::getUserId, userId)
                .eq(UserCollection::getHouseId, houseId)
                .remove();

        if (removed) {
            log.info("用户[{}]取消收藏房源[{}]成功", userId, houseId);
        } else {
            log.debug("用户[{}]取消收藏房源[{}],记录不存在", userId, houseId);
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
        // 1. 查询收藏记录(分页)
        Page<UserCollection> collectionPage = this.lambdaQuery()
                .select(UserCollection::getHouseId, UserCollection::getCreateTime)
                .eq(UserCollection::getUserId, userId)
                .orderByDesc(UserCollection::getCreateTime)
                .page(new Page<>(dto.getPageNo(), dto.getPageSize()));

        if (collectionPage.getRecords().isEmpty()) {
            return new Page<>(dto.getPageNo(), dto.getPageSize(), 0);
        }

        // 2. 获取房源ID列表和收藏时间映射
        List<Long> houseIds = collectionPage.getRecords().stream()
                .map(UserCollection::getHouseId)
                .toList();

        Map<Long, LocalDateTime> collectTimeMap = collectionPage.getRecords().stream()
                .collect(Collectors.toMap(
                        UserCollection::getHouseId,
                        UserCollection::getCreateTime
                ));

        // 3. 批量查询房源信息(包含所有状态/审核中的不允许出现在收藏中)
        LambdaQueryWrapper<House> houseQuery = new LambdaQueryWrapper<>();
        houseQuery.in(House::getId, houseIds)
                .eq(House::getIsDeleted, 0)
                .ne(House::getStatus, HouseStatusEnum.AUDITING);;

        // 关键词过滤
        if (StrUtil.isNotBlank(dto.getKeyword())) {
            String keyword = dto.getKeyword().trim();
            houseQuery.and(wrapper ->
                    wrapper.like(House::getTitle, keyword)
                            .or()
                            .like(House::getAddress, keyword));
        }

        // 状态过滤: 1-可用(已发布), 0-不可用(非发布状态)
        if (dto.getAvailableStatus() != null) {
            if (dto.getAvailableStatus() == 1) {
                houseQuery.eq(House::getStatus, HouseStatusEnum.PUBLISHED);
            } else {
                houseQuery.ne(House::getStatus, HouseStatusEnum.PUBLISHED);
            }
        }

        List<House> houses = houseService.list(houseQuery);

        // 4. 构建房源ID到House的映射
        Map<Long, House> houseMap = houses.stream()
                .collect(Collectors.toMap(House::getId, h -> h));

        // 5. 批量获取房东信息
        List<Long> landlordIds = houses.stream()
                .map(House::getLandlordId)
                .distinct()
                .toList();
        Map<Long, SysUser> landlordMap = landlordIds.isEmpty()
                ? Collections.emptyMap()
                : sysUserService.listByIds(landlordIds).stream()
                .collect(Collectors.toMap(SysUser::getId, u -> u));

        // 6. 组装VO(保持收藏时间排序)
        List<FavoriteHouseVO> voList = houseIds.stream()
                .map(houseMap::get)
                .filter(house -> house != null) // 过滤已删除的房源
                .map(house -> convertToFavoriteVO(house, collectTimeMap.get(house.getId()), landlordMap))
                .toList();

        // 7. 构建分页结果
        Page<FavoriteHouseVO> resultPage = new Page<>(
                collectionPage.getCurrent(),
                collectionPage.getSize(),
                collectionPage.getTotal()
        );
        resultPage.setRecords(voList);

        return resultPage;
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
