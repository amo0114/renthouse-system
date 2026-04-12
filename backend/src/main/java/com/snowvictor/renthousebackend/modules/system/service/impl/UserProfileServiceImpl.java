package com.snowvictor.renthousebackend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.snowvictor.renthousebackend.common.enums.ResultCode;
import com.snowvictor.renthousebackend.common.exception.BusinessException;
import com.snowvictor.renthousebackend.common.utils.DesensitizeUtils;
import com.snowvictor.renthousebackend.common.utils.PasswordUtils;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.system.dto.UpdatePasswordDTO;
import com.snowvictor.renthousebackend.modules.system.dto.UpdateProfileDTO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import com.snowvictor.renthousebackend.modules.system.service.FileUploadService;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.service.UserProfileService;
import com.snowvictor.renthousebackend.modules.system.vo.UserProfileVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;

/**
 * 用户个人资料服务实现
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserProfileServiceImpl implements UserProfileService {

    private final SysUserService sysUserService;
    private final FileUploadService fileUploadService;

    @Override
    public UserProfileVO getProfile() {
        Long userId = UserContext.getRequiredUserId();
        SysUser user = sysUserService.getById(userId);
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
        SysUser user = sysUserService.getById(userId);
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
            if (sysUserService.existsByMobile(mobile)) {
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
        sysUserService.updateById(user);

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
        SysUser user = sysUserService.getById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.USER_NOT_FOUND);
        }

        // 校验旧密码
        if (!PasswordUtils.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.USER_PASSWORD_ERROR, "旧密码错误");
        }

        // 更新密码
        user.setPassword(PasswordUtils.encode(dto.getNewPassword()));
        sysUserService.updateById(user);

        log.info("用户修改密码成功: userId={}", userId);
    }
}
