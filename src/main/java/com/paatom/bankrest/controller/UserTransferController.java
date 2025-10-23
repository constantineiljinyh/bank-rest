package com.paatom.bankrest.controller;

import com.paatom.bankrest.dto.TransferDTO;
import com.paatom.bankrest.dto.TransferRequest;
import com.paatom.bankrest.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.web.bind.annotation.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/user/transfers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('USER')")
@Tag(name = "user_transfers", description = "Пользователь: переводы и история операций")
@SecurityRequirement(name = "bearerAuth")
public class UserTransferController {

    private final TransferService transfers;

    @PostMapping
    @Operation(
            summary = "Совершить перевод",
            description = "Создаёт перевод между картами и возвращает результат операции",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    description = "Параметры перевода",
                    content = @Content(schema = @Schema(implementation = TransferRequest.class))
            )
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Перевод успешно выполнен",
                    content = @Content(schema = @Schema(implementation = TransferDTO.class))),
            @ApiResponse(responseCode = "400", description = "Некорректные данные запроса / недостаточно средств",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "401", description = "Неавторизован",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав или карта не принадлежит пользователю",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "404", description = "Карта не найдена",
                    content = @Content(schema = @Schema(implementation = String.class))),
            @ApiResponse(responseCode = "500", description = "Внутренняя ошибка сервера")
    })
    public TransferDTO transfer(
            @Valid @RequestBody TransferRequest req,
            Principal me
    ) {
        return transfers.transfer(me.getName(), req);
    }

    @GetMapping
    @Operation(
            summary = "История переводов пользователя",
            description = "Возвращает страницу переводов текущего пользователя (отправленные и полученные)"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "История переводов",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = TransferDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Неавторизован")
    })
    public Page<TransferDTO> myHistory(
            @Parameter(description = "Номер страницы (0..N)", example = "0", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "20") int size,
            Principal me
    ) {
        return transfers.historyForUser(me.getName(), page, size);
    }

    @GetMapping("/card/{cardId}")
    @Operation(
            summary = "История переводов по конкретной карте",
            description = "Возвращает страницу переводов, связанных с указанной картой пользователя"
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "История переводов по карте",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = TransferDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Неавторизован"),
            @ApiResponse(responseCode = "403", description = "Недостаточно прав / не владелец карты"),
            @ApiResponse(responseCode = "404", description = "Карта не найдена")
    })
    public Page<TransferDTO> cardHistory(
            @Parameter(description = "UUID карты", required = true,
                    example = "1d5f5f96-7a7d-4e38-9a9c-2a7b9d2e0c10")
            @PathVariable UUID cardId,
            @Parameter(description = "Номер страницы (0..N)", example = "0", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Размер страницы", example = "20", in = ParameterIn.QUERY)
            @RequestParam(defaultValue = "20") int size,
            Principal me
    ) {
        return transfers.historyForCard(cardId, page, size, me.getName());
    }
}