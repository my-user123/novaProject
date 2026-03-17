package com.yang.code.domain.vo;

import lombok.Data;

import java.util.List;

/**
 * 通知分页返回。
 */
@Data
public class NotificationPageVO {

    private Long total;

    private Long current;

    private Long pages;

    private List<NotificationVO> list;
}
