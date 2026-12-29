package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AgendaSyncStatus
import com.example.data.ApkInstallResult
import com.example.data.AresClient
import com.example.data.AresSubject
import com.example.data.AuthManager
import com.example.data.DOC_ID_PODPISY_PRONAJIMATELE
import com.example.data.DOC_ID_VZOR_SMLOUVY
import com.example.data.DOC_ID_VZOR_VOP
import com.example.data.DokumentSablona
import com.example.data.EditableContractTemplate
import com.example.data.EditableVopTemplate
import com.example.data.FirebaseManager
import com.example.data.GitHubVersionChecker
import com.example.data.GitHubVersionInfo
import com.example.data.Koje
import com.example.data.MiniskladyRepository
import com.example.data.OdeslaniZaznam
import com.example.data.PodpisPronajimateleProfil
import com.example.data.PodpisovaZadost
import com.example.data.PodpisyPronajimateleCatalog
import com.example.data.Rezervace
import com.example.data.STAV_ZAKAZKY_AKTUALNI
import com.example.data.Sklad
import com.example.data.Udalost
import com.example.data.UlozenaSmlouva
import com.example.data.Zakazka
import com.example.utils.PdfGenerator
import com.example.utils.RentalContractData
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

import android.net.ConnectivityManager
import com.example.data.UpdateNetworkType

data class GitHubUpdateUiState(
    val latestInfo: GitHubVersionInfo? = null,
    val isUpdateAvailable: Boolean = false,
    val isChecking: Boolean = false,
    val isDismissed: Boolean = false,
    val errorMessage: String? = null,
    val isDownloadingApk: Boolean = false,
    val downloadProgress: Int = 0,
    val downloadedApkPath: String? = null,
    val needsInstallPermission: Boolean = false,
    val statusMessage: String? = null,
    val networkType: UpdateNetworkType = UpdateNetworkType.OFFLINE,
    val isAutoDownloaded: Boolean = false
) {
    val isWifiConnected: Boolean get() = networkType == UpdateNetworkType.WIFI
}

