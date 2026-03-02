package com.snowvictor.renthousebackend.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.enums.BaseEnum;
import com.snowvictor.renthousebackend.modules.agreement.enums.AgreementStatusEnum;
import com.snowvictor.renthousebackend.modules.appointment.enums.AppointmentStatusEnum;
import com.snowvictor.renthousebackend.modules.bill.enums.BillStatusEnum;
import com.snowvictor.renthousebackend.modules.house.enums.HouseStatusEnum;
import com.snowvictor.renthousebackend.modules.message.enums.MessageTypeEnum;
import com.snowvictor.renthousebackend.modules.repair.enums.RepairStatusEnum;
import com.snowvictor.renthousebackend.modules.system.entity.SysDict;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import com.snowvictor.renthousebackend.modules.system.mapper.SysDictMapper;
import com.snowvictor.renthousebackend.modules.system.service.SysDictService;
import com.snowvictor.renthousebackend.modules.system.vo.DictItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.modules.system.dto.SysDictQueryDTO;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * <p>
 * 数据字典表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Service
@RequiredArgsConstructor
public class SysDictServiceImpl extends ServiceImpl<SysDictMapper, SysDict> implements SysDictService {

    private static final Map<String, Class<? extends BaseEnum>> ENUM_DICT_MAP = new ConcurrentHashMap<>();

    static {
        // 注册所有业务枚举，Key 为前端请求的 code
        // ENUM_DICT_MAP.put("user_role", UserRoleEnum.class);  // 注释掉，改用数据库
        // ENUM_DICT_MAP.put("house_status", HouseStatusEnum.class);  // 注释掉，改用数据库
        ENUM_DICT_MAP.put("appointment_status", AppointmentStatusEnum.class);
        ENUM_DICT_MAP.put("agreement_status", AgreementStatusEnum.class);
        ENUM_DICT_MAP.put("bill_status", BillStatusEnum.class);
        ENUM_DICT_MAP.put("repair_status", RepairStatusEnum.class);
        ENUM_DICT_MAP.put("message_type", MessageTypeEnum.class);
    }

    @Override
    public IPage<SysDict> pageDict(SysDictQueryDTO queryDTO) {
        Page<SysDict> page = new Page<>(queryDTO.getPageNo(), queryDTO.getPageSize());
        LambdaQueryWrapper<SysDict> wrapper = new LambdaQueryWrapper<>();

        // 父级ID筛选
        if (queryDTO.getParentId() != null) {
            wrapper.eq(SysDict::getParentId, queryDTO.getParentId());
        }

        // 状态筛选
        if (queryDTO.getStatus() != null) {
            wrapper.eq(SysDict::getStatus, queryDTO.getStatus());
        }

        // 关键词搜索
        if (StrUtil.isNotBlank(queryDTO.getKeyword())) {
            wrapper.and(w -> w.like(SysDict::getName, queryDTO.getKeyword())
                    .or()
                    .like(SysDict::getCode, queryDTO.getKeyword()));
        }

        // 排序：Sort升序 -> CreateTime倒序
        wrapper.orderByAsc(SysDict::getSort)
                .orderByDesc(SysDict::getCreateTime);

        return this.page(page, wrapper);
    }

    @Override
    @Cacheable(
            value = "sys_dict",
            key = "#code.trim().toLowerCase()",
            condition = "#code != null && #code.trim().length() > 0"
    )
    public List<DictItemVO> listByCode(String code) {
        if (code == null) {
            return List.of();
        }
        // 规范化: 去除空格并统一小写
        String normalizedCode = code.trim().toLowerCase();
        
        if (normalizedCode.isEmpty()) {
            return List.of();
        }

        // 1. 优先查找枚举
        if (ENUM_DICT_MAP.containsKey(normalizedCode)) {
            return Arrays.stream(ENUM_DICT_MAP.get(normalizedCode).getEnumConstants())
                    .map(e -> new DictItemVO(e.getName(), e.getCode(), 0, null)) // sort 默认为 0
                    .collect(Collectors.toList());
        }

        // 2. 查找数据库 (Redis 缓存由 @Cacheable 处理)
        return this.list(new LambdaQueryWrapper<SysDict>()
                        .eq(SysDict::getCode, normalizedCode)
                        .ne(SysDict::getParentId, 0) // 排除父节点
                        .eq(SysDict::getStatus, 1)   // 只查启用
                        .orderByAsc(SysDict::getSort))
                .stream()
                .map(dict -> new DictItemVO(dict.getName(), dict.getValue(), dict.getSort(), dict.getStyle()))
                .collect(Collectors.toList());
    }

    @Override
    @CacheEvict(value = "sys_dict", key = "#code.trim().toLowerCase()", condition = "#code != null && #code.trim().length() > 0")
    public void clearCache(String code) {
        // 仅用于清除缓存注解，逻辑由 Spring Cache 代理实现
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeCascadeById(Long id) {
        if (id == null) {
            return;
        }
        SysDict root = this.getById(id);
        if (root == null) {
            return;
        }

        Set<String> cacheCodes = new HashSet<>();
        cacheCodes.add(root.getCode());

        List<Long> idsToDelete = new ArrayList<>();
        collectDescendantIds(id, idsToDelete, cacheCodes);
        idsToDelete.add(id);

        this.removeBatchByIds(idsToDelete);

        cacheCodes.stream()
                .filter(StrUtil::isNotBlank)
                .forEach(this::clearCache);
    }

    private void collectDescendantIds(Long parentId, List<Long> ids, Set<String> codes) {
        List<SysDict> children = this.list(new LambdaQueryWrapper<SysDict>()
                .eq(SysDict::getParentId, parentId));
        if (children == null || children.isEmpty()) {
            return;
        }
        for (SysDict child : children) {
            ids.add(child.getId());
            if (StrUtil.isNotBlank(child.getCode())) {
                codes.add(child.getCode());
            }
            collectDescendantIds(child.getId(), ids, codes);
        }
    }
}
