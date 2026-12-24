package com.labelprint.common;

import lombok.Data;

/**
 * 统一响应体：code=1 成功，code=0 失败。
 */
@Data
public class Result<T> {

    public static final int SUCCESS_CODE = 1;
    public static final int ERROR_CODE = 0;

    private int code;

    private String msg;

    private T data;

    public static <T> Result<T> ok(T data) {
        Result<T> result = new Result<>();
        result.setCode(SUCCESS_CODE);
        result.setMsg("success");
        result.setData(data);
        return result;
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> error(String msg) {
        return error(ERROR_CODE, msg);
    }

    public static <T> Result<T> error(int code, String msg) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMsg(msg);
        return result;
    }
}
