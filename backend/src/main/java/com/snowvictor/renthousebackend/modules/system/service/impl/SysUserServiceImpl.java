package com.snowvictor.renthousebackend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.bean.copier.CopyOptions;
import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.snowvictor.renthousebackend.common.constant.RedisKeyConstants;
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
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.LoginVO;
import com.snowvictor.renthousebackend.modules.system.vo.UserInfoVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import com.snowvictor.renthousebackend.modules.system.dto.UpdatePasswordDTO;
import com.snowvictor.renthousebackend.modules.system.dto.UpdateProfileDTO;
import com.snowvictor.renthousebackend.modules.system.vo.UserProfileVO;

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

    @Autowired
    private FileUploadService fileUploadService;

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
        Integer roleCode = registerDTO.getRole();
        UserRoleEnum role = UserRoleEnum.fromCode(roleCode);
        if (role == null || (role != UserRoleEnum.LANDLORD && role != UserRoleEnum.TENANT)) {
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
        user.setRole(role);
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
    public UserProfileVO getProfile() {
        Long userId = UserContext.getRequiredUserId();
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        UserProfileVO vo = new UserProfileVO();
        BeanUtil.copyProperties(user, vo);

        if (user.getRole() != null) {
            vo.setRole(user.getRole().getCode());
        }

        // 手机号脱敏
        vo.setMobileMasked(DesensitizeUtils.mobileDesensitize(user.getMobile()));
        // 身份证脱敏
        vo.setIdCardMasked(DesensitizeUtils.idCardDesensitize(user.getIdCard()));

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateProfile(UpdateProfileDTO dto) {
        Long userId = UserContext.getRequiredUserId();
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        String nickname = StrUtil.trimToNull(dto.getNickname());
        String mobile = StrUtil.trimToNull(dto.getMobile());
        String email = StrUtil.trimToNull(dto.getEmail());
        String avatar = StrUtil.trimToNull(dto.getAvatar());
        String realName = StrUtil.trimToNull(dto.getRealName());
        String idCard = StrUtil.trimToNull(dto.getIdCard());

        // 校验手机号是否被其他用户占用
        if (StrUtil.isNotBlank(mobile) && !mobile.equals(user.getMobile())) {
            if (existsByMobile(mobile)) {
                throw new BusinessException(ResultCode.USER_ALREADY_EXISTS, "手机号已被其他用户使用");
            }
        }

        // 房东实名校验
        if (user.getRole() == UserRoleEnum.LANDLORD) {
            String finalRealName = StrUtil.isNotBlank(realName) ? realName : user.getRealName();
            String finalIdCard = StrUtil.isNotBlank(idCard) ? idCard : user.getIdCard();
            if (StrUtil.isBlank(finalRealName) || StrUtil.isBlank(finalIdCard)) {
                throw new BusinessException(ResultCode.PARAM_FORMAT_ERROR, "房东用户必须填写真实姓名和身份证号");
            }
        }

        if (nickname != null) {
            user.setNickname(nickname);
        }
        if (mobile != null) {
            user.setMobile(mobile);
        }
        if (email != null) {
            user.setEmail(email);
        }
        if (avatar != null) {
            user.setAvatar(avatar);
        }
        if (dto.getGender() != null) {
            user.setGender(dto.getGender());
        }
        if (realName != null) {
            user.setRealName(realName);
        }
        if (idCard != null) {
            user.setIdCard(idCard);
        }
        updateById(user);

        if (StrUtil.isNotBlank(dto.getAvatarFileId())) {
            fileUploadService.bindFiles(
                    Collections.singletonList(dto.getAvatarFileId()),
                    String.valueOf(userId),
                    "USER"
            );
        }

        // 更新Session中的用户信息
        UserContext.updateUser(user);
    }

    @Override
    public void updatePassword(UpdatePasswordDTO dto) {
        Long userId = UserContext.getRequiredUserId();
        SysUser user = getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 校验旧密码
        if (!PasswordUtils.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR, "旧密码错误");
        }

        // 更新密码
        user.setPassword(PasswordUtils.encode(dto.getNewPassword()));
        updateById(user);

        // 退出登录（可选，或者让用户重新登录）
        // StpUtil.logout();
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
        // 查询用户信息
        SysUser sysUser = this.getById(id);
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

    /**
     * 启用或禁用用户账号
     * @param id 用户id
     * @param status 0禁用 / 1启用
     */
    @Override
    public void updateStatus(Long id, Byte status) {
        // 1. 查询被操作用户是否存在
        SysUser targetUser = this.getById(id);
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
        boolean success = this.updateById(targetUser);
        if (!success) {
            throw new BusinessException(ResultCode.DB_UPDATE_FAILED);
        }

        log.info("更新用户状态: userId={}, status={}, operatorId={}", id, status, UserContext.getUserId());
    }

    @Override
    public void updateUser(UserUpdateDTO userUpdateDTO) {
        // 1. 检查用户是否存在
        SysUser user = getById(userUpdateDTO.getId());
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
        updateById(user);
        log.info("更新用户信息: userId={}", userUpdateDTO.getId());
    }

    @Override
    public void deleteUserById(Long id) {
        //TODO 判空已在controller完成,后期其他controller调用该方法再考虑判空
        SysUser sysUser = this.getById(id);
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
                .role(user.getRole() != null ? user.getRole().getCode() : null)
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
