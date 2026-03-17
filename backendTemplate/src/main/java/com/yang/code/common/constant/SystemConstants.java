package com.yang.code.common.constant;

/**
 * 系统通用常量
 *
 * @author yang
 */
public final class SystemConstants {

    private SystemConstants() {
    }

    // ==================== 通用状态 ====================

    /**
     * 正常状态
     */
    public static final Integer STATUS_NORMAL = 0;

    /**
     * 禁用状态
     */
    public static final Integer STATUS_DISABLE = 1;

    /**
     * 逻辑删除：未删除
     */
    public static final Integer NOT_DELETED = 0;

    /**
     * 逻辑删除：已删除
     */
    public static final Integer IS_DELETED = 1;

    // ==================== 权限角色 ====================

    /**
     * 超级管理员角色标识
     */
    public static final String ROLE_ADMIN = "ROLE_ADMIN";

    /**
     * 普通用户角色标识
     */
    public static final String ROLE_USER = "ROLE_USER";

    // ==================== 请求相关 ====================

    /**
     * 默认分页起始页码
     */
    public static final int DEFAULT_PAGE_NUM = 1;

    /**
     * 默认每页数量
     */
    public static final int DEFAULT_PAGE_SIZE = 10;

    // TODO 1: 根据业务在此追加更多通用常量
}
