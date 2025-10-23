package com.paatom.bankrest.controller;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.CardFilter;
import com.paatom.bankrest.dto.CreateCardRequest;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.service.CardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestBody;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/cards")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "admin_cards", description = "Админ: управление картами")
@SecurityRequirement(name = "bearerAuth")
public class AdminCardController {

    private final CardService cards;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Создать карту пользователю",
            description = "Создаёт карту и возвращает её DTO",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    description = "Параметры новой карты",
                    content = @Content(schema = @Schema(implementation = CreateCardRequest.class))
            )
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Карта создана",
                    content = @Content(schema = @Schema(implementation = CardDTO.class))),
            @ApiResponse(responseCode = "400", description = "Некорректные данные запроса"),
            @ApiResponse(responseCode = "401", description = "Неавторизован (нет/битый токен)"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав"),
            @ApiResponse(responseCode = "500", description = "Внутренняя ошибка")
    })
    public CardDTO create(@Valid @RequestBody CreateCardRequest req) {
        return cards.create(req);
    }

    @Operation(
            summary = "Получить карту по id",
            description = "Возвращает DTO карты"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ок",
                    content = @Content(schema = @Schema(implementation = CardDTO.class))),
            @ApiResponse(responseCode = "401", description = "Неавторизован",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "404", description = "Карта не найдена",
                    content = @Content(schema = @Schema(implementation = String.class)))
    })
    @GetMapping("/{id}")
    public CardDTO get(
            @Parameter(description = "UUID карты", required = true, example = "1d5f5f96-7a7d-4e38-9a9c-2a7b9d2e0c10")
            @PathVariable UUID id
    ) {
        return cards.get(id);
    }

    @Operation(
            summary = "Удалить карту",
            description = "Удаляет карту по id"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Удалено"),
            @ApiResponse(responseCode = "401", description = "Неавторизован",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "404", description = "Карта не найдена",
                    content = @Content(schema = @Schema(implementation = String.class)))
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @Parameter(description = "UUID карты", required = true)
            @PathVariable UUID id
    ) {
        cards.delete(id);
    }

    @Operation(
            summary = "Обновить статус карты",
            description = "Меняет статус карты на переданный"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Статус обновлён",
                    content = @Content(schema = @Schema(implementation = CardDTO.class))),
            @ApiResponse(responseCode = "400", description = "Некорректный статус/запрос",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "401", description = "Неавторизован",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "404", description = "Карта не найдена",
                    content = @Content(schema = @Schema(implementation = String.class)))
    })
    @PatchMapping("/{id}/status")
    public CardDTO updateStatus(
            @Parameter(description = "UUID карты", required = true)
            @PathVariable UUID id,
            @Parameter(description = "Новый статус карты", required = true,
                    schema = @Schema(implementation = CardStatus.class), example = "ACTIVE")
            @RequestParam CardStatus status
    ) {
        return cards.updateStatus(id, status);
    }

    @Operation(
            summary = "Поиск/листинг карт (пагинация + фильтры)",
            description = "Возвращает страницу карт с фильтрами по владельцу, статусу и полнотекстовому запросу"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Список карт"),
            @ApiResponse(responseCode = "401", description = "Неавторизован"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав")
    })
    @GetMapping
    public Page<CardDTO> find(
            @Parameter(description = "Фильтр по владельцу (UUID)")
            @RequestParam(required = false) UUID ownerId,
            @Parameter(description = "Фильтр по статусу", schema = @Schema(implementation = CardStatus.class))
            @RequestParam(required = false) CardStatus status,
            @Parameter(description = "Поисковая строка (номер/маска и т.п.)")
            @RequestParam(required = false) String q,
            @Parameter(description = "Номер страницы (0..N)", example = "0", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Сортировка, например: 'expiryDate,desc' или несколько: 'status,asc;expiryDate,desc'")
            @RequestParam(required = false) String sort
    ) {
        CardFilter filter = new CardFilter(ownerId, status, q);
        return cards.find(filter, page, size, sort);
    }
}