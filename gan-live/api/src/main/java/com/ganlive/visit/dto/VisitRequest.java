package com.ganlive.visit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 前台 /visit.js 上报的一次页面访问。
 * 只接收页面维度数据；IP / User-Agent / 登录用户由服务端根据请求补齐，不能由客户端指定。
 */
@Data
public class VisitRequest {
    @NotBlank(message = "path 不能为空")
    @Size(max = 255, message = "path 过长")
    private String path;

    @Size(max = 200, message = "title 过长")
    private String title;

    @Size(max = 512, message = "referrer 过长")
    private String referrer;

    @NotBlank(message = "visitorId 不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_-]{8,64}$", message = "visitorId 不合法")
    private String visitorId;
}
