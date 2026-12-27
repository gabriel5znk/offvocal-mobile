package com.znk.offvocal.data.models

import android.content.Context
import com.znk.offvocal.R
import com.znk.offvocal.domain.model.AppLanguage
import com.znk.offvocal.domain.model.ModelStatus
import com.znk.offvocal.i18n.LocaleHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class ModelManager(private val context: Context) {
    private val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }

    private val _status = MutableStateFlow<ModelStatus>(evaluateCurrentStatus())
    val status: StateFlow<ModelStatus> = _status.asStateFlow()

    fun getFile(spec: ModelFileSpec): File = File(modelsDir, spec.fileName)

    fun areModelsReady(): Boolean = ModelCatalog.REQUIRED_FILES.all { spec ->
        val f = getFile(spec)
        f.exists() && f.length() >= spec.minExpectedBytes
    }

    fun totalInstalledBytes(): Long = ModelCatalog.REQUIRED_FILES.sumOf { spec ->
        getFile(spec).takeIf { it.exists() }?.length() ?: 0L
    }

    private fun evaluateCurrentStatus(): ModelStatus {
        return if (areModelsReady()) {
            ModelStatus.Ready(totalInstalledBytes())
        } else {
            ModelStatus.NotDownloaded
        }
    }

    fun refreshStatus() {
        _status.value = evaluateCurrentStatus()
    }

    suspend fun downloadRequiredModels(language: AppLanguage = AppLanguage.SYSTEM) = withContext(Dispatchers.IO) {
        val localizedContext = LocaleHelper.applyLanguage(context, language)
        try {
            for (spec in ModelCatalog.REQUIRED_FILES) {
                val target = getFile(spec)
                if (target.exists() && target.length() >= spec.minExpectedBytes) {
                    continue
                }
                downloadAndVerify(spec, target, localizedContext)
            }
            _status.value = ModelStatus.Ready(totalInstalledBytes())
        } catch (e: Exception) {
            _status.value = ModelStatus.Error(
                e.message ?: localizedContext.getString(R.string.model_error_generic)
            )
        }
    }

    suspend fun deleteModels() = withContext(Dispatchers.IO) {
        for (spec in ModelCatalog.REQUIRED_FILES) {
            getFile(spec).delete()
            File(modelsDir, "${spec.fileName}.tmp").delete()
        }
        _status.value = ModelStatus.NotDownloaded
    }

    private fun downloadAndVerify(spec: ModelFileSpec, target: File, localizedContext: Context) {
        val url = URL(spec.url)
        require(url.protocol.equals("https", ignoreCase = true)) {
            localizedContext.getString(R.string.model_error_https_only)
        }
        require(url.host.lowercase() in ModelCatalog.ALLOWED_HOSTS) {
            localizedContext.getString(R.string.model_error_host_blocked, url.host)
        }

        val tmpFile = File(modelsDir, "${spec.fileName}.tmp")
        var connection: HttpURLConnection? = null
        try {
            _status.value = ModelStatus.Downloading(spec.fileName, 0f)
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            connection.connect()
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException(
                    localizedContext.getString(R.string.model_error_http, code, spec.fileName)
                )
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0 } ?: spec.minExpectedBytes
            var downloaded = 0L
            val buf = ByteArray(32 * 1024)
            connection.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    while (true) {
                        val read = input.read(buf)
                        if (read == -1) break
                        output.write(buf, 0, read)
                        downloaded += read
                        val progress = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        _status.value = ModelStatus.Downloading(spec.fileName, progress)
                    }
                    output.flush()
                }
            }

            if (tmpFile.length() < spec.minExpectedBytes) {
                throw IllegalStateException(
                    localizedContext.getString(R.string.model_error_incomplete, spec.fileName)
                )
            }

            _status.value = ModelStatus.Verifying(spec.fileName)
            val actualHash = sha256Hex(tmpFile)
            if (!actualHash.equals(spec.expectedSha256, ignoreCase = true)) {
                throw IllegalStateException(
                    localizedContext.getString(R.string.model_error_sha256, spec.fileName)
                )
            }

            if (target.exists()) target.delete()
            if (!tmpFile.renameTo(target)) {
                tmpFile.copyTo(target, overwrite = true)
                tmpFile.delete()
            }
        } catch (e: Exception) {
            tmpFile.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        fun sha256Hex(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read == -1) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
