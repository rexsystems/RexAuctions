---
title: RexAuctions
description: Auction house for Paper, Purpur, and Folia.
---

RexAuctions lets players sell the item in their hand for Vault money. Everyone browses the listings in one menu, sorted and filtered the way they like. A listing that expires, or a purchase that does not fit, goes to the owner's collection box.

Messages use MiniMessage. Legacy `&` codes, `&#RRGGBB`, and `#RRGGBB` also work.

## Files

```
plugins/RexAuctions/
  config.yml
  data.yml
  transactions.log
```

`data.yml` holds the listings, collection boxes, and offline sale notices. It is saved every `autosave-seconds` and when the server stops. A reload that changes `config.yml` writes `config.yml.bak.<timestamp>` first, then adds any keys that were missing. Categories and menu buttons you deleted stay deleted.

## How a sale works

1. The seller runs `/ah sell 2.5k` with the item in hand. The listing fee, if any, is taken.
2. A buyer clicks the item and confirms.
3. The buyer pays the full price. The seller gets the price minus `sale-tax-percent`, even when offline.
4. The item goes to the buyer's inventory, or to their collection box when it is full.
