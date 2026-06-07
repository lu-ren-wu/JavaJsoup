package com.contentgen.module.publish.wechat;

import lombok.Getter;

@Getter
public class WechatApiException extends RuntimeException {
    private final int errCode;
    public WechatApiException(int errCode, String message) {
        super(message);
        this.errCode = errCode;
    }
}
