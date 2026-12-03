package com.asimansari.bankpro.account.dto;

import com.asimansari.bankpro.account.DebitCard;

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
