package com.paatom.bankrest.repository;


import com.paatom.bankrest.entity.CardEntity;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import jakarta.persistence.EntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({CardDao.class, com.paatom.bankrest.config.QuerydslConfig.class})
@ActiveProfiles("test")
class CardDaoTest {

    @Autowired EntityManager em;
    @Autowired CardDao cardDao;

    private UserEntity alice;
    private UserEntity bob;

    private CardEntity a1_active_4111;
    private CardEntity a2_blocked_4222;
    private CardEntity b1_active_4333;

    @BeforeEach
    void setUp() {
        // пользователи (ВАЖНО: role не null)
        alice = UserEntity.builder()
                .username("alice").password("x")
                .role(Role.USER)
                .build();
        bob = UserEntity.builder()
                .username("bob").password("x")
                .role(Role.USER)
                .build();
        em.persist(alice);
        em.persist(bob);

        // карты Alice
        a1_active_4111 = CardEntity.builder()
                .encryptedNumber("enc-4111")
                .maskedNumber("4111 **** **** 1111")
                .owner(alice)
                .expiryDate(LocalDate.now().plusYears(3))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("100.00"))
                .build();
        em.persist(a1_active_4111);

        a2_blocked_4222 = CardEntity.builder()
                .encryptedNumber("enc-4222")
                .maskedNumber("4222 **** **** 2222")
                .owner(alice)
                .expiryDate(LocalDate.now().plusYears(1))
                .status(CardStatus.BLOCKED)
                .balance(new BigDecimal("50.00"))
                .build();
        em.persist(a2_blocked_4222);

        // карта Bob
        b1_active_4333 = CardEntity.builder()
                .encryptedNumber("enc-4333")
                .maskedNumber("4333 **** **** 3333")
                .owner(bob)
                .expiryDate(LocalDate.now().plusYears(2))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("77.77"))
                .build();
        em.persist(b1_active_4333);

        em.flush();
        em.clear();
    }

    @Test
    @DisplayName("search: owner+status+query, пагинация и сортировка по maskedNumber desc")
    void search_filters_pagination_sort() {
        var pageable = PageRequest.of(0, 10, Sort.by(Sort.Order.desc("maskedNumber")));
        Page<CardEntity> page = cardDao.search(
                alice.getId(),
                CardStatus.ACTIVE,
                "11",
                pageable
        );

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(CardEntity::getId)
                .containsExactly(a1_active_4111.getId());
    }

    @Test
    @DisplayName("search: пустые фильтры -> пагинация и сортировка asc по maskedNumber")
    void search_noFilters_pagination_sortAsc() {
        var pageable = PageRequest.of(0, 5, Sort.by(Sort.Order.asc("maskedNumber")));
        Page<CardEntity> page = cardDao.search(null, null, null, pageable);

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).extracting(CardEntity::getMaskedNumber)
                .containsExactly(
                        "4111 **** **** 1111",
                        "4222 **** **** 2222",
                        "4333 **** **** 3333"
                );
    }

    @Test
    @DisplayName("findByIdAndOwner: карта принадлежит owner -> найдено")
    void findByIdAndOwner_owned_ok() {
        var found = cardDao.findByIdAndOwner(a2_blocked_4222.getId(), alice.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getMaskedNumber()).isEqualTo("4222 **** **** 2222");
    }

    @Test
    @DisplayName("findByIdAndOwner: карта чужая -> пусто")
    void findByIdAndOwner_foreign_empty() {
        var found = cardDao.findByIdAndOwner(a1_active_4111.getId(), bob.getId());
        assertThat(found).isEmpty();
    }

    @Test
    @DisplayName("findAllByIdForUpdate: список по id, пустой ввод -> пустой список")
    void findAllByIdForUpdate_ok_and_empty() {
        var ids = List.of(a1_active_4111.getId(), b1_active_4333.getId());
        var locked = cardDao.findAllByIdForUpdate(ids);

        assertThat(locked).extracting(CardEntity::getId)
                .containsExactlyInAnyOrder(a1_active_4111.getId(), b1_active_4333.getId());

        var empty = cardDao.findAllByIdForUpdate(List.of());
        assertThat(empty).isEmpty();
    }

    @Test
    @DisplayName("save / findById / existsById / deleteById работают")
    void basic_crud_ops() {
        var tmp = CardEntity.builder()
                .encryptedNumber("enc-4999")
                .maskedNumber("4999 **** **** 9999")
                .owner(alice)
                .expiryDate(LocalDate.now().plusYears(5))
                .status(CardStatus.ACTIVE)
                .balance(new BigDecimal("9.99"))
                .build();

        var saved = cardDao.save(tmp);
        UUID id = saved.getId();

        assertThat(id).isNotNull();
        assertThat(cardDao.existsById(id)).isTrue();

        var found = cardDao.findById(id);
        assertThat(found).isPresent();
        assertThat(found.get().getMaskedNumber()).isEqualTo("4999 **** **** 9999");

        cardDao.deleteById(id);
        assertThat(cardDao.findById(id)).isEmpty();
        assertThat(cardDao.existsById(id)).isFalse();
    }
}