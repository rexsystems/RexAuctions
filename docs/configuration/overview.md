---
title: Settings
description: The settings section of config.yml.
sidebar:
  order: 1
---

| Key | Default | Meaning |
|---|---|---|
| `enabled` | `true` | Turns the auction house on or off |
| `listing-duration` | `48h` | How long a listing stays up, like `2d 12h` or `90m` |
| `default-listing-limit` | `5` | Active listings per player without a limit permission |
| `min-price` / `max-price` | `1` / `1000000000` | Allowed price range |
| `sale-tax-percent` | `5` | Taken from the seller's earnings. Paid to nobody |
| `listing-fee-percent` / `listing-fee-flat` | `0` / `0` | Charged to the seller when listing |
| `number-format` | `short` | `short` shows `1.5K`, `full` shows `1500` |
| `price-format` | `${amount}` | How every price is shown |
| `broadcast-new-listings` | `false` | Announce each new listing to everyone |
| `return-after-purchase` | `true` | Open the auction house again after buying |
| `log-transactions` | `true` | Write `transactions.log` |
| `expire-check-seconds` | `30` | How often expired listings move to collection boxes |
| `autosave-seconds` | `120` | How often changed data is saved |
| `blocked-worlds` | `[]` | Worlds where `/ah` does not work |
| `blocked-gamemodes` | `[CREATIVE, SPECTATOR]` | Gamemodes where `/ah` does not work |
| `blacklisted-materials` | command blocks, barriers and similar | Items that cannot be listed |
