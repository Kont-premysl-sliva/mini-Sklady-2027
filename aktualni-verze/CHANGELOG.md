# Přehled změn – Minisklady

## v2.56 (30. 12. 2026)

- **Přesun celé legendy i ovládání pod mapu areálu (Android i PC/PWA):**
  - Stavová legenda (`Obsazeno`, `Volná`, `Oprava`, `Foto`, `Obsazenost %`), měřítko/popis osy, ovládací tlačítka (`Nahrát kóje`, `Krok 200`, lupa `− / 100% / +`), lišta neumístěných kójí i panel vybrané kóje jsou nyní umístěny přehledně až dole pod samotnou mapou areálu.

## v2.55 (29. 12. 2026)

- **Úprava rozložení Mapy areálu (PC/PWA):**
  - Lišta neumístěných kójí (`Neumístěné kóje` + `Rozmístit vše do mřížky (200)`) i panel souřadnic a rozměrů vybrané kóje (`X`, `Y`, `Vel. X`, `Vel. Y`, `Otočit X↔Y`, předvolby a tlačítka `Uložit pozici` / `Otevřít detail`) byly přesunuty dolů pod mapu areálu.

## v2.54 (29. 12. 2026)

- Kontrolní navýšení verze Android i PC aplikace na `v2.54` (`versionCode = 55`) pro ověření sestavení APK a automatické aktualizace přes Wi-Fi z GitHubu.

## v2.53 (29. 12. 2026)

- **Červená tečka u kontejnerů s přiřazenou fotografií (Android i PC/PWA):**
  - Na mapě areálu byla původní zelená tečka v levém horním rohu kontejneru (kóje) s alespoň jednou fotografií nahrazena červenou tečkou (`#DC2626`) včetně aktualizace popisku legendy.

## v2.52 (29. 12. 2026)

- Kontrolní navýšení verze Android i PC aplikace na `v2.52` (`versionCode = 53`) pro ověření automatické aktualizace přes Wi-Fi z GitHubu.

## v2.51 (29. 12. 2026)

- **Ověření a vylepšení automatické Wi-Fi aktualizace Android aplikace z GitHubu:**
  - Přidáno oprávnění `ACCESS_NETWORK_STATE` a živé sledování připojení k Wi-Fi (`ConnectivityManager.NetworkCallback`): jakmile se telefon připojí k Wi-Fi, aplikace automaticky zkontroluje novou verzi na GitHubu.
  - Na Wi-Fi síti se nové APK z GitHub Releases / GitHub Pages automaticky stáhne na pozadí, ověří kontrolní součet SHA-256 i `versionCode` balíčku přes `PackageManager` a rovnou nabídne nebo spustí instalátor Androidu (na mobilních datech zůstává bezpečné ruční stažení).
  - Do GitHub Release titulku přidáno `(build <versionCode>)` pro spolehlivé rozpoznání čísla sestavení i při čtení z GitHub Releases API a přidána podpora záložních URL při výpadku primárního odkazu.

## v2.43 (20. 12. 2026)

- **Vytvoření všech 114 zakázek dle přílohy `Zakázky.pdf` (Android i PC/webová PWA, živě synchronizováno přes Cloud Firestore):**
  - Automatické jednorázové založení všech 114 aktivních zakázek (`č. 472` až `č. 3`, s přesným jménem zákazníka a daty `Pronájem od` / `Pronájem do`) ve stavu **`Aktuální`** pod samostatným cloudovým markerem (`ud_v243_zakazky_import`), bez přepsání ručně upravených či již existujících zakázek.
  - Každá zakázka se automaticky propojí s odpovídajícím zákazníkem (včetně e-mailu, telefonu, IČO/DIČ) a se všemi jeho přiřazenými kójemi (včetně více kójí u jednoho nájemce, např. `Jirková SINGH Petra`, `Voltík elektro s.r.o.`, `Shape Steel a.s.`, `Dalibor Stepek` aj.).
  - Vylepšen přehled **ZAKÁZKY**: seznam se nově řadí numericky sestupně podle čísla zakázky (`472`, `471`, …, `3`), při prázdné záložce **NOVÉ** se rovnou otevře **AKTUÁLNÍ** a v nastavení Firebase přibylo tlačítko pro ruční doplnění/synchronizaci zakázek dle přílohy.

## v2.42 (20. 12. 2026)

- **Doplnění dalších 31 obsazených (červených) řádků ze čtvrté přílohy (celkem 135 kójí, Android i PC/webová PWA, živě synchronizováno přes Cloud Firestore):**
  - Z přiložené tabulky byly zaevidovány výhradně červené (obsazené) řádky (bílé volné řádky byly vynechány) pod samostatným cloudovým markerem (`ud_v242_prirazeni_koji_4`) podle stejných 5 pravidel (`Typ`, označení `Koje <označení>`, `Zákazník`, `Popis kóje` z `Vlastník – Popis` a `Stav: Obsazeno`).
  - Stávající kóje na mapě (`24084`, `24085`, `867`, `002231-1`, `002241-4`, `002233-2`, `02269-3`, `002266-7`, `002238-0`, `25093`–`25102`, `25127`, `344670`, `381159`, `205935`, `994051-4`, `XHCU 272804-8`, `26104`–`26106`, `220622`) si zachovávají souřadnice `X, Y`, rozměry i fotky; nově evidované kóje (`Koje 002258-5`, `Koje 02268-8`) se automaticky založí a všichni přiřazení zákazníci se přesunou do **Zákazníci → REALIZOVANÉ**.

