# mince-mod

**[⬇ Stáhnout mod (mince-1.21.1-2.1.1.jar)](https://github.com/Matyas08/mince-mod/raw/main/mince-1.21.1-2.1.1.jar)**

Nainstalujte Forge 52.1.22 pro Minecraft 1.21.1 a soubor vložte do složky `mods` na serveru **i** u každého hráče. Starší verzi modu nejdřív smažte.

![Město na spawnu](docs/town.jpg)

> V tomto repozitáři je i druhý, samostatný mod **[Matyho kuchyně](matyho-kuchyne/README.md)** s jídly, také pro Minecraft 1.21.1 a Forge. Oba mody můžou běžet na serveru zároveň.

> Třetí samostatný mod **[Survival](survival/README.md)** přidává kempování, 14 zvířat, nové lesy, řeky, rudy a krystalové jeskyně. Všechny tři mody můžou běžet zároveň.

> Malý mod **[Spawn](spawn/README.md)** přidává příkazy `/spawn`, `/tpa` a `/back`. Stačí ho dát jen na server.

> Malý mod **[Dřevorubec](drevorubec/README.md)** pokácí se shiftem a sekerou celý strom a s lopatou vykope 3×3 bloky hlíny. Krumpáč vykope 3×3 bloky kamene nebo celou žílu rudy. Zralé plodiny jdou sklízet pravým tlačítkem. Také stačí jen na serveru.

> Malý mod **[Truhly](truhly/README.md)** ukáže, co je v truhle, na kterou se díváte. Také stačí jen na serveru.

> Malý mod **[Tabulka](tabulka/README.md)** vylepší seznam hráčů pod klávesou Tab. Také stačí jen na serveru.

## Výpravy a bossové

![Tábor banditů, zřícenina, jeskyně a Prokletý rytíř](docs/expeditions.jpg)

Jednou za čas (po 2 hodinách hraní) se 400 až 1100 bloků od spawnu objeví místo s bossem a pokladem. Všem to oznámí chat, kliknutí na zprávu nebo `/vyprava` zapne šipku, která tam dovede.

| Místo | Boss | Útoky | Vzácná zbraň |
|---|---|---|---|
| Tábor banditů | Král banditů | výpad skokem, přivolá bandity | **Šavle krále banditů**: z každého nepřítele vyrazí mince, trojnásobně (denní strop platí dál) |
| Prokletá zřícenina | Prokletý rytíř | roztočí se s mečem, čelisti ze země, přivolá panoše | **Čepel prokletého rytíře**: za zabitého nepřítele vrátí 2 srdce |
| Obrova jeskyně | Kamenný obr | dupnutí (dá se přeskočit), hází balvany, přivolá skřety | **Obrova palice**: pravý klik odhodí nepřátele kolem |

- Pod polovinou životů se boss rozzuří. Když přijde víc hráčů, má víc životů.
- Každý, kdo bosse zranil, dostane 2 zlaté a 5 stříbrných mincí a s trochou štěstí jeho zbraň (nejpozději napotřetí).
- Truhla s pokladem se odemkne až po výhře.
- Místo zmizí 5 minut po výhře, nebo po hodině, když nikdo nepřijde. Krajina se vrátí přesně tak, jak byla. Nestaví se u domovů, u spawnu, ve vesnicích ani tam, kde už někdo déle hrál.
- Jak často, na jak dlouho a jak daleko, jde změnit v nastavení (`vyprava.*`, `vyprava.hodin = 0` je vypne).

## Obyvatelé města

Po městě a náměstí se prochází 28 obyvatel: chodí po cestách, potkávají se, povídají si a mávají hráčům. Na kliknutí něco řeknou. Občas zajdou do některého domu, chvíli tam pobudou a zase vyjdou.
**Spawn není potřeba stavět znovu**, do hotového města se nastěhují sami, jakmile je někdo poblízku. Počet jde změnit v nastavení (`mesto.obyvatele`, 0 = nikdo).

## Strážci vesnic

Každou vesnici hlídají 4 strážci: šermíři se štítem a lučištníci. Brání vesničany před monstry a nájezdníky, hráčům nic neudělají a hráči jim taky ne.

- Přijdou sami i do vesnic, které už ve světě stojí. Stačí se přiblížit ke zvonu ve vesnici, kde žijí aspoň 2 vesničané.
- Za padlého strážce přijde nový asi za 10 minut.
- **Strážci k domovu:** na svém pozemku napište `/domov strazce`. Jeden stojí 8 kusů surového železa nebo ingotů a můžete mít nejvýš 4. Střídavě přijde šermíř a lučištník, vybrat jde i přímo: `/domov strazce sermir` nebo `/domov strazce lucistnik`. Hlídají do 16 bloků od místa, kde jste je najali. Za padlého přijde nový zdarma a při změně domova se přestěhují. Počet a cenu mění nastavení `straze.domov` a `straze.domovZelezo`.
- Krajinou občas projde hlídka 2 až 3 strážců, průměrně jednou za 20 minut.
- Nastavení: `straze.vesnice` (kolik jich hlídá vesnici) a `straze.hlidky` (po kolika minutách chodí hlídka), 0 je vypne.

## Příkazy

| Příkaz | Co dělá |
|---|---|
| `/cas kola` | kolik času zbývá do dalšího zatočení kolem štěstí |
| `/nastavit domov` | nastaví domov a ochrání jeho okolí |
| `/zrusit domov` | zruší domov i jeho ochranu, vylepšení zůstanou |
| `/kamarad jméno`, `/kamarad odebrat jméno` | dovolí nebo zakáže hráči dělat u vás doma všechno |
| `/kamarad` | seznam vašich kamarádů |
| `/domov` | teleport domů zdarma, jednou za 3 minuty |
| `/domov info`, `/domov vylepsit` | úroveň domova, koupě vylepšení |
| `/domov strazce` | najme strážce na místo, kde na svém pozemku stojíte |
| `/domov strazce sem`, `/domov strazce propustit` | nejbližší strážce začne hlídat tady, nebo odejde |
| `/ukoly` | denní úkoly |
| `/vyprava` | kde je výprava, zapne nebo vypne šipku k ní |
| `/vyprava start` | jen operátor: hned spustí výpravu, jde přidat i `tabor`, `zricenina` nebo `jeskyne` |
| `/vyprava zrusit` | jen operátor: ukončí výpravu a vrátí krajinu |
| `/mince spawn` | jen operátor: postaví kolem vás město a náměstí |
| `/mince spawn zpet` | jen operátor: odstraní je a vrátí původní terén |

## Mince

| Mince | Hodnota | K čemu |
|---|---|---|
| Bronzová | 1/9 stříbrné | výkup od vesničanů, padá z monster (nejvýš 128 denně) |
| Stříbrná | dřívější 1 smaragd | běžné zboží u vesničanů |
| Zlatá | 9 stříbrných | vzácné zboží, služby kouzelníka, vylepšení domova |

Směna v craftingu: 9 menších za 1 větší a zpět, smaragd na stříbrnou, blok smaragdů na zlatou. Wither a Warden dají 5 zlatých, Elder Guardian 2.

**Vzácné věci se kupují jen za zlaté mince** a jsou třikrát dražší než dřív: diamantové vybavení, očarované knihy, enderové perly, jmenovky a podobně. Od každé jsou nejvýš 2 kusy a obchodníci na náměstí doplňují zboží jednou za herní den (20 minut).

| Zlatomil Nugetka prodává | Zlatých mincí |
|---|---|
| zapečetěná mapa, 16 lahviček zkušeností, klobouk | 3 |
| kniha Hedvábný dotek | 12 |
| kniha Oprava, totem, 2 shulkerové krunýře | 20 |
| očarované zlaté jablko, netheritová šablona | 30 |
| trojzubec | 40 |
| elytra | 64 |

**Zlatomil Nugetka je docela často nemocný.** Asi 2 herní dny z 5 (jeden má 20 minut) má zavřeno a leží doma v posteli, v domku na severovýchodě města. Jak často, jde změnit v nastavení (`nugetka.nemoc`, 0 = nikdy). Elytru a totem vystavené v jeho obchodě si nikdo nevezme, ani operátor; jde to jen v kreativu.

## Město a náměstí

![Náměstí](docs/market.jpg)

**V novém světě se město postaví samo**, i když svět vznikl ještě bez modu a hráči v něm dohromady strávili méně než hodinu. Mod najde rovné místo poblízku a hráči se objeví rovnou ve městě. Trvá to chvíli po prvním spuštění světa. Kdo to nechce, nastaví `spawn.automaticky = false` ještě před prvním spuštěním s modem. V rozehraném světě se samo nepostaví nic.

`/mince spawn` postaví město s hradbami (95×95 bloků) se středem tam, kde stojíte. Cestička vede na náměstí o kus dál. Terén se přizpůsobí sám. Celkem se změní plocha asi 140×225 bloků, proto si předtím zazálohujte svět.

`/mince spawn zpet` smaže i všechno, co tam mezitím postavili hráči. **Město z verze 1.4 a starší je potřeba nejdřív vrátit zpět**, potom znovu spustit `/mince spawn`. Město z verze 1.5 a novější může zůstat, texty, jména i ceny se změní samy. Větší město z verze 1.9 dostanete jen po `/mince spawn zpet` a novém `/mince spawn`.

Ve městě, na cestě, na náměstí a 15 bloků kolem nich můžou stavět a bourat jen operátoři. Ochranu spawnu z Minecraftu (`spawn-protection`) mod ve světě s městem vypne sám, jinak by kolem štěstí točili jen operátoři. Neobjevují se tam monstra, nic tam nevybuchne a hráči se nemohou zraňovat.

- **Kolo štěstí**: jedno zatočení zdarma každé 3 hodiny. Od verze 2.0 je menší, v hotovém městě se vymění samo. Kdo vyhrál a co, se napíše všem do chatu.
- **Věž kouzelníka**: každý hráč jednou dostane základní výbavu a k ní jednu náhodnou věc: diamantový meč, křesadlo, sedlo, luk s 5 šípy, nebo dalekohled. Potom nabízí své služby, viz níže.
- **Pošta**: balík jde poslat každému, kdo už na serveru byl, i když zrovna nehraje. Poštovné jsou 3 bronzové mince.
- **Chatka s poklady**: Kapitán Zasebloudil vydává mapy k pokladu a prozradí tajemství utopené lodi, viz níže.
- **Chrám voidu**: tři stroje, viz níže.
- **Náměstí**: všichni obchodníci, obchod pro mazlíčky a Zlatomil Nugetka, který prodává vzácnosti za zlaté mince.

### Služby kouzelníka

| Služba | Cena | Co udělá |
|---|---|---|
| Záchrana věcí | 5 zlatých | po smrti přičaruje všechno, co po vás zůstalo ležet, i co shořelo, zmizelo nebo spadlo do voidu. Co už někdo sebral, nevrátí. Když nic nenajde, nic neplatíte |
| Očarování | 2 zlaté | náhodně očaruje věc v ruce, ale s šancí 25 % ji zničí |
| Lektvar | 10 stříbrných | na výběr z devíti |

Zachránit věci jde zaplatit i mincemi, které jsou mezi nimi. Když nestačí, kouzelník věci schová, dokud nepřinesete zbytek. Ceny i riziko jde změnit v nastavení (`kouzelnik.*`).

### Tajemství utopené lodi

Kapitán Zasebloudil chce trojici věcí, které se nehledají snadno, třeba 12 inkoustových váčků, 6 svítících a kompas. Pokaždé chce něco jiného. Za ně dá tajný zápisník: kde leží vrak, jak je hluboko a kde u něj má zakopanou vlastní truhlu se vzácnostmi. Jednou za den.

## Denní úkoly

Každý den tři nové. Postup se ukazuje nad inventářem po každém kroku a jde zobrazit příkazem `/ukoly`. Za dva lehké jsou po 2 stříbrných mincích. Za třetí, střední, je mapa k pokladu a hráč dostane zprávu, že na něj čeká v chatce. Truhla je zakopaná 250 až 700 bloků od spawnu.

## Domov

Teleport začne po 5 sekundách bez pohybu a zranění. Mazlíčci se přenesou s vámi. Teleport je zdarma, další jde použít za 3 minuty. Když se teleport přeruší, čekat se nemusí. Dobu jde změnit v nastavení (`home.minut`).

Každý má jeden domov. Na pozemku 101×101 bloků kolem něj (50 na každou stranu, od podloží po oblohu) smí stavět, bourat, otevírat truhly a dveře nebo ubližovat zvířatům jen majitel a kamarádi, které si přidá. Neškodí tam ani výbuchy. Domov nejde nastavit moc blízko města ani cizího domova. Správce serveru může zasáhnout v kreativním režimu.

| Vylepšení | Cena | Co umí |
|---|---|---|
| Úroveň 2 | 3 zlaté mince | čekání jen 2 sekundy, po příchodu léčí |
| Úroveň 3 | 6 zlatých mincí | větší chráněný pozemek: 151×151 bloků (75 na každou stranu) |

## Mluvící vesničané

Vesničané místo hekání říkají vtipné hlášky. Mluví česky různými mužskými a ženskými hlasy a text se ukáže nad inventářem. Každý vesničan má svůj stálý hlas.

Kdo chce raději angličtinu, nastaví `vesnicane.jazykHlasu = "anglicky"`.

Anglické hlasy jsou z projektu [Kokoro](https://huggingface.co/hexgrad/Kokoro-82M) (licence Apache 2.0), české z modelu [Supertonic 3](https://huggingface.co/Supertone/supertonic-3) (licence OpenRAIL-M). Vypnout to jde v nastavení: `vesnicane.mluvi = false`.

## Obraz s vlastní fotkou

Obraz se vyrobí z 1 vlny uprostřed, 4 klacků po stranách a 4 prken v rozích. Pověste ho na zeď a klikněte na něj pravým tlačítkem.

- Fotku vyberete tlačítkem z počítače, nebo ji myší přetáhnete do okna hry. Jde PNG i JPG, velké fotky se zmenší samy.
- Velikost je od 1 do 8 bloků, rám jde vypnout. Střed obrazu je na bloku, kam jste ho pověsili.
- Obraz uvidí i ostatní hráči. Na pozemku ho může měnit jen majitel a jeho kamarádi, ve městě jen operátor.
- Fotky se ukládají na server do složky světa `data/mince_obrazy`. Nejvýš jich je 500, změnit to jde v nastavení `obrazy.nejvic`.

## Chrám voidu

![Chrám](docs/temple.jpg)

Vstup stojí 1 stříbrnou minci a platí 15 minut. Kolik zbývá, ukazuje lišta nahoře. Potom void hráče vyhodí ven a platí se znovu. Změnit to jde v nastavení (`chram.vstup`, 0 = zdarma, `chram.minut`). Kdo je v kreativu, neplatí.

Surovinu hoďte dovnitř (klávesa Q).

| Stroj | Bere | Nic | Co může vypadnout |
|---|---|---|---|
| Železný | 2 železné ingoty | 45 % | jídlo, uhlí, šípy, pochodně, kůže, pár bronzových |
| Zlatý | 4 zlaté ingoty | 40 % | opotřebované očarované železné a zlaté vybavení, luk, kniha, stříbrné, vzácně diamantové vybavení |
| Diamantový | 1 diamantový blok | 30 % | očarované diamantové vybavení, diamanty, knihy, zlaté mince, netheritový úlomek (3 %), totem (2 %), trojzubec (1,4 %), očarované zlaté jablko (1 %), netheritový ingot (0,7 %), elytra (0,7 %), hvězda Netheru (0,4 %) |

Šance jsou v souborech `data/mince/loot_table/void` a jdou změnit datapackem.

## Mazlíčci

![Psi a kočky](docs/pets.jpg)

Psi a kočky mají nový vzhled. Ochočení se tulí k majiteli i k sobě navzájem, spí v pelíšcích a sami jedí z misky. Pohladíte je pravým klikem s prázdnou rukou a stisknutým Shiftem. Tlapka Mňoukalová na náměstí prodává pelíšky, misky, žrádlo, štěňátka i koťátka.

## Dekorace

| Věc | Výroba | Co umí |
|---|---|---|
| Podstavec (2×) | 3 leštěné andezity, kamenné cihly, 3 leštěné andezity | vystaví předmět |
| Sklenice (2×) | smrková půlka nad 2 skly | uloží a ukáže jeden druh věcí |
| Pytel | 2 provázky a 6 pšenic | úložný prostor |
| Glóbus | modré barvivo; zlatý nuget, papír, zlatý nuget; tmavá dubová půlka | točí se |
| Korouhvička | zlatý ingot; 3 měděné ingoty; měděný ingot | otáčí se po větru |
| Nástěnné hodiny | hodiny + tmavá dubová prkna | ukážou čas |
| Truhlík s květinami (2×) | 3 vlčí máky; prkna, hlína, prkna; 3 prkna (smrk) | na ozdobu |
| Nástěnka | 3 smrková prkna, 3 papíry, 3 smrková prkna | otevře denní úkoly |
| Poštovní schránka | 3 železa; železo, modré barvivo, železo; smrkový plot | vyzvednete v ní balíky |
| Pelíšek (6 barev) | 4 barevné vlny kolem 1 bílé (u bílého je uprostřed růžová) | spí v něm mazlíčci |
| Miska | 5 cihel | pojme 4 porce žrádla |
| Žrádlo (3×) | syrové hovězí, pšenice, kostní moučka | léčí mazlíčky |

## Nábytek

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
