<p align="center">
  <img src=".github/icon.png" alt="RexAuctions logo" width="128">
</p>

# RexAuctions

Auction house for Paper, Purpur, and Folia. Players sell the item in their hand with one command, browse everything for sale in a menu, and buy with Vault money. Expired listings and items that did not fit go to a collection box, so nothing is lost.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.21%2B-62B47A?style=for-the-badge" alt="Minecraft 1.21+">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
</p>

## Features

- `/ah sell <price> [amount]` lists the item in your hand. Prices accept `2500`, `2.5k`, `1m`, `3b`
- Browse menu with pages, four sort orders, categories, and `/ah search <text>`
- Buy confirmation menu that shows the price and your balance
- Your listings menu, where a click cancels a listing and gives the item back
- Collection box for expired listings, removed listings, and purchases that did not fit
- Sale tax and listing fee, both optional, plus min and max price
- Listing limit per player, raised per group with `rexauctions.limit.<number>`
- Offline sellers are paid at once and told what sold when they join
- Staff can shift-right click any listing to send it back to the seller's collection box
- Blacklisted materials, blocked worlds, blocked gamemodes
- Every menu, button, slot, lore line, sound, and message is in `config.yml`
- Items are saved with Paper's own item format, so names, enchantments, and components survive restarts
- Folia safe: every inventory change runs on the player's own thread, and a listing can only be sold once
- PlaceholderAPI: `%rexauctions_total%`, `%rexauctions_listings%`, `%rexauctions_limit%`, `%rexauctions_collection%`
- `plugins/RexAuctions/transactions.log` keeps a line for each listing, sale, cancel, expiry, and removal

## Requirements

- Java 21
- Paper, Purpur, or Folia 1.21+
- Vault and an economy plugin
- PlaceholderAPI, only for the placeholders

## Install

1. Put the jar in `plugins/`
2. Restart
3. Edit `plugins/RexAuctions/config.yml`
4. Run `/ah reload`

## Commands

| Command | Permission |
|---|---|
| `/ah` | `rexauctions.use` |
| `/ah sell <price> [amount]` | `rexauctions.sell` |
| `/ah search <text>` | `rexauctions.use` |
| `/ah listings` | `rexauctions.use` |
| `/ah collect` | `rexauctions.use` |
| `/ah help` | everyone |
| `/ah reload` | `rexauctions.reload` |

Aliases: `/rexauctions`, `/auction`, `/auctions`, `/auctionhouse`

## Permissions

| Permission | Default | What it does |
|---|---|---|
| `rexauctions.use` | everyone | Open the auction house and buy |
| `rexauctions.sell` | everyone | List items |
| `rexauctions.limit.<number>` | none | Raise the listing limit, for example `rexauctions.limit.20` |
| `rexauctions.admin` | op | Remove any listing with shift-right click |
| `rexauctions.reload` | op | Reload the config |

## Building

```
mvn clean package
```

The jar is in `target/`.

## Documentation

The pages in [docs/](docs/index.md) drop into a Starlight site at `src/content/docs/rexauctions/`. Paste `docs/sidebar.mjs` into the site sidebar.

## License

Licensed under the [GNU Affero General Public License v3.0](LICENSE).