## v2.41 (20. 12. 2026)

- **Doplnění dalších 24 obsazených (červených) řádků ze třetí přílohy (celkem 104 kójí, Android i PC/webová PWA, živě synchronizováno přes Cloud Firestore):**
  - Z přiložené tabulky byly zaevidovány výhradně červené (obsazené) řádky (bílé volné řádky byly vynechány) pod samostatným cloudovým markerem (`ud_v241_prirazeni_koji_3`) podle stejných 5 pravidel (`Typ`, označení `Koje <označení>`, `Zákazník`, `Popis kóje` z `Vlastník – Popis` a `Stav: Obsazeno`).
  - Stávající kóje na mapě (`22064`, `22065`, `0863`, `22067`, `22063 (6240221)`, `0721`, `23070`–`23081`, `0753`, `14104`, `15107`, `727`, `24082`) si zachovávají souřadnice `X, Y`, rozměry i fotky; nově evidovaná kóje (`Koje 61633845`) se automaticky založí a všichni přiřazení zákazníci se přesunou do **Zákazníci → REALIZOVANÉ**.

## v2.40 (20. 12. 2026)

- **Doplnění dalších 44 kójí a zákazníků dle druhé přílohy (celkem 80 kójí, Android i PC/webová PWA, živě synchronizováno přes Cloud Firestore):**
  - Automatické jednorázové spárování a zápis všech 44 nových řádků podle stejných 5 pravidel (`Typ`: `Skladový S/M/L/XL`, označení `Koje <číslo>`, `Zákazník`, `Popis kóje` z `Vlastník – Popis` a `Stav`: `Obsazeno` / `Volná`; bez použití sloupců `SČ`, `Rozměry` a `Poznámka`) pod samostatným cloudovým markerem (`ud_v240_prirazeni_koji_2`), aby se nepřepsaly případné ruční úpravy z předchozí dávky.
  - Stávající kóje na mapě (`18016`, `16108`, `23109`, `869`, `876`, `17008`–`17012`, `24086`, `866`, `20034`–`20054`, `862`, `21055`–`21059`, `22060`, `220611`, `220621`) si zachovávají souřadnice `X, Y`, rozměry i fotky; nově evidované kóje (`Koje 1008006`, `Koje 872`) se automaticky založí a všech 42 obsazených zákazníků se přesune do **Zákazníci → REALIZOVANÉ**.

## v2.39 (20. 12. 2026)

- **Přiřazení zákazníků do jednotlivých kójí dle tabulky z přílohy (36 kójí, Android i PC/webová PWA, živě synchronizováno přes Cloud Firestore):**
  - Automatické jednorázové spárování a zápis všech 36 kójí podle přílohy (`Typ`: `Skladový S` / `Skladový M` / `Skladový L`, označení ve formátu `Koje <číslo>`, `Zákazník`, `Popis kóje` z `Vlastník – Popis` a `Stav`: `Obsazeno` / `Volná`; bez použití sloupců `SČ`, `Rozměry` a `Poznámka`).
  - Stávající kóje na mapě si zachovávají své souřadnice `X, Y`, rozměry i fotografie; nově evidované kóje (`Koje 8957679`, `Koje 155108`) se automaticky založí a přiřazení zákazníci se automaticky přesunou do **Zákazníci → REALIZOVANÉ** s vazbou na přidělenou kóji (včetně podpory shody bez diakritiky a opačného pořadí jména/příjmení).
  - Rozšířena podpora typu **`Skladový S/M/L/XL`** v detailu kóje, kartách kójí, mapě areálu i v zakázkách a přidáno tlačítko pro případné ruční zopakování přiřazení v nastavení Firebase.

## v2.38 (20. 12. 2026)

- **Nová sekce ZAKÁZKY (Android i PC/webová PWA, živě synchronizováno přes Firestore `/users/{uid}/zakazky`):**
  - Přehled zakázek rozdělený do 3 stavových záložek **NOVÉ**, **AKTUÁLNÍ** (platné) a **UKONČENÉ** s vyhledáváním, vytvořením zakázky ze zákazníka/kóje i přímými rychlými akcemi (**Detail**, **E-mail**, **WhatsApp**, **Smlouva**).
  - Kompletní detail zakázky dle firemní předlohy: hlavička s číslem zakázky a splatností, údaje zákazníka (včetně e-mailu na faktury, telefonu, lokality, osoby k převzetí a poznámek), období nájmu (`Od`, `Do`, `Dodáno`, `Vráceno`, `Přeprava 1`, `Zpět 1`, `Fakturace`, `Čip`), sekce **Dokumenty** a **Kauce**, interaktivní tabulka položek s automatickým výpočtem **Cena bez DPH**, **DPH %**, **Sleva %** a **Cena s DPH** (včetně odkazu na **Mapu**) a spodní přehled **Fakturace – datum / období** s generováním měsíčních období.
  - **Generování smlouvy, trvalá historie odeslání a potvrzení podpisu:** přímo ze zakázky lze vygenerovat smlouvu do sekce **SMLOUVY** a odeslat ji **e-mailem** nebo přes **WhatsApp** (s volbou hlavičkového papíru a přiložení VOP); datum, kanál i příjemce odeslání zůstávají trvale uložené u zakázky i u smlouvy. Tlačítko **Potvrdit podpis** uloží čas podpisu a u zakázky ve stavu **Nová** nabídne automatický přesun do **AKTUÁLNÍ**.
