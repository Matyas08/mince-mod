# mince-mod

**[⬇ Stáhnout mod (mince-1.21.1-1.4.0.jar)](https://github.com/Matyas08/mince-mod/raw/main/mince-1.21.1-1.4.0.jar)**

Instalace: nainstalujte Forge 52.1.22 pro Minecraft 1.21.1 a soubor vložte do složky `mods` na serveru i u každého hráče.

## Mince (Minecraft 1.21.1, Forge 52+)

Vesničané a potulní obchodníci berou a vyplácejí mince místo smaragdů.

| Mince | Hodnota | K čemu |
|---|---|---|
| Bronzová | 1/9 stříbrné | výkup od vesničanů (6 místo dřívějšího smaragdu), padá z nepřátel (nejvýš 128 denně) |
| Stříbrná | dřívější 1 smaragd | platidlo u vesničanů |
| Zlatá | 9 stříbrných | úspory (vesničané ji neberou, rozměňte ji v craftingu) |

Směna v craftingu: 9 nižších za 1 vyšší a zpět, smaragd na stříbrnou, blok smaragdů na zlatou.

Bossové: Wither a Warden dají 5 zlatých, Elder Guardian 2. Monstra ze spawnerů mince nedávají.

## Kolo štěstí

Velké kolo stojí uprostřed spawnu. Pravým klikem na ovládací blok ho každý hráč roztočí **jednou za 3 hodiny zdarma**. Světlo běží po redstone lampách a zastaví na výhře.

| Výhra | Šance |
|---|---|
| Nic | 20 % |
| 6 bronzových | 20 % |
| 1 stříbrná | 20 % |
| 3 stříbrné | 14 % |
| 5 stříbrných | 9 % |
| Zlaté jablko | 7 % |
| Diamant | 5 % |
| 1 zlatá | 4 % |
| JACKPOT: 5 zlatých | 1 % |

## Chrám voidu

![Pohled do chrámu bez střechy](docs/chram.png)

Do stroje hoďte surovinu (klávesa Q), spotřebuje se 1 kus na pokus. Za 2,5 sekundy z voidu možná vyletí výhra.

| Stroj | Nic | Co může vypadnout |
|---|---|---|
| Železný | 45 % | jídlo, uhlí, šípy, pochodně, kůže, provázek, střelný prach, pár bronzových |
| Zlatý | 40 % | opotřebované očarované železné a zlaté vybavení, luk, kuše, prut, očarovaná kniha, stříbrné, zlaté jablko, vzácně diamantový meč nebo krumpáč (2 %) |
| Diamantový | 30 % | nové očarované diamantové vybavení, silné knihy, diamanty, zlaté mince, netheritový úlomek (3 %), totem (2 %), trojzubec (1,4 %), očarované zlaté jablko (1 %), netheritový ingot (0,7 %), elytra (0,7 %), hvězda Netheru (0,4 %) |

Šance jsou v souborech `data/mince/loot_table/void` a jdou změnit datapackem.

## Spawn

![Náhled spawnu](docs/spawn.png)

- `/mince spawn` postaví středověké městečko 65×65 bloků se středem tam, kde stojíte (jen operátor, jen Overworld).
- `/mince spawn zpet` ho odstraní a vrátí původní terén. Zmizí tím i všechno, co jste tam mezitím postavili.

Vyberte rovné místo, stavba nahradí vše do výšky 34 bloků. Na spawnu mohou stavět a bourat jen operátoři, neobjevují se tam monstra, neničí ho výbuchy a hráči se tam nemohou zraňovat. Noví hráči se objeví u kola štěstí. Osm obchodníků na tržišti má všechny úrovně nabídek a zboží doplňují jednou za 10 minut.

## Nábytek

![Náhled nábytku](docs/nabytek.png)

| Nábytek | Výroba | Co umí |
|---|---|---|
| Židle (dub, smrk, tmavý dub) | prkna + tyčky | sezení |
| Stůl, konferenční stolek (dub, smrk, tmavý dub) | 3 prkna nahoře, pod nimi tyčky | vedle sebe se spojí |
| Gauč (bílý, šedý, černý, červený, modrý, zelený) | 4 vlny + 3 prkna z tmavého dubu | sezení, vedle sebe se spojí |
| Kuchyňská linka | 3 leštěné andezity + 5 smrkových prken | úložný prostor |
| Dřez | kuchyňská linka + kbelík | naplní kbelík a lahvičku |
| Sporák | kuchyňská linka + pec | zapne a vypne se, jen na ozdobu |
| Závěsná skříňka | sud + smrkový poklop | úložný prostor |
| Lednice | truhla + 4 železné ingoty | úložný prostor, vysoká 2 bloky |
| Noční stolek | sud + smrková půlka | úložný prostor |
| Lampa | 3 bílé vlny + pochodeň + tyčka | zapne a vypne se |

## Ostatní

Nastavení: `config/mince-common.toml` (vznikne po prvním spuštění).

Sestavení: `./gradlew build`, výsledek je v `build/libs`. Herní testy: `./gradlew runGameTestServer`.
