package com.roleplaystudio.app.data

import android.content.Context
import com.roleplaystudio.app.AppConfig
import com.roleplaystudio.app.Job
import com.roleplaystudio.app.SavedConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Local single-user store. Each conversation is a separate JSON file so a
 * long transcript never lives in SharedPreferences or in a transaction log.
 */
class AppStore(context: Context) {
    private val appContext = context.applicationContext
    private val configFile = File(appContext.filesDir, "config.json")
    private val jobsDir = File(appContext.filesDir, "jobs").apply { mkdirs() }

    private val storageJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val lock = Any()

    fun loadConfig(): AppConfig? = synchronized(lock) {
        if (!configFile.isFile) return null
        return try {
            val saved = storageJson.decodeFromString<SavedConfig>(configFile.readText(Charsets.UTF_8))
            val pin = saved.pin ?: return null
            AppConfig(
                format = saved.format,
                endpoint = saved.endpoint,
                model = saved.model,
                apiKey = ApiKeyCipher.decrypt(saved.encryptedApiKey),
                characters = saved.characters,
                pin = pin,
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun saveConfig(config: AppConfig) = synchronized(lock) {
        val saved = SavedConfig(
            format = config.format,
            endpoint = config.endpoint,
            model = config.model,
            encryptedApiKey = ApiKeyCipher.encrypt(config.apiKey),
            characters = config.characters,
            pin = config.pin,
        )
        atomicWrite(configFile, storageJson.encodeToString(saved))
    }

    fun loadJobs(): List<Job> = synchronized(lock) {
        val files = jobsDir.listFiles { file -> file.isFile && file.name.endsWith(".json") } ?: return emptyList()
        files.mapNotNull { file ->
            try {
                storageJson.decodeFromString<Job>(file.readText(Charsets.UTF_8))
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun saveJob(job: Job) = synchronized(lock) {
        val file = File(jobsDir, "${safeJobFile(job.id)}.json")
        atomicWrite(file, storageJson.encodeToString(job))
    }

    fun deleteJob(id: String) = synchronized(lock) {
        val file = File(jobsDir, "${safeJobFile(id)}.json")
        if (file.exists() && !file.delete()) {
            throw IOException("Unable to delete conversation file")
        }
    }

    private fun atomicWrite(target: File, text: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            tmp.writeText(text, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(text, Charsets.UTF_8)
                if (!tmp.delete()) {
                    tmp.deleteOnExit()
                }
            }
        } catch (error: Throwable) {
            tmp.delete()
            throw error
        }
    }

    private fun safeJobFile(id: String): String =
        id.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(120)

}
