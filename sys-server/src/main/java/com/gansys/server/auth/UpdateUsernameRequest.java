package com.gansys.server.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateUsernameRequest {
    @NotBlank(message = "用户名不能为空")
    @Size(max = 32, message = "用户名最长 32 字")
    private String username;
}
