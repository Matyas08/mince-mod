# Matyho kuchyně

Deset nových surovin a deset jídel pro **Minecraft 1.21.1** s **Forge** (Java 21).

**[⬇ Stáhnout matyhokuchyne-1.21.1-1.1.0.jar](https://github.com/Matyas08/mince-mod/raw/main/matyho-kuchyne/build/libs/matyhokuchyne-1.21.1-1.1.0.jar)**

## Instalace

1. Potřebuješ Forge 52 pro Minecraft 1.21.1.
2. Stažený soubor dej do složky `mods`. Může být vedle modu Mince.
3. Na serveru musí být mod na serveru i u každého hráče.

## Jídla

| Jídlo | Recept (na pořadí nezáleží) | Hlad |
|---|---|---|
| Sýrový sendvič (2×) | 2× chléb, sýr | 6 |
| Hamburger (3×) | 2× chléb, pečené hovězí, sýr, salát, rajče | 8 |
| Pizza (2×) | těsto, sýr, rajče a k tomu hnědá houba nebo pečené vepřové (s modem Survival i jeho houby a kančí pečeně) | 8 |
| Rajčatová polévka | 2× rajče, cibule, miska (miska se vrátí) | 6 |
| Kuřecí rýže (2×) | 2× vařená rýže, pečené kuřecí | 8 |
| Zeleninový salát (2×) | salát, rajče, cibule, sýr | 4 |
| Sýrový chléb (3×) | 2× chléb, sýr, máslo | 6 |
| Kuřecí sendvič (3×) | 2× chléb, pečené kuřecí, salát, rajče | 7 |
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
| Těsto (2×) | 3× mouka, kbelík vody (kbelík se vrátí) |
| Chléb | těsto v peci, udírně nebo na táboráku |
| Kukuřice (2×) | semínka pšenice, mrkev |

## Pro vývojáře

- `./gradlew build` sestaví mod do `build/libs`.
- `./gradlew kontrolaJar` sestaví kontrolní mod do `build/kontrola`. Když se dá do složky `mods` vedle hotového modu, vyrobí v herních testech každý recept a sní každé jídlo, na klientovi vyfotí záložky, výrobu a jezení.
