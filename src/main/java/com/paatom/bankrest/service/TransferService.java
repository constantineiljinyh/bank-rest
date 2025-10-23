package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.TransferDTO;
import com.paatom.bankrest.dto.TransferRequest;
import org.springframework.data.domain.Page;

import java.util.UUID;

public interface TransferService {
    TransferDTO transfer(String username, TransferRequest req);

    Page<TransferDTO> historyForUser(String username, int page, int size);

    Page<TransferDTO> historyForCard(UUID cardId, int page, int size, String username);
}