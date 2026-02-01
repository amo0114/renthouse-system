package com.snowvictor.renthousebackend.modules.system.controller;

import com.snowvictor.renthousebackend.common.result.Result;
import com.snowvictor.renthousebackend.modules.system.dto.UpdatePasswordDTO;
import com.snowvictor.renthousebackend.modules.system.dto.UpdateProfileDTO;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import com.snowvictor.renthousebackend.modules.system.vo.UserProfileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "个人中心")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserProfileController {

    private final SysUserService sysUserService;

    @Operation(summary = "获取个人资料")
    @GetMapping("/profile")
    public Result<UserProfileVO> getProfile() {
        UserProfileVO profile = sysUserService.getProfile();
        return Result.success(profile);
    }

    @Operation(summary = "更新个人资料")
    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestBody @Valid UpdateProfileDTO updateProfileDTO) {
        sysUserService.updateProfile(updateProfileDTO);
        return Result.success();
    }

    @Operation(summary = "修改密码")
    @PostMapping("/password")
    public Result<Void> updatePassword(@RequestBody @Valid UpdatePasswordDTO updatePasswordDTO) {
        sysUserService.updatePassword(updatePasswordDTO);
        return Result.success();
    }
}
