# mince-mod

**[⬇ Download the mod (mince-1.21.1-1.5.0.jar)](https://github.com/Matyas08/mince-mod/raw/main/mince-1.21.1-1.5.0.jar)**

Install Forge 52.1.22 for Minecraft 1.21.1 and put the file into the `mods` folder on the server **and** on every player's computer. Remove the older version first.

![The spawn town](docs/town.jpg)

## Commands

| Command | What it does |
|---|---|
| `/cas kola`, `/wheel` | time left until your next spin of the Wheel of Fortune |
| `/nastavit domov`, `/sethome` | set your home |
| `/domov`, `/home` | teleport home for 1 gold coin, at most twice a day |
| `/home info`, `/home upgrade` | your home level, buy the next upgrade |
| `/ukoly`, `/daily` | daily quests |
| `/mince spawn` | operators: build the town and the market around you |
| `/mince spawn undo` | operators: remove it and bring the original terrain back |

## Coins

| Coin | Value | Use |
|---|---|---|
| Bronze | 1/9 silver | villagers pay with it, hostile mobs drop it (up to 128 a day) |
| Silver | formerly 1 emerald | villagers take it |
| Gold | 9 silver | Goldie Nuggets on the market, teleports home, home upgrades |

Craft 9 smaller coins into 1 bigger one and back, an emerald into silver, a block of emeralds into gold. The Wither and the Warden drop 5 gold, the Elder Guardian 2.

## Spawn town and market

![The market](docs/market.jpg)

`/mince spawn` builds a walled town (83×83 blocks) with its centre where you stand. A path leads to the market further away. The terrain is adjusted by itself. In total it changes an area of about 130×200 blocks, so make a backup of the world first.

`/mince spawn undo` also removes everything players built in that area in the meantime. **A town from an older version has to be undone first**, then run `/mince spawn` again.

Nobody except operators can build or break in the town, on the path, on the market and 15 blocks around them. There are no monsters, no explosions and no fighting there.

- **Wheel of Fortune**: one free spin every 3 hours.
- **Wizard's Tower**: every player gets a starter kit once, plus one of: diamond sword, flint and steel, saddle, bow with 5 arrows, spyglass.
- **Post Office**: send a parcel to any player who has been on the server, even when they are offline. Postage is 3 bronze.
- **Treasure Hut**: Captain Lost-Again hands out the treasure maps you earn.
- **Temple of the Void**: three machines, see below.
- **Market**: all the merchants, the pet shop and Goldie Nuggets, who sells rarities for gold coins.

## Daily quests

Three new tasks every day. The two easy ones pay 2 silver each. The medium one earns a treasure map, and a message tells you it is waiting in the Treasure Hut. The chest is buried 250 to 700 blocks from the spawn.

## Homes

A teleport starts after 5 seconds without moving or taking damage and costs 1 gold coin. Your pets come with you. You pay only when it succeeds.

| Upgrade | Price | Effect |
|---|---|---|
| Level 2 | 3 gold | only 2 seconds of waiting, healing after arrival |
| Level 3 | 6 gold | a second home: `/sethome 2`, `/home 2` |

## Temple of the Void

![The temple](docs/temple.jpg)

Throw the material in (key Q).

| Machine | Takes | Nothing | Possible prizes |
|---|---|---|---|
| Iron | 2 iron ingots | 45 % | food, coal, arrows, torches, leather, some bronze |
| Gold | 4 gold ingots | 40 % | worn enchanted iron and gold gear, bow, book, silver, rarely diamond gear |
| Diamond | 1 block of diamond | 7 % | enchanted diamond gear, diamonds, gold coins, netherite scrap (8 %), totem (5.5 %), netherite ingot (3.5 %), elytra (2.5 %), nether star (2 %) |

The chances are in `data/mince/loot_table/void` and a datapack can change them.

## Pets

![Dogs and cats](docs/pets.jpg)

Dogs and cats have new models. Tame ones cuddle with their owner and with each other, sleep in pet beds and eat from a bowl on their own. Sneak and right-click with an empty hand to pet them. Kitty Barkley on the market sells beds, bowls, food, puppies and kittens.

## Decorations

| Item | Recipe | Use |
|---|---|---|
| Pedestal (2×) | 3 polished andesite, stone bricks, 3 polished andesite | shows an item |
| Jar (2×) | spruce slab above 2 glass | stores and shows one kind of item |
| Sack | 2 string and 6 wheat | storage |
| Globe | blue dye; gold nugget, paper, gold nugget; dark oak slab | spins |
| Weathervane | gold ingot; 3 copper; copper | turns in the wind |
| Wall clock | clock + dark oak planks | tells the time |
| Flower box (2×) | 3 poppies; planks, dirt, planks; 3 planks (spruce) | decoration |
| Notice board | 3 spruce planks, 3 paper, 3 spruce planks | opens the daily quests |
| Mailbox | 3 iron; iron, blue dye, iron; spruce fence | collects your parcels |
| Pet bed (6 colours) | 4 coloured wool around 1 white wool (white bed: pink in the middle) | pets sleep in it |
| Food bowl | 5 bricks | holds 4 portions of pet food |
| Pet food (3×) | beef, wheat, bone meal | heals pets |

## Furniture

| Furniture | Recipe | Use |
|---|---|---|
| Chair (oak, spruce, dark oak) | planks + sticks | sit on it |
| Table, coffee table (oak, spruce, dark oak) | 3 planks on top, sticks below | joins with its neighbours |
| Sofa (white, gray, black, red, blue, green) | 4 wool + 3 dark oak planks | sit on it, joins with its neighbours |
| Kitchen counter | 3 polished andesite + 5 spruce planks | storage |
| Sink | kitchen counter + bucket | fills buckets and bottles |
| Stove | kitchen counter + furnace | turns on and off, decoration only |
| Kitchen cabinet | barrel + spruce trapdoor | storage |
| Fridge | chest + 4 iron ingots | storage, 2 blocks tall |
| Nightstand | barrel + spruce slab | storage |
| Lamp | 3 white wool + torch + stick | turns on and off |

## Other

Settings: `config/mince-common.toml` (created on the first start).

Build: `./gradlew build`, the result is in `build/libs`. Game tests: `./gradlew runGameTestServer`.
