# mince-mod

**[⬇ Stáhnout mod (mince-1.21.1-1.3.0.jar)](https://github.com/Matyas08/mince-mod/raw/main/mince-1.21.1-1.3.0.jar)**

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

Správce ho získá příkazem `/give @s mince:fortune_wheel` a položí. Hráči ho roztočí pravým klikem, v přežití nejde rozbít (odstraní ho správce v kreativu).
Zatočení stojí 1 stříbrnou, jednou denně je zdarma.

| Výhra | Šance |
|---|---|
| Nic | 30 % |
| 3 bronzové | 22 % |
| 6 bronzových | 16 % |
| 1 stříbrná | 14 % |
| 2 stříbrné | 9 % |
| 5 stříbrných | 4 % |
| Zlaté jablko | 2 % |
| Diamant | 2 % |
| Jackpot: zlatá mince | 1 % |

## Spawn

![Náhled spawnu](docs/spawn.png)

- `/mince spawn` postaví středověké náměstí 51×51 bloků se středem tam, kde stojíte (jen operátor, jen Overworld).
- `/mince spawn zpet` ho odstraní a vrátí původní terén. Zmizí tím i všechno, co jste tam mezitím postavili.

Vyberte rovné místo, stavba nahradí vše do výšky 24 bloků. Na spawnu mohou stavět a bourat jen operátoři, neobjevují se tam monstra, neničí ho výbuchy a hráči se tam nemohou zraňovat. Noví hráči se objeví u kola štěstí. Osm obchodníků na tržišti má všechny úrovně nabídek a zboží doplňují jednou za 10 minut.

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
