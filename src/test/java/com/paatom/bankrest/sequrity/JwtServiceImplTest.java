package com.paatom.bankrest.sequrity;

import com.paatom.bankrest.security.JwtServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceImplTest {

    private JwtServiceImpl jwt;
    private UserDetails user;

    @BeforeEach
    void setUp() {
        String raw = "this-is-a-very-long-secret-string-at-least-32-bytes";
        String base64 = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        jwt = new JwtServiceImpl(base64, 5_000);
        user = User.withUsername("john").password("x").roles("USER").build();
    }

    @Test
    void generate_and_validate_token() {
        String token = jwt.generateToken(user);

        assertThat(jwt.isValid(token)).isTrue();
        assertThat(jwt.getUsername(token)).isEqualTo("john");
        assertThat(jwt.isValidForUser(token, user)).isTrue();
    }

    @Test
    void invalid_token_fails() {
        assertThat(jwt.isValid("abc.def.ghi")).isFalse();
        assertThat(jwt.getUsername("abc.def.ghi")).isNull();
    }
}