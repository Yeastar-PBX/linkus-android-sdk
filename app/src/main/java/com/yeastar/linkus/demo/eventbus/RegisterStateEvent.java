package com.yeastar.linkus.demo.eventbus;

/**
 * SIP注册状态变更事件
 */
public class RegisterStateEvent {

    /**
     * 0 注册成功, -1 取消注册成功, -2 注册或取消注册失败
     */
    private int registerStatus;
    /**
     * SIP状态码
     */
    private int statusCode;

    public RegisterStateEvent(int registerStatus, int statusCode) {
        this.registerStatus = registerStatus;
        this.statusCode = statusCode;
    }

    public int getRegisterStatus() {
        return registerStatus;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
