package com.snowvictor.renthousebackend.modules.admin.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.admin.dto.UserPageQueryDTO;
import com.snowvictor.renthousebackend.modules.admin.dto.UserUpdateDTO;
import com.snowvictor.renthousebackend.modules.admin.service.AdminUserService;
import com.snowvictor.renthousebackend.modules.admin.vo.UserDetailVO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserPageVO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 管理端用户服务实现
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserServiceImpl implements AdminUserService {

    private final SysUserService sysUserService;

    @Override
    public IPage<UserPageVO> pageUsers(UserPageQueryDTO queryDTO) {
        // 1. 构造分页对象
        Page<SysUser> page = new Page<>(queryDTO.getPageNo(), queryDTO.getPageSize());

        // 2. 构造查询条件（使用 LambdaQueryWrapper 类型安全）
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();

        // 关键词：用户名 or 手机号 模糊查询
        if (StrUtil.isNotBlank(queryDTO.getKeyword())) {
            String keyword = queryDTO.getKeyword().trim();
            qw.and(w -> w.like(SysUser::getUsername, keyword)
                    .or()
                    .like(SysUser::getMobile, keyword));
        }

        // 角色筛选
        if (queryDTO.getRole() != null) {
            qw.eq(SysUser::getRole, UserRoleEnum.fromCode(queryDTO.getRole()));
        }

        // 状态筛选
        if (queryDTO.getStatus() != null) {
            qw.eq(SysUser::getStatus, queryDTO.getStatus());
        }

        // ⭐ 核心排序：管理员置顶 + 再按创建时间倒序
        // (role = 1) 在 MySQL 里会算成 0/1，管理员为1，DESC时管理员先排
        qw.last("ORDER BY (role = 1) DESC, create_time DESC");

        // 3. 执行分页查询
        IPage<SysUser> userPage = sysUserService.page(page, qw);

        // 4. 转换为 VO
        Page<UserPageVO> voPage = new Page<>();
        voPage.setCurrent(userPage.getCurrent());
        voPage.setSize(userPage.getSize());
        voPage.setTotal(userPage.getTotal());
        voPage.setRecords(
                userPage.getRecords().stream()
                        .map(this::buildUserPageVO)
                        .toList()
        );
        return voPage;
    }

    @Override
    public UserDetailVO getUserInfoById(Long id) {
        // 查询用户信息
        SysUser sysUser = sysUserService.getById(id);
        if (sysUser == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 手动构建 VO，确保枚举类型正确转换
        return UserDetailVO.builder()
                .id(sysUser.getId())
                .username(sysUser.getUsername())
                .nickname(sysUser.getNickname())
                .avatar(sysUser.getAvatar())
                .gender(sysUser.getGender() != null ? sysUser.getGender().intValue() : null)
                .role(sysUser.getRole() != null ? sysUser.getRole().getCode() : null)
                .status(sysUser.getStatus() != null ? sysUser.getStatus().intValue() : null)
                .realName(sysUser.getRealName())
                .idCard(sysUser.getIdCard())
                .mobile(sysUser.getMobile())
                .email(sysUser.getEmail())
                .lastLoginTime(sysUser.getLastLoginTime())
                .lastLoginIp(sysUser.getLastLoginIp())
                .createTime(sysUser.getCreateTime())
                .updateTime(sysUser.getUpdateTime())
                .build();
    }

    @Override
    public void updateStatus(Long id, Byte status) {
        // 1. 查询被操作用户是否存在
        SysUser targetUser = sysUserService.getById(id);
        if (targetUser == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 2. 如果状态没变，直接返回
        if (Objects.equals(targetUser.getStatus(), status)) {
            return;
        }

        // 3. 业务规则校验（仅在禁用操作时校验）
        if (status == 0) {
            // 获取当前操作人
            Long currentUserId = UserContext.getRequiredUserId();

            // 3.1 不能禁用自己
            if (currentUserId.equals(id)) {
                throw new BusinessException("不能禁用自己的账号");
            }

            // 3.2 不能禁用管理员（保护管理员账号）
            if (targetUser.getRole() == UserRoleEnum.ADMIN) {
                throw new BusinessException("不能禁用管理员账号");
            }
        }

        // 4. 更新状态
        targetUser.setStatus(status);
        boolean success = sysUserService.updateById(targetUser);
        if (!success) {
            throw new BusinessException(ResultCode.DB_UPDATE_FAILED);
        }

        log.info("更新用户状态: userId={}, status={}, operatorId={}", id, status, UserContext.getUserId());
    }

    @Override
    public void updateUser(UserUpdateDTO userUpdateDTO) {
        // 1. 检查用户是否存在
        SysUser user = sysUserService.getById(userUpdateDTO.getId());
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        // null值不复制，且忽略 role 字段(因为类型不匹配，需手动处理)
        BeanUtil.copyProperties(userUpdateDTO, user, CopyOptions.create().ignoreNullValue().setIgnoreProperties("role"));

        // 如果 DTO 中包含角色或状态，需要确保类型正确（UserUpdateDTO 里的 role 是 Integer）
        if (userUpdateDTO.getRole() != null) {
            user.setRole(UserRoleEnum.fromCode(userUpdateDTO.getRole()));
        }

        //更新
        sysUserService.updateById(user);
        log.info("更新用户信息: userId={}", userUpdateDTO.getId());
    }

    @Override
    public void deleteUserById(Long id) {
        SysUser sysUser = sysUserService.getById(id);
        if (sysUser == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 2. 业务校验（可选）
        // 不能删除超级管理员 (Assuming ADMIN is super admin)
        if (sysUser.getRole() == UserRoleEnum.ADMIN) {
            throw new BusinessException(ResultCode.FORBIDDEN, "超级管理员不能删除");
        }

        // 不能删除自己
        Long currentUserId = UserContext.getRequiredUserId();
        if (id.equals(currentUserId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不能删除自己");
        }

        // 3. 执行逻辑删除
        boolean success = sysUserService.removeById(id);
        if (!success) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "删除用户失败");
        }
        log.info("删除用户成功: userId={}, username={}", id, sysUser.getUsername());
    }

    // ==================== 私有方法 ====================

    private UserPageVO buildUserPageVO(SysUser user) {
        return UserPageVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .mobile(user.getMobile())
                .role(user.getRole() != null ? user.getRole().getCode() : null)
                .status(user.getStatus() != null ? user.getStatus().intValue() : null)
                .lastLoginTime(user.getLastLoginTime())
                .createTime(user.getCreateTime())
                .build();
    }
}
