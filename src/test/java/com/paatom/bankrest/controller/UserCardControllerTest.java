package com.paatom.bankrest.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.CardFilter;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.exception.GlobalExceptionHandler;
import com.paatom.bankrest.security.JwtAuthenticationFilter;
import com.paatom.bankrest.security.JwtService;
import com.paatom.bankrest.service.CardService;
import com.paatom.bankrest.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(UserCardController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class UserCardControllerTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @MockBean CardService cardService;
    @MockBean UserService userService;

    @MockBean JwtAuthenticationFilter jwtAuthenticationFilter;
    @MockBean JwtService jwtService;

    private CardDTO dto(UUID id, String masked, CardStatus status) {
        return CardDTO.builder()
                .id(id)
                .maskedNumber(masked)
                .ownerUsername("alice")
                .expiryDate(LocalDate.now().plusYears(2))
                .status(status)
                .balance(new BigDecimal("123.45"))
                .build();
    }

    @Test
    void get_ok() throws Exception {
        UUID id = UUID.randomUUID();
        var res = dto(id, "4111 **** **** 1111", CardStatus.ACTIVE);
        given(userService.getOwned(eq(id), eq("alice"))).willReturn(res);

        mvc.perform(get("/api/user/cards/{id}", id)
                        .principal(() -> "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.maskedNumber").value("4111 **** **** 1111"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        verify(userService).getOwned(eq(id), eq("alice"));
    }

    @Test
    void myCards_ok() throws Exception {
        UUID ownerId = UUID.randomUUID();
        var alice = UserEntity.builder().id(ownerId).username("alice").build();
        given(userService.findEntityByUsername("alice")).willReturn(Optional.of(alice));

        var c1 = dto(UUID.randomUUID(), "4111 **** **** 1111", CardStatus.ACTIVE);
        Page<CardDTO> page = new PageImpl<>(
                List.of(c1),
                PageRequest.of(0, 10, Sort.by(Sort.Order.asc("maskedNumber"))),
                1
        );
        given(cardService.find(any(CardFilter.class), eq(0), eq(10), eq("maskedNumber,asc")))
                .willReturn(page);

        mvc.perform(get("/api/user/cards")
                        .param("status", "ACTIVE")
                        .param("q", "11")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "maskedNumber,asc")
                        .principal(() -> "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));

        ArgumentCaptor<CardFilter> captor = ArgumentCaptor.forClass(CardFilter.class);
        verify(cardService).find(captor.capture(), eq(0), eq(10), eq("maskedNumber,asc"));
        var f = captor.getValue();
        assertThat(f.getOwnerId()).isEqualTo(ownerId);
        assertThat(f.getStatus()).isEqualTo(CardStatus.ACTIVE);
        assertThat(f.getQ()).isEqualTo("11");
    }

    @Test
    void myCards_notFound_user() throws Exception {
        given(userService.findEntityByUsername("alice")).willReturn(Optional.empty());

        mvc.perform(get("/api/user/cards")
                        .principal(() -> "alice"))
                .andExpect(status().isNotFound());
    }

    @Test
    void requestBlock_ok() throws Exception {
        UUID id = UUID.randomUUID();
        var res = dto(id, "4111 **** **** 1111", CardStatus.BLOCKED);
        given(userService.requestBlock(eq(id), eq("alice"))).willReturn(res);

        mvc.perform(post("/api/user/cards/{id}/block-request", id)
                        .principal(() -> "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        verify(userService).requestBlock(eq(id), eq("alice"));
    }
}