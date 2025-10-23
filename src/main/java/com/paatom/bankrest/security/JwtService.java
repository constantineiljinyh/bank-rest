package com.paatom.bankrest.security;

import org.springframework.security.core.userdetails.UserDetails;


public interface JwtService {
    String generateToken(UserDetails user);
    boolean isValid(String token);
    boolean isValidForUser(String token, UserDetails user);
    String getUsername(String token);
}
