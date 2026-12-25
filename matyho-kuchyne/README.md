# Matyho kuchyně

Deset nových surovin a deset jídel pro **Minecraft 26.1.2** s **NeoForge** (Java 25).

**[⬇ Stáhnout matyhokuchyne-26.1.2-1.0.0.jar](https://github.com/Matyas08/mince-mod/raw/main/matyho-kuchyne/build/libs/matyhokuchyne-26.1.2-1.0.0.jar)**

> Tenhle mod nejde dát na server s modem Mince. Ten je pro Minecraft 1.21.1 a Forge.

## Instalace

1. Nainstaluj NeoForge pro Minecraft 26.1.2.
2. Stažený soubor dej do složky `mods`.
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
- `./gradlew runKontrola` vyrobí s hotovým modem každý recept a sní každé jídlo.
- `./gradlew runKontrolaKlient` spustí hru a vyfotí záložky, výrobu a jezení.
