package com.cms.common;

/** 业务异常：携带标准 HTTP/业务状态码 */
public class BusinessException extends RuntimeException {

    private final Integer code;

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(String message) {
        this(400, message);
    }

    public Integer getCode() {
        return code;
    }
}
