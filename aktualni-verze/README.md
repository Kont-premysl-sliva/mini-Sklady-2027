# Minisklady – Aktuální verze

Tento adresář slouží jako centrální místo pro **aktuální vydané verze** aplikace **Minisklady** (PC webová aplikace i Android APK) spolu s přehledem změn.

## Obsah adresáře

- **`minisklady_pc.html`** – aktuální PC webová aplikace (v2.36) připravená jako Chrome PWA napojená na živý Cloud Firestore s automatickým načítáním nejnovější verze z GitHubu při spuštění
- **`Spustit_Minisklady.bat` / `Spustit_Minisklady.command`** – jednoklikové lokální spouštěče pro Windows (bez Pythonu a admin práv) a macOS/Linux pro spuštění v Google Chrome na `http://localhost:8765` bez blokování Google přihlášení (při spuštění vždy stáhnou nejnovější verzi z GitHubu)
- **`Minisklady-aktualni.apk`** – aktuální podepsaný instalační balíček pro Android (vytváří se automaticky při každém pushi do větve `main` se stejným SHA-1 otiskem, jaký je registrován ve Firebase)
- **`CHANGELOG.md`** – přehled novinek a změn v jednotlivých verzích
- **`version.json`** – strojová metadata aktuální verze (číslo verze, datum vydání, kontrolní součet APK)
- **`download.html`** – přehledová stránka pro stažení APK, spouštěčů a spuštění PC PWA verze (publikovaná v kořeni i v `/aktualni-verze/download.html` na GitHub Pages)

---

## Jednorázové nastavení po nahrání na GitHub

Aby automatický build Android APK, aktualizace této složky a HTTPS provoz PC verze fungovaly zcela automaticky, proveďte prosím tyto kroky:

1. **Povolte zápis pro GitHub Actions**
   - Otevřete **Settings → Actions → General**.
   - V sekci **Workflow permissions** zvolte **Read and write permissions** a uložte.
2. **Přidejte tajné proměnné pro podepsané Android APK (nutné pro automatický build APK na GitHubu)**
   - Otevřete **Settings → Secrets and variables → Actions → New repository secret** a přidejte:
     - `DEBUG_KEYSTORE_BASE64` – obsah souboru `debug.keystore.base64` (zaručí shodný SHA-1 otisk pro Google Sign-In a aktualizaci přes stávající aplikaci).
     - `GOOGLE_SERVICES_JSON_BASE64` (nebo `GOOGLE_SERVICES_JSON`) – obsah souboru `app/google-services.json`.
3. **Povolte doménu GitHub Pages ve Firebase Console (nutné pro Google přihlášení v PC verzi)**
   - Otevřete [Firebase Console](https://console.firebase.google.com/) → projekt **`gen-lang-client-0922742151`**.
   - Přejděte do **Authentication → Settings → Authorized domains** a ověřte přítomnost `kont-premysl-sliva.github.io`.
4. *(Volitelné)* **Přidejte klíč pro Gemini AI**
   - Název secretu: `GEMINI_API_KEY`. *(Bez tohoto secretu se APK sestaví bez chyby, pouze bez funkcí Gemini AI.)*

---

## Jak vydat novou verzi

1. V projektu navyšte synchronně verzi v `app/build.gradle.kts` (`versionCode` +1, `versionName`) a v `minisklady_pc.html` (`APP_VERSION`) a zapište změny do `aktualni-verze/CHANGELOG.md`.
2. Odešlete (synchronizujte) změny do větve `main` repozitáře `Kont-premysl-sliva/mini-Sklady-2027`.
3. GitHub Actions workflow se spustí **automaticky** (lze jej kdykoli spustit i ručně v **Actions → Vydání aktuální verze (APK + PC + Pages) → Run workflow** nebo tagem `v*`) a provede:
   - ověření shody čísla verze mezi Android a PC aplikací,
   - sestavení podepsaného Android APK (`Minisklady-aktualni.apk`) kompatibilního s Firebase Google Sign-In,
   - aktualizaci tohoto adresáře (`aktualni-verze/`),
   - vytvoření nebo aktualizaci GitHub Release s archivním balíčkem,
   - nasazení živé PC aplikace i souborů `version.json` a `download.html` na **GitHub Pages** (`https://kont-premysl-sliva.github.io/mini-Sklady-2027/`).

## Denní používání

- **PC aplikace (HTTPS):** Otevřete adresu GitHub Pages v prohlížeči a v záložce **DATABÁZE** se přihlaste stejným Google účtem jako v telefonu.
- **Android aplikace:** Stáhněte `Minisklady-aktualni.apk` z této složky (nebo z `.../download.html` či ze sekce **Releases**) a nainstalujte aktualizaci přímo přes stávající aplikaci.
