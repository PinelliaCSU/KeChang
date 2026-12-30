package com.kechang.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import lombok.Data;

/**
 * 更新用户资料 DTO
 */
@Data
public class ProfileDTO {

    private String nickname;
    private String phone;
    @Email(message = "邮箱格式不正确")
    private String email;
    private String avatar;
}
