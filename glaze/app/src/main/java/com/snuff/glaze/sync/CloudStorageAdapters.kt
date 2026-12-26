package com.snuff.glaze.sync

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** GitHub 私有仓库 Contents API 适配器（自带 SHA 乐观锁，零服务器成本）。 */
class GitHubStorageAdapter(
    repoInput: String,
    branchInput: String,
    private val token: String,
) : CloudStorageAdapter {

    private val repo = repoInput.trim().trim('/')
    private val branch = branchInput.trim().ifEmpty { "main" }
    private val json = Json { ignoreUnknownKeys = true }

    private fun validateConfig() {
        require(repo.matches(Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$"))) {
            "仓库格式应为 owner/repo，例如 AwakeningIce/glaze-cloud"
        }
        require(token.isNotBlank()) { "请填写 GitHub 访问令牌（Token）" }
    }

    private fun encodePath(relativePath: String): String =
        relativePath.trim('/').split('/').joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }

    private fun openConn(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("Authorization", "Bearer ${token.trim()}")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Glaze-Android-Sync")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            validateConfig()
            val conn = openConn("https://api.github.com/repos/$repo", "GET")
            try {
                when (val code = conn.responseCode) {
                    in 200..299 -> {
                        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val obj = json.parseToJsonElement(text).jsonObject
                        val canPush = obj["permissions"]?.jsonObject?.get("push")?.jsonPrimitive?.booleanOrNull
                        if (canPush == false) {
                            throw IllegalStateException("Token 对该仓库没有写入权限，请勾选 Contents: Read and write")
                        }
                        val isPrivate = obj["private"]?.jsonPrimitive?.booleanOrNull == true
                        "已连通 $repo（${if (isPrivate) "私有库" else "公开库"}）"
                    }
                    401 -> throw IllegalStateException("GitHub Token 无效或已过期（HTTP 401）")
                    403 -> throw IllegalStateException("权限不足或触发速率限制（HTTP 403）")
                    404 -> throw IllegalStateException("未找到仓库 $repo 或 Token 无访问权限（HTTP 404）")
                    else -> throw IllegalStateException("连接失败（HTTP $code）")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun readFile(relativePath: String): RemoteFile? = withContext(Dispatchers.IO) {
        validateConfig()
        val encoded = encodePath(relativePath)
        val url = "https://api.github.com/repos/$repo/contents/$encoded?ref=${URLEncoder.encode(branch, "UTF-8")}"
        val conn = openConn(url, "GET")
        try {
            when (val code = conn.responseCode) {
                404 -> null
                in 200..299 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val obj = json.parseToJsonElement(body).jsonObject
                    val sha = obj["sha"]?.jsonPrimitive?.content
                    val rawContent = obj["content"]?.jsonPrimitive?.content.orEmpty()
                        .replace("\n", "")
                        .replace("\r", "")
                    val decoded = if (rawContent.isNotEmpty()) {
                        String(Base64.decode(rawContent, Base64.DEFAULT), Charsets.UTF_8)
                    } else {
                        // 大于 1MB 时 Contents API 省略 content 字段，改用 download_url 或 blob API 读取
                        val blobSha = sha ?: throw IllegalStateException("远端文件缺少校验摘要")
                        readBlob(blobSha)
                    }
                    RemoteFile(content = decoded, revision = sha)
                }
                401 -> throw IllegalStateException("GitHub Token 无效或已过期（HTTP 401）")
                403 -> throw IllegalStateException("权限不足（HTTP 403）")
                else -> throw IllegalStateException("读取远端文件失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun readBlob(sha: String): String {
        val conn = openConn("https://api.github.com/repos/$repo/git/blobs/$sha", "GET")
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("读取大文件失败（HTTP $code）")
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = json.parseToJsonElement(body).jsonObject
            val b64 = obj["content"]?.jsonPrimitive?.content.orEmpty()
                .replace("\n", "")
                .replace("\r", "")
            return String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun writeFile(
        relativePath: String,
        content: String,
        expectedRevision: String?,
        commitMessage: String,
    ): String? = withContext(Dispatchers.IO) {
        validateConfig()
        val encoded = encodePath(relativePath)
        val url = "https://api.github.com/repos/$repo/contents/$encoded"
        val b64 = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val payload = buildJsonObject {
            put("message", JsonPrimitive(commitMessage))
            put("content", JsonPrimitive(b64))
            put("branch", JsonPrimitive(branch))
            if (!expectedRevision.isNullOrBlank()) {
                put("sha", JsonPrimitive(expectedRevision))
            }
        }.toString()

        val conn = openConn(url, "PUT").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            when (val code = conn.responseCode) {
                in 200..299 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val obj = json.parseToJsonElement(body).jsonObject
                    obj["content"]?.jsonObject?.get("sha")?.jsonPrimitive?.content
                }
                409 -> throw SyncConflictException("云端文件已被其他设备更新，正在重新合并")
                401 -> throw IllegalStateException("GitHub Token 无效或已过期（HTTP 401）")
                403 -> throw IllegalStateException("写入被拒绝，请确认 Token 具备 Contents 写权限（HTTP 403）")
                422 -> throw SyncConflictException("远端版本校验不一致，正在重试合并")
                else -> throw IllegalStateException("写入云端失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }
}

/** Gitee 私有仓库 Open API v5 适配器（国内直连稳定，支持新建 POST / 更新 PUT 与 SHA 乐观锁）。 */
class GiteeStorageAdapter(
    repoInput: String,
    branchInput: String,
    private val token: String,
) : CloudStorageAdapter {

    private val repo = repoInput.trim().trim('/')
    private val branch = branchInput.trim().ifEmpty { "master" }
    private val json = Json { ignoreUnknownKeys = true }

    private fun validateConfig() {
        require(repo.matches(Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$"))) {
            "Gitee 仓库格式应为 owner/repo，例如 AwakeningIce/glaze-cloud"
        }
        require(token.isNotBlank()) { "请填写 Gitee 私人令牌" }
    }

    private fun encodePath(relativePath: String): String =
        relativePath.trim('/').split('/').joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }

    private fun openConn(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "Glaze-Android-Sync")
        }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            validateConfig()
            val encToken = URLEncoder.encode(token.trim(), "UTF-8")
            val conn = openConn("https://gitee.com/api/v5/repos/$repo?access_token=$encToken", "GET")
            try {
                when (val code = conn.responseCode) {
                    in 200..299 -> {
                        val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val obj = json.parseToJsonElement(text).jsonObject
                        val canPush = obj["permissions"]?.jsonObject?.get("push")?.jsonPrimitive?.booleanOrNull
                        if (canPush == false) {
                            throw IllegalStateException("Gitee 私人令牌对该仓库没有写入权限，请勾选 projects 权限")
                        }
                        val isPrivate = obj["private"]?.jsonPrimitive?.booleanOrNull == true
                        "已连通 Gitee $repo（${if (isPrivate) "私有库" else "公开库"}）"
                    }
                    401 -> throw IllegalStateException("Gitee 私人令牌无效或已过期（HTTP 401）")
                    403 -> throw IllegalStateException("Gitee 权限不足或触发限流（HTTP 403）")
                    404 -> throw IllegalStateException("未找到 Gitee 仓库 $repo 或令牌无访问权限（HTTP 404）")
                    else -> throw IllegalStateException("Gitee 连接失败（HTTP $code）")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun readFile(relativePath: String): RemoteFile? = withContext(Dispatchers.IO) {
        validateConfig()
        val encoded = encodePath(relativePath)
        val encToken = URLEncoder.encode(token.trim(), "UTF-8")
        val encBranch = URLEncoder.encode(branch, "UTF-8")
        val url = "https://gitee.com/api/v5/repos/$repo/contents/$encoded?access_token=$encToken&ref=$encBranch"
        val conn = openConn(url, "GET")
        try {
            when (val code = conn.responseCode) {
                404 -> null
                in 200..299 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
                    // Gitee 在文件不存在时偶尔返回 HTTP 200 + 空数组 [] 或空串
                    if (body.isEmpty() || body == "[]") return@withContext null
                    val elem = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return@withContext null
                    val obj = elem as? JsonObject ?: return@withContext null
                    val sha = obj["sha"]?.jsonPrimitive?.content
                    val rawContent = obj["content"]?.jsonPrimitive?.content.orEmpty()
                        .replace("\n", "")
                        .replace("\r", "")
                    if (rawContent.isEmpty() && sha.isNullOrBlank()) return@withContext null
                    val decoded = if (rawContent.isNotEmpty()) {
                        String(Base64.decode(rawContent, Base64.DEFAULT), Charsets.UTF_8)
                    } else {
                        ""
                    }
                    RemoteFile(content = decoded, revision = sha)
                }
                401 -> throw IllegalStateException("Gitee 私人令牌无效或已过期（HTTP 401）")
                403 -> throw IllegalStateException("Gitee 权限不足（HTTP 403）")
                else -> throw IllegalStateException("读取 Gitee 远端文件失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun writeFile(
        relativePath: String,
        content: String,
        expectedRevision: String?,
        commitMessage: String,
    ): String? = withContext(Dispatchers.IO) {
        validateConfig()
        val encoded = encodePath(relativePath)
        val url = "https://gitee.com/api/v5/repos/$repo/contents/$encoded"
        val b64 = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val isCreate = expectedRevision.isNullOrBlank()
        val payload = buildJsonObject {
            put("access_token", JsonPrimitive(token.trim()))
            put("content", JsonPrimitive(b64))
            put("message", JsonPrimitive(commitMessage))
            put("branch", JsonPrimitive(branch))
            if (!isCreate) {
                put("sha", JsonPrimitive(expectedRevision))
            }
        }.toString()

        val conn = openConn(url, if (isCreate) "POST" else "PUT").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            when (val code = conn.responseCode) {
                in 200..299 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                    obj?.get("content")?.jsonObject?.get("sha")?.jsonPrimitive?.content
                }
                409, 422 -> throw SyncConflictException("Gitee 云端文件已被其他设备更新，正在重新合并")
                400 -> {
                    val errText = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty().lowercase()
                    if (errText.contains("sha") || errText.contains("already exists") || errText.contains("conflict")) {
                        throw SyncConflictException("Gitee 远端版本校验不一致，正在重试合并")
                    }
                    throw IllegalStateException("写入 Gitee 失败（HTTP 400）")
                }
                401 -> throw IllegalStateException("Gitee 私人令牌无效或已过期（HTTP 401）")
                403 -> throw IllegalStateException("Gitee 写入被拒绝，请确认令牌具备写权限（HTTP 403）")
                else -> throw IllegalStateException("写入 Gitee 失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }
}

/** 标准 WebDAV 协议适配器（兼容坚果云、Nextcloud、群晖/飞牛 NAS 等）。 */
class WebDavStorageAdapter(
    baseUrlInput: String,
    private val username: String,
    private val password: String,
) : CloudStorageAdapter {

    private val baseUrl = baseUrlInput.trim().trimEnd('/')

    private fun validateConfig() {
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "WebDAV 地址需以 https:// 或 http:// 开头"
        }
        require(username.isNotBlank()) { "请填写 WebDAV 账号" }
        require(password.isNotBlank()) { "请填写 WebDAV 密码或应用密码" }
    }

    private fun authHeader(): String {
        val raw = "$username:$password".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.encodeToString(raw, Base64.NO_WRAP)
    }

    private fun openConn(url: String, method: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 12_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("Authorization", authHeader())
            setRequestProperty("User-Agent", "Glaze-Android-WebDAV")
        }

    private fun fullUrl(relativePath: String): String {
        val cleaned = relativePath.trim('/').split('/').joinToString("/") { segment ->
            URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
        }
        return "$baseUrl/$cleaned"
    }

    private fun ensureDirectories(relativePath: String) {
        val parts = relativePath.trim('/').split('/').dropLast(1)
        var current = baseUrl
        for (dir in parts) {
            current = "$current/${URLEncoder.encode(dir, "UTF-8").replace("+", "%20")}"
            val conn = openConn("$current/", "MKCOL")
            try {
                val code = conn.responseCode
                // 201 创建成功，405 已存在，301/200/204 均视为可用
                if (code !in setOf(200, 201, 204, 301, 302, 405, 409)) {
                    throw IllegalStateException("创建目录失败（HTTP $code）")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            validateConfig()
            val conn = openConn("$baseUrl/", "PROPFIND").apply {
                setRequestProperty("Depth", "0")
            }
            try {
                when (val code = conn.responseCode) {
                    in 200..299 -> "WebDAV 连接成功（HTTP $code）"
                    401 -> throw IllegalStateException("WebDAV 账号或密码错误（HTTP 401）")
                    403 -> throw IllegalStateException("WebDAV 访问被拒绝（HTTP 403）")
                    405, 501 -> {
                        // 某些网关限制 PROPFIND，回退校验 OPTIONS
                        val opt = openConn("$baseUrl/", "OPTIONS")
                        try {
                            val optCode = opt.responseCode
                            if (optCode in 200..299) "WebDAV 连接成功"
                            else throw IllegalStateException("连接失败（HTTP $optCode）")
                        } finally {
                            opt.disconnect()
                        }
                    }
                    else -> throw IllegalStateException("WebDAV 连接失败（HTTP $code）")
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    override suspend fun readFile(relativePath: String): RemoteFile? = withContext(Dispatchers.IO) {
        validateConfig()
        val conn = openConn(fullUrl(relativePath), "GET")
        try {
            when (val code = conn.responseCode) {
                404 -> null
                in 200..299 -> {
                    val content = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val etag = conn.getHeaderField("ETag")
                    RemoteFile(content = content, revision = etag)
                }
                401 -> throw IllegalStateException("WebDAV 账号或密码错误（HTTP 401）")
                403 -> throw IllegalStateException("WebDAV 读取被拒绝（HTTP 403）")
                else -> throw IllegalStateException("WebDAV 读取失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }

    override suspend fun writeFile(
        relativePath: String,
        content: String,
        expectedRevision: String?,
        commitMessage: String,
    ): String? = withContext(Dispatchers.IO) {
        validateConfig()
        ensureDirectories(relativePath)
        val conn = openConn(fullUrl(relativePath), "PUT").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            conn.outputStream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            when (val code = conn.responseCode) {
                in 200..299 -> conn.getHeaderField("ETag")
                401 -> throw IllegalStateException("WebDAV 账号或密码错误（HTTP 401）")
                403 -> throw IllegalStateException("WebDAV 写入被拒绝（HTTP 403）")
                412 -> throw SyncConflictException("远端文件已被其他设备更新，正在重新合并")
                else -> throw IllegalStateException("WebDAV 写入失败（HTTP $code）")
            }
        } finally {
            conn.disconnect()
        }
    }
}
