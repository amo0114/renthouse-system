package com.snowvictor.renthousebackend.modules.admin.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.modules.admin.dto.UserPageQueryDTO;
import com.snowvictor.renthousebackend.modules.admin.dto.UserUpdateDTO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserDetailVO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserPageVO;
import jakarta.validation.constraints.NotNull;
import org.hibernate.validator.constraints.Range;

/**
 * 管理端用户服务
 * <p>
 * 负责管理端的用户管理操作：列表查询、详情查看、状态管理、用户编辑、删除
 * </p>
 *
 * @author MoYuan
 * @since 2025-12-26
 */
public interface AdminUserService {

    /**
     * 用户列表分页查询
     *
     * @param queryDTO 查询条件
     * @return 用户列表
     */
    IPage<UserPageVO> pageUsers(UserPageQueryDTO queryDTO);

    /**
     * 根据用户id查询用户详细信息
     *
     * @param id 用户id
     * @return 用户信息
     */
    UserDetailVO getUserInfoById(Long id);

    /**
     * 启用或禁用用户
     *
     * @param id     用户id
     * @param status 0禁用 / 1启用
     */
    void updateStatus(@NotNull(message = "用户ID不能为空") Long id,
                      @NotNull(message = "状态不能为空") @Range(min = 0, max = 1, message = "状态值无效") Byte status);

    /**
     * 管理端更新用户信息
     *
     * @param userUpdateDTO 更新信息
     */
    void updateUser(UserUpdateDTO userUpdateDTO);

    /**
     * 管理端根据用户id删除用户(软删除)
     *
     * @param id 用户id
     */
    void deleteUserById(@NotNull(message = "用户id不能为空!") Long id);
}
