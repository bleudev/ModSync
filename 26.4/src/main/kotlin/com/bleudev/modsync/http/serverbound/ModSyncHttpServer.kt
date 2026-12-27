package com.bleudev.modsync.http.serverbound

import com.bleudev.modsync.ADDITIONAL_MODS_DIR
import com.bleudev.modsync.LOGGER_DISCOVER
import com.bleudev.modsync.LOGGER_GENERAL
import com.bleudev.modsync.LOGGER_REQUEST
import com.bleudev.modsync.ModSync.Companion.JSON
import com.bleudev.modsync.config.server.ModSyncConfig
import com.bleudev.modsync.http.serverbound.serialization.ModSyncMetadata
import com.bleudev.modsync.util.ModJarReader
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import com.sun.net.httpserver.HttpServer
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.server.MinecraftServer
import java.io.File
import java.net.BindException
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.*

internal class ModSyncHttpServer {
    private val handler = RootHandler()
    private var server: HttpServer? = null
    private var mcServer: MinecraftServer? = null

    fun run(mcServer: MinecraftServer? = null) {
        require(this.server == null) { "Use reload() for rerunning!" }

        if (mcServer != null) this.mcServer = mcServer

        val c = ModSyncConfig.getInstance()
        try {
            this.server = HttpServer.create(InetSocketAddress(c.port), 0)
            this.server?.createContext("/", this.handler)
            this.server?.setExecutor(null)
            this.server?.start()
            LOGGER_GENERAL.info("Server was started!")
        }
        catch (e: BindException) {
            // Do not start server if running
            // And print error
            LOGGER_GENERAL.error("Requested port ${c.port} isn't free. Is this port for Minecraft server? Please change it to free and open port in configuration file and restart the server (or use /modsync reload). For now ModSync isn't working.")
            if (c.require_modsync_to_join) {
                throw e // You have no choice - change port. Because no one could join the server now.
            }
        }
        this.discover()
    }

    private val additionalModsPath = FabricLoader.getInstance().gameDir.resolve(ADDITIONAL_MODS_DIR)
    private val additionalMods = hashMapOf<String, ModCachedData>()
    private val mods = hashMapOf<String, ModCachedData>()

    private fun execute(action: () -> Unit) {
        if (this.mcServer == null) action()
        else this.mcServer!!.execute(action)
    }

    fun discover() {
        this.additionalMods.clear()
        this.mods.clear()

        // Discover additional mods
        if (!Files.exists(this.additionalModsPath)) {
            Files.createDirectories(this.additionalModsPath)
        }

        for (path in Files.walk(this.additionalModsPath)) {
            val f = path.toFile()
            // Read only jar files
            if (f.isFile && f.extension == "jar") {
                execute { LOGGER_DISCOVER.info("Discovered additional mod with path: $path") }
                val data = ModJarReader(path).getModData()
                if (data != null) {
                    execute { LOGGER_DISCOVER.info("Successfully generated additional mod metadata: $data") }
                    this.additionalMods[data.id] = data
                } else {
                    execute { LOGGER_DISCOVER.info("Additional mod metadata generation failed for: $path") }
                }
            }
        }

        // Discover mods
        for (id in ModSyncConfig.getInstance().mod_ids) {
            FabricLoader.getInstance().getModContainer(id).ifPresentOrElse( {
                this.mods[id] = ModCachedData(id, it.metadata.version.friendlyString, it.origin.paths.first().toFile())
            }, {
                this.additionalMods[id]?.let { this.mods[id] = it }
            })
        }
    }

    fun reload() {
        this.server?.stop(0)
        this.server = null
        this.run()
    }

    inner class RootHandler : HttpHandler {
        override fun handle(t: HttpExchange) {
            val modId = t.requestURI.path.replace("\\?.*".toRegex(), "").substring(1)

            if (ModSyncConfig.getInstance().secure_update) {
                val request = t.requestBody.readAllBytes().toString(Charsets.UTF_8)
                try {
                    val req = request.lines()
                    val id = UUID.fromString(req[0])
                    val token = req[1]
                    if (TokenStorage.MOD_UPDATE.test(id, token)) {
                        doTheThing(t, modId)
                    } else {
                        t.respondError(401, "Unauthorized")
                    }
                } catch (_: Exception) {
                    t.respondError(401, "Unauthorized")
                }
            } else {
                doTheThing(t, modId)
            }
        }

        private fun doTheThing(t: HttpExchange, modId: String) {
            if (modId.isEmpty()) {
                t.jsonRespond(ModSyncMetadata.from(mods), 200)
            } else {
                val file = mods[modId]?.file
                if (file == null || !file.exists()) {
                    t.respondError(404, "Not found")
                }
                else {
                    execute { LOGGER_REQUEST.info("${t.requestMethod} /$modId") }
                    t.fileRespond(file, 200)
                }
            }
        }

        private fun HttpExchange.respond(response: String, code: Int, contentType: String = "text/html") {
            val responseBytes = response.toByteArray(StandardCharsets.UTF_8)
            responseHeaders["Content-Type"] = "$contentType; charset=UTF-8"
            sendResponseHeaders(code, responseBytes.size.toLong())
            responseBody.use { it.write(responseBytes) }
        }

        private fun HttpExchange.respondError(code: Int, message: String) {
            responseHeaders["Mod-Sync-Error-Message"] = message
            respond("<h1>$code $message</h1>", code)
        }

        private inline fun <reified T> HttpExchange.jsonRespond(obj: T, code: Int) {
            respond(JSON.encodeToString(obj), code, "application/json")
        }

        private fun HttpExchange.fileRespond(file: File, code: Int, contentType: String = "application/java-archive") {
            responseHeaders["Content-Type"] = contentType
            responseHeaders["Content-Disposition"] = "attachment; filename=\"${file.name}\""
            sendResponseHeaders(code, file.length())
            responseBody.use { os ->
                Files.copy(file.toPath(), os)
            }
        }
    }

    data class ModCachedData(val id: String, val version: String, val file: File)
}