- **Sjednocený 5krokový pracovní postup a rozšíření sekce SMLOUVY:**
  - Hlavní navigace na Androidu i PC je sjednocena podle postupu **1. ZÁKAZNÍCI → 2. KÓJE → 3. ZAKÁZKY → 4. SMLOUVY → 5. MAPA** s přímým tlačítkem pro vytvoření zakázky z detailu zákazníka i detailu kóje.
  - V sekci **SMLOUVY** přibyla možnost **editace uložených smluv** (přepis existujícího záznamu bez duplicity), odeslání uložené i rozpracované smlouvy **e-mailem i přes WhatsApp** a zobrazení uloženého stavu odeslání a podpisu.

## v2.37 (20. 12. 2026)

- **Editovatelný vzor nájemní smlouvy i VOP (Android i PC/webová PWA, synchronizováno přes Firestore):**
  - V sekci **Smlouvy** lze nyní upravovat kompletní text vzoru **Smlouvy o pronájmu** (záhlaví, údaje pronajímatele, čl. 1–6 včetně zástupných znaků `{CIP_KS}` a `{KAUCE}`) i kompletní text **VOP** (nadpisy, účinnost, přidávání/úpravy/mazání článků i odstavců) s možností jednoklikového obnovení oficiálního výchozího znění.
  - Upravené šablony se ukládají do Cloud Firestore (`/users/{uid}/dokumenty`) a okamžitě se promítají do živého náhledu, tisku i PDF exportu na Androidu i na PC.
- **Samostatná sekce „Uložené smlouvy“ (Android i PC/webová PWA):**
  - Vytvořené a podepsané smlouvy se ukládají do samostatné záložky **ULOŽENÉ** / **ULOŽENÉ SMLOUVY** (synchronizované přes Firestore `/users/{uid}/smlouvy`) s možností vyhledávání, opětovného otevření/náhledu, tisku či PDF exportu (včetně přiložených VOP), odeslání e-mailem a smazání.
- **Nová grafika karty KÓJE (Android i PC/webová PWA):**
  - Přepracovaná karta kóje s vínovou hlavičkou, bílým odznakem velikosti (`S/M/L/XL`), označením, datem/kódem a rychlým přepínačem stavu (`VOLNÁ`, `OBSAZENO`, `OPRAVA`), růžovo-krémovým tělem s náhledem fotografie a přehledem klíčových údajů a spodní lištou s 5 tlačítky (**MAPA**, **SMLOUVA**, **WhatsApp**, **EMAIL**, **Smazat**).
- **Oprava automatické aktualizace Android aplikace z GitHubu:**
  - Kontrola aktualizací nyní přímo čte GitHub Releases API (`/releases/latest` a `/releases/tags/aktualni-verze`) spolu s `version.json`, stahuje APK přímo v aplikaci s ukazatelem průběhu a kontrolou platnosti souboru a po stažení automaticky spustí instalátor přes `FileProvider` (včetně vyžádání oprávnění pro instalaci z neznámých zdrojů a automatického dokončení po návratu z Nastavení).

## v2.36 (20. 12. 2026)

- **Všeobecné obchodní podmínky (VOP, 9 stran) v kategorii Smlouvy s možností připojit při odesílání (Android i PC/webová PWA):**
  - Do sekce **Smlouvy** (na Androidu samostatná záložka **SMLOUVY** a položka menu **SMLOUVY & VOP**, na webu/PC podzáložka **VOP (OBCHODNÍ PODMÍNKY)**) bylo vloženo kompletní oficiální znění **VOP MiniSklady Ostrava** (čl. 1–8 + Pojištění, účinné od `28.07.2021`) včetně vyhledávání, otevření a sdílení originálního 9stránkového PDF (`MiniSklady_VOP_2026.pdf`).
  - Přidána volba **„Připojit VOP při odesílání (+9 stran)“** (výchozí vypnuto, aby samotná nájemní smlouva zůstala přesně na 2 strany A4). Po zapnutí Android PDF generátor (`PdfGenerator`) automaticky připojí všech 9 stran oficiálního PDF VOP za 2stránkovou smlouvu (celkem 11 stran připravených k odeslání/sdílení) a webová verze připojí VOP přílohu ke tisku, PDF exportu i e-mailovému odeslání.

## v2.35 (20. 12. 2026)

- **Grafika firemního hlavičkového papíru miniSKLADY Ostrava na pozadí 2stránkové smlouvy (Android PDF i PC/webová PWA):**
  - Na **1. stranu smlouvy** byla přidána oficiální horní hlavička s logem *miniSKLADY OSTRAVA* a sloganem *„… na pár dnů, na sezónu, napořád !!!“* spolu se spodní tmavě modrou kontaktní lištou; QR kód vratné kauce a obsah smlouvy (čl. 1–3) jsou posunuty do bezpečné zóny bez překryvu.
  - Na **2. stranu smlouvy** byl přidán pravý horní čtvercový emblém, jemný fotografický vodoznak kontejnerů ve spodní polovině stránky a spodní lišta se sídlem a DIČ (`Office: mini SKLADY, s.r.o., ul. Pavlovova 2701/50, 700 30 Ostrava Zábřeh`, `DIČ: CZ08678669`), přičemž podpisy končí bezpečně nad spodní lištou na přesně 2 stranách A4.
  - Přidán přepínač **„Grafika hlavičkového papíru“** (výchozí zapnuto) v mobilním detailu kóje i zákazníka a v ovládacím panelu smluv na webu/PC pro snadný tisk jak na čistý papír, tak na předtištěný hlavičkový papír.

