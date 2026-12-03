package com.screenprog.application.account;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.security.SecureRandom;
import java.time.LocalDate;


@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Data
public class DebitCard {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    @Id
    @SequenceGenerator(
            name = "debit_card_seq",
            sequenceName = "debit_card_seq",
            allocationSize = 1,
            initialValue = 12345
    )
    @GeneratedValue(
            strategy = GenerationType.SEQUENCE,
            generator = "debit_card_seq"
    )
    private Long cardNumber;
    @Column(
            columnDefinition = "VARCHAR(3)"
    )
    private String cvv;
    @Column(
            columnDefinition = "VARCHAR(255)"
    )
    private String cardHolderName;
    @Column(
            columnDefinition = "DATE"
    )
    private LocalDate expirationDate;
    private String pin;

    @OneToOne(mappedBy = "card")
    @JsonBackReference
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Account account;

    public static DebitCard issue(String encodedPin, String cardHolderName) {
        String cvv = String.format("%03d", SECURE_RANDOM.nextInt(1000));
        LocalDate now = LocalDate.now();
        return DebitCard.builder()
                .cardHolderName(cardHolderName)
                .cvv(cvv)
                .expirationDate(LocalDate.of(now.getYear() + 5, now.getMonth(), 1))
                .pin(encodedPin)
                .build();
    }
}

