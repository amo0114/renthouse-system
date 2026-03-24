package com.snowvictor.renthousebackend.modules.system.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.mapper.SysUserMapper;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 用户表 服务实现类
 * <p>
 * 核心用户服务实现，提供用户基础查询能力
 * 认证、个人资料、管理端操作已拆分到独立服务
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {

    @Override
    public boolean existsByUsername(String username) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, username.toLowerCase());
        return count(wrapper) > 0;
    }

    @Override
    public boolean existsByMobile(String mobile) {
        if (StrUtil.isBlank(mobile)) {
            return false;
        }
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getMobile, mobile);
        return count(wrapper) > 0;
    }

    @Override
    public SysUser getByUsername(String username) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUser::getUsername, username.toLowerCase());
        return getOne(wrapper);
    }

    @Override
    public void updateLoginInfo(Long userId, String ip) {
        LambdaUpdateWrapper<SysUser> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(SysUser::getId, userId)
                .set(SysUser::getLastLoginTime, LocalDateTime.now())
                .set(SysUser::getLastLoginIp, ip);
        update(wrapper);
    }
}
