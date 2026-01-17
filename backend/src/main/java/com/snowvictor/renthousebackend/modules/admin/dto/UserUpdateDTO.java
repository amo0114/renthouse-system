package com.snowvictor.renthousebackend.modules.admin.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import org.hibernate.validator.constraints.Length;
import org.hibernate.validator.constraints.Range;
import org.hibernate.validator.constraints.URL;

/**
 * 修改用户信息 DTO
 * @author MoYuan
 */
@Data
public class UserUpdateDTO {
    
    @NotNull(message = "用户ID不能为空")
    private Long id;
    
    @NotBlank(message = "昵称不能为空")
    @Length(max = 50, message = "昵称最多50个字符")
    private String nickname;
    
    @Length(max = 50, message = "真实姓名最多50个字符")
    private String realName;
    
    @Range(min = 0, max = 2, message = "性别值无效")
    private Byte gender;
    
    @Email(message = "邮箱格式不正确")
    @Length(max = 100, message = "邮箱最多100个字符")
    private String email;
    
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String mobile;
    
    @URL(message = "头像URL格式不正确")
    private String avatar;

    @Range(min = 1, max = 3, message = "角色值无效")
    private Integer role;
}
