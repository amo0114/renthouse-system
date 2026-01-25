package com.snowvictor.renthousebackend.modules.house.service.impl;

import com.snowvictor.renthousebackend.modules.house.dto.HousePublishDTO;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminHousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HouseAuditDTO;
import com.snowvictor.renthousebackend.modules.house.dto.HousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseImageMapper;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseMapper;
import com.snowvictor.renthousebackend.modules.house.service.HouseImageService;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysDictService;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.DictItemVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * <p>
 * 房源信息表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HouseServiceImpl extends ServiceImpl<HouseMapper, House> implements HouseService {

    private final SysUserService sysUserService;
    private final HouseImageMapper houseImageMapper;
    private final SysDictService sysDictService;
    private final HouseImageService houseImageService;


    /**
     * H5用户端 - 房源列表分页查询
     * 只查询已发布的房源，供普通用户浏览
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    @Override
    public IPage<HousePageVO> pageForUser(HousePageQueryDTO queryDTO) {
        // 1. 构造分页对象
        Page<House> page = new Page<>(queryDTO.getPageNo(), queryDTO.getPageSize());

        // 2. 构造查询条件
        LambdaQueryWrapper<House> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(House::getIsDeleted, 0);
        // 用户端只能查询已发布的房源
        queryWrapper.eq(House::getStatus, HouseStatusEnum.PUBLISHED);

        // 关键词搜索（房源标题或地址）
        if (StrUtil.isNotBlank(queryDTO.getKeyword())) {
            String keyword = queryDTO.getKeyword().trim();
            queryWrapper.and(wrapper ->
                    wrapper.like(House::getTitle, keyword)
                            .or()
                            .like(House::getAddress, keyword));
        }

        // 按创建时间倒序
        queryWrapper.orderByDesc(House::getCreateTime);

        // 3. 分页查询
        Page<House> housePage = this.page(page, queryWrapper);

        // 4. 转换为VO
        return convertToVOPage(housePage);
    }

    /**
     * H5房东端 - 房东房源列表分页查询
     * 只查询当前房东自己的房源，支持所有状态
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    @Override
    public IPage<HousePageVO> pageForLandlord(HousePageQueryDTO queryDTO) {
        // 1. 获取当前登录的房东ID
        Long landlordId = UserContext.getRequiredUserId();

        // 2. 构造分页对象
        Page<House> page = new Page<>(queryDTO.getPageNo(), queryDTO.getPageSize());

        // 3. 构造查询条件
        LambdaQueryWrapper<House> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(House::getIsDeleted, 0);
        // 只查询当前房东的房源
        queryWrapper.eq(House::getLandlordId, landlordId);

        // 关键词搜索（房源标题或地址）
        if (StrUtil.isNotBlank(queryDTO.getKeyword())) {
            String keyword = queryDTO.getKeyword().trim();
            queryWrapper.and(wrapper ->
                    wrapper.like(House::getTitle, keyword)
                            .or()
                            .like(House::getAddress, keyword));
        }

        // 状态筛选
        if (queryDTO.getStatus() != null) {
            queryWrapper.eq(House::getStatus, HouseStatusEnum.fromCode(queryDTO.getStatus()));
        }

        // 按创建时间倒序
        queryWrapper.orderByDesc(House::getCreateTime);

        // 4. 分页查询
        Page<House> housePage = this.page(page, queryWrapper);

        // 5. 转换为VO
        return convertToVOPage(housePage);
    }

    /**
     * 管理端 - 房源列表分页查询
     * 管理员查询所有房源，支持按状态、房东筛选
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    @Override
    public IPage<HousePageVO> pageForAdmin(AdminHousePageQueryDTO queryDTO) {
        // 1. 构造分页对象
        Page<House> page = new Page<>(queryDTO.getPageNo(), queryDTO.getPageSize());

        // 2. 构造查询条件
        LambdaQueryWrapper<House> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(House::getIsDeleted, 0);

        // 关键词搜索（房源标题或地址）
        if (StrUtil.isNotBlank(queryDTO.getKeyword())) {
            String keyword = queryDTO.getKeyword().trim();
            queryWrapper.and(wrapper ->
                    wrapper.like(House::getTitle, keyword)
                            .or()
                            .like(House::getAddress, keyword));
        }

        // 状态筛选
        if (queryDTO.getStatus() != null) {
            queryWrapper.eq(House::getStatus, HouseStatusEnum.fromCode(queryDTO.getStatus()));
        }

        // 房东筛选
        if (queryDTO.getLandlordId() != null) {
            queryWrapper.eq(House::getLandlordId, queryDTO.getLandlordId());
        }

        // 按创建时间倒序
        queryWrapper.orderByDesc(House::getCreateTime);

        // 3. 分页查询
        Page<House> housePage = this.page(page, queryWrapper);

        // 4. 转换为VO
        return convertToVOPage(housePage);
    }

    /**
     * 将 House 分页结果转换为 HousePageVO 分页结果
     * 使用 IPage.convert() 方法简化分页转换
     *
     * @param housePage House 分页结果
     * @return HousePageVO 分页结果
     */
    private IPage<HousePageVO> convertToVOPage(IPage<House> housePage) {
        // 批量获取房东信息，避免 N+1 查询问题
        List<Long> landlordIds = housePage.getRecords().stream()
                .map(House::getLandlordId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, String> landlordNameMap = batchGetLandlordNames(landlordIds);

        return housePage.convert(house -> convertToVO(house, landlordNameMap));
    }

    /**
     * 获取房源详情
     * @param id 房源ID
     * @return 房源详情
     */
    @Override
    public HouseDetailVO getDetail(Long id) {
        // 查询房源基本信息
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException("房源不存在");
        }

        // 查询房东信息
        SysUser landlord = sysUserService.getById(house.getLandlordId());

        // 查询房源图片
        LambdaQueryWrapper<HouseImage> imageWrapper = new LambdaQueryWrapper<>();
        imageWrapper.eq(HouseImage::getHouseId, id)
                .orderByAsc(HouseImage::getSort);
        List<HouseImage> houseImages = houseImageMapper.selectList(imageWrapper);
        List<String> imageUrls = houseImages.stream()
                .map(HouseImage::getImgUrl)
                .toList();

        // 使用 BeanUtil 拷贝同名字段
        HouseDetailVO vo = BeanUtil.copyProperties(house, HouseDetailVO.class);

        // 手动设置名称不同的字段
        vo.setMonthlyRent(house.getRent());

        // 设置枚举状态字段
        vo.setStatus(house.getStatus() != null ? house.getStatus().getCode().byteValue() : null);

        // 字典翻译
        vo.setOrientationLabel(translateDict("orientation", house.getOrientation()));
        vo.setDecorationLabel(translateDict("decoration", house.getDecoration()));
        vo.setPayMethodLabel(translateDict("pay_method", house.getPayMethod()));
        vo.setRentTypeLabel(house.getRentType() != null ? (house.getRentType() == 1 ? "整租" : "合租") : null);
        vo.setFacilities(translateFacilities(house.getFacilities()));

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

        return vo;
    }

    /**
     * 字典value翻译为label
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
     * @param facilities 配套设施值列表
     * @return 配套设施标签列表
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
     * 房源审核
     * @param id 房源ID
     * @param auditDTO 审核信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditHouse(Long id, HouseAuditDTO auditDTO) {
        // 查询房源
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException("房源不存在");
        }

        // 校验状态 - 只有审核中的房源才能审核
        if (house.getStatus() != HouseStatusEnum.AUDITING) {
            throw new BusinessException("当前房源状态不允许审核");
        }

        // 如果是拒绝(status=3),必须填写拒绝原因
        // Assuming 3 is OFF_SHELF which is used as Rejected here?
        HouseStatusEnum newStatus = HouseStatusEnum.fromCode(auditDTO.getStatus().intValue());
        if (newStatus == HouseStatusEnum.OFF_SHELF && StrUtil.isBlank(auditDTO.getAuditRemark())) {
            throw new BusinessException("审核拒绝必须填写原因");
        }

        // 更新状态
        house.setStatus(newStatus);
        house.setAuditRemark(auditDTO.getAuditRemark());
        this.updateById(house);
    }

    /**
     * 管理员下架房源
     * @param id 房源ID
     * @param offlineReason 下架原因
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void offlineHouse(Long id, String offlineReason) {
        // 1. 查询房源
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

        log.info("管理员下架房源成功: houseId={}, reason={}", id, offlineReason);
    }

    /**
     * 房东上下架房源
     * @param id 房源ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleStatus(Long id) {
        // 查询房源
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException("房源不存在");
        }

        // 根据当前状态切换
        if (house.getStatus() == HouseStatusEnum.PUBLISHED) {
            // 已发布 → 下架
            house.setStatus(HouseStatusEnum.OFF_SHELF);
            this.updateById(house);
        } else if (house.getStatus() == HouseStatusEnum.OFF_SHELF) {
            // 已下架 → 申请上架(状态变为审核中,需要管理员重新审核)
            house.setStatus(HouseStatusEnum.AUDITING);
            house.setAuditRemark(null); // 清空之前的审核备注
            this.updateById(house);
        } else {
            // 其他状态不允许操作
            throw new BusinessException("当前房源状态不允许上下架操作");
        }
    }

    /**
     * 删除房源(逻辑删除)
     * @param id 房源ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteHouse(Long id) {
        // 查询房源
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            throw new BusinessException("房源不存在");
        }

        // 逻辑删除房源
        this.removeById(id);

        // 逻辑删除关联的房源图片
        LambdaQueryWrapper<HouseImage> imageWrapper = new LambdaQueryWrapper<>();
        imageWrapper.eq(HouseImage::getHouseId, id);
        houseImageMapper.delete(imageWrapper);
    }

    /**
     * 房东发布房源
     * @param housePublishDTO 发布房源信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishHouse(HousePublishDTO housePublishDTO) {
        log.info("接收到的信息为:{}",housePublishDTO);
        House house = BeanUtil.copyProperties(housePublishDTO, House.class);
        // 补全基础属性,新增房源默认状态应为审核中
        house.setStatus(HouseStatusEnum.AUDITING);
        // 设置房东id
        house.setLandlordId(UserContext.getUserId());
        // 新增房源
        save(house);
        // 新增房源配套图片
        List<String> urls = housePublishDTO.getImageUrls()
                .stream()
                .filter(StrUtil::isNotBlank)
                .map(String::trim)
                .distinct()
                .limit(20)
                .toList();
        List<HouseImage> images = IntStream.range(0, urls.size())
                .mapToObj(i -> {
                    HouseImage img = new HouseImage();
                    img.setHouseId(house.getId());
                    img.setImgUrl(urls.get(i));
                    img.setSort(i);
                    img.setImgType((byte) 1);
                    return img;
                })
                .toList();
        houseImageService.saveBatch(images);

    }

    /**
     * House实体转为HousePageVO
     * 使用 Hutool BeanUtil 简化字段复制
     *
     * @param house 房源实体
     * @param landlordNameMap 房东ID-姓名映射
     * @return HousePageVO
     */
    private HousePageVO convertToVO(House house, Map<Long, String> landlordNameMap) {
        HousePageVO vo = BeanUtil.copyProperties(house, HousePageVO.class);
        // 特殊字段处理
        vo.setStatus(house.getStatus() != null ? house.getStatus().getCode().byteValue() : null);
        vo.setLandlordName(landlordNameMap.get(house.getLandlordId()));
        return vo;
    }

    /**
     * 批量获取房东姓名
     * 避免 N+1 查询问题
     *
     * @param landlordIds 房东ID列表
     * @return 房东ID-姓名映射
     */
    private Map<Long, String> batchGetLandlordNames(List<Long> landlordIds) {
        if (landlordIds == null || landlordIds.isEmpty()) {
            return new java.util.HashMap<>();
        }

        List<SysUser> users = sysUserService.listByIds(landlordIds);
        return users.stream()
                .collect(Collectors.toMap(
                        SysUser::getId,
                        user -> user.getRealName() != null ? user.getRealName() : user.getNickname(),
                        (v1, v2) -> v1
                ));
    }

}