## v2.34 (20. 12. 2026)

- **Oficiální 2stránková Smlouva o pronájmu MiniSklady Ostrava (Android PDF i PC/webová PWA):**
  - Nasazeno kompletní znění **Smlouvy o pronájmu** (čl. 1–6: Předmět nájmu, Doba nájmu/nájemné/kauce 5.000,- Kč s tabulkou kontejneru, Práva a povinnosti vč. §1753 NOZ a VOP, Zadržovací právo pronajímatele, Souhlas se zpracováním osobních údajů a kamerovým systémem, Závěrečná ustanovení), hlavička **mini SKLADY, s.r.o.** a **QR kód pro vratnou kauci ČSOB 5 tis. Kč**.
  - **Striktní rozsah na 2 strany A4:** v Android aplikaci se generuje přesný 2stránkový PDF dokument (`PdfGenerator`), ve webové/PC PWA aplikaci jsou stránky rozděleny do dvou pevných stránek A4 s přímým tiskem/exportem PDF přesně na 2 strany, s automatickým doplněním údajů kóje i zákazníka.

## v2.33 (19. 12. 2026)

- **Automatický přesun zákazníka do REALIZOVANÉ po přiřazení kóje a zobrazení přidělené kóje v detailu (Android i PC/webová PWA):**
  - Při přiřazení kóje zákazníkovi (ať už z detailu kóje, z přehledu zákazníků, nebo přímo z detailu zákazníka) se stav zákazníka automaticky změní na **`Realizované`** a zákazník se okamžitě přesune ze záložky **Zákazníci → NOVÉ** do **REALIZOVANÉ** (synchronizováno do Firebase Firestore).
  - V **Detailu zákazníka** (i na kartách a v tabulce zákazníků) se nyní přehledně zobrazuje **Přidělená kóje** (včetně čísla, označení a typu) s přímým proklikem do detailu kóje a možností přiřadit volnou kóji přímo z detailu zákazníka.

## v2.32 (19. 12. 2026)

- **Oprava dvojkliku (2× kliknutí/klepnutí) na kontejner v Mapě areálu (PC, mobilní web i Android):**
  - **Webová aplikace (PC i mobilní PWA):** Opraven problém, kdy první kliknutí okamžitě překreslilo DOM prvky mapy (`renderMapaView`), takže prohlížeč nikdy nespustil událost `dblclick`. Nově se dvojklik / dvojité klepnutí detekuje spolehlivě i přes překreslení a okamžitě otevírá detail kontejneru.
  - **Android aplikace:** Do plátna **Mapy areálu** přidáno gesto `onDoubleTap`, takže dvojité klepnutí na kontejner otevře přímo jeho kompletní detail (`KojeDetailScreen`), zatímco jedno klepnutí zachovává rychlý panel pozice a stavu.

## v2.31 (19. 12. 2026)

- **Oprava chyby 404 při bezdrátové aktualizaci Android aplikace z GitHubu:**
  - Přidány soubory `download.html` a `version.json` přímo do kořene repozitáře (synchronně s `aktualni-verze/`), takže adresa `https://kont-premysl-sliva.github.io/mini-Sklady-2027/download.html` funguje bez chyby 404 i při publikaci GitHub Pages z větve `main`.
  - Oprava GitHub Actions workflow (`release-aktualni-verze.yml`): odstraněna selhávající akce `android-actions/setup-android@v3` a nahrazena použitím předinstalovaného Android SDK na `ubuntu-latest` (včetně instalace `platforms;android-36.1`), přidána podpora GitHub Secrets `DEBUG_KEYSTORE_BASE64` a `GOOGLE_SERVICES_JSON_BASE64` (resp. `GOOGLE_SERVICES_JSON`) a publikace přímého odkazu `apkUrl` z GitHub Releases.

## v2.30 (19. 12. 2026)

- **Kompletní oprava ukládání fotografií kójí v mobilní verzi (Android i mobilní web/PWA):**
  - **Android aplikace (fotoaparát i galerie):**
    - Převod 10bitových HDR (`RGBA_F16`) a hardwarových (`HARDWARE`) snímků z moderních fotoaparátů na `ARGB_8888` před JPEG kompresí a kontrola, aby nikdy nevznikla poškozená prázdná fotografie.
    - Rozšířená kompatibilita fotoaparátu (`FileProvider` s `files-path`/`external-cache-path`, explicitní `FLAG_GRANT_READ/WRITE_URI_PERMISSION` + `ClipData`, přímé čtení souboru se zachováním EXIF orientace i záložní výběr z galerie).
    - Odstraněno opakované otevírání nových Firestore odběrů při překreslování detailu kóje, odstraněno zbytečné předčítání dokumentu před zápisem a přidán bezpečný timeout pro slabý mobilní signál (zápis se zařadí do offline fronty Firestore bez zamrznutí).
    - **Okamžité automatické uložení fotografií** do Firebase Firestore hned po vyfocení, výběru z galerie, ořezu i smazání u existujících kójí, s přehledným stavovým/chybovým panelem a tlačítkem **Zkusit uložit znovu** přímo v sekci fotografií.
  - **Mobilní webová aplikace / PWA:**
    - Opravena chyba `PERMISSION_DENIED` při ukládání existující kóje (`syncSingleDoc` nyní vždy zkouší `updateDoc` před `setDoc`, aby neměnil neměnné `createdAt`).
    - Šetrné zmenšování velkých 12–50Mpx snímků z mobilního fotoaparátu přes `createImageBitmap(..., { resizeWidth })` bez pádu paměti prohlížeče a okamžité automatické ukládání fotografií do Firestore s viditelným potvrzením přímo v sekci fotografií.

