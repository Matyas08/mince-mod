# Matyho kuchyně

Deset nových surovin a deset jídel pro **Minecraft 1.21.1** s **Forge** (Java 21).

**[⬇ Stáhnout matyhokuchyne-1.21.1-1.0.0.jar](https://github.com/Matyas08/mince-mod/raw/main/matyho-kuchyne/build/libs/matyhokuchyne-1.21.1-1.0.0.jar)**

## Instalace

1. Potřebuješ Forge 52 pro Minecraft 1.21.1.
2. Stažený soubor dej do složky `mods`. Může být vedle modu Mince.
3. Na serveru musí být mod na serveru i u každého hráče.

## Jídla

| Jídlo | Recept (na pořadí nezáleží) | Hlad |
|---|---|---|
| Sýrový sendvič (2×) | 2× chléb, sýr | 6 |
| Hamburger (2×) | 2× chléb, hovězí (syrové nebo pečené), salát, rajče | 8 |
| Pizza | těsto, sýr, rajče | 8 |
| Rajčatová polévka | 2× rajče, cibule, miska (miska se vrátí) | 6 |
| Kuřecí rýže | vařená rýže, pečené kuřecí | 8 |
| Zeleninový salát | salát, rajče, cibule | 4 |
| Sýrový chléb | chléb, sýr | 6 |
| Kuřecí sendvič (2×) | 2× chléb, pečené kuřecí, salát | 7 |
| Kukuřičná placka (2×) | 2× kukuřice, mouka | 4 |
| Máslový chléb | chléb, máslo | 6 |

## Suroviny

| Surovina | Recept |
|---|---|
| Mouka | pšenice |
| Rýže (2×) | semínka pšenice, cukrová třtina |
| Vařená rýže | rýže v peci, udírně nebo na táboráku |
| Sýr (3×) | kbelík mléka, kostní moučka (kbelík se vrátí) |
| Rajče (2×) | semínka řepy, jablko |
| Cibule (2×) | brambora, červená řepa |
| Salát (2×) | semínka řepy, chaluha |
| Syrové kuřecí maso | obyčejné syrové kuřecí; upečením vznikne pečené kuřecí |
| Máslo (3×) | kbelík mléka (kbelík se vrátí) |
| Těsto (3×) | 3× mouka, kbelík vody (kbelík se vrátí) |
| Kukuřice (2×) | semínka pšenice, mrkev |

## Pro vývojáře

- `./gradlew build` sestaví mod do `build/libs`.
- `./gradlew kontrolaJar` sestaví kontrolní mod do `build/kontrola`. Když se dá do složky `mods` vedle hotového modu, vyrobí v herních testech každý recept a sní každé jídlo, na klientovi vyfotí záložky, výrobu a jezení.
