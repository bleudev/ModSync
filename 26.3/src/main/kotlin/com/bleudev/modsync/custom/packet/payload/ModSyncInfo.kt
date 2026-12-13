package com.bleudev.modsync.custom.packet.payload

import com.bleudev.modsync.config.server.ModSyncConfig
import com.bleudev.modsync.custom.ModSyncPackets
import com.bleudev.modsync.http.serverbound.TokenStorage
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import java.util.*

class ModSyncInfo(val port: Int, val token: String) : CustomPacketPayload {
    companion object {
        val CODEC: StreamCodec<FriendlyByteBuf, ModSyncInfo> = StreamCodec.composite(
            ByteBufCodecs.INT, ModSyncInfo::port,
            ByteBufCodecs.STRING_UTF8, ModSyncInfo::token,
            ::ModSyncInfo
        )
        val TYPE = CustomPacketPayload.Type<ModSyncInfo>(ModSyncPackets.MOD_SYNC_INFO)

        @JvmStatic
        fun create(id: UUID): ModSyncInfo {
            return ModSyncInfo(
                ModSyncConfig.getInstance().port,
                TokenStorage.MOD_UPDATE[id],
            )
        }
    }
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
}