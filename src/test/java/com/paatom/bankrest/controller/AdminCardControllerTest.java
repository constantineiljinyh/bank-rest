package com.paatom.bankrest.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.CardFilter;
import com.paatom.bankrest.dto.CreateCardRequest;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.security.JwtAuthenticationFilter;
import com.paatom.bankrest.security.JwtService;
import com.paatom.bankrest.service.CardService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.*;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminCardController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class AdminCardControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @MockBean
    CardService cardService;

    @MockBean
    JwtAuthenticationFilter jwtFilter;
    @MockBean
    JwtService jwtService;
    @MockBean
    UserDetailsService userDetailsService;

    private CardDTO dto(UUID id, String masked, CardStatus status) {
        return CardDTO.builder()
                .id(id)
                .ownerUsername("owner")
                .maskedNumber(masked)
                .expiryDate(LocalDate.now().plusYears(2))
                .status(status)
                .balance(new BigDecimal("100.00"))
                .build();
    }

    private CreateCardRequest createReq(UUID ownerId) {
        return CreateCardRequest.builder()
                .cardNumber("4111111111111111")
                .ownerId(ownerId)
                .expiryDate(LocalDate.now().plusYears(3))
                .initialBalance(new BigDecimal("50.00"))
                .build();
    }

    @Test
    void create_ok() throws Exception {
        UUID ownerId = UUID.randomUUID();
        CreateCardRequest req = createReq(ownerId);
        UUID id = UUID.randomUUID();
        CardDTO res = dto(id, "4111 **** **** 1111", CardStatus.ACTIVE);
        given(cardService.create(any(CreateCardRequest.class))).willReturn(res);

        mvc.perform(post("/api/admin/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        ArgumentCaptor<CreateCardRequest> captor = ArgumentCaptor.forClass(CreateCardRequest.class);
        verify(cardService).create(captor.capture());
        assertThat(captor.getValue().getCardNumber()).isEqualTo("4111111111111111");
        assertThat(captor.getValue().getOwnerId()).isEqualTo(ownerId);
    }

    @Test
    void create_badRequest_validation() throws Exception {
        CreateCardRequest bad = CreateCardRequest.builder().build();

        mvc.perform(post("/api/admin/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void get_ok() throws Exception {
        UUID id = UUID.randomUUID();
        CardDTO res = dto(id, "4111 **** **** 1111", CardStatus.BLOCKED);
        given(cardService.get(eq(id))).willReturn(res);

        mvc.perform(get("/api/admin/cards/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("BLOCKED"));
    }

    @Test
    void delete_ok() throws Exception {
        UUID id = UUID.randomUUID();

        mvc.perform(delete("/api/admin/cards/{id}", id))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(cardService).delete(eq(id));
    }

    @Test
    void updateStatus_ok() throws Exception {
        UUID id = UUID.randomUUID();
        CardDTO res = dto(id, "4111 **** **** 1111", CardStatus.BLOCKED);
        given(cardService.updateStatus(eq(id), eq(CardStatus.BLOCKED))).willReturn(res);

        mvc.perform(patch("/api/admin/cards/{id}/status", id)
                        .param("status", "BLOCKED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
    }

    @Test
    void find_ok() throws Exception {
        UUID ownerId = UUID.randomUUID();
        CardDTO c1 = dto(UUID.randomUUID(), "4111 **** **** 1111", CardStatus.ACTIVE);

        Page<CardDTO> page = new PageImpl<>(
                List.of(c1),
                PageRequest.of(1, 2, Sort.by(Sort.Order.desc("maskedNumber"))),
                3
        );

        given(cardService.find(any(CardFilter.class), eq(1), eq(2), eq("maskedNumber,desc")))
                .willReturn(page);

        mvc.perform(get("/api/admin/cards")
                        .param("ownerId", ownerId.toString())
                        .param("status", "ACTIVE")
                        .param("q", "11")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sort", "maskedNumber,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));

        ArgumentCaptor<CardFilter> captor = ArgumentCaptor.forClass(CardFilter.class);
        verify(cardService).find(captor.capture(), eq(1), eq(2), eq("maskedNumber,desc"));
        CardFilter filter = captor.getValue();
        assertThat(filter.getOwnerId()).isEqualTo(ownerId);
        assertThat(filter.getStatus()).isEqualTo(CardStatus.ACTIVE);
        assertThat(filter.getQ()).isEqualTo("11");
    }
}