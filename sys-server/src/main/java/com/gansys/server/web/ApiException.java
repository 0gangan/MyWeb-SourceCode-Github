package com.gansys.server.web;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** 带 HTTP 状态码的业务异常，响应体统一为 {"message":"..."}。 */
@Getter
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

}
