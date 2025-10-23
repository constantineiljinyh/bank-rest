package com.paatom.bankrest.sequrity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.CreateCardRequest;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.security.JwtService;
import com.paatom.bankrest.service.CardService;
import com.paatom.bankrest.service.TransferService;
import com.paatom.bankrest.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class SecurityChainMvcTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper om;

    @MockBean
    private CardService cardService;

    @MockBean
    private UserService userService;

    @MockBean
    private TransferService transferService;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private JwtService jwtService;

    @Test
    void ping_public_shouldBe200() throws Exception {
        mvc.perform(get("/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value("true"));
    }

    @Test
    void swagger_shouldBe200() throws Exception {
        mvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk());

        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk());
    }

    @Test
    void admin_withoutToken_should401() throws Exception {
        mvc.perform(get("/api/admin/cards/" + UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void admin_withValidToken_should201_onCreate() throws Exception {
        String token = "fake.jwt.token";

        Mockito.when(jwtService.isValid(eq(token))).thenReturn(true);
        Mockito.when(jwtService.getUsername(eq(token))).thenReturn("admin");

        UserDetails admin = User.withUsername("admin")
                .password("{noop}x")
                .roles("ADMIN")
                .build();

        Mockito.when(userDetailsService.loadUserByUsername("admin")).thenReturn(admin);
        Mockito.when(jwtService.isValidForUser(eq(token), eq(admin))).thenReturn(true);

        CreateCardRequest request = new CreateCardRequest();
        request.setCardNumber("1234567890123456");
        request.setOwnerId(UUID.randomUUID());
        request.setExpiryDate(LocalDate.now().plusYears(3));
        request.setInitialBalance(BigDecimal.valueOf(1000.00));

        CardDTO created = new CardDTO();
        created.setId(UUID.randomUUID());
        created.setStatus(CardStatus.ACTIVE);

        Mockito.when(cardService.create(any(CreateCardRequest.class))).thenReturn(created);

        mvc.perform(post("/api/admin/cards")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content(om.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    void user_endpoint_withoutToken_should401() throws Exception {
        mvc.perform(get("/api/user/cards"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void user_endpoint_withUserToken_should200_list() throws Exception {
        String token = "user.jwt";
        String username = "john";

        Mockito.when(jwtService.isValid(eq(token))).thenReturn(true);
        Mockito.when(jwtService.getUsername(eq(token))).thenReturn(username);

        UserDetails user = User.withUsername(username)
                .password("{noop}x")
                .roles("USER")
                .build();
        Mockito.when(userDetailsService.loadUserByUsername(username)).thenReturn(user);
        Mockito.when(jwtService.isValidForUser(eq(token), eq(user))).thenReturn(true);

        UserEntity entity = new UserEntity();
        entity.setId(UUID.randomUUID());
        entity.setUsername(username);
        Mockito.when(userService.findEntityByUsername(anyString()))
                .thenReturn(Optional.of(entity));

        Mockito.when(cardService.find(any(), anyInt(), anyInt(), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());

        mvc.perform(get("/api/user/cards")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }
}