## v2.29 (19. 12. 2026)

- **Propojení na GitHub přímo ve zdrojovém kódu a automatické publikování (`Kont-premysl-sliva/mini-Sklady-2027`, větev `main`):**
  - Přidán centrální konfigurační soubor `github-config.json` a jednotné propojení v Android i PC/PWA aplikaci (bez uložení jakýchkoli tajných tokenů).
  - GitHub Actions workflow (`release-aktualni-verze.yml` a `deploy-pc-pages.yml`) se nyní spouštějí automaticky při každém pushi do `main` – bez ručního spouštění sestaví podepsané Android APK, aktualizují `aktualni-verze/`, publikují GitHub Release a nasadí soubory do kořene i do `/aktualni-verze/` na GitHub Pages.
- **Automatické načítání nejnovější verze z GitHubu ve všech aplikacích:**
  - **PC / Chrome PWA a spouštěče:** Aplikace kontroluje oba zdroje (`./version.json`, `./aktualni-verze/version.json` i zálohu `raw.githubusercontent.com`) při spuštění, návratu do záložky i každých 5 minut a při vydání novější verze okamžitě vyčistí cache Service Workeru (`sw.js`) a načte nejnovější verzi. Automatické stažení z GitHubu nyní funguje i v macOS/Linux spouštěči (`Spustit_Minisklady.command`).
  - **Android aplikace:** Automatická kontrola novější verze při spuštění i návratu do popředí (`ON_RESUME`, s 60s ochranou proti zbytečným dotazům) a přímý odkaz ke stažení APK (`preferredUpdateUrl`) v dialogu aktualizace i v Nastavení.

## v2.28 (19. 12. 2026)

- **Spolehlivé ukládání fotografií z Fotoaparátu i Galerie v detailu kóje (Android i webová PWA):**
  - **Android aplikace:** Uchování rozpracovaných fotografií i polí formuláře v paměti při přepnutí do fotoaparátu nebo galerie, spolehlivé dekódování přes `ImageDecoder` / EXIF, zaručená komprese do `135 KB` (bezpečně pod 1 MB limit dokumentu ve Firestore i při 4 fotkách) a čekání na skutečné potvrzení zápisu do Firestore s jasným zobrazením případné chyby místo tichého zavření obrazovky.
  - **Webová aplikace (PC i mobilní PWA):** Ochrana `localStorage` proti chybě přeplnění (`QuotaExceededError`), která dříve přerušila uložení kóje před odesláním do Firestore, spolehlivější načítání snímků přes `createImageBitmap` / `ObjectURL` včetně správné EXIF orientace, indikace zpracování fotky a kontrola úspěšného uložení do Firestore před zavřením modálního okna.

## v2.27 (19. 12. 2026)

- **Přímé focení kóje fotoaparátem mobilu v detailu kóje (Android i webová PWA):**
  - **Android aplikace:** V sekci **Fotografie kóje (max 4)** přibylo tlačítko **Vyfotit** pro okamžité pořízení snímku fotoaparátem mobilu přímo do volného slotu, samostatná ikona fotoaparátu i galerie u každého prázdného slotu a volba **Vyfotit fotoaparátem / Vybrat z galerie** při úpravě nebo nahrazení. Vyfocené snímky se automaticky otočí správně podle EXIF orientace, zkomprimují a synchronizují do Cloud Firestore.
  - **Webová aplikace (PWA v mobilu):** Přidáno tlačítko **Vyfotit z mobilu** / **Vyfotit** využívající zadní fotoaparát telefonu (`capture="environment"`).

## v2.26 (19. 12. 2026)

- **Kontrolka doplněného fota v mapě kójí (PC i Android):** Pokud má kóje v detailu vloženou alespoň jednu fotografii, zobrazuje se v jejím levém horním rohu v **Mapě kójí** malá zelená tečka s bílým lemem (dobře viditelná na volných, obsazených i opravovaných kójích). Do legendy mapy přibylo také počítadlo kójí s doplněnou fotografií.

## v2.25 (18. 12. 2026)

- **Automatické načítání nejnovější verze z GitHubu při každém spuštění (PC PWA, Windows spouštěč i Android):**
  - **PC / Chrome PWA (ikona červené M):** Service Worker (`sw.js`) vždy stahuje HTML aplikaci s parametrem `cache: 'no-store'` (bez staré HTTP mezipaměti), při spuštění i návratu do okna kontroluje `aktualni-verze/version.json` na GitHub Pages a při detekci novější verze automaticky vyčistí mezipaměť a načte aktuální verzi z GitHubu.
  - **Windows spouštěč (`Spustit_Minisklady.bat`):** Při každém spuštění nejprve automaticky stáhne nejnovější `minisklady_pc.html` z GitHubu (v offline režimu plynule použije lokální kopii).
  - **Android aplikace:** Při každém spuštění kontroluje nejnovější verzi v `aktualni-verze/version.json` na GitHubu a v případě nové verze zobrazí přímou výzvu s tlačítkem pro otevření aktualizace.

## v2.24 (18. 12. 2026)

