package com.shengdong.meetingaction.security;

import com.shengdong.meetingaction.entity.SysUser;
import com.shengdong.meetingaction.mapper.SysUserMapper;
import com.shengdong.meetingaction.common.ApiException;
import com.shengdong.meetingaction.common.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class JwtAuthInterceptor implements HandlerInterceptor {
    private final JwtService jwtService;
    private final SysUserMapper userMapper;

    public JwtAuthInterceptor(JwtService jwtService, SysUserMapper userMapper) {
        this.jwtService = jwtService;
        this.userMapper = userMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (!StringUtils.hasText(header) || !header.startsWith("Bearer ")) {
            throw new ApiException(ErrorCode.AUTH_002);
        }
        String token = header.substring(7).trim();
        if (!StringUtils.hasText(token)) {
            throw new ApiException(ErrorCode.AUTH_002);
        }
        Long userId = jwtService.parseUserId(token);
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw new ApiException(ErrorCode.AUTH_002);
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new ApiException(ErrorCode.AUTH_003);
        }
        AuthContext.set(new CurrentUser(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole()));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        AuthContext.clear();
    }
}
