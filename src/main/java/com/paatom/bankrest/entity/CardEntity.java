package com.paatom.bankrest.entity;

import com.paatom.bankrest.enums.CardStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "cards")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CardEntity extends AbstractEntity <UUID> {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    /**
     * Храним ШИФРОВАННОЕ значение номера карты.

     */
    @Column(name = "card_number_encrypted", nullable = false, length = 512)
    private String encryptedNumber;

    /**
     * Маска для отображения: **** **** **** 1234
     */
    @Column(name = "masked_number", nullable = false, length = 19)
    private String maskedNumber;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private UserEntity owner;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CardStatus status;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal balance;
}