- **Bezpečná příprava pro veřejný GitHub Pages (odstranění osobních údajů ze zdrojového kódu):** Ze všech zdrojových souborů (PC i Android aplikace, testů a ukázkových placeholderů) byl kompletně odstraněn napevno uložený seznam 104 zákazníků i reálné ukázkové kontakty. Veškerá data zákazníků jsou nyní uložena výhradně v soukromé databázi Firebase Cloud Firestore chráněné přihlášením Google účtem, takže lze repozitář bezpečně přepnout na veřejný pro bezplatné spouštění přes GitHub Pages a instalaci PWA s červenou ikonou **M**.

## v2.23 (18. 12. 2026)

- **Označení všech zákazníků jako Nová (Android i PC):** Všech 104 platících zákazníků ve výchozím katalogu je nyní vedeno pod stavem **Nová** (protože zatím nemají přiřazenou kóji) a při spuštění aplikace se jednorázově (bezpečně napříč zařízeními přes cloudový marker, bez přepsání později přiřazených zákazníků) přepnou do stavu **Nová** i všichni stávající zákazníci ve Firebase Firestore a lokální mezipaměti.
- **Tlačítko pro hromadné přepnutí zákazníků:** V PC i Android verzi (v sekci **Zákazníci** i v **Nastavení / Firebase**) přibylo tlačítko s potvrzením **Označit všechny zákazníky jako Nové**.

## v2.22 (18. 12. 2026)

- **Spolehlivá živá synchronizace zákazníků na Androidu:** Nasazena aktuální bezpečnostní pravidla Firestore (`firestore.rules`) pokrývající všechna pole zákazníků (`adresa`, `ico`, `dic`, `delkaNajmu`, `cena`, termíny), přepnuty Firestore listenery v mobilní aplikaci na trvalé živé odběry s automatickým obnovením po výpadku sítě, přidáno tlačítko ruční synchronizace přímo v sekci **Zákazníci**, zobrazení počtu synchronizovaných zákazníků v dialogu Firebase a automatické zobrazení záložky **Realizované**, pokud je **Nové** prázdné.

## v2.21 (18. 12. 2026)

- **Červená ikona `M` pro všechny webové stránky (favicon):** Přidána výrazná červená ikona s bílým písmenem **M** vložená přímo jako SVG data URI do všech HTML stránek (`minisklady_pc.html`, `index.html`, `download.html`, rezervační formuláře) i do `icon-minisklady.svg`, takže se ikona zobrazuje v záložce prohlížeče okamžitě i při samostatném lokálním spuštění bez dalších souborů.

## v2.20 (18. 12. 2026)

- **Oprava lokálního spouštěče `Spustit_Minisklady.bat` pro Windows:** Opravena chyba PowerShellu při detekci jediné instalace Google Chrome (`Start-Process -FilePath $chromePaths[0]` předával pouze písmeno `C` a ukončil lokální server s chybou „Systém nemůže nalézt uvedený soubor“). Spouštěč nyní bezpečně vyhledá `chrome.exe`, má ošetřené spuštění přes `try/catch` a lokální server `http://localhost:8765` běží spolehlivě v jakékoli konfiguraci Windows.

## v2.19 (18. 12. 2026)

- **Označení všech obsazených kójí jako Volná (Android i PC):** Všech 144 kójí ve výchozím katalogu je nyní nastaveno jako **Volná** (`obsazeno = false`) a při spuštění aplikace se jednorázově (bezpečně napříč zařízeními přes cloudový marker, bez rizika pozdějšího přepsání nově přiřazených nájemců) přepnou i všechny aktuálně obsazené kóje v Cloud Firestore a lokální mezipaměti na **Volná** (kóje ve stavu **Oprava** zůstávají beze změny).
- **Tlačítko pro hromadné uvolnění obsazených kójí:** V obou verzích (v záložce **Obsazeno** i v sekci **Nastavení / Firebase**) přibyla akce s potvrzením **Označit všechny obsazené kóje jako volné**.

## v2.18 (15. 12. 2026)

- **104 stávajících platících zákazníků v sekci Zákazníci / Realizované (Android i PC):** Z vložených podkladů byl vytvořen kompletní seznam všech 104 stávajících platících zákazníků (včetně cen, adres, telefonů, e-mailů, IČO/DIČ a čísel dokladů) pod stavem **Realizované** (`Dokončena`), bez pevně přiřazené kóje (`Čeká na kóji`), takže jsou připraveni k postupnému přiřazení ke konkrétním kójím v detailu kóje.
- **Automatické aditivní doplnění bez přepsání změn:** Oba klienti (Android i PC) používají shodné identifikátory (`cust_001`–`cust_104`), řazení v záložce **Realizované**, vyhledávání v Android aplikaci i jednoklikové doplnění z přehledu zákazníků a nastavení bez rizika duplicit nebo přepsání ručních úprav.

## v2.17 (15. 12. 2026)

- **Ověření shody Firebase User ID (`8ca5hFqacLbZpdqhD2ArV8klsBj2`) v Android i PC aplikaci:** Obě verze nyní zobrazují plné přihlášené Firebase User ID a okamžitě kontrolují shodu s cílovým synchronizačním účtem `8ca5hFqacLbZpdqhD2ArV8klsBj2` (`premysl.sliva@gmail.com`), aby bylo na první pohled vidět, že telefon i PC pracují nad totožnými kolekcemi ve Firestore.

## v2.16 (15. 12. 2026)

