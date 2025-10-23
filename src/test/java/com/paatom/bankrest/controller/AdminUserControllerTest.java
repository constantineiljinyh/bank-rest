package com.paatom.bankrest.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paatom.bankrest.dto.CreateUserRequest;
import com.paatom.bankrest.dto.UserDTO;
import com.paatom.bankrest.enums.Role;
import com.paatom.bankrest.security.JwtAuthenticationFilter;
import com.paatom.bankrest.security.JwtService;
import com.paatom.bankrest.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AdminUserController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class AdminUserControllerTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;

    @MockBean
    UserService userService;

    @MockBean
    JwtAuthenticationFilter jwtFilter;
    @MockBean
    JwtService jwtService;
    @MockBean
    UserDetailsService userDetailsService;

    private UserDTO dto(UUID id, String username, Role role) {
        return UserDTO.builder()
                .id(id)
                .username(username)
                .role(role)
                .build();
    }

    private CreateUserRequest createReq(String username) {
        return CreateUserRequest.builder()
                .username(username)
                .password("secret123")
                .role(Role.USER)
                .build();
    }

    @Test
    void create_ok() throws Exception {
        UUID id = UUID.randomUUID();
        CreateUserRequest req = createReq("alice");
        UserDTO res = dto(id, "alice", Role.USER);

        // третий аргумент — String
        given(userService.create(anyString(), anyString(), anyString())).willReturn(res);

        mvc.perform(post("/api/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.role").value("USER"));

        ArgumentCaptor<String> usernameCaptor = ArgumentCaptor.forClass(String.class);
        verify(userService).create(usernameCaptor.capture(), eq("secret123"), eq("USER"));
        assertThat(usernameCaptor.getValue()).isEqualTo("alice");
    }

    @Test
    void create_badRequest_validation() throws Exception {
        CreateUserRequest bad = CreateUserRequest.builder().build();

        mvc.perform(post("/api/admin/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(bad)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void get_ok() throws Exception {
        UUID id = UUID.randomUUID();
        UserDTO res = dto(id, "bob", Role.ADMIN);
        given(userService.get(eq(id))).willReturn(res);

        mvc.perform(get("/api/admin/users/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.username").value("bob"))
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void delete_ok() throws Exception {
        UUID id = UUID.randomUUID();

        mvc.perform(delete("/api/admin/users/{id}", id))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(userService).delete(eq(id));
    }
}