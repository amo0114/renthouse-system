package com.snowvictor.renthousebackend.modules.system.controller;

import com.snowvictor.renthousebackend.common.annotation.OperLog;
import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.system.dto.UpdatePasswordDTO;
import com.snowvictor.renthousebackend.modules.system.dto.UpdateProfileDTO;
import com.snowvictor.renthousebackend.modules.system.service.UserProfileService;
import com.snowvictor.renthousebackend.modules.system.vo.UserProfileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 个人中心控制器
 *
 * @author MoYuan
 * @since 2025-12-26
 */
@Tag(name = "个人中心")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserProfileController {

    private final UserProfileService userProfileService;

    @Operation(summary = "获取个人资料")
    @GetMapping("/profile")
    public Result<UserProfileVO> getProfile() {
        UserProfileVO profile = userProfileService.getProfile();
        return Result.success(profile);
    }

    @Operation(summary = "更新个人资料")
    @PutMapping("/profile")
    @OperLog(module = "用户中心", operation = "更新个人资料", saveResult = false)
    public Result<Void> updateProfile(@RequestBody @Valid UpdateProfileDTO updateProfileDTO) {
        userProfileService.updateProfile(updateProfileDTO);
        return Result.success();
    }

    @Operation(summary = "修改密码")
    @PostMapping("/password")
    @OperLog(module = "用户中心", operation = "修改密码", saveResult = false)
    public Result<Void> updatePassword(@RequestBody @Valid UpdatePasswordDTO updatePasswordDTO) {
        userProfileService.updatePassword(updatePasswordDTO);
        return Result.success();
    }
}
