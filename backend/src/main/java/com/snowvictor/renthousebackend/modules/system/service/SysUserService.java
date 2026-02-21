package com.snowvictor.renthousebackend.modules.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.snowvictor.renthousebackend.modules.admin.dto.UserPageQueryDTO;
import com.snowvictor.renthousebackend.modules.admin.dto.UserUpdateDTO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserDetailVO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserPageVO;
import com.snowvictor.renthousebackend.modules.system.dto.LoginDTO;
import com.snowvictor.renthousebackend.modules.system.dto.RegisterDTO;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.vo.LoginVO;
import com.snowvictor.renthousebackend.modules.system.vo.UserInfoVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.Range;

import com.snowvictor.renthousebackend.modules.system.dto.UpdatePasswordDTO;
import com.snowvictor.renthousebackend.modules.system.dto.UpdateProfileDTO;
import com.snowvictor.renthousebackend.modules.system.vo.UserProfileVO;

/**
 * 用户表 服务类
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface SysUserService extends IService<SysUser> {

    /**
     * 用户登录
     *
     * @param loginDTO 登录参数
     * @return 登录结果
     */
    LoginVO login(LoginDTO loginDTO);

    /**
     * 用户注册
     *
     * @param registerDTO 注册参数
     * @return 注册后自动登录的结果
     */
    LoginVO register(RegisterDTO registerDTO);

    /**
     * 用户登出
     */
    void logout();

    /**
     * 获取当前登录用户信息
     *
     * @return 用户信息
     */
    UserInfoVO getCurrentUserInfo();

    /**
     * 获取个人资料
     * @return 个人资料VO
     */
    UserProfileVO getProfile();

    /**
     * 更新个人资料
     * @param updateProfileDTO 更新参数
     */
    void updateProfile(UpdateProfileDTO updateProfileDTO);

    /**
     * 修改密码
     * @param updatePasswordDTO 密码参数
     */
    void updatePassword(UpdatePasswordDTO updatePasswordDTO);

    /**
     * 刷新Token
     *
     * @return 新的登录信息
     */
    LoginVO refreshToken();

    /**
     * 根据用户名查询用户
     *
     * @param username 用户名
     * @return 用户信息
     */
    SysUser getByUsername(String username);

    /**
     * 检查用户名是否已存在
     *
     * @param username 用户名
     * @return true-已存在 false-不存在
     */
    boolean existsByUsername(String username);

    /**
     * 检查手机号是否已存在
     *
     * @param mobile 手机号
     * @return true-已存在 false-不存在
     */
    boolean existsByMobile(String mobile);

    /**
     * 更新用户最后登录信息
     *
     * @param userId 用户ID
     * @param ip     登录IP
     */
    void updateLoginInfo(Long userId, String ip);

    /**
     *  用户列表分页查询
     * @param queryDTO 查询条件
     * @return 用户列表
     */
    IPage<UserPageVO> pageUsers(UserPageQueryDTO queryDTO);

    /**
     * 根据用户id查询用户详细信息
     * @param id 用户id
     * @return 用户信息
     */
    UserDetailVO getUserInfoById(Long id);

    /**
     *  启用或禁用用户
     * @param id 用户id
     * @param status 0禁用 / 1启用
     */
    void updateStatus(@NotNull(message = "用户ID不能为空") Long id, @NotNull(message = "状态不能为空") @Range(min = 0, max = 1, message = "状态值无效") Byte status);

    /**
     * 管理端更新用户信息
     * @param userUpdateDTO 更新信息
     */
    void updateUser(@Valid UserUpdateDTO userUpdateDTO);

    /**
     * 管理端根据用户id删除用户(软删除)
     * @param id 用户id
     */
    void deleteUserById(@NotNull(message = "用户id不能为空!") Long id);
}
