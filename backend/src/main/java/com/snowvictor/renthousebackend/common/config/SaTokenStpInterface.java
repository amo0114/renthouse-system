package com.snowvictor.renthousebackend.common.config;

import com.snowvictor.renthousebackend.modules.system.enums.UserRoleEnum;
import cn.dev33.satoken.stp.StpInterface;
import com.snowvictor.renthousebackend.common.utils.UserContext;
import com.snowvictor.renthousebackend.modules.system.entity.SysUser;
import com.snowvictor.renthousebackend.modules.system.service.SysUserService;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class SaTokenStpInterface implements StpInterface {

    private final SysUserService sysUserService;

    public SaTokenStpInterface(SysUserService sysUserService) {
        this.sysUserService = sysUserService;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        return Collections.emptyList();
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        SysUser user = UserContext.getUser();
        if (user == null) {
            Long userId = parseLoginId(loginId);
            if (userId != null) {
                user = sysUserService.getById(userId);
                if (user != null) {
                    UserContext.updateUser(user);
                }
            }
        }
        return mapRole(user != null ? user.getRole() : null);
    }

    private List<String> mapRole(UserRoleEnum role) {
        if (role == null) {
            return Collections.emptyList();
        }
        return switch (role) {
            case ADMIN -> List.of("ADMIN");
            case LANDLORD -> List.of("LANDLORD");
            case TENANT -> List.of("TENANT");
        };
    }

    private Long parseLoginId(Object loginId) {
        if (loginId == null) {
            return null;
        }
        if (loginId instanceof Long) {
            return (Long) loginId;
        }
        if (loginId instanceof Number) {
            return ((Number) loginId).longValue();
        }
        try {
            return Long.parseLong(loginId.toString());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
