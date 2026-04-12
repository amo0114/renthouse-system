package com.snowvictor.renthousebackend.modules.system.service;

import com.snowvictor.renthousebackend.modules.system.dto.UpdatePasswordDTO;
import com.snowvictor.renthousebackend.modules.system.dto.UpdateProfileDTO;
import com.snowvictor.renthousebackend.modules.system.vo.UserProfileVO;

/**
 * 用户个人资料服务
 * <p>
 * 负责用户个人资料的查询和修改，以及密码修改
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface UserProfileService {

    /**
     * 获取个人资料
     *
     * @return 个人资料VO
     */
    UserProfileVO getProfile();

    /**
     * 更新个人资料
     *
     * @param updateProfileDTO 更新参数
     */
    void updateProfile(UpdateProfileDTO updateProfileDTO);

    /**
     * 修改密码
     *
     * @param updatePasswordDTO 密码参数
     */
    void updatePassword(UpdatePasswordDTO updatePasswordDTO);
}
