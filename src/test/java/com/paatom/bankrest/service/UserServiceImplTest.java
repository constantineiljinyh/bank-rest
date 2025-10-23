package com.paatom.bankrest.service;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.UserDTO;
import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.enums.Role;
import com.paatom.bankrest.exception.ForbiddenException;
import com.paatom.bankrest.exception.NotFoundException;
import com.paatom.bankrest.exception.ValidationException;
import com.paatom.bankrest.repository.CardDao;
import com.paatom.bankrest.repository.UserDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UserServiceImplTest {

    @Mock
    private UserDao userDao;

    @Mock
    private CardDao cardDao;

    @Mock
    private PasswordEncoder encoder;

    @InjectMocks
    private UserServiceImpl service;

    @Captor
    private ArgumentCaptor<UserEntity> userCaptor;

    @BeforeEach
    void init() {
        MockitoAnnotations.openMocks(this);
    }

    // -------- getEntity --------

    @Test
    void getEntity_shouldReturn_whenFound() {
        UUID id = UUID.randomUUID();
        UserEntity u = UserEntity.builder().id(id).username("alice").role(Role.USER).build();
        when(userDao.findById(id)).thenReturn(Optional.of(u));

        UserEntity out = service.getEntity(id);

        assertThat(out).isSameAs(u);
    }

    @Test
    void getEntity_shouldThrow_whenMissing() {
        UUID id = UUID.randomUUID();
        when(userDao.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getEntity(id))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User not found");
    }

    @Test
    void findEntityByUsername_shouldProxyDao() {
        UserEntity u = UserEntity.builder().id(UUID.randomUUID()).username("bob").build();
        when(userDao.findByUsername("bob")).thenReturn(Optional.of(u));

        Optional<UserEntity> res = service.findEntityByUsername("bob");

        assertThat(res).containsSame(u);
    }

    @Test
    void getOwned_shouldThrow_whenUserNotFound() {
        when(userDao.findByUsername("alice")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOwned(UUID.randomUUID(), "alice"))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("User not found");
    }

    @Test
    void getOwned_shouldThrow_whenCardNotOwned() {
        UUID meId = UUID.randomUUID();
        UserEntity me = UserEntity.builder().id(meId).username("alice").build();
        when(userDao.findByUsername("alice")).thenReturn(Optional.of(me));
        when(cardDao.findByIdAndOwner(any(), eq(meId))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOwned(UUID.randomUUID(), "alice"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Card not owned");
    }

    @Test
    void getOwned_shouldReturnDto_whenOk() {
        UUID meId = UUID.randomUUID();
        UserEntity me = UserEntity.builder().id(meId).username("alice").build();
        when(userDao.findByUsername("alice")).thenReturn(Optional.of(me));

        UUID cardId = UUID.randomUUID();
        CardEntity card = CardEntity.builder()
                .id(cardId)
                .maskedNumber("**** **** **** 1111")
                .status(CardStatus.ACTIVE)
                .build();

        when(cardDao.findByIdAndOwner(cardId, meId)).thenReturn(Optional.of(card));

        CardDTO dto = service.getOwned(cardId, "alice");

        assertThat(dto.getId()).isEqualTo(cardId);
        assertThat(dto.getMaskedNumber()).isEqualTo("**** **** **** 1111");
        assertThat(dto.getStatus()).isEqualTo(CardStatus.ACTIVE);
    }

    @Test
    void requestBlock_shouldThrow_whenUserNotFound() {
        when(userDao.findByUsername("alice")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requestBlock(UUID.randomUUID(), "alice"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void requestBlock_shouldThrow_whenCardNotOwned() {
        UUID meId = UUID.randomUUID();
        when(userDao.findByUsername("alice"))
                .thenReturn(Optional.of(UserEntity.builder().id(meId).username("alice").build()));
        when(cardDao.findByIdAndOwner(any(), eq(meId))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requestBlock(UUID.randomUUID(), "alice"))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void requestBlock_shouldThrow_whenCardExpired() {
        UUID meId = UUID.randomUUID();
        when(userDao.findByUsername("alice"))
                .thenReturn(Optional.of(UserEntity.builder().id(meId).username("alice").build()));
        CardEntity card = CardEntity.builder().id(UUID.randomUUID()).status(CardStatus.EXPIRED).build();
        when(cardDao.findByIdAndOwner(card.getId(), meId)).thenReturn(Optional.of(card));

        assertThatThrownBy(() -> service.requestBlock(card.getId(), "alice"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void requestBlock_shouldSetBlocked_whenNotBlockedYet() {
        UUID meId = UUID.randomUUID();
        when(userDao.findByUsername("alice"))
                .thenReturn(Optional.of(UserEntity.builder().id(meId).username("alice").build()));

        CardEntity card = CardEntity.builder().id(UUID.randomUUID()).status(CardStatus.ACTIVE).build();
        when(cardDao.findByIdAndOwner(card.getId(), meId)).thenReturn(Optional.of(card));

        CardDTO dto = service.requestBlock(card.getId(), "alice");

        assertThat(card.getStatus()).isEqualTo(CardStatus.BLOCKED);
        assertThat(dto.getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    @Test
    void requestBlock_shouldBeIdempotent_whenAlreadyBlocked() {
        UUID meId = UUID.randomUUID();
        when(userDao.findByUsername("alice"))
                .thenReturn(Optional.of(UserEntity.builder().id(meId).username("alice").build()));

        CardEntity card = CardEntity.builder().id(UUID.randomUUID()).status(CardStatus.BLOCKED).build();
        when(cardDao.findByIdAndOwner(card.getId(), meId)).thenReturn(Optional.of(card));

        CardDTO dto = service.requestBlock(card.getId(), "alice");

        assertThat(card.getStatus()).isEqualTo(CardStatus.BLOCKED);
        assertThat(dto.getStatus()).isEqualTo(CardStatus.BLOCKED);
    }

    @Test
    void get_shouldReturnDto() {
        UUID id = UUID.randomUUID();
        UserEntity e = UserEntity.builder().id(id).username("root").role(Role.ADMIN).build();
        when(userDao.findById(id)).thenReturn(Optional.of(e));

        UserDTO dto = service.get(id);

        assertThat(dto.getId()).isEqualTo(id);
        assertThat(dto.getUsername()).isEqualTo("root");
        assertThat(dto.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void create_shouldThrow_whenUsernameBlank() {
        assertThatThrownBy(() -> service.create("  ", "secret", "user"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Username is required");
    }

    @Test
    void create_shouldThrow_whenPasswordBlank() {
        assertThatThrownBy(() -> service.create("alice", " ", "user"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("Password is required");
    }

    @Test
    void create_shouldThrow_whenUsernameExists() {
        when(userDao.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> service.create("alice", "secret", "user"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void create_shouldCreate_whenValid_andUppercasesRole_andEncodesPassword() {
        when(userDao.existsByUsername("alice")).thenReturn(false);
        when(encoder.encode("secret")).thenReturn("ENC(secret)");

        UUID newId = UUID.randomUUID();
        when(userDao.save(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity u = inv.getArgument(0);
            u.setId(newId);
            return u;
        });

        UserDTO dto = service.create("alice", "secret", "aDmIn");

        verify(userDao).save(userCaptor.capture());
        UserEntity saved = userCaptor.getValue();

        assertThat(saved.getUsername()).isEqualTo("alice");
        assertThat(saved.getPassword()).isEqualTo("ENC(secret)");
        assertThat(saved.getRole()).isEqualTo(Role.ADMIN);

        assertThat(dto.getId()).isEqualTo(newId);
        assertThat(dto.getUsername()).isEqualTo("alice");
        assertThat(dto.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void create_shouldThrow_whenRoleInvalid() {
        when(userDao.existsByUsername("alice")).thenReturn(false);

        assertThatThrownBy(() -> service.create("alice", "secret", "not_a_role"))
                .isInstanceOf(IllegalArgumentException.class); // Role.valueOf бросит
    }

    @Test
    void delete_shouldDelegateToDao() {
        UUID id = UUID.randomUUID();

        service.delete(id);

        verify(userDao).deleteById(id);
    }
}