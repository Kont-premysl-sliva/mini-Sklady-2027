# Přehled změn – Minisklady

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