- **Přímé spouštění v Google Chrome jako PWA (ikona na plochu):** Přidán webový manifest (`manifest.webmanifest`), PNG/SVG ikony a lehký network-first Service Worker (`sw.js`, s vyloučením požadavků Firebase Auth/Firestore a ARES), takže při otevření přes HTTPS nabízí Chrome tlačítko **Nainstalovat aplikaci** přímo do samostatného okna.
- **Jednoklikový lokální spouštěč bez blokování (`Spustit_Minisklady.bat` / `.command`):** Nový spouštěč pro Windows (vestavěný PowerShell `.NET TcpListener` na `http://localhost:8765` bez potřeby Pythonu, Node.js či administrátorských práv) a macOS/Linux otevírá aplikaci přímo v Google Chrome s plně funkčním Google přihlášením. Spouštěč lze stáhnout i na 1 klik přímo uvnitř aplikace.
- **Odolné Google přihlášení a průvodce při otevření z disku (`file://`):** Tlačítko **PŘIHLÁSIT GOOGLE** zobrazuje okamžitý stav načítání, při otevření z disku otevře přehledného průvodce se stažením spouštěče či otevřením online HTTPS adresy, a při chybě nepovolené domény nabídne zkopírování domény a přímý odkaz do Firebase Console.

## v2.15 (15. 12. 2026)

- **Rozšíření areálu o 79 nových kójí (`066`–`144`, celkem 144 kójí):** Na základě pravé části schématu areálu (`X = 6000` až `11200`) bylo do Android i PC aplikace přidáno všech 79 nových kontejnerů plynule navazujících na stávajících 65 kójí (`001`–`065`), včetně pojmenování, popisů, barevného rozlišení (`Obsazeno`/`Volná`) a růžového příznaku `F` (`M24085`, `SKLAD L25102`).
- **Rozšíření mapy areálu (krok mřížky 200):** Výchozí šířka mapy areálu a automatického rozmístění byla rozšířena na `11 600` (`Y = 2 600`), takže celá levá i pravá část areálu se zobrazuje souvisle v jediné souřadnicové síti bez překryvů.
- **Bezpečné aditivní doplnění stávajících dat:** Nové kóje `066`–`144` se automaticky doplní v lokální mezipaměti PC i ve Firebase Firestore bez přepsání existujících nájemců, stavů, poznámek či fotografií u kójí `001`–`065`.

## v2.14 (13. 12. 2026)

- **Oprava vytvoření a usazení 65 kójí areálu (001–065) v PC i Android verzi:** Opravena chyba v PC verzi, která bránila zápisu všech 65 kójí do Firebase Firestore (`buildKojePayload`/`buildSkladPayload`), a sjednocena kontrola chybějících či neusazených kójí z katalogu `001`–`065` na obou platformách.
- **Automatické doplnění i 1-klik obnova:** Při spuštění aplikace i z lokální mezipaměti se automaticky doplní všechny chybějící kóje areálu včetně souřadnic `X, Y` a velikostí (měřítko 200) a při chybějících kójích se zobrazí přímý panel pro jejich okamžité vytvoření a usazení.
- **Vykreslení příznaku `F` na mapě areálu:** Kontejnery s příznakem `F` dle schématu mají v Android i PC mapě areálu zvýrazněný spodní růžový pruh `F`.

## v2.13 (13. 12. 2026)

- **Aktualizace firemních zákazníků z registru ARES (Android i PC):** U zákazníků označených jako firma s **IČO** lze jedním kliknutím načíst oficiální údaje z veřejného REST API registru ARES (MF ČR) s kontrolou formátu i kontrolního součtu IČO.
- **Vložení správných údajů a synchronizace:** Po načtení z ARES aplikace zobrazí ověřený náhled (obchodní jméno, IČO, DIČ, plátcovství DPH a sídlo) a umožní data vložit do zákazníka i rovnou uložit do Firebase Firestore (včetně tlačítka **ARES** na kartách a v tabulce PC verze i podpory `IČO`/`DIČ` v PDF exportu a při načítání webových objednávek).

## v2.12 (13. 12. 2026)

- **65 samostatných kójí areálu (systémová čísla `001`–`065`):** Vytvořeno všech 65 kontejnerů přesně podle mapy areálu včetně pojmenování, popisů a souřadnic/velikostí v měřítku 200 a automatického nahrání do Firebase Firestore.
- **Zrušení sekce SKLADY z hlavního menu (Android i PC):** Areál je sjednocen pod jeden hlavní sklad bez zbytečného členění.
- **Záložka `MAPA` v hlavním vodorovném menu (Android i PC):** Interaktivní mapa areálu je dostupná přímo jako samostatná záložka **MAPA** v hlavním vodorovném menu.

## v2.11 (13. 12. 2026)

- **Načtení zákazníka přímo z objednávky webu (miniSKLADY.cz) na Androidu i PC:** Nový přímý parser webových objednávek s vložením ze schránky a živým náhledem všech rozpoznaných polí (bez nutnosti AI API klíče).
- **Kompletní struktura Zákazníka:** Přidána pole **Adresa**, **Délka nájmu**, **Cena**, **Datum zahájení** a **Ukončení pronájmu** vedle stávajících polí (**Kóje**, **Zákazník**, **Telefon**, **E-mail**, **Poznámka**) v detailu, kartách, tabulce, exportu PDF i v živé synchronizaci Firebase Firestore.

## v2.10 (13. 12. 2026)

