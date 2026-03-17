package com.yang.code.service;

import com.yang.code.domain.dto.LoginDTO;
import com.yang.code.domain.dto.RegisterDTO;
import com.yang.code.domain.vo.LoginVO;

public interface AuthService {

    LoginVO login(LoginDTO loginDTO);

    void register(RegisterDTO registerDTO);

    void checkEmail(String email);

    void logout(Long userId, String jwtId);
}
