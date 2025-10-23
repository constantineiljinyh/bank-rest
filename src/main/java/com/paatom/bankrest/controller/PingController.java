package com.paatom.bankrest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/ping")
@Tag(name = "system", description = "Системные эндпоинты")
public class PingController {

    @GetMapping
    @Operation(
            summary = "Проверка доступности API",
            description = "Возвращает `{ \"ok\": \"true\" }`, если сервер работает"
    )
    @ApiResponse(
            responseCode = "200",
            description = "Сервис доступен",
            content = @Content(schema = @Schema(example = "{\"ok\":\"true\"}"))
    )
    public Map<String, String> ping() {
        return Map.of("ok", "true");
    }
}