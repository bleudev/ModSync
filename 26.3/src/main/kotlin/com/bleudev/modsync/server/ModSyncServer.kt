package com.bleudev.modsync.server

import com.bleudev.modsync.http.serverbound.ModSyncHttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import net.fabricmc.api.DedicatedServerModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.minecraft.server.permissions.PermissionCheck
import net.minecraft.server.permissions.Permissions

class ModSyncServer : DedicatedServerModInitializer {
    private val server = ModSyncHttpServer()
    fun discover() {
        server.discover()
    }

    fun reload() {
        server.reload()
    }

    override fun onInitializeServer() {
        ServerLifecycleEvents.SERVER_STARTING.register { mcServer ->
            runBlocking {
                launch(Dispatchers.IO) {
                    server.run(mcServer)
                }
            }
        }

        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(Commands.literal("modsync")
                .then(Commands
                    .literal("reload")
                    .requires(Commands.hasPermission(PermissionCheck.Require(Permissions.COMMANDS_ADMIN)))
                    .executes { ctx ->
                        ctx.source.sendSuccess({ Component.translatableWithFallback("commands.modsync.reload", "The ModSync server is reloading")}, true)
                        reload()
                        1
                    }
                )
                .then(Commands
                    .literal("discover")
                    .requires(Commands.hasPermission(PermissionCheck.Require(Permissions.COMMANDS_ADMIN)))
                    .executes { ctx ->
                        ctx.source.sendSuccess({ Component.translatableWithFallback("commands.modsync.discover", "Mod discover initiated")}, true)
                        discover()
                        1
                    }
                )
            )
        }
    }
}