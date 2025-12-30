package com.snowvictor.renthousebackend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
import com.snowvictor.renthousebackend.common.constant.UserRoleConstants;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.DesensitizeUtils;
import com.snowvictor.renthousebackend.common.utils.PasswordUtils;
import com.snowvictor.renthousebackend.common.utils.ServletUtils;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.admin.dto.UserPageQueryDTO;
import com.snowvictor.renthousebackend.modules.admin.dto.UserUpdateDTO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserDetailVO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserPageVO;
import com.snowvictor.renthousebackend.modules.system.dto.LoginDTO;
import com.snowvictor.renthousebackend.modules.system.dto.RegisterDTO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.mapper.SysUserMapper;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.LoginVO;
import com.snowvictor.renthousebackend.modules.system.vo.UserInfoVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 * 用户表 服务实现类
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {

    /**
     * 最大登录失败次数
     */
    private static final int MAX_FAIL_COUNT = 5;

    /**
     * 锁定时间（分钟）
     */
    private static final int LOCK_MINUTES = 30;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Override
    public LoginVO login(LoginDTO loginDTO) {
        // 用户名不区分大小写
        String username = loginDTO.getUsername().toLowerCase();

        // 1. 检查账号是否被锁定
        checkAccountLock(username);

        // 2. 查询用户
        SysUser user = getByUsername(username);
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
        updateLoginInfo(user.getId(), clientIp);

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
        Integer role = registerDTO.getRole();
        if (role == null || (role != UserRoleConstants.LANDLORD && role != UserRoleConstants.TENANT)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "角色只能选择房东或租客");
        }

        // 3. 用户名转小写（不区分大小写）
        String username = registerDTO.getUsername().toLowerCase();

        // 4. 检查用户名是否已存在
        if (existsByUsername(username)) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS, "用户名已被注册");
        }

        // 5. 检查手机号是否已存在（如果填写了手机号）
        if (StrUtil.isNotBlank(registerDTO.getMobile()) && existsByMobile(registerDTO.getMobile())) {
            throw new BusinessException(ResultCode.USER_ALREADY_EXISTS, "手机号已被注册");
        }

        // 6. 创建用户
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(PasswordUtils.encode(registerDTO.getPassword()));
        user.setNickname(StrUtil.isNotBlank(registerDTO.getNickname()) ? registerDTO.getNickname() : username);
        user.setMobile(registerDTO.getMobile());
        user.setRole(role.byteValue());
        user.setStatus((byte) 1);
        user.setGender((byte) 0);

        // 7. 保存用户
        save(user);
        log.info("用户注册成功: userId={}, username={}", user.getId(), username);

        // 8. 注册成功后自动登录
        String device = getDeviceType();
        StpUtil.login(user.getId(), device);
        StpUtil.getSession().set("user", user);

        // 9. 更新登录信息
        String clientIp = ServletUtils.getClientIp();
        updateLoginInfo(user.getId(), clientIp);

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
            user = getById(userId);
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
            user = getById(userId);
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

    /**
     *  用户列表分页查询
     * @param queryDTO 查询条件
     * @return
     */
    @Override
    public IPage<UserPageVO> pageUsers(UserPageQueryDTO queryDTO) {
        // 1. 构造分页对象
        Page<SysUser> page = new Page<>(queryDTO.getPageNo(), queryDTO.getPageSize());

        // 2. 构造查询条件（使用 QueryWrapper 以便支持表达式排序）
        QueryWrapper<SysUser> qw = new QueryWrapper<>();

        // 逻辑删除过滤
        qw.eq("is_deleted", 0);

        // 关键词：用户名 or 手机号 模糊查询
        if (StrUtil.isNotBlank(queryDTO.getKeyword())) {
            String keyword = queryDTO.getKeyword().trim();
            qw.and(w -> w.like("username", keyword)
                    .or()
                    .like("mobile", keyword));
        }

        // 角色筛选
        if (queryDTO.getRole() != null) {
            qw.eq("role", queryDTO.getRole());
        }

        // 状态筛选
        if (queryDTO.getStatus() != null) {
            qw.eq("status", queryDTO.getStatus());
        }

        // ⭐ 核心排序：管理员置顶 + 再按创建时间倒序
        // (role = 1) 在 MySQL 里会算成 0/1，管理员为1，DESC时管理员先排
        qw.last("ORDER BY (role = 1) DESC, create_time DESC");

        // 3. 执行分页查询
        IPage<SysUser> userPage = this.page(page, qw);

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

    /**
     *  根据用户id查询用户详情
     * @param id 用户id
     * @return
     */
    @Override
    public UserDetailVO getUserInfoById(Long id) {
        // 判空
        // 查询用户信息
        SysUser sysUser = this.getById(id);
        if (sysUser == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        //TODO 用户信息某些字段不需要返回
        //存在返回用户信息
        return BeanUtil.copyProperties(sysUser, UserDetailVO.class);
    }

    /**
     * 启用或禁用用户账号
     * @param id 用户id
     * @param status 0禁用 / 1启用
     */
    @Override
    public void updateStatus(Long id, Integer status) {
        // 1. 检查用户是否存在
        SysUser user = this.getById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }

        // 2. 业务规则校验
        Long currentUserId = UserContext.getRequiredUserId();

        // 2.1 不能禁用自己
        if (id.equals(currentUserId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能修改自己的账号状态");
        }

        // 2.2 管理员不能禁用其他管理员
        if (user.getRole() != null && user.getRole() == UserRoleConstants.ADMIN) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不能修改管理员的账号状态");
        }

        // 3. 执行更新
        boolean result = this.update(Wrappers.<SysUser>lambdaUpdate()
                .eq(SysUser::getId, id)
                .set(SysUser::getStatus, status)
        );

        // 4. 检查更新结果(可选,MyBatis-Plus的update返回false时通常是条件不匹配)
        if (!result) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR);
        }

        // 5. 记录日志
        log.info("更新用户状态: userId={}, status={}, operatorId={}", id, status, currentUserId);
    }

    /**
     * 更新用户信息
     * @param userUpdateDTO 更新信息
     */
    @Override
    public void updateUser(UserUpdateDTO userUpdateDTO) {
        // 1. 检查用户是否存在
        SysUser user = getById(userUpdateDTO.getId());
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }
        // null值不复制
        BeanUtil.copyProperties(userUpdateDTO,user, CopyOptions.create().ignoreNullValue());
        //更新
        updateById(user);
        log.info("更新用户信息: userId={}", userUpdateDTO.getId());
    }

    /**
     * 根据用户id删除用户/软删除
     * @param id 用户id
     */
    @Override
    public void deleteUserById(Long id) {
        //TODO 判空已在controller完成,后期其他controller调用该方法再考虑判空
        SysUser sysUser = this.getById(id);
        if (sysUser == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 2. 业务校验（可选）
        // 不能删除超级管理员
        if (sysUser.getRole().equals((byte) 0)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "超级管理员不能删除");
        }

        // 不能删除自己
         Long currentUserId = UserContext.getRequiredUserId();
         if (id.equals(currentUserId)) {
             throw new BusinessException(ResultCode.FORBIDDEN, "不能删除自己");
         }

        // 3. 执行逻辑删除
        boolean success = this.removeById(id);
        if (!success) {
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "删除用户失败");
        }
        log.info("删除用户成功: userId={}, username={}", id, sysUser.getUsername());
    }

    private UserPageVO buildUserPageVO(SysUser user) {
        return UserPageVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .mobile(user.getMobile())
                .role(user.getRole() != null ? user.getRole().intValue() : null)
                .status(user.getStatus() != null ? user.getStatus().intValue() : null)
                .lastLoginTime(user.getLastLoginTime())
                .createTime(user.getCreateTime())
                .build();
    }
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
                    return "MINI";  // 微信小程序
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
                .role(user.getRole() != null ? user.getRole().intValue() : null)
                .roleName(UserRoleConstants.getRoleName(user.getRole()))
                .lastLoginTime(user.getLastLoginTime())
                .lastLoginIp(user.getLastLoginIp())
                .createTime(user.getCreateTime())
                .build();
    }
}
