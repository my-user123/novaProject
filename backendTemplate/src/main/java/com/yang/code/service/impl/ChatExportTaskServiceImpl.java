package com.yang.code.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.domain.entity.ChatExportTask;
import com.yang.code.mapper.ChatExportTaskMapper;
import com.yang.code.service.ChatExportTaskService;
import org.springframework.stereotype.Service;

@Service
public class ChatExportTaskServiceImpl extends ServiceImpl<ChatExportTaskMapper, ChatExportTask>
        implements ChatExportTaskService {
}
