package com.labelprint.common;

/**
 * 业务异常：由全局异常处理器转换为 Result.error(msg)。
 */
public class BusinessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }
}
