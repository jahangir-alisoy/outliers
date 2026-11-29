package com.outliers.security;

import com.outliers.handler.exception.UnauthorizedException;
import com.outliers.model.User;
import com.outliers.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {
    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long id) return id;
        throw new UnauthorizedException();
    }

    public User get() {
        return users.findById(id()).orElseThrow(UnauthorizedException::new);
    }
}
