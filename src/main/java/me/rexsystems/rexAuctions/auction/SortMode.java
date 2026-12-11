package me.rexsystems.rexAuctions.auction;

import java.util.Comparator;

public enum SortMode {
    NEWEST("newest", Comparator.comparingLong(Listing::createdAt).reversed()),
    OLDEST("oldest", Comparator.comparingLong(Listing::createdAt)),
    PRICE_LOW("price-low", Comparator.comparing(Listing::price).thenComparing(Comparator.comparingLong(Listing::createdAt).reversed())),
    PRICE_HIGH("price-high", Comparator.comparing(Listing::price).reversed().thenComparing(Comparator.comparingLong(Listing::createdAt).reversed()));

    private final String key;
    private final Comparator<Listing> comparator;

    SortMode(String key, Comparator<Listing> comparator) {
        this.key = key;
        this.comparator = comparator;
    }

    public String key() {
        return key;
    }

    public Comparator<Listing> comparator() {
        return comparator;
    }

    public SortMode next() {
        SortMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
