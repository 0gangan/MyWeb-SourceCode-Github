package com.gancoldher.common;

import lombok.Getter;

/**
 * 可预期的业务/规则错误。
 */
@Getter
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        this(400, message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }
}
