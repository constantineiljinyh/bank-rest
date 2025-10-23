package com.paatom.bankrest.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paatom.bankrest.dto.TransferDTO;
import com.paatom.bankrest.dto.TransferRequest;
import com.paatom.bankrest.exception.GlobalExceptionHandler;
import com.paatom.bankrest.security.JwtAuthenticationFilter;
import com.paatom.bankrest.security.JwtService;
import com.paatom.bankrest.service.TransferService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserTransferController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class UserTransferControllerTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;

    @MockBean
    TransferService transfers;

    @MockBean
    JwtAuthenticationFilter jwtAuthenticationFilter;
    @MockBean
    JwtService jwtService;

    private TransferDTO dto(UUID id, BigDecimal amount, String fromMasked, String toMasked) {
        return TransferDTO.builder()
                .id(id)
                .fromCardMasked(fromMasked)
                .toCardMasked(toMasked)
                .amount(amount)
                .createdAt(Instant.now())
                .build();
    }

    private TransferRequest req(UUID fromId, UUID toId, BigDecimal amount) {
        return TransferRequest.builder()
                .fromCardId(fromId)
                .toCardId(toId)
                .amount(amount)
                .build();
    }

    @Test
    void transfer_ok() throws Exception {
        UUID fromId = UUID.randomUUID();
        UUID toId = UUID.randomUUID();

        var request = req(fromId, toId, new BigDecimal("100.00"));
        var response = dto(
                UUID.randomUUID(),
                new BigDecimal("100.00"),
                "4111 **** **** 1111",
                "5222 **** **** 2222"
        );

        given(transfers.transfer(eq("alice"), any(TransferRequest.class))).willReturn(response);

        mvc.perform(post("/api/user/transfers")
                        .contentType("application/json")
                        .content(mapper.writeValueAsString(request))
                        .principal(() -> "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(100.00))
                .andExpect(jsonPath("$.fromCardMasked").value("4111 **** **** 1111"))
                .andExpect(jsonPath("$.toCardMasked").value("5222 **** **** 2222"));

        ArgumentCaptor<TransferRequest> captor = ArgumentCaptor.forClass(TransferRequest.class);
        verify(transfers).transfer(eq("alice"), captor.capture());
        var sent = captor.getValue();
        assertThat(sent.getFromCardId()).isEqualTo(fromId);
        assertThat(sent.getToCardId()).isEqualTo(toId);
        assertThat(sent.getAmount()).isEqualByComparingTo("100.00");
    }

    @Test
    void myHistory_ok() throws Exception {
        var t1 = dto(UUID.randomUUID(), new BigDecimal("50.00"),
                "4111 **** **** 1111", "5333 **** **** 3333");
        Page<TransferDTO> page = new PageImpl<>(List.of(t1), PageRequest.of(0, 10), 1);

        given(transfers.historyForUser(eq("alice"), eq(0), eq(10))).willReturn(page);

        mvc.perform(get("/api/user/transfers")
                        .param("page", "0")
                        .param("size", "10")
                        .principal(() -> "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].amount").value(50.00));

        verify(transfers).historyForUser("alice", 0, 10);
    }

    @Test
    void cardHistory_ok() throws Exception {
        UUID cardId = UUID.randomUUID();
        var t1 = dto(UUID.randomUUID(), new BigDecimal("70.00"),
                "4111 **** **** 1111", "5444 **** **** 4444");
        Page<TransferDTO> page = new PageImpl<>(List.of(t1), PageRequest.of(0, 5), 1);

        given(transfers.historyForCard(eq(cardId), eq(0), eq(5), eq("alice"))).willReturn(page);

        mvc.perform(get("/api/user/transfers/card/{cardId}", cardId)
                        .param("page", "0")
                        .param("size", "5")
                        .principal(() -> "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].amount").value(70.00));

        verify(transfers).historyForCard(cardId, 0, 5, "alice");
    }
}