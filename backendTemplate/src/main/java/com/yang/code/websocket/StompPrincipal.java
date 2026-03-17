package com.yang.code.websocket;

import java.security.Principal;

/**
 * STOMP 用户标识，name 使用 userId 字符串。
 */
public class StompPrincipal implements Principal {

    private final String name;

    public StompPrincipal(String name) {
        this.name = name;
    }

    @Override
    public String getName() {
        return name;
    }
}
