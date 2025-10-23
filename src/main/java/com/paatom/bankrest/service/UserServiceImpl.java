package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.UserDTO;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.enums.Role;
import com.paatom.bankrest.exception.ForbiddenException;
import com.paatom.bankrest.mapper.CardMapper;
import com.paatom.bankrest.repository.CardDao;
import com.paatom.bankrest.repository.UserDao;
import com.paatom.bankrest.exception.NotFoundException;
import com.paatom.bankrest.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserDao users;
    private final CardDao cards;
    private final PasswordEncoder encoder;

    @Override
    @Transactional(readOnly = true)
    public UserEntity getEntity(UUID id) {
        log.debug("Поиск пользователя по id={}", id);
        return users.findById(id)
                .orElseThrow(() -> {
                    log.error("Пользователь не найден: {}", id);
                    return new NotFoundException("User not found: " + id);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UserEntity> findEntityByUsername(String username) {
        log.debug("Поиск пользователя по username='{}'", username);
        return users.findByUsername(username);
    }

    @Override
    @Transactional(readOnly = true)
    public CardDTO getOwned(UUID cardId, String username) {
        log.info("Пользователь '{}' запрашивает карту {}", username, cardId);

        UserEntity me = users.findByUsername(username)
                .orElseThrow(() -> {
                    log.error("Пользователь не найден: {}", username);
                    return new NotFoundException("User not found: " + username);
                });

        CardEntity entity = cards.findByIdAndOwner(cardId, me.getId())
                .orElseThrow(() -> {
                    log.warn("Попытка доступа к чужой карте: user={}, card={}", username, cardId);
                    return new ForbiddenException("Card not owned by user");
                });

        log.debug("Карта {} успешно найдена для пользователя '{}'", cardId, username);
        return CardMapper.toDto(entity);
    }

    @Override
    public CardDTO requestBlock(UUID cardId, String username) {
        log.info("Пользователь '{}' запрашивает блокировку карты {}", username, cardId);

        UserEntity me = users.findByUsername(username)
                .orElseThrow(() -> {
                    log.error("Пользователь не найден: {}", username);
                    return new NotFoundException("User not found: " + username);
                });

        CardEntity entity = cards.findByIdAndOwner(cardId, me.getId())
                .orElseThrow(() -> {
                    log.warn("Попытка блокировки чужой карты: user={}, card={}", username, cardId);
                    return new ForbiddenException("Card not owned by user");
                });

        if (entity.getStatus() == CardStatus.EXPIRED) {
            log.warn("Попытка блокировать просроченную карту: {}", cardId);
            throw new ValidationException("Card is expired");
        }

        if (entity.getStatus() != CardStatus.BLOCKED) {
            entity.setStatus(CardStatus.BLOCKED);
            log.info("Карта {} пользователя '{}' успешно заблокирована", cardId, username);
        } else {
            log.debug("Карта {} уже заблокирована", cardId);
        }

        return CardMapper.toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public UserDTO get(UUID id) {
        log.debug("Получение DTO пользователя по id={}", id);
        UserEntity e = getEntity(id);
        return toDto(e);
    }

    // === управление пользователями (ADMIN) ===
    @Override
    public UserDTO create(String username, String rawPassword, String role) {
        log.info("Создание пользователя: username='{}', role='{}'", username, role);

        if (username == null || username.isBlank()) {
            log.warn("Попытка создания пользователя без username");
            throw new ValidationException("Username is required");
        }
        if (rawPassword == null || rawPassword.isBlank()) {
            log.warn("Попытка создания пользователя '{}' без пароля", username);
            throw new ValidationException("Password is required");
        }
        if (users.existsByUsername(username)) {
            log.warn("Попытка создания дубликата пользователя '{}'", username);
            throw new ValidationException("Username already exists");
        }

        UserEntity e = UserEntity.builder()
                .username(username)
                .password(encoder.encode(rawPassword))
                .role(Role.valueOf(role.toUpperCase()))
                .build();

        UserEntity saved = users.save(e);
        log.info("Пользователь успешно создан: id={}, username='{}', role={}",
                saved.getId(), saved.getUsername(), saved.getRole());
        return toDto(saved);
    }

    @Override
    public void delete(UUID id) {
        log.info("Удаление пользователя id={}", id);
        users.deleteById(id);
    }

    private UserDTO toDto(UserEntity e) {
        return UserDTO.builder()
                .id(e.getId())
                .username(e.getUsername())
                .role(e.getRole())
                .build();
    }
}