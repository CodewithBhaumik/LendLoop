package com.lendloop.security;

import com.lendloop.common.ApiException;
import com.lendloop.user.User;
import com.lendloop.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * The signed-in user, loaded fresh from the database for every request, so a suspension
 * takes effect immediately even though the token itself is still valid.
 */
@Component
public class CurrentUser {

    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public User get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken token)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in again.");
        }
        User user = users.findById(Long.valueOf(token.getName()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Please sign in again."));
        if (user.isSuspended()) {
            throw ApiException.forbidden("This account is suspended. Please contact the LendLoop team.");
        }
        return user;
    }
}
