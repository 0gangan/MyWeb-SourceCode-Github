package com.gansys.auth;

/**
 * sys 未登录/登录已失效。各业务后端的 GlobalExceptionHandler 可以把它映射成自己的 401 响应。
 */
public class SysUnauthenticatedException extends RuntimeException {

    public SysUnauthenticatedException(String message) {
        super(message);
    }
}
