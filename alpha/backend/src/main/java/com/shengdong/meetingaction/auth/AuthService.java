package com.shengdong.meetingaction.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import com.shengdong.meetingaction.entity.SysUser;
import com.shengdong.meetingaction.mapper.SysUserMapper;
import com.shengdong.meetingaction.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(SysUserMapper userMapper, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional(readOnly = true)
    public AuthDtos.LoginResponse login(LoginRequest request) {
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.username().trim()));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(ErrorCode.AUTH_001);
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiException(ErrorCode.AUTH_003);
        }
        String token = jwtService.issue(user.getId(), user.getRole());
        return new AuthDtos.LoginResponse(token, jwtService.ttlSeconds(), toBrief(user));
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserBrief me(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new ApiException(ErrorCode.AUTH_002);
        }
        return toBrief(user);
    }

    private AuthDtos.UserBrief toBrief(SysUser user) {
        return new AuthDtos.UserBrief(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getRole(), user.getStatus());
    }
}
