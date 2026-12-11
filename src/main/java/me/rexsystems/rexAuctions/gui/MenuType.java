package me.rexsystems.rexAuctions.gui;

public enum MenuType {
    BROWSE("browse"),
    MY_LISTINGS("my-listings"),
    COLLECTION("collection"),
    CONFIRM("confirm");

    private final String configKey;

    MenuType(String configKey) {
        this.configKey = configKey;
    }

    public String configKey() {
        return configKey;
    }
}