class AppViewModel(
    application: Application,
    val userId: String = ""
) : AndroidViewModel(application) {
    private val repository = MiniskladyRepository(
        context = application.applicationContext,
        db = FirebaseManager.getFirestore(application.applicationContext)
    )

    val currentUser = AuthManager.currentUser
    val isFirebaseConnected: StateFlow<Boolean> = FirebaseManager.isFirestoreConnected
    val firestoreError: StateFlow<String?> = FirebaseManager.firestoreError
    val agendaSyncStatuses: StateFlow<Map<String, AgendaSyncStatus>> = FirebaseManager.agendaSyncStatuses

    val firebaseProjectId: String = FirebaseManager.getProjectId(application.applicationContext)
    val firestoreDatabaseId: String = FirebaseManager.getDatabaseId(application.applicationContext)

    private val refreshTrigger = MutableStateFlow(0)

    private val _isSyncRefreshing = MutableStateFlow(false)
    val isSyncRefreshing: StateFlow<Boolean> = _isSyncRefreshing

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> Flow<List<T>>.toSafeListState(
        agendaKey: String,
        initialCached: List<T> = emptyList()
    ): StateFlow<List<T>> {
        var lastGood = initialCached
        return refreshTrigger
            .flatMapLatest { this }
            .map { fresh ->
                lastGood = fresh
                fresh
            }
            .retryWhen { error, attempt ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) return@retryWhen false
                val rootError = firestoreError ?: error
                FirebaseManager.updateAgendaStatus(
                    key = agendaKey,
                    ok = false,
                    errorMsg = rootError.localizedMessage ?: "Chyba synchronizace s Firestore"
                )
                if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return@retryWhen false
                }
                if (attempt < 5L) {
                    delay(2000L * (attempt + 1L))
                    true
                } else {
                    false
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                FirebaseManager.updateAgendaStatus(
                    key = agendaKey,
                    ok = false,
                    errorMsg = rootError.localizedMessage ?: "Chyba synchronizace s Firestore"
                )
                emit(lastGood)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = initialCached
            )
    }

    val vsechnyKoje: StateFlow<List<Koje>> =
        repository.vsechnyKoje.toSafeListState("koje", repository.loadCachedKoje())
    val vsechnyUdalosti: StateFlow<List<Udalost>> =
        repository.vsechnyUdalosti.toSafeListState("udalosti")
    val vsechnyRezervace: StateFlow<List<Rezervace>> =
        repository.vsechnyRezervace.toSafeListState("rezervace", repository.loadCachedRezervace())
    val vsechnySklady: StateFlow<List<Sklad>> =
        repository.vsechnySklady.toSafeListState("sklady", repository.loadCachedSklady())
    val vsechnyDokumenty: StateFlow<List<DokumentSablona>> =
        repository.vsechnyDokumenty.toSafeListState("dokumenty")
    val ulozeneSmlouvy: StateFlow<List<UlozenaSmlouva>> =
        repository.vsechnyUlozeneSmlouvy.toSafeListState("smlouvy")
    val vsechnyZakazky: StateFlow<List<Zakazka>> =
        repository.vsechnyZakazky.toSafeListState("zakazky", repository.loadCachedZakazky())
    val podpisoveZadosti: StateFlow<List<PodpisovaZadost>> =
        repository.vsechnyPodpisoveZadosti.toSafeListState("podpisove_zadosti")

    val contractTemplate: StateFlow<EditableContractTemplate> = vsechnyDokumenty
        .map { docs ->
            val doc = docs.firstOrNull { it.id == DOC_ID_VZOR_SMLOUVY || it.typ == DOC_ID_VZOR_SMLOUVY }
            EditableContractTemplate.fromJson(doc?.obsahJson)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EditableContractTemplate.default())

    val vopTemplate: StateFlow<EditableVopTemplate> = vsechnyDokumenty
        .map { docs ->
            val doc = docs.firstOrNull { it.id == DOC_ID_VZOR_VOP || it.typ == DOC_ID_VZOR_VOP }
            EditableVopTemplate.fromJson(doc?.obsahJson)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, EditableVopTemplate.default())

    val podpisyPronajimatele: StateFlow<PodpisyPronajimateleCatalog> = vsechnyDokumenty
        .map { docs ->
            val doc = docs.firstOrNull { it.id == DOC_ID_PODPISY_PRONAJIMATELE || it.typ == DOC_ID_PODPISY_PRONAJIMATELE }
            PodpisyPronajimateleCatalog.fromJson(doc?.obsahJson)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PodpisyPronajimateleCatalog.default())

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _githubUpdateState = MutableStateFlow(GitHubUpdateUiState())
    val githubUpdateState: StateFlow<GitHubUpdateUiState> = _githubUpdateState

    private val processingSignedTokens = mutableSetOf<String>()
    private var lastGitHubCheckAtMs: Long = 0L
    private var wifiNetworkCallback: ConnectivityManager.NetworkCallback? = null
    private var lastWifiAutoDownloadKey: String? = null

    val aktualniUzivatel: String
        get() = currentUser.value?.displayName?.takeIf { it.isNotBlank() }
            ?: currentUser.value?.email?.takeIf { it.isNotBlank() }
            ?: "Správce"

    init {
        FirebaseManager.resetAgendaStatuses()
        val appCtx = application.applicationContext
        _githubUpdateState.value = _githubUpdateState.value.copy(
            networkType = GitHubVersionChecker.getNetworkType(appCtx)
        )
        wifiNetworkCallback = GitHubVersionChecker.registerWifiAvailableCallback(appCtx) {
            viewModelScope.launch {
                val prevType = _githubUpdateState.value.networkType
                val currentType = GitHubVersionChecker.getNetworkType(appCtx)
                _githubUpdateState.value = _githubUpdateState.value.copy(networkType = currentType)
                if (currentType == UpdateNetworkType.WIFI && prevType != UpdateNetworkType.WIFI) {
                    lastGitHubCheckAtMs = 0L
                    checkGitHubLatestVersion(manual = false)
                }
            }
        }
        checkGitHubLatestVersion(manual = false)
        if (userId.isNotBlank()) {
            // Android is the companion app; PC is master. Pull fresh state for all 7 agendas and run idempotent one-time v2.47 pairing/strip migration.
            viewModelScope.launch {
                val res = repository.syncZakazkyAndStripKojeV247(
                    onlyIfNotMigrated = true,
                    uzivatel = aktualniUzivatel
                )
                if (res.getOrDefault(0) > 0) {
                    repository.forceRefreshAllAgendas()
                }
            }
            // Real-time auto-sync of remotely signed customer contracts into smlouvy & zakazky
            viewModelScope.launch {
                podpisoveZadosti.collect { requests ->
                    requests.filter { it.stav == "podepsano" && !it.podpisNajemceBase64.isNullOrBlank() }
                        .forEach { req ->
                            if (processingSignedTokens.add(req.id)) {
                                syncSignedRequestIntoApp(req)
                            }
                        }
                }
            }
            forceRefreshAllAgendas(silent = true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        GitHubVersionChecker.unregisterNetworkCallback(
            getApplication<Application>().applicationContext,
            wifiNetworkCallback
        )
        wifiNetworkCallback = null
    }

    private suspend fun syncSignedRequestIntoApp(req: PodpisovaZadost) {
        try {
            val signedAt = req.podepsanoKdy?.takeIf { it.isNotBlank() } ?: Zakazka.nowShortDateTimeString()
            val matchedSml = req.smlouvaId?.let { sid -> ulozeneSmlouvy.value.firstOrNull { it.id == sid } }
                ?: ulozeneSmlouvy.value.firstOrNull { it.podpisToken == req.id }
                ?: ulozeneSmlouvy.value.firstOrNull { it.cisloSmlouvy.equals(req.cisloSmlouvy, ignoreCase = true) }

            if (matchedSml != null) {
                val updatedSml = matchedSml.copy(
                    podepsano = true,
                    podpisBase64 = req.podpisNajemceBase64,
                    podpisPronajimateleBase64 = req.podpisPronajimateleBase64 ?: matchedSml.podpisPronajimateleBase64,
                    podepsalZaPronajimatele = req.podepsalZaPronajimatele ?: matchedSml.podepsalZaPronajimatele,
                    souhlasVop = req.souhlasVop,
                    podpisToken = req.id,
                    podpisStav = "podepsano",
                    stav = "Podepsána",
                    podepsanoKdy = signedAt
                )
                repository.saveUlozenaSmlouva(updatedSml, "Online podpis (${req.najemceJmeno})")
            }

            val matchedZak = req.zakazkaId?.let { zid -> vsechnyZakazky.value.firstOrNull { it.id == zid } }
                ?: matchedSml?.zakazkaId?.let { zid -> vsechnyZakazky.value.firstOrNull { it.id == zid } }
            if (matchedZak != null) {
                val updatedZak = matchedZak.copy(
                    smlouvaPodepsana = true,
                    smlouvaPodepsanaKdy = signedAt,
                    smlouvaOdeslana = true
                )
                repository.saveZakazka(updatedZak, "Online podpis (${req.najemceJmeno})")
            }

            repository.markPodpisovaZadostZpracovana(req.id)
        } catch (_: Exception) {
            processingSignedTokens.remove(req.id)
        }
    }

    fun forceRefreshAllAgendas(
        silent: Boolean = false,
        onResult: (Boolean, Map<String, Int>, String?) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            if (!silent) _isSyncRefreshing.value = true
            try {
                refreshTrigger.value = refreshTrigger.value + 1
                val res = repository.forceRefreshAllAgendas()
                if (res.isSuccess) {
                    onResult(true, res.getOrDefault(emptyMap()), null)
                } else {
                    onResult(false, emptyMap(), res.exceptionOrNull()?.localizedMessage)
                }
            } finally {
                if (!silent) _isSyncRefreshing.value = false
            }
        }
    }

    fun checkGitHubLatestVersion(manual: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!manual && (now - lastGitHubCheckAtMs) < 30_000L) return
        lastGitHubCheckAtMs = now
        val appContext = getApplication<Application>().applicationContext
        val netType = GitHubVersionChecker.getNetworkType(appContext)
        _githubUpdateState.value = _githubUpdateState.value.copy(networkType = netType)

        if (netType == UpdateNetworkType.OFFLINE) {
            _githubUpdateState.value = _githubUpdateState.value.copy(
                isChecking = false,
                errorMessage = if (manual) "Zařízení je offline. Připojte se k Wi-Fi pro kontrolu aktualizací." else null,
                statusMessage = if (manual) null else _githubUpdateState.value.statusMessage
            )
            return
        }

        viewModelScope.launch {
            _githubUpdateState.value = _githubUpdateState.value.copy(
                isChecking = true,
                errorMessage = null,
                networkType = netType,
                statusMessage = if (manual) "Kontroluji GitHub Releases a GitHub Pages..." else _githubUpdateState.value.statusMessage,
                isDismissed = if (manual) false else _githubUpdateState.value.isDismissed
            )
            val result = GitHubVersionChecker.fetchLatestVersion()
            if (result.isSuccess) {
                val info = result.getOrNull()!!
                val newer = GitHubVersionChecker.isNewerVersion(
                    remoteCode = info.versionCode,
                    remoteVersionName = info.versionName,
                    localCode = BuildConfig.VERSION_CODE,
                    localVersionName = BuildConfig.VERSION_NAME
                )
                val cachedApk = if (newer && info.apkReady) {
                    GitHubVersionChecker.getCachedApkIfValid(
                        context = appContext,
                        expectedVersionCode = info.versionCode,
                        expectedSha256 = info.apkSha256
                    )
                } else null
                val hasInstallPerm = GitHubVersionChecker.canInstallPackages(appContext)

                val statusMsg = when {
                    newer && cachedApk != null && hasInstallPerm ->
                        "Nová verze ${info.version} je stažena a připravena k instalaci."
                    newer && cachedApk != null && !hasInstallPerm ->
                        "Nová verze ${info.version} je stažena. Povolte instalaci z této aplikace."
                    newer && info.apkReady && netType == UpdateNetworkType.WIFI ->
                        "Nová verze ${info.version} nalezena – automaticky načítám přes Wi-Fi..."
                    newer && info.apkReady ->
                        "Nová verze ${info.version} je připravena (${info.sourceLabel}). Připojte se k Wi-Fi pro automatické stažení."
                    newer && !info.apkReady -> info.diagnosticSummary.ifBlank {
                        "V repozitáři je ${info.version}, ale APK na GitHub Releases ještě není sestaveno."
                    }
                    manual -> "Máte aktuální verzi v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})."
                    else -> null
                }
                _githubUpdateState.value = _githubUpdateState.value.copy(
                    latestInfo = info,
                    isUpdateAvailable = newer,
                    isChecking = false,
                    isDismissed = if (manual) false else _githubUpdateState.value.isDismissed,
                    downloadedApkPath = cachedApk?.absolutePath,
                    downloadProgress = if (cachedApk != null) 100 else 0,
                    isAutoDownloaded = cachedApk != null,
                    needsInstallPermission = cachedApk != null && !hasInstallPerm,
                    errorMessage = if (newer && !info.apkReady && manual) info.diagnosticSummary.takeIf { it.isNotBlank() } else null,
                    statusMessage = statusMsg
                )

                // Automatic background download over Wi-Fi when a newer APK is ready
                if (newer && info.apkReady && cachedApk == null && netType == UpdateNetworkType.WIFI) {
                    val downloadKey = "${info.versionCode}_${info.versionName}"
                    if (manual || lastWifiAutoDownloadKey != downloadKey) {
                        lastWifiAutoDownloadKey = downloadKey
                        downloadAndInstallGitHubUpdate(context = appContext, autoTriggered = true)
                    }
                }
            } else {
                _githubUpdateState.value = _githubUpdateState.value.copy(
                    isChecking = false,
                    errorMessage = if (manual) {
                        result.exceptionOrNull()?.localizedMessage ?: "Nepodařilo se zkontrolovat verzi na GitHubu"
                    } else null,
                    statusMessage = if (manual) null else _githubUpdateState.value.statusMessage
                )
            }
        }
    }

    fun downloadAndInstallGitHubUpdate(
        context: android.content.Context,
        autoTriggered: Boolean = false
    ) {
        val info = _githubUpdateState.value.latestInfo ?: return
        val apkUrl = info.apkDownloadUrl?.takeIf { it.isNotBlank() }
        if (apkUrl == null) {
            _githubUpdateState.value = _githubUpdateState.value.copy(
                errorMessage = "APK balíček pro ${info.version} ještě není připravený na GitHub Releases."
            )
            return
        }
        if (_githubUpdateState.value.isDownloadingApk) return

        val appContext = context.applicationContext
        viewModelScope.launch {
            _githubUpdateState.value = _githubUpdateState.value.copy(
                isDownloadingApk = true,
                downloadProgress = 0,
                errorMessage = null,
                needsInstallPermission = false,
                statusMessage = if (autoTriggered) {
                    "Automaticky stahuji aktualizaci ${info.version} přes Wi-Fi..."
                } else {
                    "Stahuji aktualizaci ${info.version} z GitHubu..."
                }
            )
            val res = GitHubVersionChecker.downloadApkToCache(
                context = appContext,
                apkUrl = apkUrl,
                expectedVersionCode = info.versionCode,
                expectedSha256 = info.apkSha256,
                fallbackUrls = info.fallbackApkDownloadUrls,
                onProgress = { pct ->
                    _githubUpdateState.value = _githubUpdateState.value.copy(downloadProgress = pct)
                }
            )
            if (res.isSuccess) {
                val apkFile = res.getOrNull()!!
                if (autoTriggered) {
                    val canInstall = GitHubVersionChecker.canInstallPackages(appContext)
                    val prefs = appContext.getSharedPreferences("minisklady_updater_prefs", android.content.Context.MODE_PRIVATE)
                    val promptedVersionCode = prefs.getInt("auto_prompted_version_code", -1)
                    if (canInstall && info.versionCode > 0 && promptedVersionCode != info.versionCode) {
                        prefs.edit().putInt("auto_prompted_version_code", info.versionCode).apply()
                        val installResult = GitHubVersionChecker.installDownloadedApk(context, apkFile)
                        _githubUpdateState.value = _githubUpdateState.value.copy(
                            isDownloadingApk = false,
                            downloadProgress = 100,
                            downloadedApkPath = apkFile.absolutePath,
                            isAutoDownloaded = true,
                            needsInstallPermission = false,
                            statusMessage = if (installResult == ApkInstallResult.LAUNCHED) {
                                "Nová verze ${info.version} byla automaticky stažena přes Wi-Fi. Potvrďte instalaci."
                            } else {
                                "Nová verze ${info.version} je stažena přes Wi-Fi a připravena k instalaci."
                            }
                        )
                    } else {
                        _githubUpdateState.value = _githubUpdateState.value.copy(
                            isDownloadingApk = false,
                            downloadProgress = 100,
                            downloadedApkPath = apkFile.absolutePath,
                            isAutoDownloaded = true,
                            needsInstallPermission = !canInstall,
                            statusMessage = if (!canInstall) {
                                "Nová verze ${info.version} byla stažena přes Wi-Fi. Povolte instalaci z této aplikace a klepněte na Dokončit instalaci."
                            } else {
                                "Nová verze ${info.version} byla automaticky stažena přes Wi-Fi a je připravena k instalaci."
                            }
                        )
                    }
                    return@launch
                }

                val installResult = GitHubVersionChecker.installDownloadedApk(context, apkFile)
                when (installResult) {
                    ApkInstallResult.LAUNCHED -> {
                        _githubUpdateState.value = _githubUpdateState.value.copy(
                            isDownloadingApk = false,
                            downloadProgress = 100,
                            downloadedApkPath = apkFile.absolutePath,
                            isAutoDownloaded = true,
                            needsInstallPermission = false,
                            statusMessage = "Instalační okno Androidu bylo otevřeno."
                        )
                    }
                    ApkInstallResult.NEEDS_PERMISSION -> {
                        _githubUpdateState.value = _githubUpdateState.value.copy(
                            isDownloadingApk = false,
                            downloadProgress = 100,
                            downloadedApkPath = apkFile.absolutePath,
                            isAutoDownloaded = true,
                            needsInstallPermission = true,
                            statusMessage = "Povolte instalaci aktualizací z této aplikace v Nastavení Androidu a poté klepněte na Dokončit instalaci."
                        )
                        GitHubVersionChecker.openInstallUnknownAppsSettings(context)
                    }
                    ApkInstallResult.FAILED -> {
                        _githubUpdateState.value = _githubUpdateState.value.copy(
                            isDownloadingApk = false,
                            downloadedApkPath = apkFile.absolutePath,
                            errorMessage = "Nepodařilo se spustit instalátor APK. Zkuste otevřít GitHub Releases v prohlížeči."
                        )
                    }
                }
            } else {
                _githubUpdateState.value = _githubUpdateState.value.copy(
                    isDownloadingApk = false,
                    errorMessage = if (autoTriggered) null else (res.exceptionOrNull()?.localizedMessage ?: "Stažení APK selhalo."),
                    statusMessage = if (autoTriggered) {
                        "Nová verze ${info.version} je k dispozici – klepněte na Aktualizovat."
                    } else null
                )
            }
        }
    }

    fun retryPendingApkInstall(context: android.content.Context) {
        val path = _githubUpdateState.value.downloadedApkPath ?: return
        val file = File(path)
        if (!file.exists()) {
            downloadAndInstallGitHubUpdate(context, autoTriggered = false)
            return
        }
        when (GitHubVersionChecker.installDownloadedApk(context, file)) {
            ApkInstallResult.LAUNCHED -> {
                _githubUpdateState.value = _githubUpdateState.value.copy(
                    needsInstallPermission = false,
                    errorMessage = null,
                    statusMessage = "Instalační okno Androidu bylo otevřeno."
                )
            }
            ApkInstallResult.NEEDS_PERMISSION -> {
                _githubUpdateState.value = _githubUpdateState.value.copy(
                    needsInstallPermission = true,
                    statusMessage = "Oprávnění k instalaci aplikací stále není povoleno."
                )
                GitHubVersionChecker.openInstallUnknownAppsSettings(context)
            }
            ApkInstallResult.FAILED -> {
                _githubUpdateState.value = _githubUpdateState.value.copy(
                    errorMessage = "Instalaci APK se nepodařilo spustit."
                )
            }
        }
    }

    fun dismissGitHubUpdateBanner() {
        _githubUpdateState.value = _githubUpdateState.value.copy(isDismissed = true)
    }

    // --- Editable Contract & VOP Templates + Saved Contracts Archive ---

    fun saveContractTemplate(
        template: EditableContractTemplate,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.saveDokumentSablona(
            docId = DOC_ID_VZOR_SMLOUVY,
            nazev = "Vzor nájemní smlouvy MiniSklady Ostrava",
            obsahJson = template.toJson(),
            upraveno = template.isCustomized(),
            uzivatel = aktualniUzivatel
        )
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun resetContractTemplate(onResult: (Boolean, String?) -> Unit = { _, _ -> }) = viewModelScope.launch {
        val res = repository.deleteDokumentSablona(
            docId = DOC_ID_VZOR_SMLOUVY,
            nazev = "Vzor nájemní smlouvy MiniSklady Ostrava",
            uzivatel = aktualniUzivatel
        )
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun saveVopTemplate(
        template: EditableVopTemplate,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.saveDokumentSablona(
            docId = DOC_ID_VZOR_VOP,
            nazev = "Všeobecné obchodní podmínky MiniSklady Ostrava",
            obsahJson = template.toJson(),
            upraveno = template.isCustomized(),
            uzivatel = aktualniUzivatel
        )
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun resetVopTemplate(onResult: (Boolean, String?) -> Unit = { _, _ -> }) = viewModelScope.launch {
        val res = repository.deleteDokumentSablona(
            docId = DOC_ID_VZOR_VOP,
            nazev = "Všeobecné obchodní podmínky MiniSklady Ostrava",
            uzivatel = aktualniUzivatel
        )
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun saveUlozenaSmlouva(
        smlouva: UlozenaSmlouva,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.saveUlozenaSmlouva(smlouva, aktualniUzivatel)
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun saveLandlordSignaturesCatalog(
        catalog: PodpisyPronajimateleCatalog,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.saveDokumentSablona(
            docId = DOC_ID_PODPISY_PRONAJIMATELE,
            nazev = "Uložené podpisy pronajímatele",
            obsahJson = catalog.toJson(),
            upraveno = true,
            uzivatel = aktualniUzivatel
        )
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun selectLandlordSigner(signerId: String) {
        val current = podpisyPronajimatele.value
        if (current.selectedSignerId == signerId) return
        saveLandlordSignaturesCatalog(current.copy(selectedSignerId = signerId))
    }

    fun saveLandlordSignerProfile(
        signerId: String,
        jmeno: String,
        role: String,
        signatureBitmap: android.graphics.Bitmap?,
        keepExistingSignatureIfNull: Boolean = true,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val current = podpisyPronajimatele.value
        val existing = current.signers.firstOrNull { it.id == signerId }
        val newBase64 = when {
            signatureBitmap != null -> PdfGenerator.bitmapToBase64Png(signatureBitmap).orEmpty()
            keepExistingSignatureIfNull -> existing?.podpisBase64.orEmpty()
            else -> ""
        }
        val cleanId = signerId.trim().ifBlank { "signer_${System.currentTimeMillis()}" }
        val updatedProfile = PodpisPronajimateleProfil(
            id = cleanId,
            jmeno = jmeno.trim().ifBlank { existing?.jmeno ?: "Pronajímatel" },
            role = role.trim(),
            podpisBase64 = newBase64
        )
        val nextList = if (current.signers.any { it.id == cleanId }) {
            current.signers.map { if (it.id == cleanId) updatedProfile else it }
        } else {
            current.signers + updatedProfile
        }
        saveLandlordSignaturesCatalog(
            catalog = current.copy(selectedSignerId = cleanId, signers = nextList),
            onResult = onResult
        )
    }

    fun saveContractSnapshotFromData(
        data: RentalContractData,
        koje: Koje?,
        rezervace: Rezervace?,
        includeLetterhead: Boolean,
        attachVop: Boolean,
        signatureBitmap: android.graphics.Bitmap? = null,
        landlordSignatureBase64: String? = null,
        landlordSignerName: String? = null,
        souhlasVop: Boolean = false,
        podpisToken: String? = null,
        podpisStav: String? = null,
        stav: String = if (signatureBitmap != null) "Podepsána" else "Uložena",
        poznamka: String = "",
        existingId: String = "",
        existingCislo: String = "",
        zakazkaId: String? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val existingDoc = if (existingId.isNotBlank()) ulozeneSmlouvy.value.firstOrNull { it.id == existingId } else null
        val cislo = existingCislo.trim().ifBlank {
            existingDoc?.cisloSmlouvy?.takeIf { it.isNotBlank() }
                ?: UlozenaSmlouva.generateContractNumber(koje?.kod.orEmpty().ifBlank { data.oznaceniKontejneru }, now)
        }
        val cTpl = contractTemplate.value
        val vTpl = vopTemplate.value
        val activeSigner = podpisyPronajimatele.value.activeSigner()
        val resolvedLandlordSig = landlordSignatureBase64?.takeIf { it.isNotBlank() }
            ?: existingDoc?.podpisPronajimateleBase64?.takeIf { it.isNotBlank() }
            ?: activeSigner?.podpisBase64?.takeIf { it.isNotBlank() }
        val resolvedLandlordName = landlordSignerName?.takeIf { it.isNotBlank() }
            ?: existingDoc?.podepsalZaPronajimatele?.takeIf { it.isNotBlank() }
            ?: activeSigner?.displayLabel?.takeIf { it.isNotBlank() }
        val signedNow = signatureBitmap != null || existingDoc?.podepsano == true || stav.equals("Podepsána", ignoreCase = true)
        val record = UlozenaSmlouva(
            id = existingId,
            cisloSmlouvy = cislo,
            kojeId = koje?.id?.takeIf { it.isNotBlank() } ?: existingDoc?.kojeId,
            kojeOznaceni = data.oznaceniKontejneru.ifBlank { koje?.znaceni.orEmpty() },
            kojeTyp = data.velikostKontejneru.ifBlank { koje?.typ.orEmpty() },
            rezervaceId = rezervace?.id?.takeIf { it.isNotBlank() } ?: existingDoc?.rezervaceId,
            zakazkaId = zakazkaId?.takeIf { it.isNotBlank() } ?: existingDoc?.zakazkaId,
            najemceJmeno = data.najemceJmeno.ifBlank { "Nájemce" },
            najemceAdresa = data.najemceAdresa.takeIf { it.isNotBlank() },
            najemceIco = data.najemceIco.takeIf { it.isNotBlank() },
            najemceTelefon = data.najemceTelefon.takeIf { it.isNotBlank() },
            najemceEmail = data.najemceEmail.takeIf { it.isNotBlank() },
            cipCislo = data.cipCislo.takeIf { it.isNotBlank() },
            cipPocetKs = data.cipPocetKs.takeIf { it.isNotBlank() },
            dobaNajmu = data.dobaNajmu,
            cenaNajmu = data.cenaNajmu,
            kauce = data.kauce,
            datumPodpisu = data.datumPodpisu,
            smsCode = data.smsCode.takeIf { it.isNotBlank() },
            includeLetterhead = includeLetterhead,
            attachVop = attachVop,
            podepsano = signedNow,
            podpisBase64 = PdfGenerator.bitmapToBase64Png(signatureBitmap) ?: existingDoc?.podpisBase64,
            podpisPronajimateleBase64 = resolvedLandlordSig,
            podepsalZaPronajimatele = resolvedLandlordName,
            souhlasVop = souhlasVop || existingDoc?.souhlasVop == true,
            podpisToken = podpisToken ?: existingDoc?.podpisToken,
            podpisStav = podpisStav ?: if (signedNow) "podepsano" else existingDoc?.podpisStav,
            stav = stav,
            poznamka = poznamka.trim().takeIf { it.isNotBlank() },
            vzorSmlouvyJson = if (cTpl.isCustomized()) cTpl.toJson() else existingDoc?.vzorSmlouvyJson,
            vzorVopJson = if (attachVop && vTpl.isCustomized()) vTpl.toJson() else existingDoc?.vzorVopJson,
            odeslanoKdy = existingDoc?.odeslanoKdy,
            odeslanoKanal = existingDoc?.odeslanoKanal,
            odeslanoKam = existingDoc?.odeslanoKam,
            podepsanoKdy = if (signedNow) (existingDoc?.podepsanoKdy ?: Zakazka.nowShortDateTimeString(now)) else existingDoc?.podepsanoKdy,
            historieOdeslani = existingDoc?.historieOdeslani ?: emptyList(),
            datumVytvoreni = existingDoc?.datumVytvoreni ?: now
        )
        val res = repository.saveUlozenaSmlouva(record, aktualniUzivatel)
        onResult(res.isSuccess, res.getOrNull() ?: res.exceptionOrNull()?.localizedMessage)
    }

    fun createOnlineSigningRequest(
        data: RentalContractData,
        koje: Koje?,
        rezervace: Rezervace?,
        zakazka: Zakazka? = null,
        includeLetterhead: Boolean = true,
        attachVop: Boolean = true,
        existingContractId: String = "",
        existingContractCislo: String = "",
        poznamka: String = "",
        landlordSigner: PodpisPronajimateleProfil? = podpisyPronajimatele.value.activeSigner(),
        channelLabel: String = "Online podpis",
        recipientLabel: String = "",
        onResult: (Boolean, String?, Zakazka?, UlozenaSmlouva?, String?) -> Unit
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val nowShort = Zakazka.nowShortDateTimeString(now)
        val token = com.example.utils.OnlineSigningHelper.generateSecureToken(32)
        val signingUrl = com.example.utils.OnlineSigningHelper.buildSigningUrl(token)

        val existingDoc = existingContractId.takeIf { it.isNotBlank() }?.let { id -> ulozeneSmlouvy.value.firstOrNull { it.id == id } }
            ?: zakazka?.smlouvaId?.let { id -> ulozeneSmlouvy.value.firstOrNull { it.id == id } }
        val contractNo = existingContractCislo.trim().ifBlank {
            zakazka?.smlouvaCislo?.takeIf { it.isNotBlank() }
                ?: existingDoc?.cisloSmlouvy?.takeIf { it.isNotBlank() }
                ?: if (zakazka != null && zakazka.cisloZakazky.isNotBlank()) "SML-${zakazka.cisloZakazky}"
                else UlozenaSmlouva.generateContractNumber(koje?.kod.orEmpty().ifBlank { data.oznaceniKontejneru }, now)
        }

        // Ensure zakazka has a stable ID if provided
        var stableZak = zakazka
        if (zakazka != null && zakazka.id.isBlank()) {
            val zRes = repository.saveZakazka(zakazka, aktualniUzivatel)
            val zid = zRes.getOrNull()
            if (zid == null) {
                onResult(false, null, null, null, zRes.exceptionOrNull()?.localizedMessage)
                return@launch
            }
            stableZak = zakazka.copy(id = zid)
        }

        val cTpl = contractTemplate.value
        val vTpl = vopTemplate.value
        val dispatchEntry = OdeslaniZaznam(
            datumCas = nowShort,
            kanal = channelLabel,
            prijemce = recipientLabel.ifBlank { data.najemceTelefon.ifBlank { data.najemceEmail.ifBlank { data.najemceJmeno } } },
            prilozenyVop = attachVop,
            poznamka = "Odeslán odkaz k online podpisu"
        )
        val nextSmlHistory = listOf(dispatchEntry) + (existingDoc?.historieOdeslani ?: emptyList())
        val landlordSig = landlordSigner?.podpisBase64?.takeIf { it.isNotBlank() } ?: existingDoc?.podpisPronajimateleBase64
        val landlordName = landlordSigner?.displayLabel?.takeIf { it.isNotBlank() } ?: existingDoc?.podepsalZaPronajimatele

        val contractRecord = UlozenaSmlouva(
            id = existingDoc?.id ?: existingContractId,
            cisloSmlouvy = contractNo,
            kojeId = koje?.id?.takeIf { it.isNotBlank() } ?: stableZak?.kojeId ?: existingDoc?.kojeId,
            kojeOznaceni = data.oznaceniKontejneru.ifBlank { koje?.znaceni.orEmpty() },
            kojeTyp = data.velikostKontejneru.ifBlank { koje?.typ.orEmpty() },
            rezervaceId = rezervace?.id?.takeIf { it.isNotBlank() } ?: stableZak?.rezervaceId ?: existingDoc?.rezervaceId,
            zakazkaId = stableZak?.id?.takeIf { it.isNotBlank() } ?: existingDoc?.zakazkaId,
            najemceJmeno = data.najemceJmeno.ifBlank { "Nájemce" },
            najemceAdresa = data.najemceAdresa.takeIf { it.isNotBlank() },
            najemceIco = data.najemceIco.takeIf { it.isNotBlank() },
            najemceTelefon = data.najemceTelefon.takeIf { it.isNotBlank() },
            najemceEmail = data.najemceEmail.takeIf { it.isNotBlank() },
            cipCislo = data.cipCislo.takeIf { it.isNotBlank() },
            cipPocetKs = data.cipPocetKs.takeIf { it.isNotBlank() },
            dobaNajmu = data.dobaNajmu,
            cenaNajmu = data.cenaNajmu,
            kauce = data.kauce,
            datumPodpisu = data.datumPodpisu,
            smsCode = existingDoc?.smsCode,
            includeLetterhead = includeLetterhead,
            attachVop = attachVop,
            podepsano = existingDoc?.podepsano == true,
            podpisBase64 = existingDoc?.podpisBase64,
            podpisPronajimateleBase64 = landlordSig,
            podepsalZaPronajimatele = landlordName,
            souhlasVop = existingDoc?.souhlasVop == true,
            podpisToken = token,
            podpisStav = "ceka",
            stav = if (existingDoc?.podepsano == true) "Podepsána" else "Čeká na podpis",
            poznamka = poznamka.trim().takeIf { it.isNotBlank() } ?: existingDoc?.poznamka,
            vzorSmlouvyJson = if (cTpl.isCustomized()) cTpl.toJson() else existingDoc?.vzorSmlouvyJson,
            vzorVopJson = if (vTpl.isCustomized()) vTpl.toJson() else existingDoc?.vzorVopJson,
            odeslanoKdy = nowShort,
            odeslanoKanal = channelLabel,
            odeslanoKam = dispatchEntry.prijemce,
            podepsanoKdy = existingDoc?.podepsanoKdy,
            historieOdeslani = nextSmlHistory,
            datumVytvoreni = existingDoc?.datumVytvoreni ?: now
        )
        val savedSmlRes = repository.saveUlozenaSmlouva(contractRecord, aktualniUzivatel)
        val stableSmlId = savedSmlRes.getOrNull()
        if (stableSmlId == null) {
            onResult(false, null, null, null, savedSmlRes.exceptionOrNull()?.localizedMessage)
            return@launch
        }

        val zadost = PodpisovaZadost(
            id = token,
            smlouvaId = stableSmlId,
            zakazkaId = stableZak?.id?.takeIf { it.isNotBlank() } ?: existingDoc?.zakazkaId,
            cisloSmlouvy = contractNo,
            kojeOznaceni = contractRecord.kojeOznaceni,
            kojeTyp = contractRecord.kojeTyp,
            najemceJmeno = contractRecord.najemceJmeno,
            najemceAdresa = contractRecord.najemceAdresa,
            najemceIco = contractRecord.najemceIco,
            najemceTelefon = contractRecord.najemceTelefon,
            najemceEmail = contractRecord.najemceEmail,
            cipCislo = contractRecord.cipCislo,
            cipPocetKs = contractRecord.cipPocetKs,
            dobaNajmu = contractRecord.dobaNajmu,
            cenaNajmu = contractRecord.cenaNajmu,
            kauce = contractRecord.kauce,
            datumPodpisu = contractRecord.datumPodpisu,
            attachVop = true,
            includeLetterhead = includeLetterhead,
            vzorSmlouvyJson = contractRecord.vzorSmlouvyJson,
            vzorVopJson = contractRecord.vzorVopJson,
            podpisPronajimateleBase64 = landlordSig,
            podepsalZaPronajimatele = landlordName,
            stav = "ceka",
            souhlasVop = false,
            platnostDoMs = now + 30L * 24L * 60L * 60L * 1000L
        )
        val reqRes = repository.createPodpisovaZadost(token, zadost, aktualniUzivatel)
        if (reqRes.isFailure) {
            onResult(false, null, stableZak, contractRecord.copy(id = stableSmlId), reqRes.exceptionOrNull()?.localizedMessage)
            return@launch
        }

        var updatedZak: Zakazka? = stableZak
        if (stableZak != null) {
            val nextZak = stableZak.copy(
                smlouvaId = stableSmlId,
                smlouvaCislo = contractNo,
                smlouvaOdeslana = true,
                smlouvaOdeslanaKdy = nowShort,
                smlouvaOdeslanaKanal = channelLabel,
                smlouvaOdeslanaKam = dispatchEntry.prijemce,
                historieOdeslani = listOf(dispatchEntry) + stableZak.historieOdeslani
            )
            repository.saveZakazka(nextZak, aktualniUzivatel)
            updatedZak = nextZak
        }

        onResult(true, signingUrl, updatedZak, contractRecord.copy(id = stableSmlId), null)
    }

    fun deleteUlozenaSmlouva(
        smlouva: UlozenaSmlouva,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.deleteUlozenaSmlouva(smlouva, aktualniUzivatel)
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun saveZakazka(
        zakazka: Zakazka,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.saveZakazka(zakazka, aktualniUzivatel)
        onResult(res.isSuccess, res.getOrNull() ?: res.exceptionOrNull()?.localizedMessage)
    }

    fun deleteZakazka(
        zakazka: Zakazka,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.deleteZakazka(zakazka, aktualniUzivatel)
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun uploadVyklizeniPriloha(
        zakazkaId: String,
        typ: String,
        nazev: String,
        mimeType: String,
        bytes: ByteArray,
        nahledBase64: String = "",
        onResult: (Result<com.example.data.VyklizeniPrilohaRef>) -> Unit
    ) = viewModelScope.launch {
        val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            repository.uploadZakazkaPriloha(
                zakazkaId = zakazkaId,
                typ = typ,
                nazev = nazev,
                mimeType = mimeType,
                bytes = bytes,
                nahledBase64 = nahledBase64
            )
        }
        onResult(res)
    }

    fun downloadVyklizeniPriloha(
        ref: com.example.data.VyklizeniPrilohaRef,
        onResult: (Result<ByteArray>) -> Unit
    ) = viewModelScope.launch {
        val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            repository.downloadZakazkaPrilohaBytes(ref)
        }
        onResult(res)
    }

    fun deleteVyklizeniPriloha(
        ref: com.example.data.VyklizeniPrilohaRef,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            repository.deleteZakazkaPriloha(ref)
        }
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun generateAndSaveContractForZakazka(
        zakazka: Zakazka,
        signatureBitmap: android.graphics.Bitmap? = null,
        landlordSignatureBase64: String? = null,
        landlordSignerName: String? = null,
        souhlasVop: Boolean = false,
        dispatchChannel: String? = null,
        dispatchRecipient: String? = null,
        markSigned: Boolean = false,
        promoteToAktualni: Boolean = false,
        onResult: (Boolean, Zakazka?, UlozenaSmlouva?, String?) -> Unit = { _, _, _, _ -> }
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        val nowShort = Zakazka.nowShortDateTimeString(now)
        val matchedKoje = zakazka.kojeId?.let { kid -> vsechnyKoje.value.firstOrNull { it.id == kid } }
            ?: zakazka.polozky.firstOrNull()?.kojeId?.let { kid -> vsechnyKoje.value.firstOrNull { it.id == kid } }
        val contractData = zakazka.toRentalContractData(matchedKoje)
        val existingContract = zakazka.smlouvaId?.let { sid -> ulozeneSmlouvy.value.firstOrNull { it.id == sid } }
        val contractNo = zakazka.smlouvaCislo?.takeIf { it.isNotBlank() }
            ?: existingContract?.cisloSmlouvy?.takeIf { it.isNotBlank() }
            ?: "SML-${zakazka.cisloZakazky.ifBlank { now.toString().takeLast(4) }}"

        val newEntry = if (!dispatchChannel.isNullOrBlank()) {
            OdeslaniZaznam(
                datumCas = nowShort,
                kanal = dispatchChannel,
                prijemce = dispatchRecipient.orEmpty(),
                prilozenyVop = zakazka.vopPrilozeny,
                poznamka = "Odesláno ze zakázky č. ${zakazka.cisloZakazky}"
            )
        } else null

        val nextHistory = if (newEntry != null) listOf(newEntry) + zakazka.historieOdeslani else zakazka.historieOdeslani
        val isSigned = markSigned || signatureBitmap != null || zakazka.smlouvaPodepsana || existingContract?.podepsano == true
        val signedAt = if (isSigned) (zakazka.smlouvaPodepsanaKdy ?: existingContract?.podepsanoKdy ?: nowShort) else null
        val isSent = newEntry != null || zakazka.smlouvaOdeslana || !existingContract?.odeslanoKdy.isNullOrBlank()
        val sentAt = newEntry?.datumCas ?: zakazka.smlouvaOdeslanaKdy ?: existingContract?.odeslanoKdy
        val sentChannel = newEntry?.kanal ?: zakazka.smlouvaOdeslanaKanal ?: existingContract?.odeslanoKanal
        val sentTo = newEntry?.prijemce ?: zakazka.smlouvaOdeslanaKam ?: existingContract?.odeslanoKam

        // Ensure Zakazka itself is saved first so we have a stable zakazkaId
        val savedZakIdRes = if (zakazka.id.isBlank()) {
            repository.saveZakazka(zakazka, aktualniUzivatel)
        } else {
            Result.success(zakazka.id)
        }
        val stableZakId = savedZakIdRes.getOrNull()
        if (stableZakId == null) {
            onResult(false, null, null, savedZakIdRes.exceptionOrNull()?.localizedMessage)
            return@launch
        }

        val cTpl = contractTemplate.value
        val vTpl = vopTemplate.value
        val activeSigner = podpisyPronajimatele.value.activeSigner()
        val resolvedLandlordSig = landlordSignatureBase64?.takeIf { it.isNotBlank() }
            ?: existingContract?.podpisPronajimateleBase64?.takeIf { it.isNotBlank() }
            ?: activeSigner?.podpisBase64?.takeIf { it.isNotBlank() }
        val resolvedLandlordName = landlordSignerName?.takeIf { it.isNotBlank() }
            ?: existingContract?.podepsalZaPronajimatele?.takeIf { it.isNotBlank() }
            ?: activeSigner?.displayLabel?.takeIf { it.isNotBlank() }
        val contractStav = when {
            isSigned -> "Podepsána"
            isSent -> "Odeslána"
            else -> "Uložena"
        }
        val contractRecord = UlozenaSmlouva(
            id = existingContract?.id ?: zakazka.smlouvaId.orEmpty(),
            cisloSmlouvy = contractNo,
            kojeId = matchedKoje?.id ?: zakazka.kojeId,
            kojeOznaceni = contractData.oznaceniKontejneru,
            kojeTyp = contractData.velikostKontejneru,
            rezervaceId = zakazka.rezervaceId,
            zakazkaId = stableZakId,
            najemceJmeno = contractData.najemceJmeno.ifBlank { "Nájemce" },
            najemceAdresa = contractData.najemceAdresa.takeIf { it.isNotBlank() },
            najemceIco = contractData.najemceIco.takeIf { it.isNotBlank() },
            najemceTelefon = contractData.najemceTelefon.takeIf { it.isNotBlank() },
            najemceEmail = contractData.najemceEmail.takeIf { it.isNotBlank() },
            cipCislo = contractData.cipCislo.takeIf { it.isNotBlank() },
            cipPocetKs = contractData.cipPocetKs.takeIf { it.isNotBlank() },
            dobaNajmu = contractData.dobaNajmu,
            cenaNajmu = contractData.cenaNajmu,
            kauce = contractData.kauce,
            datumPodpisu = contractData.datumPodpisu,
            smsCode = existingContract?.smsCode,
            includeLetterhead = zakazka.includeLetterhead,
            attachVop = zakazka.vopPrilozeny,
            podepsano = isSigned,
            podpisBase64 = PdfGenerator.bitmapToBase64Png(signatureBitmap) ?: existingContract?.podpisBase64,
            podpisPronajimateleBase64 = resolvedLandlordSig,
            podepsalZaPronajimatele = resolvedLandlordName,
            souhlasVop = souhlasVop || existingContract?.souhlasVop == true,
            podpisToken = existingContract?.podpisToken,
            podpisStav = if (isSigned) "podepsano" else existingContract?.podpisStav,
            stav = contractStav,
            poznamka = zakazka.poznamkaObjednavka.takeIf { it.isNotBlank() } ?: existingContract?.poznamka,
            vzorSmlouvyJson = if (cTpl.isCustomized()) cTpl.toJson() else existingContract?.vzorSmlouvyJson,
            vzorVopJson = if (zakazka.vopPrilozeny && vTpl.isCustomized()) vTpl.toJson() else existingContract?.vzorVopJson,
            odeslanoKdy = sentAt,
            odeslanoKanal = sentChannel,
            odeslanoKam = sentTo,
            podepsanoKdy = signedAt,
            historieOdeslani = nextHistory,
            datumVytvoreni = existingContract?.datumVytvoreni ?: now
        )
        val savedSmlRes = repository.saveUlozenaSmlouva(contractRecord, aktualniUzivatel)
        val stableSmlId = savedSmlRes.getOrNull()
        if (stableSmlId == null) {
            onResult(false, null, null, savedSmlRes.exceptionOrNull()?.localizedMessage)
            return@launch
        }

        val updatedZak = zakazka.copy(
            id = stableZakId,
            smlouvaId = stableSmlId,
            smlouvaCislo = contractNo,
            smlouvaOdeslana = isSent,
            smlouvaOdeslanaKdy = sentAt,
            smlouvaOdeslanaKanal = sentChannel,
            smlouvaOdeslanaKam = sentTo,
            smlouvaPodepsana = isSigned,
            smlouvaPodepsanaKdy = signedAt,
            stav = if (promoteToAktualni && zakazka.stav == com.example.data.STAV_ZAKAZKY_NOVA) STAV_ZAKAZKY_AKTUALNI else zakazka.stav,
            historieOdeslani = nextHistory
        )
        val finalZakRes = repository.saveZakazka(updatedZak, aktualniUzivatel)
        onResult(
            finalZakRes.isSuccess,
            updatedZak,
            contractRecord.copy(id = stableSmlId),
            finalZakRes.exceptionOrNull()?.localizedMessage
        )
    }

    fun recordSavedContractDispatch(
        smlouva: UlozenaSmlouva,
        channel: String,
        recipient: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val nowShort = Zakazka.nowShortDateTimeString()
        val entry = OdeslaniZaznam(
            datumCas = nowShort,
            kanal = channel,
            prijemce = recipient,
            prilozenyVop = smlouva.attachVop,
            poznamka = "Odesláno ze sekce Smlouvy"
        )
        val updatedSml = smlouva.copy(
            stav = if (smlouva.podepsano) "Podepsána" else "Odeslána",
            odeslanoKdy = nowShort,
            odeslanoKanal = channel,
            odeslanoKam = recipient,
            historieOdeslani = listOf(entry) + smlouva.historieOdeslani
        )
        val res = repository.saveUlozenaSmlouva(updatedSml, aktualniUzivatel)
        val linkedZak = smlouva.zakazkaId?.let { zid -> vsechnyZakazky.value.firstOrNull { it.id == zid } }
        if (linkedZak != null) {
            repository.saveZakazka(
                linkedZak.copy(
                    smlouvaOdeslana = true,
                    smlouvaOdeslanaKdy = nowShort,
                    smlouvaOdeslanaKanal = channel,
                    smlouvaOdeslanaKam = recipient,
                    historieOdeslani = listOf(entry) + linkedZak.historieOdeslani
                ),
                aktualniUzivatel
            )
        }
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage)
    }

    fun setBiometricEnabled(enabled: Boolean) {
        AuthManager.setBiometricEnabled(getApplication<Application>().applicationContext, enabled)
    }

    fun nahrajVychoziData(onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.nahrajVychoziDataDoFirestore(onlyIfCloudEmpty = false)
            if (res.isSuccess) {
                onResult(true, null)
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun oznacitVsechnyObsazeneJakoVolne(onResult: (Boolean, Int, String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.oznacitVsechnyObsazeneJakoVolne(
                onlyIfNotMigratedV219 = false,
                uzivatel = aktualniUzivatel
            )
            if (res.isSuccess) {
                onResult(true, res.getOrDefault(0), null)
            } else {
                onResult(false, 0, res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun oznacitVsechnyZakaznikyJakoNove(onResult: (Boolean, Int, String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.oznacitVsechnyZakaznikyJakoNove(
                onlyIfNotMigratedV223 = false,
                uzivatel = aktualniUzivatel
            )
            if (res.isSuccess) {
                onResult(true, res.getOrDefault(0), null)
            } else {
                onResult(false, 0, res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun priraditZakaznikyDoKojiDlePrilohy(onResult: (Boolean, Int, String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.priraditZakaznikyDoKojiDlePrilohy(
                onlyIfNotMigratedV239 = false,
                uzivatel = aktualniUzivatel
            )
            if (res.isSuccess) {
                onResult(true, res.getOrDefault(0), null)
            } else {
                onResult(false, 0, res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun vytvoritZakazkyDlePrilohy(onResult: (Boolean, Int, String?) -> Unit) {
        viewModelScope.launch {
            val res = repository.syncZakazkyAndStripKojeV247(
                onlyIfNotMigrated = false,
                uzivatel = aktualniUzivatel
            )
            if (res.isSuccess) {
                repository.forceRefreshAllAgendas()
                onResult(true, res.getOrDefault(0), null)
            } else {
                onResult(false, 0, res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    private val kojePhotoDrafts = mutableMapOf<String, List<String?>>()

    fun getKojePhotoDraft(draftKey: String): List<String?>? = kojePhotoDrafts[draftKey]

    fun setKojePhotoDraft(draftKey: String, slots: List<String?>) {
        kojePhotoDrafts[draftKey] = slots.toList()
    }

    fun clearKojePhotoDraft(draftKey: String) {
        kojePhotoDrafts.remove(draftKey)
    }

    fun getKojeById(id: String): Flow<Koje?> = vsechnyKoje.map { list -> list.find { it.id == id } }
    fun getSkladById(id: String): Flow<Sklad?> = vsechnySklady.map { list -> list.find { it.id == id } }

    fun decodeAndCompressKojePhoto(
        context: android.content.Context,
        uri: android.net.Uri,
        fallbackFilePath: String? = null,
        onComplete: (String?) -> Unit
    ) = viewModelScope.launch {
        val dataUri = loadAndCompressPhotoUri(
            context = context.applicationContext,
            uri = uri,
            maxLengthChars = MAX_KOJE_PHOTO_DATA_URI_CHARS,
            fallbackFilePath = fallbackFilePath
        )
        onComplete(dataUri)
    }

    fun saveKojePhotos(
        kojeId: String,
        znaceni: String,
        fotografie: List<String>,
        fallbackKoje: Koje?,
        onResult: (Boolean, Boolean, String?) -> Unit = { _, _, _ -> }
    ) = viewModelScope.launch {
        val res = repository.updateKojePhotos(
            kojeId = kojeId,
            znaceni = znaceni,
            fotografie = fotografie,
            fallbackKoje = fallbackKoje,
            uzivatel = aktualniUzivatel
        )
        if (res.isSuccess) {
            onResult(true, res.getOrDefault(true), null)
        } else {
            val err = res.exceptionOrNull()?.localizedMessage ?: res.exceptionOrNull()?.message
            onResult(false, false, err)
        }
    }

    private suspend fun promoteAssignedCustomersToRealizovane(koje: Koje) {
        val toPromote = com.example.data.findCustomersToPromoteForKoje(koje, vsechnyRezervace.value)
        toPromote.forEach { customer ->
            repository.updateRezervace(
                customer.copy(stav = com.example.data.STAV_REZERVACE_REALIZOVANE),
                aktualniUzivatel
            )
        }
    }

    fun assignKojeToCustomer(
        koje: Koje,
        rezervace: Rezervace,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) = viewModelScope.launch {
        val customerName = rezervace.jmeno.trim()
        val contact = rezervace.telefon.trim().ifBlank { rezervace.email.trim() }
        val todayStr = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
            .format(java.util.Date())
        val predanoStr = com.example.data.WebOrderParser.formatMillisToCzDate(rezervace.datumZahajeni)
            .ifBlank { todayStr }
        val vracenoStr = com.example.data.WebOrderParser.formatMillisToCzDate(rezervace.ukonceniPronajmu)
        val defaultKontejner = koje.najemci.firstOrNull { it.kontejner.isNotBlank() }?.kontejner
            ?: if (koje.znaceni.isNotBlank()) "Skladový ${koje.znaceni}" else ""

        val alreadyHasActiveSameCustomer = koje.najemci.any {
            it.nazev.trim().equals(customerName, ignoreCase = true) && it.vraceno.isBlank()
        }
        val nextNajemci = if (alreadyHasActiveSameCustomer) {
            com.example.data.sortNajemciWithActiveFirst(koje.najemci)
        } else {
            val draftRow = com.example.data.NajemceZaznam(
                nazev = customerName,
                predano = predanoStr,
                vraceno = vracenoStr,
                kontejner = defaultKontejner
            )
            val resolvedZak = com.example.data.resolveZakazkaForNajemce(
                zaznam = draftRow,
                kojeId = koje.id,
                kojeZnaceni = koje.znaceni,
                zakazky = vsechnyZakazky.value
            )
            com.example.data.sortNajemciWithActiveFirst(
                listOf(draftRow.copy(zakazka = resolvedZak)) + koje.najemci
            )
        }

        val updatedKoje = koje.copy(
            stav = "Obsazeno",
            obsazeno = true,
            najemceJmeno = customerName,
            najemceKontakt = contact.takeIf { it.isNotBlank() },
            najemci = nextNajemci
        )
        val kojeRes = repository.updateKoje(updatedKoje, aktualniUzivatel)
        if (kojeRes.isFailure) {
            onResult(false, kojeRes.exceptionOrNull()?.localizedMessage ?: kojeRes.exceptionOrNull()?.message)
            return@launch
        }

        val updatedRez = rezervace.copy(
            stav = com.example.data.STAV_REZERVACE_REALIZOVANE,
            pozadovanyTyp = rezervace.pozadovanyTyp.ifBlank { koje.typ }
        )
        val rezRes = repository.updateRezervace(updatedRez, aktualniUzivatel)
        onResult(rezRes.isSuccess, rezRes.exceptionOrNull()?.localizedMessage ?: rezRes.exceptionOrNull()?.message)
    }

    fun insertKoje(koje: Koje, onResult: (Boolean, String?) -> Unit = { _, _ -> }) = viewModelScope.launch {
        val res = repository.insertKoje(koje, aktualniUzivatel)
        if (res.isSuccess) {
            promoteAssignedCustomersToRealizovane(koje)
        }
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage ?: res.exceptionOrNull()?.message)
    }

    fun updateKoje(koje: Koje, onResult: (Boolean, String?) -> Unit = { _, _ -> }) = viewModelScope.launch {
        val res = repository.updateKoje(koje, aktualniUzivatel)
        if (res.isSuccess) {
            promoteAssignedCustomersToRealizovane(koje)
        }
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage ?: res.exceptionOrNull()?.message)
    }

    fun deleteKoje(koje: Koje, onResult: (Boolean, String?) -> Unit = { _, _ -> }) = viewModelScope.launch {
        val res = repository.deleteKoje(koje, aktualniUzivatel)
        onResult(res.isSuccess, res.exceptionOrNull()?.localizedMessage ?: res.exceptionOrNull()?.message)
    }

    fun insertSklad(sklad: Sklad) = viewModelScope.launch { repository.insertSklad(sklad, aktualniUzivatel) }
    fun updateSklad(sklad: Sklad) = viewModelScope.launch { repository.updateSklad(sklad, aktualniUzivatel) }
    fun deleteSklad(sklad: Sklad) = viewModelScope.launch { repository.deleteSklad(sklad, aktualniUzivatel) }

    fun obnovitSynchronizaciZakazniku(onResult: (Boolean, Int, String?) -> Unit) {
        viewModelScope.launch {
            refreshTrigger.value = refreshTrigger.value + 1
            val res = repository.overitSynchronizaciZakazniku()
            if (res.isSuccess) {
                onResult(true, res.getOrDefault(0), null)
            } else {
                onResult(false, 0, res.exceptionOrNull()?.localizedMessage)
            }
        }
    }

    fun updateRezervace(rezervace: Rezervace) = viewModelScope.launch {
        val res = repository.updateRezervace(rezervace, aktualniUzivatel)
        if (res.isFailure) {
            android.widget.Toast.makeText(
                getApplication(),
                "Chyba synchronizace zákazníka: ${res.exceptionOrNull()?.localizedMessage ?: "nepodařilo se uložit"}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }
    fun addRezervace(rezervace: Rezervace) = viewModelScope.launch {
        val res = repository.insertRezervace(rezervace, aktualniUzivatel)
        if (res.isFailure) {
            android.widget.Toast.makeText(
                getApplication(),
                "Chyba uložení zákazníka do Firebase: ${res.exceptionOrNull()?.localizedMessage ?: "nepodařilo se uložit"}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }
    fun deleteRezervace(rezervace: Rezervace) = viewModelScope.launch {
        val res = repository.deleteRezervace(rezervace, aktualniUzivatel)
        if (res.isFailure) {
            android.widget.Toast.makeText(
                getApplication(),
                "Chyba smazání zákazníka ve Firebase: ${res.exceptionOrNull()?.localizedMessage ?: "nepodařilo se smazat"}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    fun fetchAresByIco(ico: String, onResult: (Result<AresSubject>) -> Unit) {
        viewModelScope.launch {
            val res = AresClient.fetchSubjectByIco(ico)
            onResult(res)
        }
    }

    fun logAresUpdate(jmeno: String, ico: String) {
        viewModelScope.launch {
            repository.zaznamenejUdalost(
                "ARES",
                "Aktualizace firmy $jmeno (IČO $ico) z registru ARES",
                aktualniUzivatel
            )
        }
    }

    companion object {
        fun provideFactory(application: Application, userId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppViewModel(application, userId) as T
                }
            }
    }

    fun processImageUriForRezervace(context: android.content.Context, uri: android.net.Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _isLoading.value = true
            try {
                val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                // 1. Get dimensions to avoid loading huge images into memory
                val options = android.graphics.BitmapFactory.Options()
                options.inJustDecodeBounds = true
                var inputStream = context.contentResolver.openInputStream(uri)
                android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
                inputStream?.close()

                // Calculate inSampleSize
                val maxDim = 1024
                var inSampleSize = 1
                if (options.outHeight > maxDim || options.outWidth > maxDim) {
                    val halfHeight: Int = options.outHeight / 2
                    val halfWidth: Int = options.outWidth / 2
                    while (halfHeight / inSampleSize >= maxDim && halfWidth / inSampleSize >= maxDim) {
                        inSampleSize *= 2
                    }
                }

                // 2. Decode with inSampleSize
                options.inJustDecodeBounds = false
                options.inSampleSize = inSampleSize
                inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
                inputStream?.close()

                if (bitmap != null) {
                    val scale = Math.min(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                    val scaledBitmap = if (scale < 1f) {
                        android.graphics.Bitmap.createScaledBitmap(
                            bitmap,
                            (bitmap.width * scale).toInt(),
                            (bitmap.height * scale).toInt(),
                            true
                        )
                    } else bitmap

                    val outputStream = java.io.ByteArrayOutputStream()
                    val compressFormat = if (mimeType.contains("png")) android.graphics.Bitmap.CompressFormat.PNG else android.graphics.Bitmap.CompressFormat.JPEG
                    val outMimeType = if (mimeType.contains("png")) "image/png" else "image/jpeg"
                    scaledBitmap.compress(compressFormat, 80, outputStream)
                    val bytes = outputStream.toByteArray()
                    val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    
                    if (scaledBitmap != bitmap) {
                        scaledBitmap.recycle()
                    }
                    bitmap.recycle()

                    // Switch back to Main for parseImageToRezervace which updates _isLoading
                    viewModelScope.launch {
                        parseImageToRezervace(base64, outMimeType)
                    }
                } else {
                    _isLoading.value = false
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _isLoading.value = false
            }
        }
    }

    private fun validGeminiApiKey(): String? {
        val key = com.example.BuildConfig.GEMINI_API_KEY.trim()
        return if (key.isBlank() || key == "MY_GEMINI_API_KEY") null else key
    }

    fun hasGeminiApiKey(): Boolean = validGeminiApiKey() != null

    fun parseImageToRezervace(base64Image: String, mimeType: String = "image/jpeg") {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val apiKey = validGeminiApiKey()
                if (apiKey == null) {
                    android.widget.Toast.makeText(getApplication(), "Chybí GEMINI_API_KEY v konfiguraci Secrets.", android.widget.Toast.LENGTH_LONG).show()
                    return@launch
                }
                val requestBody = com.example.data.GenerateContentRequest(
                    contents = listOf(com.example.data.Content(
                        parts = listOf(
                            com.example.data.Part(
                                text = "Extract the reservation details from the following email screenshot. Format as JSON with keys: jmeno (String), adresa (String), email (String), telefon (String), pozadovanyTyp (String - extract just the size like XS, S, M, L, L+, XL), delkaNajmu (String), cena (String), zprava (String), platceDph (String - Ano/Ne), datumZahajeni (String YYYY-MM-DD), ukonceniPronajmu (String YYYY-MM-DD). Return ONLY JSON, no markdown."
                            ),
                            com.example.data.Part(
                                inlineData = com.example.data.InlineData(
                                    mimeType = mimeType,
                                    data = base64Image
                                )
                            )
                        )
                    ))
                )
                val response = com.example.data.RetrofitClient.service.generateContent(apiKey, requestBody)
                val responseText = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
                
                val jsonRegex = Regex("\\{.*\\}", RegexOption.DOT_MATCHES_ALL)
                val matchResult = jsonRegex.find(responseText)
                if (matchResult != null) {
                    val jsonString = matchResult.value
                    try {
                        val jsonObject = org.json.JSONObject(jsonString)
                        val jmeno = jsonObject.optString("jmeno", "Neznámé")
                        val adresa = jsonObject.optString("adresa", "")
                        val email = jsonObject.optString("email", "")
                        val telefon = jsonObject.optString("telefon", "")
                        val pozadovanyTyp = com.example.data.WebOrderParser.normalizeKojeTyp(
                            jsonObject.optString("pozadovanyTyp", "M")
                        ).ifBlank { "M" }
                        val delkaNajmu = jsonObject.optString("delkaNajmu", "")
                        val cena = jsonObject.optString("cena", "")
                        val zprava = jsonObject.optString("zprava", "")
                        val platceDph = jsonObject.optString("platceDph", "Ne").equals("Ano", ignoreCase = true)
                        val datumZahajeni = com.example.data.WebOrderParser.parseOrderDateToMillis(
                            jsonObject.optString("datumZahajeni", "")
                        )
                        val ukonceniPronajmu = com.example.data.WebOrderParser.parseOrderDateToMillis(
                            jsonObject.optString("ukonceniPronajmu", "")
                        )
                        
                        val novaRezervace = Rezervace(
                            jmeno = jmeno,
                            adresa = adresa,
                            email = email,
                            telefon = telefon,
                            pozadovanyTyp = pozadovanyTyp,
                            delkaNajmu = delkaNajmu,
                            cena = cena,
                            zprava = zprava,
                            platceDph = platceDph,
                            datumZahajeni = datumZahajeni,
                            ukonceniPronajmu = ukonceniPronajmu
                        )
                        repository.insertRezervace(novaRezervace, aktualniUzivatel)
                        android.widget.Toast.makeText(getApplication(), "Obrázek úspěšně analyzován", android.widget.Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        e.printStackTrace()
                        android.widget.Toast.makeText(getApplication(), "Chyba při parsování JSON", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } else {
                    android.widget.Toast.makeText(getApplication(), "AI nedokázala zpracovat obrázek", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: retrofit2.HttpException) {
                e.printStackTrace()
                val errorBody = e.response()?.errorBody()?.string() ?: ""
                android.widget.Toast.makeText(getApplication(), "Chyba API (${e.code()}): $errorBody", android.widget.Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                e.printStackTrace()
                android.widget.Toast.makeText(getApplication(), "Chyba komunikace s AI z galerie: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun parseEmailToRezervace(emailText: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val parsed = com.example.data.WebOrderParser.parse(emailText)
                if (parsed.matchedFieldsCount > 0 && (parsed.isStructuredWebOrder || validGeminiApiKey() == null)) {
                    val nova = parsed.rezervace.copy(
                        jmeno = parsed.rezervace.jmeno.trim().ifBlank { "Nový zákazník" }
                    )
                    repository.insertRezervace(nova, aktualniUzivatel)
                    android.widget.Toast.makeText(
                        getApplication(),
                        "Zákazník ${nova.jmeno} načten z objednávky webu",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }

                val apiKey = validGeminiApiKey()
                if (apiKey == null) {
                    android.widget.Toast.makeText(getApplication(), "Nepodařilo se rozpoznat údaje z objednávky.", android.widget.Toast.LENGTH_LONG).show()
                    return@launch
                }
                val requestBody = com.example.data.GenerateContentRequest(
                    contents = listOf(com.example.data.Content(
                        parts = listOf(com.example.data.Part(
                            text = "Extract the reservation details from the following email. Format as JSON with keys: jmeno (String), adresa (String), email (String), telefon (String), pozadovanyTyp (String - XS, S, M, L, L+, XL), delkaNajmu (String), cena (String), datumZahajeni (String YYYY-MM-DD), ukonceniPronajmu (String YYYY-MM-DD), zprava (String). Return ONLY JSON, no markdown.\n\n$emailText"
                        ))
                    ))
                )
                val response = com.example.data.RetrofitClient.service.generateContent(apiKey, requestBody)
                val responseText = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
                
                val jsonRegex = Regex("\\{.*\\}", RegexOption.DOT_MATCHES_ALL)
                val matchResult = jsonRegex.find(responseText)
                if (matchResult != null) {
                    val jsonString = matchResult.value
                    try {
                        val jsonObject = org.json.JSONObject(jsonString)
                        val novaRezervace = Rezervace(
                            jmeno = jsonObject.optString("jmeno", "Neznámé"),
                            adresa = jsonObject.optString("adresa", ""),
                            email = jsonObject.optString("email", ""),
                            telefon = jsonObject.optString("telefon", ""),
                            pozadovanyTyp = com.example.data.WebOrderParser.normalizeKojeTyp(
                                jsonObject.optString("pozadovanyTyp", "M")
                            ).ifBlank { "M" },
                            delkaNajmu = jsonObject.optString("delkaNajmu", ""),
                            cena = jsonObject.optString("cena", ""),
                            datumZahajeni = com.example.data.WebOrderParser.parseOrderDateToMillis(
                                jsonObject.optString("datumZahajeni", "")
                            ),
                            ukonceniPronajmu = com.example.data.WebOrderParser.parseOrderDateToMillis(
                                jsonObject.optString("ukonceniPronajmu", "")
                            ),
                            zprava = jsonObject.optString("zprava", "")
                        )
                        repository.insertRezervace(novaRezervace, aktualniUzivatel)
                        android.widget.Toast.makeText(getApplication(), "Zákazník úspěšně načten z textu", android.widget.Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        e.printStackTrace()
                        android.widget.Toast.makeText(getApplication(), "Chyba při čtení dat z AI", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } else {
                    android.widget.Toast.makeText(getApplication(), "Nepodařilo se extrahovat data z textu", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: retrofit2.HttpException) {
                e.printStackTrace()
                val errorBody = e.response()?.errorBody()?.string() ?: ""
                android.widget.Toast.makeText(getApplication(), "Chyba API (${e.code()}): $errorBody", android.widget.Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                e.printStackTrace()
                android.widget.Toast.makeText(getApplication(), "Chyba při zpracování: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    suspend fun processAndCompressImageToDataUri(context: android.content.Context, uri: android.net.Uri): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val options = android.graphics.BitmapFactory.Options()
            options.inJustDecodeBounds = true
            var inputStream = context.contentResolver.openInputStream(uri)
            android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
            inputStream?.close()

            val maxDim = 800
            var inSampleSize = 1
            if (options.outHeight > maxDim || options.outWidth > maxDim) {
                val halfHeight = options.outHeight / 2
                val halfWidth = options.outWidth / 2
                while (halfHeight / inSampleSize >= maxDim && halfWidth / inSampleSize >= maxDim) {
                    inSampleSize *= 2
                }
            }

            options.inJustDecodeBounds = false
            options.inSampleSize = inSampleSize
            inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
            inputStream?.close()

            if (bitmap != null) {
                val scale = Math.min(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                val scaledBitmap = if (scale < 1f) {
                    android.graphics.Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt(),
                        (bitmap.height * scale).toInt(),
                        true
                    )
                } else bitmap

                val outputStream = java.io.ByteArrayOutputStream()
                scaledBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, outputStream)
                val bytes = outputStream.toByteArray()
                val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

                if (scaledBitmap != bitmap) {
                    scaledBitmap.recycle()
                }
                bitmap.recycle()

                "data:image/jpeg;base64,$base64"
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun copyUriToLocal(context: android.content.Context, uri: android.net.Uri): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val fileName = "koje_photo_${System.currentTimeMillis()}.jpg"
            val file = java.io.File(context.filesDir, fileName)
            val outputStream = java.io.FileOutputStream(file)
            inputStream.copyTo(outputStream)
            inputStream.close()
            outputStream.close()
            return@withContext android.net.Uri.fromFile(file).toString()
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        }
    }

    fun parseImageToKojePopis(context: android.content.Context, uri: android.net.Uri, onResult: (String, String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _isLoading.value = true
            try {
                val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                val options = android.graphics.BitmapFactory.Options()
                options.inJustDecodeBounds = true
                var inputStream = context.contentResolver.openInputStream(uri)
                android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
                inputStream?.close()

                val maxDim = 1024
                var inSampleSize = 1
                if (options.outHeight > maxDim || options.outWidth > maxDim) {
                    val halfHeight: Int = options.outHeight / 2
                    val halfWidth: Int = options.outWidth / 2
                    while (halfHeight / inSampleSize >= maxDim && halfWidth / inSampleSize >= maxDim) {
                        inSampleSize *= 2
                    }
                }

                options.inJustDecodeBounds = false
                options.inSampleSize = inSampleSize
                inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
                inputStream?.close()

                if (bitmap != null) {
                    val scale = Math.min(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                    val scaledBitmap = if (scale < 1f) {
                        android.graphics.Bitmap.createScaledBitmap(
                            bitmap,
                            (bitmap.width * scale).toInt(),
                            (bitmap.height * scale).toInt(),
                            true
                        )
                    } else bitmap

                    val outputStream = java.io.ByteArrayOutputStream()
                    val compressFormat = if (mimeType.contains("png")) android.graphics.Bitmap.CompressFormat.PNG else android.graphics.Bitmap.CompressFormat.JPEG
                    val outMimeType = if (mimeType.contains("png")) "image/png" else "image/jpeg"
                    scaledBitmap.compress(compressFormat, 80, outputStream)
                    val bytes = outputStream.toByteArray()
                    val base64Image = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    
                    if (scaledBitmap != bitmap) {
                        scaledBitmap.recycle()
                    }
                    bitmap.recycle()

                    val apiKey = validGeminiApiKey()
                    if (apiKey == null) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "Chybí GEMINI_API_KEY pro AI analýzu.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }
                    val requestBody = com.example.data.GenerateContentRequest(
                        contents = listOf(com.example.data.Content(
                            parts = listOf(
                                com.example.data.Part(
                                    text = "Na tomto obrázku je pravděpodobně skladovací kontejner/kóje. Důkladně prohledej obrázek (zejména dveře, stěny nebo štítky) a najdi jakékoliv číslo/označení kóje. Zapiš jej. Pokud tam opravdu žádné není, zapiš 'Neznámé'. Kóji zároveň stručně popiš (barva, materiál, max 5 slov). Odpověz PŘESNĚ a POUZE v tomto formátu odděleném svislítkem: CISLO|POPIS. Příklad: 104|Modrý skladovací kontejner."
                                ),
                                com.example.data.Part(
                                    inlineData = com.example.data.InlineData(
                                        mimeType = outMimeType,
                                        data = base64Image
                                    )
                                )
                            )
                        ))
                    )
                    
                    val response = com.example.data.RetrofitClient.service.generateContent(apiKey, requestBody)
                    val responseText = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
                    
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Analyzováno: ${responseText}", android.widget.Toast.LENGTH_SHORT).show()
                        val parts = responseText.split("|").map { it.trim() }
                        if (parts.size >= 2) {
                            val extractedNumber = if (parts[0] == "Neznámé") "" else parts[0]
                            onResult(extractedNumber, parts[1].take(50))
                        } else {
                            onResult("", responseText.trim().take(50))
                        }
                    }
                } else {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Nelze dekódovat obrázek", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: retrofit2.HttpException) {
                e.printStackTrace()
                val errorBody = e.response()?.errorBody()?.string() ?: ""
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Chyba API (${e.code()}): $errorBody", android.widget.Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Chyba API: ${e.message ?: "Neznámá chyba"}", android.widget.Toast.LENGTH_LONG).show()
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun parseImageToSkladPopis(context: android.content.Context, uri: android.net.Uri, onResult: (String, String, String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _isLoading.value = true
            try {
                val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                val options = android.graphics.BitmapFactory.Options()
                options.inJustDecodeBounds = true
                var inputStream = context.contentResolver.openInputStream(uri)
                android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
                inputStream?.close()

                val maxDim = 1024
                var inSampleSize = 1
                if (options.outHeight > maxDim || options.outWidth > maxDim) {
                    val halfHeight: Int = options.outHeight / 2
                    val halfWidth: Int = options.outWidth / 2
                    while (halfHeight / inSampleSize >= maxDim && halfWidth / inSampleSize >= maxDim) {
                        inSampleSize *= 2
                    }
                }

                options.inJustDecodeBounds = false
                options.inSampleSize = inSampleSize
                inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
                inputStream?.close()

                if (bitmap != null) {
                    val scale = Math.min(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
                    val scaledBitmap = if (scale < 1f) {
                        android.graphics.Bitmap.createScaledBitmap(
                            bitmap,
                            (bitmap.width * scale).toInt(),
                            (bitmap.height * scale).toInt(),
                            true
                        )
                    } else bitmap

                    val outputStream = java.io.ByteArrayOutputStream()
                    val compressFormat = if (mimeType.contains("png")) android.graphics.Bitmap.CompressFormat.PNG else android.graphics.Bitmap.CompressFormat.JPEG
                    val outMimeType = if (mimeType.contains("png")) "image/png" else "image/jpeg"
                    scaledBitmap.compress(compressFormat, 80, outputStream)
                    val bytes = outputStream.toByteArray()
                    val base64Image = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                    
                    if (scaledBitmap != bitmap) {
                        scaledBitmap.recycle()
                    }
                    bitmap.recycle()

                    val apiKey = validGeminiApiKey()
                    if (apiKey == null) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            android.widget.Toast.makeText(context, "Chybí GEMINI_API_KEY pro AI analýzu.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }
                    val requestBody = com.example.data.GenerateContentRequest(
                        contents = listOf(com.example.data.Content(
                            parts = listOf(
                                com.example.data.Part(
                                    text = "Na tomto obrázku je sklad. Z obrázku vyčti: 1. Označení (pokud je vidět, jinak 'Neznámé'), 2. Barvu, 3. Stručný popis na max 6 slov. Odpověz přesně v tomto formátu odděleném svislítkem: Oznaceni|Barva|Popis"
                                ),
                                com.example.data.Part(
                                    inlineData = com.example.data.InlineData(
                                        mimeType = outMimeType,
                                        data = base64Image
                                    )
                                )
                            )
                        ))
                    )
                    
                    val response = com.example.data.RetrofitClient.service.generateContent(apiKey, requestBody)
                    val responseText = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
                    
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Analyzováno sklad: ${responseText}", android.widget.Toast.LENGTH_SHORT).show()
                        val parts = responseText.split("|").map { it.trim() }
                        if (parts.size >= 3) {
                            val extractedNum = if (parts[0] == "Neznámé") "" else parts[0]
                            onResult(extractedNum, parts[1], parts[2].take(50))
                        } else {
                            onResult("", "", responseText.trim().take(50))
                        }
                    }
                } else {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        android.widget.Toast.makeText(context, "Nelze dekódovat obrázek", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: retrofit2.HttpException) {
                e.printStackTrace()
                val errorBody = e.response()?.errorBody()?.string() ?: ""
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Chyba API (${e.code()}): $errorBody", android.widget.Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    android.widget.Toast.makeText(context, "Chyba API: ${e.message ?: "Neznámá chyba"}", android.widget.Toast.LENGTH_LONG).show()
                }
            } finally {
                _isLoading.value = false
            }
        }
    }
}
