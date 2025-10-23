package com.paatom.bankrest.repository;

import com.paatom.bankrest.config.QuerydslConfig;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.Role;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({UserDao.class, QuerydslConfig.class})
@ActiveProfiles("test")
class UserDaoTest {

    @Autowired EntityManager em;
    @Autowired UserDao userDao;

    private UserEntity alice;
    private UserEntity bob;

    @BeforeEach
    void setUp() {
        alice = UserEntity.builder()
                .username("alice")
                .password("pass1")
                .role(Role.USER)
                .build();
        bob = UserEntity.builder()
                .username("bob")
                .password("pass2")
                .role(Role.ADMIN)
                .build();

        em.persist(alice);
        em.persist(bob);
        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("findByUsername: возвращает пользователя, если существует")
    void findByUsername_found_ok() {
        var found = userDao.findByUsername("alice");

        assertThat(found).isPresent();
        assertThat(found.get().getUsername()).isEqualTo("alice");
        assertThat(found.get().getRole()).isEqualTo(Role.USER);
    }

    @Test
    @DisplayName("findByUsername: возвращает пусто, если пользователя нет")
    void findByUsername_notFound_empty() {
        var found = userDao.findByUsername("charlie");
        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("existsByUsername: возвращает true, если пользователь существует")
    void existsByUsername_true_ok() {
        assertThat(userDao.existsByUsername("bob")).isTrue();
    }

    @Test
    @DisplayName("existsByUsername: возвращает false, если пользователя нет")
    void existsByUsername_false_ok() {
        assertThat(userDao.existsByUsername("charlie")).isFalse();
    }

    @Test
    @DisplayName("CRUD: save / findById / existsById / deleteById работают")
    void basicCrud_ok() {
        var tmp = UserEntity.builder()
                .username("charlie")
                .password("123")
                .role(Role.USER)
                .build();

        var saved = userDao.save(tmp);
        UUID id = saved.getId();

        assertThat(id).isNotNull();
        assertThat(userDao.existsById(id)).isTrue();

        var found = userDao.findById(id);
        assertThat(found).isPresent();
        assertThat(found.get().getUsername()).isEqualTo("charlie");

        userDao.deleteById(id);
        assertThat(userDao.existsById(id)).isFalse();
    }
}