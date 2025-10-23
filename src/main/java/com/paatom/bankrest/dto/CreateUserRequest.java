package com.paatom.bankrest.dto;

import com.paatom.bankrest.enums.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateUserRequest {
    @NotBlank
    String username;
    @NotBlank
    String password;
    @NotNull
    Role role;
}