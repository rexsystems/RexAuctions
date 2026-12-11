---
title: Menus and categories
description: Change the auction house menus.
sidebar:
  order: 2
---

There are four menus under `menus`: `browse`, `my-listings`, `collection`, and `confirm`. Each has:

- `title`, `rows`, and `filler`
- `item-slots`, the slots that show listings or items
- `lore`, lines added under each item. Browse uses `listing`, `own`, and `admin`
- `buttons`, each with `slot`, `material`, `name`, and `lore`

A button's key decides what a click does: `previous`, `next`, `sort`, `category`, `search`, `my-listings`, `collection`, `back`, `claim-all`, `confirm`, `cancel`. Any other key is decoration. The category button shows the icon of the selected category.

## Placeholders

| Where | Placeholders |
|---|---|
| Browse buttons and title | `{page}` `{pages}` `{balance}` `{total}` `{sort}` `{category}` `{search}` `{count}` `{limit}` `{collection}` |
| Listing lore and confirm menu | `{price}` `{seller}` `{time}` `{tax}` `{balance}` |
| Collection lore | `{time}` |

## Categories

Each category has a `name`, a `material` for the button, and `items`. An item entry is a material name, a glob like `*_SWORD`, or `@all`, `@blocks`, or `@edible`. Left click on the category button moves forward, right click moves back.
