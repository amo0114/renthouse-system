package com.snowvictor.renthousebackend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.DesensitizeUtils;
import com.snowvictor.renthousebackend.common.utils.PasswordUtils;
import com.snowvictor.renthousebackend.common.utils.ServletUtils;
import com.snowvictor.renthousebackend.modules.system.dto.LoginDTO;
import com.snowvictor.renthousebackend.modules.system.dto.RegisterDTO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import com.snowvictor.renthousebackend.modules.system.service.AuthService;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.LoginVO;
import com.snowvictor.renthousebackend.modules.system.vo.UserInfoVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

/**
 * 认证服务实现
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /**
     * 最大登录失败次数
     */
    private static final int MAX_FAIL_COUNT = 5;

    /**
     * 锁定时间（分钟）
     */
    private static final int LOCK_MINUTES = 30;

    private final SysUserService sysUserService;
    private final StringRedisTemplate redisTemplate;

    @Override
    public LoginVO login(LoginDTO loginDTO) {
        // 用户名不区分大小写
        String username = loginDTO.getUsername().toLowerCase();

        // 1. 检查账号是否被锁定
        checkAccountLock(username);

        // 2. 查询用户
        SysUser user = sysUserService.getByUsername(username);
        if (user == null) {
            handleLoginFail(username);
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR);
        }

        // 3. 校验密码
        if (!PasswordUtils.matches(loginDTO.getPassword(), user.getPassword())) {
            handleLoginFail(username);
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR);
        }

        // 4. 检查用户状态
        if (user.getStatus() == null || user.getStatus() == 0) {
            throw new BusinessException(ResultCode.USER_DISABLED);
        }

        // 5. 清除登录失败记录
        clearLoginFail(username);

        // 6. 获取设备标识（从请求头或参数获取，默认为PC）
        String device = getDeviceType();

        // 7. 使用Sa-Token登录（指定设备类型，同设备会踢掉旧登录）
        StpUtil.login(user.getId(), device);

        // 8. 将用户信息存入Session
        StpUtil.getSession().set("user", user);

        // 9. 更新登录信息
        String clientIp = ServletUtils.getClientIp();
        sysUserService.updateLoginInfo(user.getId(), clientIp);

        // 10. 构建返回结果
        log.info("用户登录成功: userId={}, username={}, ip={}", user.getId(), username, clientIp);
        return buildLoginVO(user);
    }

    @Override
    public void logout() {
        if (StpUtil.isLogin()) {
            Long userId = StpUtil.getLoginIdAsLong();
            log.info("用户登出: userId={}", userId);
            StpUtil.logout();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginVO register(RegisterDTO registerDTO) {
        // 1. 校验两次密码是否一致
        if (!registerDTO.getPassword().equals(registerDTO.getConfirmPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "两次输入的密码不一致");
        }

        // 2. 校验角色（只允许注册房东或租客）
        Integer roleCode = registerDTO.getRole();
        UserRoleEnum role = UserRoleEnum.fromCode(roleCode);
        if (role == null || (role != UserRoleEnum.LANDLORD && role != UserRoleEnum.TENANT)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "角色只能选择房东或租客");
        }

        // 3. 用户名转小写（不区分大小写）
        String username = registerDTO.getUsername().toLowerCase();

        // 4. 检查用户名是否已存在
        if (sysUserService.existsByUsername(username)) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS, "用户名已被注册");
        }

        // 5. 检查手机号是否已存在（如果填写了手机号）
        if (StrUtil.isNotBlank(registerDTO.getMobile()) && sysUserService.existsByMobile(registerDTO.getMobile())) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS, "手机号已被注册");
        }

        // 6. 创建用户
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(PasswordUtils.encode(registerDTO.getPassword()));
        user.setNickname(StrUtil.isNotBlank(registerDTO.getNickname()) ? registerDTO.getNickname() : username);
        user.setMobile(registerDTO.getMobile());
        user.setRole(role);
        user.setStatus((byte) 1);
        user.setGender((byte) 0);

        // 7. 保存用户
        sysUserService.save(user);
        log.info("用户注册成功: userId={}, username={}", user.getId(), username);

        // 8. 注册成功后自动登录
        String device = getDeviceType();
        StpUtil.login(user.getId(), device);
        StpUtil.getSession().set("user", user);

        // 9. 更新登录信息
        String clientIp = ServletUtils.getClientIp();
        sysUserService.updateLoginInfo(user.getId(), clientIp);

        // 10. 返回登录结果
        return buildLoginVO(user);
    }

    @Override
    public UserInfoVO getCurrentUserInfo() {
        // 1. 获取当前登录用户ID
        Long userId = StpUtil.getLoginIdAsLong();

        // 2. 优先从Session获取
        SysUser user = StpUtil.getSession().getModel("user", SysUser.class);

        // 3. Session中没有则从数据库查询
        if (user == null) {
            user = sysUserService.getById(userId);
            if (user == null) {
                throw new BusinessException(ResultCode.USER_NOT_FOUND);
            }
            // 更新Session
            StpUtil.getSession().set("user", user);
        }

        // 4. 构建返回VO
        return buildUserInfoVO(user);
    }

    @Override
    public LoginVO refreshToken() {
        // 1. 获取当前登录用户
        Long userId = StpUtil.getLoginIdAsLong();
        SysUser user = StpUtil.getSession().getModel("user", SysUser.class);

        if (user == null) {
            user = sysUserService.getById(userId);
            if (user == null) {
                throw new BusinessException(ResultCode.USER_NOT_FOUND);
            }
        }

        // 2. 获取设备类型
        String device = getDeviceType();

        // 3. 注销当前Token
        StpUtil.logout();

        // 4. 重新登录生成新Token
        StpUtil.login(userId, device);
        StpUtil.getSession().set("user", user);

        log.info("Token刷新成功: userId={}", userId);

        // 5. 返回新的登录信息
        return buildLoginVO(user);
    }

    // ==================== 私有方法 ====================

    /**
     * 检查账号是否被锁定
     */
    private void checkAccountLock(String username) {
        String lockKey = RedisKeyConstants.LOGIN_LOCK + username;
        Boolean isLocked = redisTemplate.hasKey(lockKey);
        if (Boolean.TRUE.equals(isLocked)) {
            Long ttl = redisTemplate.getExpire(lockKey, TimeUnit.MINUTES);
            throw new BusinessException(ResultCode.USER_LOGIN_LIMIT,
                    "登录失败次数过多，请" + (ttl != null ? ttl : LOCK_MINUTES) + "分钟后再试");
        }
    }

    /**
     * 处理登录失败
     */
    private void handleLoginFail(String username) {
        String failKey = RedisKeyConstants.LOGIN_FAIL_COUNT + username;
        String lockKey = RedisKeyConstants.LOGIN_LOCK + username;

        // 增加失败次数
        Long failCount = redisTemplate.opsForValue().increment(failKey);
        if (failCount == null) {
            failCount = 1L;
        }

        // 设置失败记录过期时间
        redisTemplate.expire(failKey, LOCK_MINUTES, TimeUnit.MINUTES);

        // 达到最大失败次数，锁定账号
        if (failCount >= MAX_FAIL_COUNT) {
            redisTemplate.opsForValue().set(lockKey, "1", LOCK_MINUTES, TimeUnit.MINUTES);
            redisTemplate.delete(failKey);
            log.warn("账号登录失败次数过多，已锁定: username={}", username);
            throw new BusinessException(ResultCode.USER_LOGIN_LIMIT,
                    "登录失败次数过多，请" + LOCK_MINUTES + "分钟后再试");
        }

        log.warn("登录失败: username={}, 剩余尝试次数={}", username, MAX_FAIL_COUNT - failCount);
    }

    /**
     * 清除登录失败记录
     */
    private void clearLoginFail(String username) {
        String failKey = RedisKeyConstants.LOGIN_FAIL_COUNT + username;
        redisTemplate.delete(failKey);
    }

    /**
     * 获取设备类型
     * 从请求头 X-Device-Type 获取，支持：PC、APP、H5、MINI（小程序）
     * 默认为 PC
     */
    private String getDeviceType() {
        String device = ServletUtils.getRequest() != null
                ? ServletUtils.getRequest().getHeader("X-Device-Type")
                : null;

        // 如果没有传设备类型，根据 User-Agent 简单判断
        if (device == null || device.isEmpty()) {
            String userAgent = ServletUtils.getUserAgent();
            if (userAgent != null) {
                userAgent = userAgent.toLowerCase();
                if (userAgent.contains("android") || userAgent.contains("iphone")) {
                    return "APP";
                } else if (userAgent.contains("micromessenger")) {
                    // 微信小程序
                    return "MINI";
                }
            }
            return "PC";
        }

        return device.toUpperCase();
    }

    /**
     * 构建登录返回VO
     */
    private LoginVO buildLoginVO(SysUser user) {
        // 计算Token过期时间戳
        long tokenTimeout = StpUtil.getTokenTimeout();
        long tokenExpire = System.currentTimeMillis() + (tokenTimeout * 1000);

        return LoginVO.builder()
                .token(StpUtil.getTokenValue())
                .tokenExpire(tokenExpire)
                .userInfo(buildUserInfoVO(user))
                .build();
    }

    /**
     * 构建用户信息VO（手机号脱敏）
     */
    private UserInfoVO buildUserInfoVO(SysUser user) {
        return UserInfoVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .avatar(user.getAvatar())
                .mobile(DesensitizeUtils.mobileDesensitize(user.getMobile()))
                .email(user.getEmail())
                .gender(user.getGender() != null ? user.getGender().intValue() : null)
                .role(user.getRole() != null ? user.getRole().getCode() : null)
                .roleName(user.getRole() != null ? user.getRole().getName() : "未知")
                .lastLoginTime(user.getLastLoginTime())
                .lastLoginIp(user.getLastLoginIp())
                .createTime(user.getCreateTime())
                .build();
    }
}
