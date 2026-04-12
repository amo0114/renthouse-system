package com.snowvictor.renthousebackend.modules.admin.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.admin.dto.UserPageQueryDTO;
import com.snowvictor.renthousebackend.modules.admin.dto.UserUpdateDTO;
import com.snowvictor.renthousebackend.modules.admin.service.AdminUserService;
import com.snowvictor.renthousebackend.modules.admin.vo.UserDetailVO;
import com.snowvictor.renthousebackend.modules.admin.vo.UserPageVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.validator.constraints.Range;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端用户模块控制器
 *
 * @author MoYuan
 * @since 2025-12-28
 */
@Tag(name = "管理端用户模块", description = "管理员用户端")
@RestController
@RequestMapping("/admin")
@Slf4j
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    @Operation(summary = "查询用户列表", description = "管理端用户列表分页查询")
    @GetMapping("/user/page")
    public Result<IPage<UserPageVO>> pageUsers(UserPageQueryDTO queryDTO) {
        IPage<UserPageVO> page = adminUserService.pageUsers(queryDTO);
        return Result.success(page);
    }

    @Operation(summary = "根据用户id查询用户信息", description = "管理端根据用户id查询用户信息")
    @GetMapping("/user/{id}")
    public Result<UserDetailVO> getUserInfoById(@PathVariable @NotNull(message = "用户ID不能为空") Long id) {
        log.info("传入的用户id为:{}", id);
        UserDetailVO sysUser = adminUserService.getUserInfoById(id);
        return Result.success(sysUser);
    }

    @Operation(summary = "启用或禁用用户", description = "管理端用户列表启用或禁用用户")
    @PutMapping("/user/{id}/status")
    @OperLog(module = "用户管理", operation = "修改用户状态")
    public Result<Void> updateStatus(
            @PathVariable @NotNull(message = "用户ID不能为空") Long id,
            @RequestParam @NotNull(message = "状态不能为空")
            @Range(min = 0, max = 1, message = "状态值无效") Byte status) {

        adminUserService.updateStatus(id, status);
        return Result.success();
    }

    @Operation(summary = "修改用户信息", description = "管理端修改用户信息")
    @PutMapping("/user")
    @OperLog(module = "用户管理", operation = "修改用户信息")
    public Result<Void> update(@RequestBody @Valid UserUpdateDTO userUpdateDTO) {
        adminUserService.updateUser(userUpdateDTO);
        return Result.success();
    }

    @Operation(summary = "根据id删除用户", description = "管理端根据id删除用户(软删除)")
    @DeleteMapping("/user/{id}")
    @OperLog(module = "用户管理", operation = "删除用户")
    public Result<Void> deleteUserById(@PathVariable @NotNull(message = "用户id不能为空!") Long id) {
        adminUserService.deleteUserById(id);
        return Result.success();
    }
}
