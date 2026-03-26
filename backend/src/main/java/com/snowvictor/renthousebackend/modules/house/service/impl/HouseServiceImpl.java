package com.snowvictor.renthousebackend.modules.house.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.lang.TypeReference;
import cn.hutool.core.util.RandomUtil;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;
import com.snowvictor.renthousebackend.common.constant.MqConstants;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.entity.CursorPageResult;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.notification.NotificationAppService;
import com.snowvictor.renthousebackend.modules.appointment.publisher.AppointmentMessagePublisher;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.house.dto.*;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.ServletUtils;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.admin.dto.AdminHousePageQueryDTO;
import com.snowvictor.renthousebackend.modules.house.entity.House;
import com.snowvictor.renthousebackend.modules.house.entity.HouseImage;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseImageMapper;
import com.snowvictor.renthousebackend.modules.house.mapper.HouseMapper;
import com.snowvictor.renthousebackend.modules.house.service.BrowsingHistoryService;
import com.snowvictor.renthousebackend.modules.house.service.HouseImageService;
import com.snowvictor.renthousebackend.modules.house.service.HouseService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.house.vo.HouseDetailVO;
import com.snowvictor.renthousebackend.modules.house.vo.HousePageVO;
import com.snowvictor.renthousebackend.modules.system.entity.FileDetail;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.FileDetailService;
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import com.snowvictor.renthousebackend.modules.system.service.SysDictService;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.DictItemVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.TimeUnit;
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

    private static final String BIZ_TYPE_HOUSE_AUDIT_APPROVED = "HOUSE_AUDIT_APPROVED";
    private static final String BIZ_TYPE_HOUSE_AUDIT_REJECTED = "HOUSE_AUDIT_REJECTED";
    private static final String BIZ_TYPE_HOUSE_OFFLINE = "HOUSE_OFFLINE";

    private final SysUserService sysUserService;
    private final HouseImageMapper houseImageMapper;
    private final SysDictService sysDictService;
    private final HouseImageService houseImageService;
    private final FileUploadService fileUploadService;
    private final FileDetailService fileDetailService;
    private final StringRedisTemplate stringRedisTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final BrowsingHistoryRecordService browsingHistoryRecordService;
    private final NotificationAppService notificationAppService;
    private final AppointmentMessagePublisher appointmentMessagePublisher;


    /**
     * H5用户端 - 房源列表分页查询
     * 只查询已发布的房源，供普通用户浏览
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    @Override
    public CursorPageResult<HousePageVO> pageForUserCursor(HouseUserCursorQueryDTO queryDTO) {

        // 1. 构造分页对象
        int size = queryDTO.getPageSize();
        // 缓存第一页
        boolean isFirstPage = queryDTO.getCursorTime() == null && queryDTO.getCursorId() == null;
        String cacheKey = null;
        if (isFirstPage) {
            HouseUserFirstPageCacheKeyDTO keyDTO = new HouseUserFirstPageCacheKeyDTO();
            keyDTO.setPageSize(size);
            keyDTO.setKeyword(StrUtil.blankToDefault(queryDTO.getKeyword(), null));
            keyDTO.setCity(StrUtil.blankToDefault(queryDTO.getCity(), null));
            keyDTO.setCityAdcode(StrUtil.blankToDefault(queryDTO.getCityAdcode(), null));
            keyDTO.setDistrict(StrUtil.blankToDefault(queryDTO.getDistrict(), null));
            keyDTO.setDistrictAdcode(StrUtil.blankToDefault(queryDTO.getDistrictAdcode(), null));
            keyDTO.setMinRent(queryDTO.getMinRent());
            keyDTO.setMaxRent(queryDTO.getMaxRent());
            keyDTO.setRoomType(StrUtil.blankToDefault(queryDTO.getRoomType(), null));
            keyDTO.setOrientation(StrUtil.blankToDefault(queryDTO.getOrientation(), null));
            keyDTO.setPayMethod(StrUtil.blankToDefault(queryDTO.getPayMethod(), null));
            keyDTO.setDecoration(StrUtil.blankToDefault(queryDTO.getDecoration(), null));
            keyDTO.setFeatures(queryDTO.getFeatures());
            keyDTO.setRentType(queryDTO.getRentType());
            cacheKey = RedisKeyConstants.HOUSE_LIST_FIRST_PAGE
                    + DigestUtil.md5Hex(JSONUtil.toJsonStr(keyDTO));
            String cached = stringRedisTemplate.opsForValue().get(cacheKey);
            if (StrUtil.isNotBlank(cached)) {
                return JSONUtil.toBean(cached, new TypeReference<>() {
                }, false);
            }
        }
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

        // 城市筛选（adcode 优先，名称兜底）
        if (StrUtil.isNotBlank(queryDTO.getCityAdcode())) {
            // 优先使用 adcode 精确匹配
            queryWrapper.eq(House::getCityAdcode, queryDTO.getCityAdcode().trim());
        } else if (StrUtil.isNotBlank(queryDTO.getCity())) {
            // 兜底：名称模糊匹配（兼容 "杭州" vs "杭州市" 等差异）
            String city = queryDTO.getCity().trim();
            queryWrapper.and(wrapper -> wrapper
                    .eq(House::getCity, city)
                    .or()
                    .likeRight(House::getCity, city.replace("市", ""))
            );
        }

        // 区域筛选（adcode 优先，名称兜底）
        if (StrUtil.isNotBlank(queryDTO.getDistrictAdcode())) {
            // 优先使用 adcode 精确匹配
            queryWrapper.eq(House::getDistrictAdcode, queryDTO.getDistrictAdcode().trim());
        } else if (StrUtil.isNotBlank(queryDTO.getDistrict())) {
            // 兜底：名称匹配（兼容历史数据）
            // 支持模糊匹配，避免"宣威市" vs "宣威"的问题
            String district = queryDTO.getDistrict().trim();
            queryWrapper.and(wrapper -> wrapper
                    .eq(House::getDistrict, district)
                    .or()
                    .likeRight(House::getDistrict, district.replace("市", "").replace("区", "").replace("县", ""))
            );
        }

        // 租金范围筛选
        if (queryDTO.getMinRent() != null) {
            queryWrapper.ge(House::getRent, queryDTO.getMinRent());
        }
        if (queryDTO.getMaxRent() != null) {
            queryWrapper.le(House::getRent, queryDTO.getMaxRent());
        }

        // 户型筛选 (前端传 "1室", 库里存 Integer roomNum)
        if (StrUtil.isNotBlank(queryDTO.getRoomType())) {
            String roomType = queryDTO.getRoomType();
            // 简单的正则或截取: "1室" -> 1, "3室+" -> >=3
            if (roomType.endsWith("室+")) {
                String numStr = StrUtil.subBefore(roomType, "室+", false);
                if (StrUtil.isNumeric(numStr)) {
                    queryWrapper.ge(House::getRoomNum, Integer.parseInt(numStr));
                }
            } else if (roomType.endsWith("室")) {
                String numStr = StrUtil.subBefore(roomType, "室", false);
                if (StrUtil.isNumeric(numStr)) {
                    queryWrapper.eq(House::getRoomNum, Integer.parseInt(numStr));
                }
            }
        }

        // 朝向筛选
        if (StrUtil.isNotBlank(queryDTO.getOrientation())) {
            queryWrapper.eq(House::getOrientation, queryDTO.getOrientation());
        }

        // 付款方式筛选
        if (StrUtil.isNotBlank(queryDTO.getPayMethod())) {
            queryWrapper.eq(House::getPayMethod, queryDTO.getPayMethod());
        }

        // 装修情况筛选
        if (StrUtil.isNotBlank(queryDTO.getDecoration())) {
            queryWrapper.eq(House::getDecoration, queryDTO.getDecoration());
        }

        // 特色/配套筛选 (JSON数组包含查询)
        // 注意：MySQL JSON 函数需 MySQL 5.7+
        if (queryDTO.getFeatures() != null && !queryDTO.getFeatures().isEmpty()) {
            for (String feature : queryDTO.getFeatures()) {
                // JSON_CONTAINS(facilities, '"近地铁"')
                // 注意转义双引号
                queryWrapper.apply("JSON_CONTAINS(facilities, {0})", "\"" + feature + "\"");
            }
        }

        // 租赁类型筛选: 1-整租 2-合租
        if (queryDTO.getRentType() != null) {
            queryWrapper.eq(House::getRentType, queryDTO.getRentType());
        }

        // 游标条件
        if (queryDTO.getCursorTime() != null && queryDTO.getCursorId() != null) {
            queryWrapper.and(wrapper -> wrapper.lt(House::getCreateTime,queryDTO.getCursorTime())
                    .or()
                    .eq(House::getCreateTime,queryDTO.getCursorTime())
                    .lt(House::getId,queryDTO.getCursorId())
            );
        }

        // 按创建时间倒序,二级排序
        queryWrapper.orderByDesc(House::getCreateTime).orderByDesc(House::getId);
        queryWrapper.last("limit " + (size + 1));
        List<House> list = this.list(queryWrapper);
        boolean hasMore = list.size() > size;
        if (hasMore) {
            list = list.subList(0, size);
        }
        List<HousePageVO> voList = convertToVOList(list);
        CursorPageResult<HousePageVO> result = new CursorPageResult<>();
        result.setList(voList);
        result.setHasMore(hasMore);
        if (!list.isEmpty()) {
            House last = list.get(list.size() - 1);
            result.setNextCursorTime(last.getCreateTime());
            result.setNextCursorId(last.getId());
        }
        // 写入第一页缓存
        if (isFirstPage && cacheKey != null) {
            // 1~2分钟即可
            long ttl = 60 + RandomUtil.randomInt(0, 60);
            stringRedisTemplate.opsForValue().set(cacheKey, JSONUtil.toJsonStr(result), ttl, TimeUnit.SECONDS);
        }

        return result;
    }

    /**
     * H5房东端 - 房东房源列表分页查询
     * 只查询当前房东自己的房源，支持所有状态
     *
     * @param queryDTO 分页查询条件
     * @return 分页结果
     */
    @Override
    public IPage<HousePageVO> pageForLandlord(HouseLandlordPageQueryDTO queryDTO) {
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

    private List<HousePageVO> convertToVOList(List<House> houses) {
        if (houses == null || houses.isEmpty()) {
            return Collections.emptyList();
        }

        // 批量获取房东信息，避免 N+1
        List<Long> landlordIds = houses.stream()
                .map(House::getLandlordId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, String> landlordNameMap = batchGetLandlordNames(landlordIds);

        // 转 VO
        return houses.stream()
                .map(house -> convertToVO(house, landlordNameMap))
                .toList();
    }

    /**
     * 获取房源详情
     * @param id 房源ID
     * @return 房源详情
     */
    @Override
    public HouseDetailVO getDetail(Long id) {
        String key = RedisKeyConstants.HOUSE_DETAIL + id;
        //查redis
        String houseJson = stringRedisTemplate.opsForValue().get(key);
        if (StrUtil.isNotBlank(houseJson)){
            // 判断是否是空值缓存
            if ("null".equals(houseJson)){
                throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
            }
            // 返回缓存，补充可能缺失的新字段（兼容旧缓存）
            HouseDetailVO cachedVo = JSONUtil.toBean(houseJson, HouseDetailVO.class);
            boolean cachePatched = false;
            if (cachedVo.getTags() == null) {
                cachedVo.setTags(generateHouseTags(buildHouseFromDetail(cachedVo)));
                cachePatched = true;
            }
            if (cachedVo.getHouseTypeLabel() == null) {
                cachedVo.setHouseTypeLabel(resolveHouseTypeLabel(cachedVo.getHouseType()));
                cachePatched = true;
            }
            // 将补丁后的数据写回缓存，避免每次请求重复计算
            if (cachePatched) {
                Long ttlSeconds = stringRedisTemplate.getExpire(key, TimeUnit.SECONDS);
                String patchedJson = JSONUtil.toJsonStr(cachedVo);
                if (ttlSeconds != null && ttlSeconds > 0) {
                    stringRedisTemplate.opsForValue().set(key, patchedJson, ttlSeconds, TimeUnit.SECONDS);
                } else {
                    stringRedisTemplate.opsForValue().set(key, patchedJson);
                }
            }

            // 合并 Redis 中的浏览量增量（解决展示滞后问题）
            mergeViewCountDelta(cachedVo);

            asyncRecordView(id);
            //浏览历史
            asyncRecordBrowsingHistory(id);
            return cachedVo;
        }
        // 查询房源基本信息
        House house = this.getById(id);
        if (house == null || house.getIsDeleted() == 1) {
            //缓存空值
            stringRedisTemplate.opsForValue().set(key,"null",300,TimeUnit.SECONDS);
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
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
        List<String> imageIds = houseImages.stream()
                .map(HouseImage::getFileId)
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
        vo.setHouseTypeLabel(resolveHouseTypeLabel(house.getHouseType()));
        vo.setFacilities(translateFacilities(house.getFacilities()));
        vo.setTags(generateHouseTags(house));

        // 地铁信息预留字段，后续接入地图服务后填充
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

        // 回填/校准 Redis 中的收藏计数 (防止 Redis 计数丢失导致从 0 开始计数)
        String collectCntKey = RedisKeyConstants.HOUSE_COLLECT_COUNT + id;
        stringRedisTemplate.opsForValue().setIfAbsent(collectCntKey, String.valueOf(house.getCollectCount()));

        // 合并 Redis 中的浏览量增量（解决展示滞后问题）
        mergeViewCountDelta(vo);

        asyncRecordView(id);
        //浏览历史
        asyncRecordBrowsingHistory(id);
        //写入缓存
        long ttlSeconds = 3600 + RandomUtil.randomInt(0,300);
        stringRedisTemplate.opsForValue().set(key,JSONUtil.toJsonStr(vo),ttlSeconds, TimeUnit.SECONDS);
        return vo;
    }

    /**
     * 合并 Redis 中的浏览量增量到 VO（解决展示滞后问题）
     * 详情缓存命中时，viewCount 可能仍是旧的 DB 值，需要加上 Redis 中尚未落库的 delta。
     *
     * 注意：这里不能合并 processing key。
     * processing 中的 delta 可能已经写入 MySQL，只是确认清理尚未完成；
     * 若继续并入展示值，会导致详情页短时重复计数。
     *
     * @param vo 房源详情 VO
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
     * 异步记录房源浏览量（PV/UV统计入口）
     *
     * <p>
     * 用户访问房源详情页时，会触发浏览量统计。
     * 为了避免每次访问都直接更新数据库（高并发下会造成 DB 压力过大），
     * 本项目采用"消息队列 + Redis 增量 + 定时落库"的异步方案：
     * </p>
     *
     * <ul>
     *   <li>1. 本方法仅负责发送浏览事件消息到 RabbitMQ（非阻塞、快速返回）</li>
     *   <li>2. 消费端 {@code HouseViewConsumer} 会执行去重逻辑（同一用户/设备24h内只算一次）</li>
     *   <li>3. 去重通过后，Redis 浏览增量计数 {@code INCR view_delta}</li>
     *   <li>4. 定时任务 {@code HouseViewSyncJob} 周期性批量同步增量到 MySQL</li>
     * </ul>
     *
     * <p>
     * 统计规则：
     * - 登录用户：以 userId 作为唯一标识
     * - 未登录用户：以 IP + User-Agent 组合作为匿名标识
     * </p>
     *
     * @param houseId 房源ID
     */
    private void asyncRecordView(Long houseId) {
        try {
            String visitorId;
            boolean isAnonymous = false;

            if (StpUtil.isLogin()) {
                // 登录用户：使用 userId
                visitorId = String.valueOf(StpUtil.getLoginIdAsLong());
            } else {
                // 未登录用户：使用 IP + UA Hash 作为匿名标识
                isAnonymous = true;
                String clientIp = ServletUtils.getClientIp();
                String userAgent = ServletUtils.getUserAgent();
                // 组合 IP + UA 生成匿名标识，避免 IP 共享导致的误判
                String rawIdentity = clientIp + "|" + (userAgent != null ? userAgent : "");
                visitorId = "anon:" + DigestUtil.md5Hex(rawIdentity);
            }

            Map<String, Object> msg = new HashMap<>();
            msg.put("houseId", houseId);
            msg.put("visitorId", visitorId);
            msg.put("isAnonymous", isAnonymous);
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
     * 浏览历史
     * @param houseId 房源id
     */
    private void asyncRecordBrowsingHistory(Long houseId) {
        try {
            if (!StpUtil.isLogin()) return;
            Long userId = StpUtil.getLoginIdAsLong();

            // 方案：一人一房一条记录 + 更新时间更新
            browsingHistoryRecordService.record(userId, houseId);

        } catch (Exception e) {
            log.warn("记录浏览历史失败: houseId={}", houseId, e);
        }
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
     * 房源审核（优化版 - 添加消息通知）
     * @param id 房源ID
     * @param auditDTO 审核信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditHouse(Long id, HouseAuditDTO auditDTO) {
        // 1. 查询房源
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

        // 7. 清除缓存
        clearHouseCache(id);

        log.info("房源审核完成: houseId={}, status={}, landlordId={}", id, newStatus, house.getLandlordId());
    }


    /**
     * 管理员下架房源（优化版 - 添加消息通知）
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

        // 6. 发送消息通知房东
        sendOfflineNotification(house, offlineReason);

        // 7. 清除缓存
        clearHouseCache(id);

        log.info("管理员下架房源成功: houseId={}, reason={}, landlordId={}", id, offlineReason, house.getLandlordId());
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

        // 清除缓存
        clearHouseCache(id);

        log.info("房东切换房源状态: houseId={}, newStatus={}", id, house.getStatus());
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
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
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

        // B. 发送延迟删除消息
        for (HouseImage img : images) {
            // 优先使用 fileId 删除，兼容旧数据使用 imgUrl
            String delId = StrUtil.isNotBlank(img.getFileId()) ? img.getFileId() : img.getImgUrl();
            fileUploadService.removeFileAsync(delId);
        }

        // 清除缓存
        clearHouseCache(id);

        log.info("删除房源成功: houseId={}", id);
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
                
        List<String> ids = housePublishDTO.getImageIds();
        boolean hasIds = (ids != null && ids.size() >= urls.size()); // 简单校验，假设前端按顺序传

        List<HouseImage> images = IntStream.range(0, urls.size())
                .mapToObj(i -> {
                    HouseImage img = new HouseImage();
                    img.setHouseId(house.getId());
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
             fileUploadService.bindFiles(validIds, String.valueOf(house.getId()), "HOUSE");
        } else {
             // 降级：使用 URL 反查 ID 绑定
             bindHouseImages(house.getId(), urls);
        }

        // 清除列表缓存
        clearHouseListCache();

        log.info("发布房源成功: houseId={}, landlordId={}", house.getId(), UserContext.getUserId());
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
     * 房东编辑自己的房源（全量更新）
     * @param id 房源id
     * @param houseUpdateDTO 完整的房源数据
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateHouse(Long id, HouseUpdateDTO houseUpdateDTO) {
        // 1. 校验房源存在性和权限
        House house = getById(id);
        if (house == null) {
            throw new BusinessException(ResultCode.HOUSE_NOT_FOUND);
        }
        if (!UserContext.getUserId().equals(house.getLandlordId())) {
            throw new BusinessException(ResultCode.HOUSE_NO_PERMISSION);
        }

        // 2. 全量更新房源信息
        House updateHouse = BeanUtil.copyProperties(houseUpdateDTO, House.class);
        updateHouse.setId(id);
        updateHouse.setLandlordId(house.getLandlordId()); // 保持不变
        updateHouse.setStatus(HouseStatusEnum.AUDITING);   // 重新审核
        updateHouse.setAuditRemark(null);                  // 清空审核备注

        boolean success = updateById(updateHouse);
        if (!success) {
            throw new BusinessException("房源更新失败，请重试");
        }

        // 3. 全量更新房源图片（先删后增）
        updateHouseImages(id, houseUpdateDTO.getImageUrls(), houseUpdateDTO.getImageIds());
        
        // 4. 重新绑定新上传的图片
        if (houseUpdateDTO.getImageIds() != null && !houseUpdateDTO.getImageIds().isEmpty()) {
            fileUploadService.bindFiles(houseUpdateDTO.getImageIds(), String.valueOf(id), "HOUSE");
        } else {
            bindHouseImages(id, houseUpdateDTO.getImageUrls());
        }

        // 清除缓存
        clearHouseCache(id);

        log.info("房东更新房源成功: houseId={}, landlordId={}", id, UserContext.getUserId());
    }

    /**
     * 全量更新房源图片
     * @param houseId 房源ID
     * @param imageUrls 图片URL列表
     * @param imageIds 图片ID列表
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

        // 4. 计算需要保留的图片 (在 cleanUrls 里的旧图)
        // 凡是 cleanUrls 里有的，都不应该删。所以，真正要删的是：oldImages - (oldImages ∩ cleanUrls)
        List<HouseImage> toDeleteImages = oldImages.stream()
                .filter(oldImg -> !cleanUrls.contains(oldImg.getImgUrl()))
                .toList();

        // 5. 先执行数据库删除 (全删旧记录，为了重建顺序)
        houseImageService.lambdaUpdate()
                .eq(HouseImage::getHouseId, houseId)
                .eq(HouseImage::getImgType, (byte) 1)
                .remove();

        // 6. 发送 MQ 删除指令 (只针对真正废弃的图片)
        for (HouseImage delImg : toDeleteImages) {
            String delId = StrUtil.isNotBlank(delImg.getFileId()) ? delImg.getFileId() : delImg.getImgUrl();
            fileUploadService.removeFileAsync(delId);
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
                        // A. 优先从前端传来的 imageIds 取 (如果是新上传的)
                        if (hasIds && StrUtil.isNotBlank(imageIds.get(i))) {
                            img.setFileId(imageIds.get(i));
                        }
                        // B. 如果前端没传 ID (比如回显的老图)，尝试从旧记录里找回 ID
                        else if (oldImageMap.containsKey(url)) {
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
        // 生成房源特色标签
        vo.setTags(generateHouseTags(house));
        return vo;
    }

    /**
     * 根据房源属性生成特色标签
     *
     * @param house 房源实体
     * @return 特色标签列表（最多3个）
     */
    private List<String> generateHouseTags(House house) {
        List<String> tags = new ArrayList<>();

        // 1. 朝向标签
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

        // 2. 楼层标签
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

        // 3. 装修标签
        String decorationLabel = translateDict("decoration", house.getDecoration());
        if (StrUtil.isNotBlank(decorationLabel)) {
            if (decorationLabel.contains("精装") || decorationLabel.contains("豪装")) {
                addTagIfAbsent(tags, "精装修");
            } else if (decorationLabel.contains("简装")) {
                addTagIfAbsent(tags, "简装修");
            }
        }

        // 4. 设施标签（从 facilities 中选取热门设施）
        List<String> facilityLabels = translateFacilities(house.getFacilities());
        if (!facilityLabels.isEmpty()) {
            // 热门设施优先级
            List<String> hotFacilities = List.of("空调", "冰箱", "洗衣机", "热水器", "宽带", "电梯");
            for (String facility : hotFacilities) {
                if (facilityLabels.contains(facility)) {
                    addTagIfAbsent(tags, facility);
                }
            }
        }

        // 最多返回3个标签，避免列表过长
        return tags.size() > 3 ? tags.subList(0, 3) : tags;
    }

    private void addTagIfAbsent(List<String> tags, String tag) {
        if (tags.size() < 5 && !tags.contains(tag)) {
            tags.add(tag);
        }
    }

    /**
     * 解析房屋类型标签
     * @param houseType 房屋类型编码（1-住宅 2-公寓 3-别墅）
     * @return 房屋类型标签
     */
    private String resolveHouseTypeLabel(Byte houseType) {
        if (houseType == null) {
            return null;
        }
        switch (houseType) {
            case 1:
                return "住宅";
            case 2:
                return "公寓";
            case 3:
                return "别墅";
            default:
                return null;
        }
    }

    /**
     * 从 HouseDetailVO 构建 House 对象（用于缓存场景的标签生成）
     * @param detailVO 详情VO
     * @return House 实体（仅包含标签生成所需字段）
     */
    private House buildHouseFromDetail(HouseDetailVO detailVO) {
        if (detailVO == null) {
            return new House();
        }
        House house = new House();
        house.setOrientation(detailVO.getOrientation());
        house.setFloor(detailVO.getFloor());
        house.setTotalFloor(detailVO.getTotalFloor());
        house.setDecoration(detailVO.getDecoration());
        // facilities 在 VO 中已是中文列表，generateHouseTags 内部调用 translateFacilities
        // 该方法对中文列表会直接返回，因此可以安全设置
        house.setFacilities(detailVO.getFacilities());
        return house;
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
    /**
     * 发送审核结果通知给房东
     * @param house 房源信息
     * @param auditStatus 审核后的状态
     * @param auditRemark 审核备注
     */
    private void sendAuditNotification(House house, HouseStatusEnum auditStatus, String auditRemark) {
        String title;
        String content;

        if (auditStatus == HouseStatusEnum.PUBLISHED) {
            // 审核通过
            title = "房源审核通过";
            content = String.format("您的房源《%s》已通过审核，现已发布上线",
                    house.getTitle());
            sendHouseMessage(
                    house.getLandlordId(),
                    BIZ_TYPE_HOUSE_AUDIT_APPROVED,
                    title,
                    content,
                    house.getId()
            );
        } else if (auditStatus == HouseStatusEnum.OFF_SHELF) {
            // 审核拒绝
            title = "房源审核未通过";
            content = String.format("很抱歉，您的房源《%s》审核未通过",
                    house.getTitle());
            if (StrUtil.isNotBlank(auditRemark)) {
                content += "，原因：" + auditRemark;
            }
            sendHouseMessage(
                    house.getLandlordId(),
                    BIZ_TYPE_HOUSE_AUDIT_REJECTED,
                    title,
                    content,
                    house.getId()
            );
        } else {
            // 其他状态不发送通知
            return;
        }
    }

    /**
     * 发送下架通知给房东
     * @param house 房源信息
     * @param offlineReason 下架原因
     */
    private void sendOfflineNotification(House house, String offlineReason) {
        String title = "房源已被下架";
        String content = String.format("您的房源《%s》已被管理员下架",
                house.getTitle());

        if (StrUtil.isNotBlank(offlineReason)) {
            content += "，原因：" + offlineReason;
        }

        sendHouseMessage(
                house.getLandlordId(),
                BIZ_TYPE_HOUSE_OFFLINE,
                title,
                content,
                house.getId()
        );
    }

    /**
     * 发送房源相关消息（包含事务后MQ推送）
     * @param receiverId 接收人ID（房东ID）
     * @param title 消息标题
     * @param content 消息内容
     * @param houseId 房源ID
     */
    private void sendHouseMessage(Long receiverId, String bizType, String title, String content, Long houseId) {
        notificationAppService.sendHouseMessage(receiverId, bizType, houseId, title, content,
                messageId -> appointmentMessagePublisher.publishCreated(messageId));
    }

    /**
     * 清除房源详情缓存
     * @param houseId 房源ID
     */
    private void clearHouseDetailCache(Long houseId) {
        if (houseId != null) {
            stringRedisTemplate.delete(RedisKeyConstants.HOUSE_DETAIL + houseId);
        }
    }

    /**
     * 清除房源列表第一页缓存
     * 由于 key 包含查询条件的 md5 哈希，需要使用 SCAN 批量删除
     */
    private void clearHouseListCache() {
        try {
            // 使用 SCAN 命令扫描匹配前缀的所有 key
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
     * 清除房源相关所有缓存（详情 + 列表）
     * @param houseId 房源ID（可为null，只清除列表缓存）
     */
    private void clearHouseCache(Long houseId) {
        clearHouseDetailCache(houseId);
        clearHouseListCache();
    }

    /**
     * 获取附近房源（基于地理位置排序）
     * 使用内存计算距离，适合中小规模数据
     *
     * @param queryDTO 附近查询条件（包含用户经纬度）
     * @return 按距离排序的房源列表
     */
    @Override
    public List<HousePageVO> getNearbyHouses(NearbyHouseQueryDTO queryDTO) {
        // 1. 参数校验：必须提供用户位置
        if (queryDTO.getLongitude() == null || queryDTO.getLatitude() == null) {
            log.warn("附近房源查询缺少用户位置信息");
            return Collections.emptyList();
        }

        // 2. 构建查询条件
        LambdaQueryWrapper<House> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(House::getIsDeleted, 0);
        queryWrapper.eq(House::getStatus, HouseStatusEnum.PUBLISHED);
        queryWrapper.isNotNull(House::getLongitude);
        queryWrapper.isNotNull(House::getLatitude);

        // 城市筛选
        if (StrUtil.isNotBlank(queryDTO.getCityAdcode())) {
            queryWrapper.eq(House::getCityAdcode, queryDTO.getCityAdcode());
        }
        if (StrUtil.isNotBlank(queryDTO.getDistrictAdcode())) {
            queryWrapper.eq(House::getDistrictAdcode, queryDTO.getDistrictAdcode());
        }

        // 限制查询数量（避免内存计算过多）
        int limit = queryDTO.getLimit() != null ? Math.min(queryDTO.getLimit(), 20) : 10;
        // 先取更多候选数据，再过滤距离
        queryWrapper.last("LIMIT " + Math.min(limit * 5, 100));

        List<House> houses = this.list(queryWrapper);

        if (houses.isEmpty()) {
            return Collections.emptyList();
        }

        // 3. 批量获取房东信息
        List<Long> landlordIds = houses.stream()
                .map(House::getLandlordId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, String> landlordNameMap = batchGetLandlordNames(landlordIds);

        // 4. 计算距离并排序
        double userLng = queryDTO.getLongitude().doubleValue();
        double userLat = queryDTO.getLatitude().doubleValue();
        double radiusKm = queryDTO.getRadius() != null ? queryDTO.getRadius() : 5.0;

        return houses.stream()
                .map(house -> {
                    HousePageVO vo = convertToVO(house, landlordNameMap);
                    if (house.getLongitude() != null && house.getLatitude() != null) {
                        double distance = calculateDistance(
                                userLat, userLng,
                                house.getLatitude().doubleValue(),
                                house.getLongitude().doubleValue()
                        );
                        vo.setDistance(distance);
                    }
                    return vo;
                })
                .filter(vo -> vo.getDistance() != null && vo.getDistance() <= radiusKm)
                .sorted(Comparator.comparingDouble(HousePageVO::getDistance))
                .limit(limit)
                .collect(Collectors.toList());
    }

    /**
     * Haversine 公式计算球面距离（公里）
     *
     * @param lat1 点1纬度
     * @param lng1 点1经度
     * @param lat2 点2纬度
     * @param lng2 点2经度
     * @return 距离（公里）
     */
    private double calculateDistance(double lat1, double lng1, double lat2, double lng2) {
        double earthRadius = 6371; // 地球半径（公里）

        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return earthRadius * c;
    }

}
