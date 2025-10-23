package com.paatom.bankrest.controller;

import com.paatom.bankrest.dto.CardDTO;
import com.paatom.bankrest.dto.CardFilter;
import com.paatom.bankrest.entity.UserEntity;
import com.paatom.bankrest.enums.CardStatus;
import com.paatom.bankrest.exception.NotFoundException;
import com.paatom.bankrest.service.CardService;
import com.paatom.bankrest.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/user/cards")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
@Tag(name = "user_cards", description = "Пользователь: операции с собственными картами")
@SecurityRequirement(name = "bearerAuth")
public class UserCardController {

    private final CardService cards;
    private final UserService users;

    @GetMapping("/{id}")
    @Operation(
            summary = "Получить свою карту по id",
            description = "Возвращает DTO карты, если карта принадлежит текущему пользователю"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ок",
                    content = @Content(schema = @Schema(implementation = CardDTO.class))),
            @ApiResponse(responseCode = "401", description = "Неавторизован",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав / не владелец",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "404", description = "Карта не найдена",
                    content = @Content(schema = @Schema(implementation = String.class)))
    })
    public CardDTO get(
            @Parameter(description = "UUID карты", required = true,
                    example = "1d5f5f96-7a7d-4e38-9a9c-2a7b9d2e0c10")
            @PathVariable UUID id,
            Principal me
    ) {
        return users.getOwned(id, me.getName());
    }

    @GetMapping
    @Operation(
            summary = "Мои карты (листинг с фильтрами и пагинацией)",
            description = "Возвращает страницу карт текущего пользователя. Поддерживаются фильтры по статусу и поисковая строка."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Список карт",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = CardDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Неавторизован",
                    content = @Content(schema = @Schema(implementation = String.class)))
    })
    public Page<CardDTO> myCards(
            @Parameter(description = "Фильтр по статусу", schema = @Schema(implementation = CardStatus.class))
            @RequestParam(required = false) CardStatus status,
            @Parameter(description = "Поисковая строка (номер/маска и т.п.)")
            @RequestParam(required = false) String q,
            @Parameter(description = "Номер страницы (0..N)", example = "0", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Сортировка, например: 'expiryDate,desc' или несколько: 'status,asc;expiryDate,desc'")
            @RequestParam(required = false) String sort,
            Principal me
    ) {
        UserEntity owner = users.findEntityByUsername(me.getName())
                .orElseThrow(() -> new NotFoundException("User not found: " + me.getName()));

        CardFilter filter = new CardFilter(owner.getId(), status, q);
        return cards.find(filter, page, size, sort);
    }

    @PostMapping("/{id}/block-request")
    @Operation(
            summary = "Запросить блокировку своей карты",
            description = "Создаёт запрос на блокировку карты, если карта принадлежит текущему пользователю"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Запрос принят, карта (или её статус) возвращается в ответе",
                    content = @Content(schema = @Schema(implementation = CardDTO.class))),
            @ApiResponse(responseCode = "400", description = "Некорректный запрос",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "401", description = "Неавторизован",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав / не владелец",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "404", description = "Карта не найдена",
                    content = @Content(schema = @Schema(implementation = String.class)))
    })
    public CardDTO requestBlock(
            @Parameter(description = "UUID карты", required = true)
            @PathVariable UUID id,
            Principal me
    ) {
        return users.requestBlock(id, me.getName());
    }
}