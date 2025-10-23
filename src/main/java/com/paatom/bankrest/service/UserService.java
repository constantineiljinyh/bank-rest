package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.UserDTO;
import com.paatom.bankrest.entity.UserEntity;

import java.util.Optional;
import java.util.UUID;

public interface UserService {

    UserEntity getEntity(UUID id);

    Optional<UserEntity> findEntityByUsername(String username);

    CardDTO getOwned(UUID cardId, String username);

    CardDTO requestBlock(UUID cardId, String username);

    UserDTO get(UUID id);

    UserDTO create(String username, String rawPassword, String role);

    void delete(UUID id);
}