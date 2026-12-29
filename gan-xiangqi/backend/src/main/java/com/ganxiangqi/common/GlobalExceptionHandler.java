package com.ganxiangqi.common;

import com.gansys.auth.SysUnauthenticatedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理，统一转换为 ApiResult。
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ApiResult<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return ApiResult.fail(e.getCode(), e.getMessage());
    }

    @ExceptionHandler(SysUnauthenticatedException.class)
    public ApiResult<Void> handleUnauthenticated(SysUnauthenticatedException e) {
        log.warn("未登录: {}", e.getMessage());
        return ApiResult.fail(401, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ApiResult<Void> handleBadJson(HttpMessageNotReadableException e) {
        return ApiResult.fail(400, "请求参数格式不正确");
    }

    /** 未知路径（含扫描器和旧版页面留下的旧接口）按 404 返回，不记为系统异常。 */
    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiResult<Void> handleNotFound(NoResourceFoundException e) {
        return ApiResult.fail(404, "接口或资源不存在");
    }

    @ExceptionHandler(Exception.class)
    public ApiResult<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return ApiResult.fail(500, "服务器内部错误");
    }
}
