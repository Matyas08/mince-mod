# mince-mod

**[⬇ Stáhnout mod (mince-1.21.1-1.0.0.jar)](https://github.com/Matyas08/mince-mod/raw/main/mince-1.21.1-1.0.0.jar)**

Instalace: nainstalujte Forge 52.1.22 pro Minecraft 1.21.1 a soubor vložte do složky `mods` na serveru i u každého hráče.

## Mince (Minecraft 1.21.1, Forge 52+)

Vesničané a potulní obchodníci berou a vyplácejí mince místo smaragdů.

| Mince | Hodnota | K čemu |
|---|---|---|
| Bronzová | 1/9 stříbrné | padá z nepřátel zabitých hráčem |
| Stříbrná | dřívější 1 smaragd | platidlo u vesničanů |
| Zlatá | 9 stříbrných | úspory (vesničané ji neberou, rozměňte ji v craftingu) |

Směna v craftingu: 9 nižších za 1 vyšší a zpět, smaragd na stříbrnou, blok smaragdů na zlatou.

Nastavení: `config/mince-common.toml` (vznikne po prvním spuštění).

Sestavení: `./gradlew build`, výsledek je v `build/libs`. Herní testy: `./gradlew runGameTestServer`.
