package com.java.eventticketingspring.auth;

import com.java.eventticketingspring.auth.AuthDtos.AuthResponse;
import com.java.eventticketingspring.auth.AuthDtos.LoginRequest;
import com.java.eventticketingspring.auth.AuthDtos.RegisterRequest;
import com.java.eventticketingspring.common.ConflictException;
import com.java.eventticketingspring.user.User;
import com.java.eventticketingspring.user.UserRepository;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = normalize(req.email());
        if (users.existsByEmail(email)) {
            throw new ConflictException("Email is already registered.");
        }
        // The UNIQUE(email) constraint still backs this check if two requests race.
        User user = users.saveAndFlush(new User(email, encoder.encode(req.password()), req.role()));
        return toResponse(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmail(normalize(req.email()))
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                // Same message for unknown email and wrong password: no user enumeration.
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password."));
        return toResponse(user);
    }

    private AuthResponse toResponse(User user) {
        return new AuthResponse(jwt.issue(user), "Bearer", jwt.ttlSeconds());
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