- **Mapa areálu s osou X a Y (měřítko 200) na Androidu i PC:** Nová souřadnicová mapa areálu s mřížkou po 200 jednotkách (hlavní osy po 1000), barevným rozlišením stavu kójí a přiblížením.
- **Souřadnice a velikost kontejnerů (X × Y):** Každá kóje má vlastní pozici `X, Y` a rozměry `Velikost X` a `Velikost Y` (včetně předvoleb `S 200×200`, `M 400×200`, `L 600×200`, `XL 200×600` a otočení `X↔Y`) synchronizované živě přes Firebase Firestore.
- **Interaktivní rozmístění:** Přetahování kontejnerů myší s přichytáváním na krok 200 v PC verzi, klepnutí do mřížky pro umístění na Androidu i automatické rozmístění neumístěných kójí.

## v2.9 (13. 12. 2026)

- **Ověření aktuálního nájemce v detailu kóje (Android i PC):** Automatická kontrola, že aktuální nájemce je skutečně poslední a aktivní záznam v tabulce Nájemci (bez data Vráceno), včetně zvýraznění aktivního řádku a tlačítka **Seřadit a ověřit**.
- **Výběr nájemců ze seznamu Zákazníci:** Při přidávání nebo úpravě nájemce v detailu kóje lze nájemce načíst přímo ze seznamu **Zákazníci** s automatickým předvyplněním jména, kontaktu i dat.
- **4 fotografie v detailu kóje + editor (ořez, zvětšení, otočení):** Rozšíření detailu kóje na 4 synchronizované fotografie a přidání vestavěného editoru fotek s ořezem (4:3, 1:1, 16:9, 3:4), přiblížením, posunem a otočením o ±90° na Androidu i PC.

## v2.8 (13. 12. 2026)

- **Upravený detail kóje (Android i PC):** Z detailu kóje byla odebrána pole **Kód kóje / PIN zámku** a **Sklad**.
- **Tabulka Nájemci v detailu kóje:** Přidán přehled a historie nájemců se sloupci **Název**, **Předáno**, **Vráceno** a **Kontejner** včetně přidávání, úprav a mazání záznamů a plné živé synchronizace přes Firebase Firestore.

## v2.7 (13. 12. 2026)

- **Přednastavené Google přihlášení pro PC verzi (`premysl.sliva@gmail.com`):** Přihlášení v PC aplikaci automaticky předvyplňuje účet `premysl.sliva@gmail.com` (`login_hint`), ukládá trvalou relaci v prohlížeči a při zablokování vyskakovacího okna přejde na přihlášení přes přesměrování.
- **Rychlé přihlášení na 1 kliknutí:** Přidáno tlačítko přihlášení přímo do horní lišty i stavového banneru, upozornění při přihlášení jiným Google účtem a srozumitelná diagnostika nepovolené domény ve Firebase.

## v2.6 (13. 12. 2026)

- **Bezpečnostní a vstupní ochrana (PC i Android):** Escapování a sanitizace vykreslovaných dat, obrázků i JSON importů v PC aplikaci, bezpečné zacházení s identifikátory dokumentů a kontrola platnosti Gemini API klíče před voláním AI na Androidu.
- **Plně funkční správa skladů na obou platformách:** V PC aplikaci obnovena záložka **SKLADY** a na Androidu v hlavním menu nahrazena nefunkční položka Dokumenty odkazem na obrazovku **SKLADY**.
- **Oprava PDF smluv a plánků na Androidu:** Doplněna reálná tvorba vícestránkového PDF dokumentu (`PdfDocument`) včetně podpisu, PINu a SMS kódu a bezpečné sdílení přes `FileProvider`.
- **Sjednocená synchronizace a stavy rezervací:** Oprava zápisu typu kóje u nových rezervací, čitelné formátování dat, odstranění nadbytečných automatických zápisů při pouhém otevření detailu a přesná cílená synchronizace změn mezi PC a Androidem.
- **Dynamická identita uživatele a oprava testů:** Záhlaví PC aplikace zobrazuje aktuálně přihlášený Google účet místo pevně zadaného jména; opraveny a ověřeny unit/Robolectric testy.

## v2.5 (13. 12. 2026)

- **Živá synchronizace přes Firebase Cloud Firestore:** Nahrazení dočasného REST synchronizačního API přímým napojením Android aplikace i PC webové verze na databázi Cloud Firestore v projektu `gen-lang-client-0922742151`.
- **Google přihlášení na obou platformách:** Zabezpečení přístupu k datům pomocí přihlášení Google účtem (Jetpack Credential Manager na Androidu, Firebase Auth na PC) a nasazení přísných bezpečnostních pravidel Firestore (každý uživatel má přístup pouze ke svým datům).
- **Okamžité obousměrné aktualizace:** Změny skladů, kójí, rezervací a událostí se promítají v reálném čase mezi mobilem a PC.
- **Automatická migrace stávajících dat:** Při prvním přihlášení do prázdného cloudu Android aplikace jednorázově nahraje lokálně uložená data do Firestore.
- **GitHub distribuce a GitHub Pages:** Založen adresář `aktualni-verze/` a automatizované workflow pro build Android APK a HTTPS provoz PC webové aplikace.

## v2.4 (předchozí verze)

- Základní správa skladů, kójí, rezervací a historie událostí na Androidu i v samostatném PC HTML rozhraní.
- Synchronizace přes dočasné cloudové REST rozhraní a export/import JSON záloh.
