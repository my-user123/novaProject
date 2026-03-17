package com.yang.code.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.yang.code.domain.entity.ConversationMember;
import com.yang.code.mapper.ConversationMemberMapper;
import com.yang.code.service.ConversationMemberService;
import com.yang.code.service.ConversationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ConversationMemberServiceImpl extends ServiceImpl<ConversationMemberMapper, ConversationMember>
        implements ConversationMemberService {

    private final ConversationService conversationService;

}
