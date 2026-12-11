package me.rexsystems.rexAuctions.gui;

import me.rexsystems.rexAuctions.auction.SortMode;

/**
 * Where a player was in the auction house, so going back from another menu keeps
 * their page, sort, category and search.
 */
public final class BrowseState {

    private int page;
    private SortMode sort = SortMode.NEWEST;
    private int category;
    private String search = "";

    public int page() {
        return page;
    }

    public void page(int page) {
        this.page = Math.max(0, page);
    }

    public SortMode sort() {
        return sort;
    }

    public void sort(SortMode sort) {
        this.sort = sort;
        this.page = 0;
    }

    public int category() {
        return category;
    }

    public void category(int category) {
        this.category = category;
        this.page = 0;
    }

    public String search() {
        return search;
    }

    public void search(String search) {
        this.search = search == null ? "" : search.trim();
        this.page = 0;
    }
}
