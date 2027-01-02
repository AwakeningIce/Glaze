package com.snuff.glaze.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snuff.glaze.BuildConfig
import com.snuff.glaze.data.backup.GlazeBackupManager
import com.snuff.glaze.data.backup.GlazeBackupSnapshot
import com.snuff.glaze.data.model.nowMillis
import com.snuff.glaze.data.prefs.GlazePreferences
import com.snuff.glaze.data.repository.GlazeRepository
import com.snuff.glaze.data.repository.GuardStarRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream

private val Context.glazeSyncDataStore: DataStore<Preferences> by preferencesDataStore(name = "glaze_sync_prefs")

/**
 * 统一云同步与多账号管理器。
 *
 * - 支持 GitHub 私有仓库多账号体系（`accounts/<username>/profile.json` + `sync.json`）与标准 WebDAV 双后端；
 * - 敏感凭证经 Android Keystore AES-GCM 加密保存在独立 DataStore，绝不混入备份 JSON 或日志；
 * - 仅同步 10 张 SQLite 业务表、账号资料（昵称 + 压缩圆形头像），并支持分层双向同步跨端通用偏好。
 */
@OptIn(FlowPreview::class)
class CloudSyncManager(
    private val context: Context,
    private val repository: GlazeRepository,
    private val guardStarRepository: GuardStarRepository,
    private val backupManager: GlazeBackupManager,
    private val preferences: GlazePreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val _uiState = MutableStateFlow(CloudSyncUiState())
    val uiState: StateFlow<CloudSyncUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastAutoTriggerAt: Long = 0L

    @Volatile
    private var lastAppliedRemotePrefsUpdatedAt: Long = 0L

    @Volatile
    private var initialized: Boolean = false

    private object Keys {
        val LOGGED_IN = booleanPreferencesKey("logged_in")
        val BACKEND = stringPreferencesKey("backend")
        val USERNAME = stringPreferencesKey("username")
        val NICKNAME = stringPreferencesKey("nickname")
        val AVATAR_BASE64 = stringPreferencesKey("avatar_base64")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val GITHUB_BRANCH = stringPreferencesKey("github_branch")
        val GITHUB_TOKEN_ENC = stringPreferencesKey("github_token_enc")
        val GITEE_REPO = stringPreferencesKey("gitee_repo")
        val GITEE_BRANCH = stringPreferencesKey("gitee_branch")
        val GITEE_TOKEN_ENC = stringPreferencesKey("gitee_token_enc")
        val WEBDAV_URL = stringPreferencesKey("webdav_url")
        val WEBDAV_USER = stringPreferencesKey("webdav_user")
        val WEBDAV_PASS_ENC = stringPreferencesKey("webdav_pass_enc")
        val ACCOUNT_PASS_SALT = stringPreferencesKey("account_pass_salt")
        val ACCOUNT_PASS_HASH = stringPreferencesKey("account_pass_hash")
        val PROFILE_UPDATED_AT = longPreferencesKey("profile_updated_at")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val SYNC_PREFS_ENABLED = booleanPreferencesKey("sync_prefs_enabled")
        val LAST_PREFS_SYNC_AT = longPreferencesKey("last_prefs_sync_at")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val LAST_SYNC_MESSAGE = stringPreferencesKey("last_sync_message")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
    }

    init {
        scope.launch {
            ensureLoaded()
            repository.dataChangeTick
                .drop(1)
                .debounce(5_000L)
                .collect {
                    val state = _uiState.value
                    if (state.loggedIn && state.autoSyncEnabled && !state.syncing && isNetworkAllowed(state.wifiOnlyAutoSync)) {
                        syncNow(SyncMode.MERGE, silent = true)
                    }
                }
        }
        scope.launch {
            ensureLoaded()
            guardStarRepository.dataChangeTick
                .drop(1)
                .debounce(6_000L)
                .collect {
                    val state = _uiState.value
                    if (state.loggedIn && state.autoSyncEnabled && !state.syncing && isNetworkAllowed(state.wifiOnlyAutoSync)) {
                        syncNow(SyncMode.MERGE, silent = true)
                    }
                }
        }
        scope.launch {
            ensureLoaded()
            preferences.sharedPrefsUpdatedAtFlow
                .drop(1)
                .debounce(5_000L)
                .collect { updatedAt ->
                    if (updatedAt == 0L || updatedAt == lastAppliedRemotePrefsUpdatedAt) return@collect
                    val state = _uiState.value
                    if (
                        state.loggedIn &&
                        state.autoSyncEnabled &&
                        state.syncPreferencesEnabled &&
                        !state.syncing &&
                        isNetworkAllowed(state.wifiOnlyAutoSync)
                    ) {
                        syncNow(SyncMode.MERGE, silent = true)
                    }
                }
        }
    }

    suspend fun ensureLoaded() {
        if (initialized) return
        val prefs = context.glazeSyncDataStore.data.first()
        _uiState.value = prefs.toUiState()
        initialized = true
    }

    private fun Preferences.toUiState(): CloudSyncUiState {
        val rawBackend = this[Keys.BACKEND]?.let { runCatching { SyncBackendType.valueOf(it) }.getOrNull() }
        val backend = when (rawBackend) {
            SyncBackendType.GITHUB, SyncBackendType.GITEE -> rawBackend
            else -> SyncBackendType.GITEE
        }
        return CloudSyncUiState(
            loaded = true,
            loggedIn = this[Keys.LOGGED_IN] ?: false,
            backend = backend,
            username = this[Keys.USERNAME].orEmpty(),
            nickname = this[Keys.NICKNAME].orEmpty(),
            avatarBase64 = this[Keys.AVATAR_BASE64].orEmpty(),
            githubRepo = this[Keys.GITHUB_REPO]?.ifBlank { CloudSyncUiState.DEFAULT_GITHUB_REPO }
                ?: CloudSyncUiState.DEFAULT_GITHUB_REPO,
            githubBranch = this[Keys.GITHUB_BRANCH]?.ifBlank { CloudSyncUiState.DEFAULT_GITHUB_BRANCH }
                ?: CloudSyncUiState.DEFAULT_GITHUB_BRANCH,
            giteeRepo = this[Keys.GITEE_REPO]?.ifBlank { CloudSyncUiState.DEFAULT_GITEE_REPO }
                ?: CloudSyncUiState.DEFAULT_GITEE_REPO,
            giteeBranch = this[Keys.GITEE_BRANCH]?.ifBlank { CloudSyncUiState.DEFAULT_GITEE_BRANCH }
                ?: CloudSyncUiState.DEFAULT_GITEE_BRANCH,
            webDavUrl = this[Keys.WEBDAV_URL].orEmpty(),
            webDavUser = this[Keys.WEBDAV_USER].orEmpty(),
            autoSyncEnabled = this[Keys.AUTO_SYNC] ?: true,
            wifiOnlyAutoSync = this[Keys.WIFI_ONLY] ?: false,
            syncPreferencesEnabled = this[Keys.SYNC_PREFS_ENABLED] ?: true,
            lastPrefsSyncAt = this[Keys.LAST_PREFS_SYNC_AT] ?: 0L,
            syncing = _uiState.value.syncing,
            lastSyncAt = this[Keys.LAST_SYNC_AT] ?: 0L,
            lastSyncMessage = this[Keys.LAST_SYNC_MESSAGE].orEmpty(),
            lastSyncError = this[Keys.LAST_SYNC_ERROR].orEmpty(),
            profileUpdatedAt = this[Keys.PROFILE_UPDATED_AT] ?: 0L,
        )
    }

    private suspend fun editPrefs(block: (MutablePreferences) -> Unit) {
        context.glazeSyncDataStore.edit(block)
        val refreshed = context.glazeSyncDataStore.data.first().toUiState()
        _uiState.value = refreshed.copy(syncing = _uiState.value.syncing)
    }

    fun onAppForeground() = maybeTriggerLifecycleSync()

    fun onAppBackground() = maybeTriggerLifecycleSync()

    private fun maybeTriggerLifecycleSync() {
        val now = nowMillis()
        if (now - lastAutoTriggerAt < 30_000L) return
        scope.launch {
            ensureLoaded()
            val state = _uiState.value
            if (!state.loggedIn || !state.autoSyncEnabled || state.syncing) return@launch
            if (!isNetworkAllowed(state.wifiOnlyAutoSync)) return@launch
            lastAutoTriggerAt = now
            syncNow(SyncMode.MERGE, silent = true)
        }
    }

    private fun isNetworkAllowed(wifiOnly: Boolean): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
        return if (wifiOnly) caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) else true
    }

    private fun normalizeUsername(raw: String): String {
        val cleaned = raw.trim().lowercase()
        require(cleaned.matches(Regex("^[a-z0-9_-]{2,24}$"))) {
            "用户名需为 2～24 位字母、数字、下划线或短横线"
        }
        return cleaned
    }

    private fun resolveGitHubToken(input: String): String =
        input.trim().ifEmpty { BuildConfig.BUILTIN_GITHUB_TOKEN }

    private fun resolveGiteeToken(input: String): String =
        input.trim().ifEmpty { BuildConfig.BUILTIN_GITEE_TOKEN }

    private fun buildAdapter(
        backend: SyncBackendType,
        githubRepo: String,
        githubBranch: String,
        githubToken: String,
        giteeRepo: String,
        giteeBranch: String,
        giteeToken: String,
        webDavUrl: String,
        webDavUser: String,
        webDavPass: String,
    ): CloudStorageAdapter = when (backend) {
        SyncBackendType.GITHUB -> GitHubStorageAdapter(
            githubRepo,
            githubBranch,
            resolveGitHubToken(githubToken),
        )
        SyncBackendType.GITEE -> GiteeStorageAdapter(
            giteeRepo,
            giteeBranch,
            resolveGiteeToken(giteeToken),
        )
        SyncBackendType.WEBDAV -> WebDavStorageAdapter(webDavUrl, webDavUser, webDavPass)
    }

    private fun normalizeBackend(backend: SyncBackendType): SyncBackendType =
        when (backend) {
            SyncBackendType.GITHUB, SyncBackendType.GITEE -> backend
            SyncBackendType.WEBDAV -> SyncBackendType.GITEE
        }

    private fun buildBuiltInAdapter(backend: SyncBackendType): CloudStorageAdapter =
        when (normalizeBackend(backend)) {
            SyncBackendType.GITHUB -> GitHubStorageAdapter(
                CloudSyncUiState.DEFAULT_GITHUB_REPO,
                CloudSyncUiState.DEFAULT_GITHUB_BRANCH,
                BuildConfig.BUILTIN_GITHUB_TOKEN,
            )
            else -> GiteeStorageAdapter(
                CloudSyncUiState.DEFAULT_GITEE_REPO,
                CloudSyncUiState.DEFAULT_GITEE_BRANCH,
                BuildConfig.BUILTIN_GITEE_TOKEN,
            )
        }

    private suspend fun buildCurrentAdapter(): CloudStorageAdapter {
        val prefs = context.glazeSyncDataStore.data.first()
        val rawBackend = prefs[Keys.BACKEND]?.let { runCatching { SyncBackendType.valueOf(it) }.getOrNull() }
        val backend = normalizeBackend(rawBackend ?: SyncBackendType.GITEE)
        return when (backend) {
            SyncBackendType.GITHUB -> GitHubStorageAdapter(
                CloudSyncUiState.DEFAULT_GITHUB_REPO,
                CloudSyncUiState.DEFAULT_GITHUB_BRANCH,
                BuildConfig.BUILTIN_GITHUB_TOKEN.ifBlank {
                    SyncCrypto.decryptLocal(prefs[Keys.GITHUB_TOKEN_ENC].orEmpty())
                },
            )
            else -> GiteeStorageAdapter(
                CloudSyncUiState.DEFAULT_GITEE_REPO,
                CloudSyncUiState.DEFAULT_GITEE_BRANCH,
                BuildConfig.BUILTIN_GITEE_TOKEN.ifBlank {
                    SyncCrypto.decryptLocal(prefs[Keys.GITEE_TOKEN_ENC].orEmpty())
                },
            )
        }
    }

    private fun profilePath(username: String) = "accounts/$username/profile.json"
    private fun syncDataPath(username: String) = "accounts/$username/sync.json"
    private fun preferencesPath(username: String) = "accounts/$username/preferences.json"

    suspend fun testConnection(backend: SyncBackendType): Result<String> = runCatching {
        buildBuiltInAdapter(backend).testConnection().getOrThrow()
    }

    suspend fun testConnection(
        backend: SyncBackendType,
        githubRepo: String,
        githubBranch: String,
        githubToken: String,
        giteeRepo: String,
        giteeBranch: String,
        giteeToken: String,
        webDavUrl: String,
        webDavUser: String,
        webDavPass: String,
    ): Result<String> = testConnection(backend)

    suspend fun testCurrentConnection(): Result<String> = runCatching {
        ensureLoaded()
        buildCurrentAdapter().testConnection().getOrThrow()
    }

    /** 已登录状态下快速切换同步线路（仅支持 Gitee / GitHub），先验连通再落盘避免切错断联。 */
    suspend fun switchBackend(target: SyncBackendType): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensureLoaded()
            val normalized = normalizeBackend(target)
            buildBuiltInAdapter(normalized).testConnection().getOrThrow()
            editPrefs { p ->
                p[Keys.BACKEND] = normalized.name
                p[Keys.GITHUB_REPO] = CloudSyncUiState.DEFAULT_GITHUB_REPO
                p[Keys.GITHUB_BRANCH] = CloudSyncUiState.DEFAULT_GITHUB_BRANCH
                p[Keys.GITEE_REPO] = CloudSyncUiState.DEFAULT_GITEE_REPO
                p[Keys.GITEE_BRANCH] = CloudSyncUiState.DEFAULT_GITEE_BRANCH
                p[Keys.LAST_SYNC_ERROR] = ""
                p[Keys.LAST_SYNC_MESSAGE] = "已切换至 ${normalized.label} 线路"
            }
            "已切换至 ${normalized.label} 同步线路"
        }
    }

    suspend fun registerAccount(
        backend: SyncBackendType,
        rawUsername: String,
        rawNickname: String,
        password: String,
    ): Result<SyncResult> = registerAccount(
        backend = backend,
        githubRepo = CloudSyncUiState.DEFAULT_GITHUB_REPO,
        githubBranch = CloudSyncUiState.DEFAULT_GITHUB_BRANCH,
        githubToken = BuildConfig.BUILTIN_GITHUB_TOKEN,
        giteeRepo = CloudSyncUiState.DEFAULT_GITEE_REPO,
        giteeBranch = CloudSyncUiState.DEFAULT_GITEE_BRANCH,
        giteeToken = BuildConfig.BUILTIN_GITEE_TOKEN,
        webDavUrl = "",
        webDavUser = "",
        webDavPass = "",
        rawUsername = rawUsername,
        rawNickname = rawNickname,
        password = password,
    )

    suspend fun loginAccount(
        backend: SyncBackendType,
        rawUsername: String,
        password: String,
    ): Result<SyncResult> = loginAccount(
        backend = backend,
        githubRepo = CloudSyncUiState.DEFAULT_GITHUB_REPO,
        githubBranch = CloudSyncUiState.DEFAULT_GITHUB_BRANCH,
        githubToken = BuildConfig.BUILTIN_GITHUB_TOKEN,
        giteeRepo = CloudSyncUiState.DEFAULT_GITEE_REPO,
        giteeBranch = CloudSyncUiState.DEFAULT_GITEE_BRANCH,
        giteeToken = BuildConfig.BUILTIN_GITEE_TOKEN,
        webDavUrl = "",
        webDavUser = "",
        webDavPass = "",
        rawUsername = rawUsername,
        password = password,
    )

    suspend fun registerAccount(
        backend: SyncBackendType,
        githubRepo: String,
        githubBranch: String,
        githubToken: String,
        giteeRepo: String,
        giteeBranch: String,
        giteeToken: String,
        webDavUrl: String,
        webDavUser: String,
        webDavPass: String,
        rawUsername: String,
        rawNickname: String,
        password: String,
    ): Result<SyncResult> = runCatching {
        val username = normalizeUsername(rawUsername)
        val nickname = rawNickname.trim().ifEmpty { username }
        require(password.length >= 4) { "账号密码至少需要 4 位字符" }

        val adapter = buildAdapter(
            backend = backend,
            githubRepo = githubRepo,
            githubBranch = githubBranch,
            githubToken = githubToken,
            giteeRepo = giteeRepo,
            giteeBranch = giteeBranch,
            giteeToken = giteeToken,
            webDavUrl = webDavUrl,
            webDavUser = webDavUser,
            webDavPass = webDavPass,
        )
        adapter.testConnection().exceptionOrNull()?.let { throw it }

        val existing = adapter.readFile(profilePath(username))
        if (existing != null) {
            throw IllegalStateException("账号 @$username 已存在，请直接切换至「账号登录」")
        }

        val (salt, hash) = SyncCrypto.hashPassword(password)
        val now = nowMillis()
        val profile = CloudAccountProfile(
            username = username,
            nickname = nickname,
            avatarBase64 = "",
            saltBase64 = salt,
            passwordHashBase64 = hash,
            createdAt = now,
            updatedAt = now,
        )
        adapter.writeFile(
            relativePath = profilePath(username),
            content = json.encodeToString(profile),
            expectedRevision = null,
            commitMessage = "sync: register account $username",
        )

        editPrefs { p ->
            p[Keys.LOGGED_IN] = true
            p[Keys.BACKEND] = backend.name
            p[Keys.USERNAME] = username
            p[Keys.NICKNAME] = nickname
            p[Keys.AVATAR_BASE64] = ""
            p[Keys.GITHUB_REPO] = githubRepo.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITHUB_REPO }
            p[Keys.GITHUB_BRANCH] = githubBranch.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITHUB_BRANCH }
            p[Keys.GITHUB_TOKEN_ENC] = if (backend == SyncBackendType.GITHUB) {
                SyncCrypto.encryptLocal(resolveGitHubToken(githubToken))
            } else ""
            p[Keys.GITEE_REPO] = giteeRepo.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITEE_REPO }
            p[Keys.GITEE_BRANCH] = giteeBranch.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITEE_BRANCH }
            p[Keys.GITEE_TOKEN_ENC] = if (backend == SyncBackendType.GITEE) {
                SyncCrypto.encryptLocal(resolveGiteeToken(giteeToken))
            } else ""
            p[Keys.WEBDAV_URL] = webDavUrl.trim().trimEnd('/')
            p[Keys.WEBDAV_USER] = webDavUser.trim()
            p[Keys.WEBDAV_PASS_ENC] = if (backend == SyncBackendType.WEBDAV) SyncCrypto.encryptLocal(webDavPass) else ""
            p[Keys.ACCOUNT_PASS_SALT] = salt
            p[Keys.ACCOUNT_PASS_HASH] = hash
            p[Keys.PROFILE_UPDATED_AT] = now
            p[Keys.LAST_SYNC_ERROR] = ""
            p[Keys.LAST_SYNC_MESSAGE] = "注册成功，正在初始化同步…"
        }

        syncNow(SyncMode.MERGE, silent = false).getOrThrow()
    }

    suspend fun loginAccount(
        backend: SyncBackendType,
        githubRepo: String,
        githubBranch: String,
        githubToken: String,
        giteeRepo: String,
        giteeBranch: String,
        giteeToken: String,
        webDavUrl: String,
        webDavUser: String,
        webDavPass: String,
        rawUsername: String,
        password: String,
    ): Result<SyncResult> = runCatching {
        val username = normalizeUsername(rawUsername)
        require(password.isNotEmpty()) { "请输入账号密码" }

        val adapter = buildAdapter(
            backend = backend,
            githubRepo = githubRepo,
            githubBranch = githubBranch,
            githubToken = githubToken,
            giteeRepo = giteeRepo,
            giteeBranch = giteeBranch,
            giteeToken = giteeToken,
            webDavUrl = webDavUrl,
            webDavUser = webDavUser,
            webDavPass = webDavPass,
        )
        adapter.testConnection().exceptionOrNull()?.let { throw it }

        val profileFile = adapter.readFile(profilePath(username))
            ?: throw IllegalStateException("云端未找到账号 @$username，请先注册")
        val profile = json.decodeFromString<CloudAccountProfile>(profileFile.content)
        if (!SyncCrypto.verifyPassword(password, profile.saltBase64, profile.passwordHashBase64)) {
            throw IllegalStateException("账号密码不正确")
        }

        editPrefs { p ->
            p[Keys.LOGGED_IN] = true
            p[Keys.BACKEND] = backend.name
            p[Keys.USERNAME] = profile.username
            p[Keys.NICKNAME] = profile.nickname.ifBlank { profile.username }
            p[Keys.AVATAR_BASE64] = profile.avatarBase64
            p[Keys.GITHUB_REPO] = githubRepo.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITHUB_REPO }
            p[Keys.GITHUB_BRANCH] = githubBranch.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITHUB_BRANCH }
            p[Keys.GITHUB_TOKEN_ENC] = if (backend == SyncBackendType.GITHUB) {
                SyncCrypto.encryptLocal(resolveGitHubToken(githubToken))
            } else ""
            p[Keys.GITEE_REPO] = giteeRepo.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITEE_REPO }
            p[Keys.GITEE_BRANCH] = giteeBranch.trim().ifEmpty { CloudSyncUiState.DEFAULT_GITEE_BRANCH }
            p[Keys.GITEE_TOKEN_ENC] = if (backend == SyncBackendType.GITEE) {
                SyncCrypto.encryptLocal(resolveGiteeToken(giteeToken))
            } else ""
            p[Keys.WEBDAV_URL] = webDavUrl.trim().trimEnd('/')
            p[Keys.WEBDAV_USER] = webDavUser.trim()
            p[Keys.WEBDAV_PASS_ENC] = if (backend == SyncBackendType.WEBDAV) SyncCrypto.encryptLocal(webDavPass) else ""
            p[Keys.ACCOUNT_PASS_SALT] = profile.saltBase64
            p[Keys.ACCOUNT_PASS_HASH] = profile.passwordHashBase64
            p[Keys.PROFILE_UPDATED_AT] = profile.updatedAt
            p[Keys.LAST_SYNC_ERROR] = ""
            p[Keys.LAST_SYNC_MESSAGE] = "登录成功，正在同步…"
        }

        syncNow(SyncMode.MERGE, silent = false).getOrThrow()
    }

    suspend fun loginWithTransferCode(transferCode: String, password: String): Result<SyncResult> = runCatching {
        require(password.isNotEmpty()) { "请输入账号密码以解密口令" }
        val payloadJson = SyncCrypto.decodeTransferCode(transferCode, password)
        val payload = json.decodeFromString<TransferAuthPayload>(payloadJson)
        loginAccount(
            backend = payload.backend,
            githubRepo = payload.githubRepo,
            githubBranch = payload.githubBranch,
            githubToken = payload.githubToken,
            giteeRepo = payload.giteeRepo,
            giteeBranch = payload.giteeBranch,
            giteeToken = payload.giteeToken,
            webDavUrl = payload.webDavUrl,
            webDavUser = payload.webDavUser,
            webDavPass = payload.webDavPass,
            rawUsername = payload.username,
            password = password,
        ).getOrThrow()
    }

    suspend fun generateTransferCode(password: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensureLoaded()
            val prefs = context.glazeSyncDataStore.data.first()
            require(prefs[Keys.LOGGED_IN] == true) { "当前未登录账号" }
            val salt = prefs[Keys.ACCOUNT_PASS_SALT].orEmpty()
            val hash = prefs[Keys.ACCOUNT_PASS_HASH].orEmpty()
            if (!SyncCrypto.verifyPassword(password, salt, hash)) {
                throw IllegalStateException("账号密码验证失败")
            }
            val backend = prefs[Keys.BACKEND]?.let { runCatching { SyncBackendType.valueOf(it) }.getOrNull() }
                ?: SyncBackendType.GITEE
            val payload = TransferAuthPayload(
                backend = backend,
                username = prefs[Keys.USERNAME].orEmpty(),
                githubRepo = prefs[Keys.GITHUB_REPO].orEmpty(),
                githubBranch = prefs[Keys.GITHUB_BRANCH].orEmpty(),
                githubToken = resolveGitHubToken(SyncCrypto.decryptLocal(prefs[Keys.GITHUB_TOKEN_ENC].orEmpty())),
                giteeRepo = prefs[Keys.GITEE_REPO].orEmpty(),
                giteeBranch = prefs[Keys.GITEE_BRANCH].orEmpty(),
                giteeToken = resolveGiteeToken(SyncCrypto.decryptLocal(prefs[Keys.GITEE_TOKEN_ENC].orEmpty())),
                webDavUrl = prefs[Keys.WEBDAV_URL].orEmpty(),
                webDavUser = prefs[Keys.WEBDAV_USER].orEmpty(),
                webDavPass = SyncCrypto.decryptLocal(prefs[Keys.WEBDAV_PASS_ENC].orEmpty()),
            )
            SyncCrypto.encodeTransferCode(json.encodeToString(payload), password)
        }
    }

    suspend fun updateProfile(
        newNickname: String? = null,
        newAvatarBase64: String? = null,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            ensureLoaded()
            val prefs = context.glazeSyncDataStore.data.first()
            require(prefs[Keys.LOGGED_IN] == true) { "请先登录账号" }
            val username = prefs[Keys.USERNAME].orEmpty()
            val nickname = (newNickname ?: prefs[Keys.NICKNAME].orEmpty()).trim().ifEmpty { username }
            val avatar = newAvatarBase64 ?: prefs[Keys.AVATAR_BASE64].orEmpty()
            val now = nowMillis()

            val adapter = buildCurrentAdapter()
            val remoteFile = adapter.readFile(profilePath(username))
            val existingRemote = remoteFile?.let {
                runCatching { json.decodeFromString<CloudAccountProfile>(it.content) }.getOrNull()
            }
            val profile = CloudAccountProfile(
                username = username,
                nickname = nickname,
                avatarBase64 = avatar,
                saltBase64 = existingRemote?.saltBase64 ?: prefs[Keys.ACCOUNT_PASS_SALT].orEmpty(),
                passwordHashBase64 = existingRemote?.passwordHashBase64 ?: prefs[Keys.ACCOUNT_PASS_HASH].orEmpty(),
                createdAt = existingRemote?.createdAt ?: now,
                updatedAt = now,
            )
            adapter.writeFile(
                relativePath = profilePath(username),
                content = json.encodeToString(profile),
                expectedRevision = remoteFile?.revision,
                commitMessage = "sync: update profile $username",
            )
            editPrefs { p ->
                p[Keys.NICKNAME] = nickname
                p[Keys.AVATAR_BASE64] = avatar
                p[Keys.PROFILE_UPDATED_AT] = now
            }
        }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) = editPrefs { it[Keys.AUTO_SYNC] = enabled }

    suspend fun setWifiOnlyAutoSync(enabled: Boolean) = editPrefs { it[Keys.WIFI_ONLY] = enabled }

    suspend fun setSyncPreferencesEnabled(enabled: Boolean) = editPrefs { it[Keys.SYNC_PREFS_ENABLED] = enabled }

    /** 一键将包含设备专属项在内的全部设置推送至云端。 */
    suspend fun pushAllPreferencesIncludingDevice(): Result<String> = withContext(Dispatchers.IO) {
        ensureLoaded()
        if (!syncMutex.tryLock()) {
            return@withContext Result.failure(IllegalStateException("正在同步中，请稍候"))
        }
        _uiState.value = _uiState.value.copy(syncing = true, lastSyncError = "")
        try {
            val prefs = context.glazeSyncDataStore.data.first()
            require(prefs[Keys.LOGGED_IN] == true) { "当前未登录云同步账号" }
            val username = prefs[Keys.USERNAME].orEmpty()
            val adapter = buildCurrentAdapter()
            val remoteFile = adapter.readFile(preferencesPath(username))
            val now = nowMillis()
            val payload = preferences.exportPreferencePayload(includeDevice = true).copy(
                updatedAt = now,
                deviceUpdatedAt = now,
            )
            adapter.writeFile(
                relativePath = preferencesPath(username),
                content = json.encodeToString(payload),
                expectedRevision = remoteFile?.revision,
                commitMessage = "sync: force push all preferences for $username",
            )
            val msg = "已推送全部设置（含设备专属）至云端"
            editPrefs { p ->
                p[Keys.LAST_PREFS_SYNC_AT] = now
                p[Keys.LAST_SYNC_MESSAGE] = msg
                p[Keys.LAST_SYNC_ERROR] = ""
            }
            Result.success(msg)
        } catch (err: Throwable) {
            val msg = err.message ?: err.javaClass.simpleName
            editPrefs { p -> p[Keys.LAST_SYNC_ERROR] = msg }
            Result.failure(err)
        } finally {
            _uiState.value = _uiState.value.copy(syncing = false)
            syncMutex.unlock()
        }
    }

    /** 一键从云端拉取全部设置（含设备专属项）并应用到本机。 */
    suspend fun pullAllPreferencesIncludingDevice(): Result<String> = withContext(Dispatchers.IO) {
        ensureLoaded()
        if (!syncMutex.tryLock()) {
            return@withContext Result.failure(IllegalStateException("正在同步中，请稍候"))
        }
        _uiState.value = _uiState.value.copy(syncing = true, lastSyncError = "")
        try {
            val prefs = context.glazeSyncDataStore.data.first()
            require(prefs[Keys.LOGGED_IN] == true) { "当前未登录云同步账号" }
            val username = prefs[Keys.USERNAME].orEmpty()
            val adapter = buildCurrentAdapter()
            val remoteFile = adapter.readFile(preferencesPath(username))
                ?: throw IllegalStateException("云端暂无偏好设置快照")
            val remotePayload = json.decodeFromString<PreferenceSyncPayload>(remoteFile.content)
            val hasDevice = remotePayload.device != null
            lastAppliedRemotePrefsUpdatedAt = remotePayload.updatedAt.takeIf { it > 0L } ?: nowMillis()
            preferences.applyPreferencePayload(
                payload = remotePayload.copy(updatedAt = lastAppliedRemotePrefsUpdatedAt),
                includeDevice = hasDevice,
            )
            val now = nowMillis()
            val msg = if (hasDevice) {
                "已从云端拉取全部设置（含设备专属）"
            } else {
                "已拉取跨端通用偏好（云端暂无设备专属快照）"
            }
            editPrefs { p ->
                p[Keys.LAST_PREFS_SYNC_AT] = now
                p[Keys.LAST_SYNC_MESSAGE] = msg
                p[Keys.LAST_SYNC_ERROR] = ""
            }
            Result.success(msg)
        } catch (err: Throwable) {
            val msg = err.message ?: err.javaClass.simpleName
            editPrefs { p -> p[Keys.LAST_SYNC_ERROR] = msg }
            Result.failure(err)
        } finally {
            _uiState.value = _uiState.value.copy(syncing = false)
            syncMutex.unlock()
        }
    }

    suspend fun logout() {
        editPrefs { p ->
            p[Keys.LOGGED_IN] = false
            p[Keys.USERNAME] = ""
            p[Keys.NICKNAME] = ""
            p[Keys.AVATAR_BASE64] = ""
            p[Keys.GITHUB_TOKEN_ENC] = ""
            p[Keys.GITEE_TOKEN_ENC] = ""
            p[Keys.WEBDAV_PASS_ENC] = ""
            p[Keys.ACCOUNT_PASS_SALT] = ""
            p[Keys.ACCOUNT_PASS_HASH] = ""
            p[Keys.PROFILE_UPDATED_AT] = 0L
            p[Keys.LAST_SYNC_AT] = 0L
            p[Keys.LAST_SYNC_MESSAGE] = ""
            p[Keys.LAST_SYNC_ERROR] = ""
        }
    }

    /** 执行云端同步（默认双向时间戳合并，支持并发串行锁与冲突重试）。 */
    suspend fun syncNow(
        mode: SyncMode = SyncMode.MERGE,
        silent: Boolean = false,
    ): Result<SyncResult> = withContext(Dispatchers.IO) {
        ensureLoaded()
        if (!syncMutex.tryLock()) {
            return@withContext Result.failure(IllegalStateException("正在同步中，请稍候"))
        }
        _uiState.value = _uiState.value.copy(syncing = true, lastSyncError = "")
        try {
            val prefs = context.glazeSyncDataStore.data.first()
            require(prefs[Keys.LOGGED_IN] == true) { "当前未登录云同步账号" }
            val username = prefs[Keys.USERNAME].orEmpty()
            val adapter = buildCurrentAdapter()

            var lastError: Throwable? = null
            for (attempt in 0..1) {
                try {
                    // 1. 同步账号资料（昵称与圆形头像）
                    val remoteProfileFile = adapter.readFile(profilePath(username))
                    val localProfileUpdated = prefs[Keys.PROFILE_UPDATED_AT] ?: 0L
                    if (remoteProfileFile != null) {
                        val remoteProfile = runCatching {
                            json.decodeFromString<CloudAccountProfile>(remoteProfileFile.content)
                        }.getOrNull()
                        if (remoteProfile != null && remoteProfile.updatedAt > localProfileUpdated) {
                            editPrefs { p ->
                                p[Keys.NICKNAME] = remoteProfile.nickname.ifBlank { username }
                                p[Keys.AVATAR_BASE64] = remoteProfile.avatarBase64
                                p[Keys.PROFILE_UPDATED_AT] = remoteProfile.updatedAt
                            }
                        }
                    }

                    // 2. 读取远端业务数据快照
                    val remoteDataFile = adapter.readFile(syncDataPath(username))
                    val remoteSnap = remoteDataFile?.let {
                        json.decodeFromString<GlazeBackupSnapshot>(it.content)
                    }

                    var appliedLocal = 0
                    var uploadedRemote = false
                    val finalSnap: GlazeBackupSnapshot

                    when (mode) {
                        SyncMode.MERGE -> {
                            if (remoteSnap != null) {
                                appliedLocal = backupManager.applyFullSnapshot19(remoteSnap, mergeMode = true)
                                backupManager.rescheduleAllReminders()
                            }
                            val mergedSnap = backupManager.readFullSnapshot19()
                            val needUpload = remoteSnap == null || !snapshotsDataEqual(remoteSnap, mergedSnap)
                            if (needUpload) {
                                adapter.writeFile(
                                    relativePath = syncDataPath(username),
                                    content = json.encodeToString(mergedSnap),
                                    expectedRevision = remoteDataFile?.revision,
                                    commitMessage = "sync: merge 19-table data for $username",
                                )
                                uploadedRemote = true
                            }
                            finalSnap = mergedSnap
                        }

                        SyncMode.FORCE_PUSH_LOCAL -> {
                            val localSnap = backupManager.readFullSnapshot19()
                            adapter.writeFile(
                                relativePath = syncDataPath(username),
                                content = json.encodeToString(localSnap),
                                expectedRevision = remoteDataFile?.revision,
                                commitMessage = "sync: force push local for $username",
                            )
                            uploadedRemote = true
                            finalSnap = localSnap
                        }

                        SyncMode.FORCE_PULL_REMOTE -> {
                            require(remoteSnap != null) { "云端暂无可拉取的数据备份" }
                            appliedLocal = backupManager.applyFullSnapshot19(remoteSnap, mergeMode = false)
                            backupManager.rescheduleAllReminders()
                            finalSnap = remoteSnap
                        }
                    }

                    // 3. 分层同步跨端通用偏好（不覆盖本机设备专属材质/极光/侧栏）
                    var prefsSynced = false
                    val syncPrefsOn = prefs[Keys.SYNC_PREFS_ENABLED] ?: true
                    if (syncPrefsOn) {
                        val remotePrefsFile = adapter.readFile(preferencesPath(username))
                        val remotePrefs = remotePrefsFile?.let {
                            runCatching { json.decodeFromString<PreferenceSyncPayload>(it.content) }.getOrNull()
                        }
                        val localPrefs = preferences.exportPreferencePayload(includeDevice = false)
                        when (mode) {
                            SyncMode.MERGE -> {
                                when {
                                    remotePrefs == null -> {
                                        val upload = localPrefs.copy(
                                            updatedAt = localPrefs.updatedAt.takeIf { it > 0L } ?: nowMillis(),
                                        )
                                        adapter.writeFile(
                                            relativePath = preferencesPath(username),
                                            content = json.encodeToString(upload),
                                            expectedRevision = null,
                                            commitMessage = "sync: init shared preferences for $username",
                                        )
                                        prefsSynced = true
                                    }
                                    remotePrefs.updatedAt > localPrefs.updatedAt && remotePrefs.shared != localPrefs.shared -> {
                                        lastAppliedRemotePrefsUpdatedAt = remotePrefs.updatedAt
                                        preferences.applyPreferencePayload(remotePrefs, includeDevice = false)
                                        prefsSynced = true
                                    }
                                    localPrefs.updatedAt > remotePrefs.updatedAt && remotePrefs.shared != localPrefs.shared -> {
                                        val upload = localPrefs.copy(
                                            device = remotePrefs.device,
                                            deviceUpdatedAt = remotePrefs.deviceUpdatedAt,
                                        )
                                        adapter.writeFile(
                                            relativePath = preferencesPath(username),
                                            content = json.encodeToString(upload),
                                            expectedRevision = remotePrefsFile.revision,
                                            commitMessage = "sync: merge shared preferences for $username",
                                        )
                                        prefsSynced = true
                                    }
                                }
                            }
                            SyncMode.FORCE_PUSH_LOCAL -> {
                                val upload = localPrefs.copy(
                                    updatedAt = nowMillis(),
                                    device = remotePrefs?.device,
                                    deviceUpdatedAt = remotePrefs?.deviceUpdatedAt ?: 0L,
                                )
                                adapter.writeFile(
                                    relativePath = preferencesPath(username),
                                    content = json.encodeToString(upload),
                                    expectedRevision = remotePrefsFile?.revision,
                                    commitMessage = "sync: force push shared preferences for $username",
                                )
                                prefsSynced = true
                            }
                            SyncMode.FORCE_PULL_REMOTE -> {
                                if (remotePrefs != null) {
                                    lastAppliedRemotePrefsUpdatedAt = remotePrefs.updatedAt.takeIf { it > 0L } ?: nowMillis()
                                    preferences.applyPreferencePayload(
                                        remotePrefs.copy(updatedAt = lastAppliedRemotePrefsUpdatedAt),
                                        includeDevice = false,
                                    )
                                    prefsSynced = true
                                }
                            }
                        }
                    }

                    val total = finalSnap.recordCount()
                    val now = nowMillis()
                    val baseSummary = when (mode) {
                        SyncMode.FORCE_PUSH_LOCAL -> "已用本地覆盖云端（共 $total 条）"
                        SyncMode.FORCE_PULL_REMOTE -> "已用云端覆盖本地（共 $appliedLocal 条）"
                        SyncMode.MERGE -> when {
                            appliedLocal > 0 && uploadedRemote -> "已合并 $appliedLocal 条并上传云端"
                            uploadedRemote -> "已上传最新数据至云端（共 $total 条）"
                            appliedLocal > 0 -> "已从云端合并 $appliedLocal 条记录"
                            else -> "云端与本地已是最新一致"
                        }
                    }
                    val summary = if (prefsSynced) "$baseSummary · 跨端偏好已同步" else baseSummary
                    editPrefs { p ->
                        p[Keys.LAST_SYNC_AT] = now
                        if (prefsSynced) p[Keys.LAST_PREFS_SYNC_AT] = now
                        p[Keys.LAST_SYNC_MESSAGE] = summary
                        p[Keys.LAST_SYNC_ERROR] = ""
                    }
                    return@withContext Result.success(
                        SyncResult(
                            appliedLocalCount = appliedLocal,
                            uploadedRemote = uploadedRemote,
                            totalRecords = total,
                            syncedAt = now,
                            summary = summary,
                            preferencesSynced = prefsSynced,
                        ),
                    )
                } catch (conflict: SyncConflictException) {
                    lastError = conflict
                    if (attempt == 1) throw conflict
                }
            }
            throw (lastError ?: IllegalStateException("同步失败"))
        } catch (err: Throwable) {
            val msg = err.message ?: err.javaClass.simpleName
            if (!silent || _uiState.value.lastSyncError != msg) {
                editPrefs { p -> p[Keys.LAST_SYNC_ERROR] = msg }
            }
            Result.failure(err)
        } finally {
            _uiState.value = _uiState.value.copy(syncing = false)
            syncMutex.unlock()
        }
    }

    /** 忽略导出时间戳与版本号，仅比较 8 张业务表内容是否完全一致。 */
    private fun snapshotsDataEqual(a: GlazeBackupSnapshot, b: GlazeBackupSnapshot): Boolean {
        val normA = a.copy(exportedAt = 0L, appVersion = "")
        val normB = b.copy(exportedAt = 0L, appVersion = "")
        return json.encodeToString(normA) == json.encodeToString(normB)
    }

    private fun GlazeBackupSnapshot.recordCount(): Int =
        collections.size + todos.size + habitCheckIns.size + futureCountdowns.size +
            focusSessions.size + clockOnRecords.size + reminders.size + mottos.size +
            subtasks.size + tags.size +
            guardAppRules.size + guardSuggestedApps.size + guardTimedSchedules.size +
            guardWebsiteRules.size + guardShieldPresets.size + guardUnlockLogs.size +
            starCollectionRecords.size + starMilestoneStates.size + audioSpectrumCaches.size

    companion object {
        /** 将用户选择的图片居中裁剪并压缩为 160×160 JPEG Base64（约 10–25KB）。 */
        fun compressAvatarToBase64(context: Context, uri: Uri): String {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxDim / (sample * 2) >= 240) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: throw IllegalStateException("无法读取所选图片")

            val side = minOf(decoded.width, decoded.height)
            val cropX = (decoded.width - side) / 2
            val cropY = (decoded.height - side) / 2
            val square = Bitmap.createBitmap(decoded, cropX, cropY, side, side)
            val scaled = if (side != 160) {
                Bitmap.createScaledBitmap(square, 160, 160, true)
            } else {
                square
            }

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 78, baos)
            val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

            if (scaled !== square && scaled !== decoded) scaled.recycle()
            if (square !== decoded) square.recycle()
            decoded.recycle()
            return encoded
        }

        /** Base64 字符串解码为位图（用于头像展示）。 */
        fun decodeAvatarBitmap(base64: String): Bitmap? {
            if (base64.isBlank()) return null
            return runCatching {
                val bytes = Base64.decode(base64, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }

        /** 友好的相对时间文案。 */
        fun formatSyncTime(epochMillis: Long): String {
            if (epochMillis <= 0L) return "尚未同步"
            val diffSec = ((nowMillis() - epochMillis) / 1000L).coerceAtLeast(0L)
            return when {
                diffSec < 60L -> "刚刚已同步"
                diffSec < 3600L -> "${diffSec / 60L} 分钟前同步"
                diffSec < 86_400L -> "${diffSec / 3600L} 小时前同步"
                else -> "${diffSec / 86_400L} 天前同步"
            }
        }
    }
}
