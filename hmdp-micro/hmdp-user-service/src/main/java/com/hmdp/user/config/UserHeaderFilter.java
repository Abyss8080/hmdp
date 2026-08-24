package com.hmdp.user.config;

import com.hmdp.user.dto.UserDTO;
import com.hmdp.user.utils.UserHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@Component
public class UserHeaderFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String userId = request.getHeader("X-User-Id");
        if (userId != null && !userId.isEmpty()) {
            UserDTO userDTO = new UserDTO();
            userDTO.setId(Long.parseLong(userId));
            userDTO.setNickName(request.getHeader("X-User-NickName"));
            userDTO.setIcon(request.getHeader("X-User-Icon"));
            UserHolder.saveUser(userDTO);
        }
        try {
            filterChain.doFilter(request, response);
        } finally {
            UserHolder.removeUser();
        }
    }
}
