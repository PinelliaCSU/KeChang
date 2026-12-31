package com.kechang.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 更新用户资料 DTO
 */
@Data
public class ProfileDTO {

    @Size(max = 50, message = "昵称不能超过50个字符")
    private String nickname;
    @Size(max = 20, message = "手机号不能超过20个字符")
    private String phone;
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过100个字符")
    private String email;
    @Size(max = 255, message = "头像地址不能超过255个字符")
    private String avatar;
}
