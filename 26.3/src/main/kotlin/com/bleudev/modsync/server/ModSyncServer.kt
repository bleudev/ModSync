package com.bleudev.modsync.server

import com.bleudev.modsync.http.serverbound.ModSyncHttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.fabricmc.api.DedicatedServerModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents

class ModSyncServer : DedicatedServerModInitializer {

    override fun onInitializeServer() {
        ServerLifecycleEvents.SERVER_STARTING.register { mcServer ->
            runBlocking {
                launch(Dispatchers.IO) {
                    server.run(mcServer)
                }
            }
        }
    }

    companion object {
        private val server = ModSyncHttpServer()
        fun discover() {
            server.discover()
        }

        fun reload() {
            server.reload()
        }
    }
}