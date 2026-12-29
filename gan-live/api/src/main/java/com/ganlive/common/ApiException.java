package com.ganlive.common;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 业务异常：带 HTTP 状态码，由 GlobalExceptionHandler 统一转成 JSON。
 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

}
