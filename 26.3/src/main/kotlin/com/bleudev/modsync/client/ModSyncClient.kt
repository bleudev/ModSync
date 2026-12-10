package com.bleudev.modsync.client

import com.bleudev.modsync.client.custom.gui.screens.ModsUpdatingScreen
import com.bleudev.modsync.client.util.ModSyncer
import com.bleudev.modsync.client.util.cancel
import com.bleudev.modsync.client.util.closeScreen
import com.bleudev.modsync.custom.packet.payload.ModSyncInfo
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.ErrorScreen
import net.minecraft.network.chat.Component

class ModSyncClient : ClientModInitializer {
    override fun onInitializeClient() {
        ClientConfigurationNetworking.registerGlobalReceiver(ModSyncInfo.TYPE) { payload, _ ->
            val tmp = ClientTempStorageManager.getInstance()
            val host = tmp.mcServerHost ?: return@registerGlobalReceiver
            tmp.syncUpdateAddress = "http://$host:${payload.port}"
            tmp.syncToUpdate = ModSyncer.getInstance().fetch(tmp.syncUpdateAddress)
            tmp.syncToken = payload.token
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            val tmp = ClientTempStorageManager.getInstance()
            val already = tmp.serverRequireRestart()
            if (!tmp.syncUpdating) {
                if (tmp.syncUpdateAddress.isNotEmpty() && tmp.syncToUpdate.isNotEmpty() && !already) {
                    tmp.syncUpdating = true
                    mc.ensureCancelConnect()
                    mc.disconnect(confirmUpdateScreen(), true)
                }
                if (mc.gui.screen() is ConnectScreen && already) {
                    mc.ensureCancelConnect()
                    mc.showRestartScreen()
                }
            }
        }
    }

    private fun Minecraft.ensureCancelConnect() {
        (this.gui.screen() as? ConnectScreen)?.cancel()
    }

    private fun confirmUpdateScreen(): ConfirmScreen {
        val message = Component.translatable("modsync.update.confirm.message")
        for ((id, version) in ClientTempStorageManager.getInstance().syncToUpdate) {
            val container = FabricLoader.getInstance().getModContainer(id)

            if (container.isPresent) {
                val current = container.get().metadata.version.friendlyString
                message.append(Component.literal("\n$id: $current -> $version").withStyle(ChatFormatting.GREEN))
            } else {
                message.append(Component.literal("\n$id: $version").withStyle(ChatFormatting.AQUA))
            }
        }
        return ConfirmScreen(
            {
                val mc = Minecraft.getInstance()
                val tmp = ClientTempStorageManager.getInstance()
                if (it) {
                    val already = tmp.serverRequireRestart()
                    if (tmp.syncUpdateAddress.isNotEmpty() && tmp.syncToUpdate.isNotEmpty() && !already) {
                        tmp.mcServerAddress?.let { a -> tmp.requireRestartAddresses.add(a) }
                        mc.gui.setScreen(updatingScreen())
                        Thread {
                            try {
                                for (data in tmp.syncToUpdate) {
                                    if (!ModSyncer.getInstance().sync(tmp.syncUpdateAddress, data)) {
                                        break
                                    }
                                }
                                mc.execute { mc.showRestartScreen() }
                            } catch (e: ServerErrorException) {
                                mc.execute { mc.setScreenAndShow(ErrorScreen(
                                    Component.translatable("disconnect.lost"),
                                    Component.literal("${e.code} ${e.message.orEmpty()}")
                                )) }
                            }
                            tmp.syncToUpdate = listOf()
                            tmp.syncUpdateAddress = ""
                            tmp.syncUpdating = false
                        }.start()
                    } else {
                        mc.closeScreen()
                    }
                } else {
                    tmp.syncToUpdate = listOf()
                    tmp.syncUpdateAddress = ""
                    tmp.syncUpdating = false
                    mc.closeScreen()
                }
            },
            Component.translatable("modsync.update.confirm.title"),
            message,
            Component.translatable("modsync.update.confirm.yes"),
            Component.translatable("modsync.update.confirm.no")
        )
    }

    private fun updatingScreen() = ModsUpdatingScreen()

    private fun Minecraft.showRestartScreen() {
        this.setScreenAndShow(ConfirmScreen(
            {
                if (it) {
                    this.stop()
                } else {
                    this.gui.setScreen(null)
                }
            },
            Component.translatable("modsync.update.end.restart"),
            Component.translatable("modsync.update.end.restart.more"),
            Component.translatable("modsync.update.end.restart.yes"),
            Component.translatable("modsync.update.end.restart.no")
        ))
    }
}
