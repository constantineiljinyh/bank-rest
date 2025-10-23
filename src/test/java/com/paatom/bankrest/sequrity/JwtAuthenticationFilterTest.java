package com.paatom.bankrest.sequrity;

import com.paatom.bankrest.security.JwtAuthenticationFilter;
import com.paatom.bankrest.security.JwtServiceImpl;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {

    private JwtServiceImpl jwtService;
    private UserDetailsService uds;
    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        jwtService = mock(JwtServiceImpl.class);
        uds = mock(UserDetailsService.class);
        filter = new JwtAuthenticationFilter(jwtService, uds);
        SecurityContextHolder.clearContext();
    }

    @Test
    void no_header_skips() throws ServletException, IOException {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/ping/secure");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void valid_token_sets_authentication() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/ping/secure");
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer good.token");
        MockHttpServletResponse res = new MockHttpServletResponse();

        when(jwtService.isValid("good.token")).thenReturn(true);
        when(jwtService.getUsername("good.token")).thenReturn("john");
        UserDetails user = User.withUsername("john").password("x").roles("USER").build();
        when(uds.loadUserByUsername("john")).thenReturn(user);
        when(jwtService.isValidForUser("good.token", user)).thenReturn(true);

        filter.doFilter(req, res, new MockFilterChain());

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isInstanceOf(UsernamePasswordAuthenticationToken.class);
        assertThat(auth.getName()).isEqualTo("john");
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void invalid_token_does_not_authenticate() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/ping/secure");
        req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer bad.token");
        MockHttpServletResponse res = new MockHttpServletResponse();

        when(jwtService.isValid("bad.token")).thenReturn(false);

        filter.doFilter(req, res, new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}