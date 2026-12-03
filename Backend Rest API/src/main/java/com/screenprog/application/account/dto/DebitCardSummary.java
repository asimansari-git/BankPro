package com.screenprog.application.account.dto;

import com.screenprog.application.account.DebitCard;

import java.time.LocalDate;

public record DebitCardSummary(
        Long cardNumber,
        String cardHolderName,
        LocalDate expirationDate
) {
    public static DebitCardSummary from(DebitCard card) {
        if (card == null) return null;
        return new DebitCardSummary(card.getCardNumber(), card.getCardHolderName(), card.getExpirationDate());
    }
}
