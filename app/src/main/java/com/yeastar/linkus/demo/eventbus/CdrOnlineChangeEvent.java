package com.yeastar.linkus.demo.eventbus;

/**
 * 在线 CDR 变更事件（App 层由 CdrOnlineCallback 转发，20050/20067/20161）
 */
public class CdrOnlineChangeEvent {

    private final int eventCode;

    public CdrOnlineChangeEvent(int eventCode) {
        this.eventCode = eventCode;
    }

    public int getEventCode() {
        return eventCode;
    }
}
