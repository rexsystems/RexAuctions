package me.rexsystems.rexAuctions.auction;

import java.math.BigDecimal;

/**
 * Sales that happened while the seller was offline, shown to them when they join.
 */
public record Notice(int count, BigDecimal earned) {

    public Notice add(BigDecimal amount) {
        return new Notice(count + 1, earned.add(amount));
    }
}
