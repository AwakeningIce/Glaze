package com.snuff.glaze.sync

import com.snuff.glaze.BuildConfig
import kotlinx.serialization.Serializable

@Serializable
enum class SyncBackendType(val label: String) {
    GITEE("Gitee"),
    GITHUB("GitHub"),
    WEBDAV("WebDAV"),
}

enum class SyncMode {
    MERGE,
    FORCE_PUSH_LOCAL,
    FORCE_PULL_REMOTE,
}

@Serializable
data class CloudAccountProfile(
    val username: String,
    val nickname: String,
    val avatarBase64: String = "",
    val saltBase64: String,
    val passwordHashBase64: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class TransferAuthPayload(
    val backend: SyncBackendType,
    val username: String,
    val githubRepo: String = "",
    val githubBranch: String = "main",
    val githubToken: String = "",
    val giteeRepo: String = "",
    val giteeBranch: String = "master",
    val giteeToken: String = "",
    val webDavUrl: String = "",
    val webDavUser: String = "",
    val webDavPass: String = "",
)

data class CloudSyncUiState(
    val loaded: Boolean = false,
    val loggedIn: Boolean = false,
    val backend: SyncBackendType = SyncBackendType.GITEE,
    val username: String = "",
    val nickname: String = "",
    val avatarBase64: String = "",
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val githubBranch: String = DEFAULT_GITHUB_BRANCH,
    val giteeRepo: String = DEFAULT_GITEE_REPO,
    val giteeBranch: String = DEFAULT_GITEE_BRANCH,
    val webDavUrl: String = "",
    val webDavUser: String = "",
    val autoSyncEnabled: Boolean = true,
    val wifiOnlyAutoSync: Boolean = false,
    val syncPreferencesEnabled: Boolean = true,
    val lastPrefsSyncAt: Long = 0L,
    val syncing: Boolean = false,
    val lastSyncAt: Long = 0L,
    val lastSyncMessage: String = "",
    val lastSyncError: String = "",
    val profileUpdatedAt: Long = 0L,
) {
    companion object {
        val DEFAULT_GITHUB_REPO: String
            get() = BuildConfig.BUILTIN_GITHUB_REPO.ifBlank { "AwakeningIce/glaze-cloud" }
        val DEFAULT_GITHUB_BRANCH: String
            get() = BuildConfig.BUILTIN_GITHUB_BRANCH.ifBlank { "main" }
        val DEFAULT_GITEE_REPO: String
            get() = BuildConfig.BUILTIN_GITEE_REPO.ifBlank { "AwakeningIce/glaze-cloud" }
        val DEFAULT_GITEE_BRANCH: String
            get() = BuildConfig.BUILTIN_GITEE_BRANCH.ifBlank { "master" }
    }
}

data class SyncResult(
    val appliedLocalCount: Int,
    val uploadedRemote: Boolean,
    val totalRecords: Int,
    val syncedAt: Long,
    val summary: String,
    val preferencesSynced: Boolean = false,
)

data class RemoteFile(
    val content: String,
    val revision: String?,
)

class SyncConflictException(message: String) : Exception(message)

interface CloudStorageAdapter {
    suspend fun testConnection(): Result<String>
    suspend fun readFile(relativePath: String): RemoteFile?
    suspend fun writeFile(
        relativePath: String,
        content: String,
        expectedRevision: String?,
        commitMessage: String,
    ): String?
}
