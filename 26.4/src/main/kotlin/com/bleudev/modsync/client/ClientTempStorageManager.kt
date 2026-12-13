package com.bleudev.modsync.client

import com.bleudev.modsync.http.serverbound.serialization.ModSyncMetadata

internal class ClientTempStorageManager {
    var mcServerHost: String? = null
    var mcServerPort: Int? = null
    val mcServerAddress: String? get() {
        val h = mcServerHost ?: return null
        val p = mcServerPort ?: return null
        return "$h:$p"
    }
    val requireRestartAddresses = arrayListOf<String>()

    fun serverRequireRestart(): Boolean = mcServerAddress in requireRestartAddresses

    var syncUpdateAddress: String = ""
    var syncToken: String = ""
    var syncToUpdate: List<ModSyncMetadata.ModMetadata> = listOf()
    var syncUpdating: Boolean = false

    var downloadModId: String? = null
    var downloadReadBytes: Long = 0
    var downloadTotalBytes: Long? = null

    companion object {
        private var instance: ClientTempStorageManager? = null

        @JvmStatic
        fun getInstance(): ClientTempStorageManager {
            if (instance == null) {
                instance = ClientTempStorageManager()
            }
            return instance!!
        }
    }
}