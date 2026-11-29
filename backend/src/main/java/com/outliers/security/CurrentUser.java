package com.outliers.security;

import com.outliers.handler.exception.UnauthorizedException;
import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CurrentUser {
    private final UserRepository userRepository;

    public Long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Long id) {
            return id;
        }
        throw new UnauthorizedException();
    }

    public User get() {
        return userRepository.findById(id()).orElseThrow(UnauthorizedException::new);
    }
}
