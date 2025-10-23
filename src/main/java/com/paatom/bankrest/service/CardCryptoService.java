package com.paatom.bankrest.service;

public interface CardCryptoService {
    String encrypt(String plain);
    String decrypt(String encrypted);
}
