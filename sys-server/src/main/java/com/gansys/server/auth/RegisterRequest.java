package com.gansys.server.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank(message = "用户名不能为空")
    @Size(max = 32, message = "用户名最长 32 字")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 64, message = "密码长度需 6-64 位")
    private String password;

    @NotBlank(message = "邀请码不能为空")
    private String inviteCode;
}
