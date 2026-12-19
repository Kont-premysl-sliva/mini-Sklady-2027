# Minisklady – Aktuální verze

Tento adresář slouží jako centrální místo pro **aktuální vydané verze** aplikace **Minisklady** (PC webová aplikace i Android APK) spolu s přehledem změn.

## Obsah adresáře

- **`minisklady_pc.html`** – aktuální PC webová aplikace (v2.28) připravená jako Chrome PWA napojená na živý Cloud Firestore s automatickým načítáním nejnovější verze z GitHubu při spuštění
- **`Spustit_Minisklady.bat` / `Spustit_Minisklady.command`** – jednoklikové lokální spouštěče pro Windows (bez Pythonu a admin práv) a macOS/Linux pro spuštění v Google Chrome na `http://localhost:8765` bez blokování Google přihlášení
- **`Minisklady-aktualni.apk`** – aktuální podepsaný instalační balíček pro Android (vytváří se automaticky při spuštění GitHub Actions workflow se stejným SHA-1 otiskem, jaký je registrován ve Firebase)
- **`CHANGELOG.md`** – přehled novinek a změn v jednotlivých verzích
- **`version.json`** – strojová metadata aktuální verze (číslo verze, datum vydání, kontrolní součet APK)
- **`download.html`** – přehledová stránka pro stažení APK, spouštěčů a spuštění PC PWA verze (publikovaná i na GitHub Pages na adrese `.../download.html`)

---

## Jednorázové nastavení po nahrání na GitHub

Aby automatický build Android APK, aktualizace této složky a HTTPS provoz PC verze fungovaly na jedno kliknutí, proveďte prosím tyto 4 rychlé kroky:

1. **Zapněte GitHub Pages přes GitHub Actions**
   - V repozitáři otevřete **Settings → Pages**.
   - V poli **Build and deployment → Source** vyberte **GitHub Actions**.
2. **Povolte zápis pro GitHub Actions**
   - Otevřete **Settings → Actions → General**.
   - V sekci **Workflow permissions** zvolte **Read and write permissions** a uložte.
3. **Povolte doménu GitHub Pages ve Firebase Console (nutné pro Google přihlášení v PC verzi)**
   - Otevřete [Firebase Console](https://console.firebase.google.com/) → projekt **`gen-lang-client-0922742151`**.
   - Přejděte do **Authentication → Settings → Authorized domains**.
   - Klikněte na **Add domain** a přidejte `<vase-github-jmeno>.github.io`.
4. *(Volitelné)* **Přidejte klíč pro Gemini AI**
   - Otevřete **Settings → Secrets and variables → Actions → New repository secret**.
   - Název: `GEMINI_API_KEY`, hodnota: váš Gemini API klíč. *(Bez tohoto secretu se APK sestaví bez chyby, pouze bez funkcí Gemini AI.)*

---

## Jak vydat novou verzi

1. V projektu navyšte synchronně verzi v `app/build.gradle.kts` (`versionCode` +1, `versionName`) a v `minisklady_pc.html` (`APP_VERSION`) a zapište změny do `aktualni-verze/CHANGELOG.md`.
2. Pushněte změny do GitHub repozitáře.
3. Spusťte vydání jedním ze dvou způsobů:
   - **Ručně na 1 kliknutí:** na GitHubu otevřete záložku **Actions → Vydání aktuální verze (APK + PC + Pages) → Run workflow**.
   - **Automaticky tagem:** vytvořte a pushněte Git tag začínající na `v` (např. `git tag v2.5 && git push origin v2.5`).
4. Workflow automaticky:
   - ověří shodu čísla verze mezi Android a PC aplikací,
   - sestaví podepsané Android APK (`Minisklady-aktualni.apk`) kompatibilní s Firebase Google Sign-In,
   - zaktualizuje tento adresář (`aktualni-verze/`),
   - vytvoří GitHub Release s archivním balíčkem,
   - nasadí živou PC aplikaci na **GitHub Pages** (`https://<vase-github-jmeno>.github.io/<nazev-repozitare>/`).

## Denní používání

- **PC aplikace (HTTPS):** Otevřete adresu GitHub Pages v prohlížeči a v záložce **DATABÁZE** se přihlaste stejným Google účtem jako v telefonu.
- **Android aplikace:** Stáhněte `Minisklady-aktualni.apk` z této složky (nebo z `.../download.html` či ze sekce **Releases**) a nainstalujte aktualizaci přímo přes stávající aplikaci.
