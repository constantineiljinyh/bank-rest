package com.paatom.bankrest.service;

import org.springframework.context.annotation.Profile;

import org.springframework.stereotype.Service;

import java.util.Base64;

@Service
@Profile({"dev","test","prod"})
public class Base64CardCryptoService implements CardCryptoService {
    @Override public String encrypt(String plain) { return Base64.getEncoder().encodeToString(plain.getBytes()); }
    @Override public String decrypt(String enc) { return new String(Base64.getDecoder().decode(enc)); }
}