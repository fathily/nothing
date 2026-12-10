package com.israadev.nuxlauncher.core.account.offline

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.io.*
import java.net.ServerSocket
import java.net.Socket
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local embedded Yggdrasil session server for offline Minecraft accounts.
 * Enables in-game custom skin & cape rendering via authlib-injector (matching Zalith Launcher & HMCL).
 */
class OfflineYggdrasilServer(
    private val preferredPort: Int = 0
) {
    companion object {
        private const val TAG = "OfflineYggdrasil"
        var activeInstance: OfflineYggdrasilServer? = null
            private set
    }

    private val gson = Gson()
    private val isRunning = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val executor = Executors.newCachedThreadPool()

    private val keyPair: KeyPair = KeyPairGenerator.getInstance("RSA").apply {
        initialize(2048)
    }.genKeyPair()

    private val charactersByUuid = ConcurrentHashMap<String, Character>()
    private val charactersByName = ConcurrentHashMap<String, Character>()

    data class Character(
        val username: String,
        val uuid: String,
        val skinFile: File?,
        val capeFile: File?
    )

    val port: Int
        get() = serverSocket?.localPort ?: preferredPort

    val baseUrl: String
        get() = "http://127.0.0.1:$port"

    fun registerCharacter(username: String, uuid: String, skinFile: File?, capeFile: File?) {
        val normalizedUuid = uuid.replace("-", "").lowercase()
        val character = Character(username, normalizedUuid, skinFile, capeFile)
        charactersByUuid[normalizedUuid] = character
        charactersByName[username.lowercase()] = character
        Log.i(TAG, "Registered offline character: $username ($normalizedUuid), skin=${skinFile?.exists()}, cape=${capeFile?.exists()}")
    }

    fun start(): Boolean {
        if (isRunning.get()) return true
        return try {
            serverSocket = ServerSocket(preferredPort, 50, java.net.InetAddress.getByName("127.0.0.1"))
            isRunning.set(true)
            activeInstance = this
            executor.submit {
                Log.i(TAG, "Offline Yggdrasil server listening on $baseUrl")
                while (isRunning.get()) {
                    try {
                        val socket = serverSocket?.accept() ?: break
                        executor.submit { handleClient(socket) }
                    } catch (e: IOException) {
                        if (isRunning.get()) Log.e(TAG, "Accept failed", e)
                    }
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start offline Yggdrasil server", e)
            isRunning.set(false)
            false
        }
    }

    fun stop() {
        isRunning.set(false)
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        executor.shutdownNow()
        if (activeInstance === this) activeInstance = null
        Log.i(TAG, "Offline Yggdrasil server stopped")
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            try {
                client.soTimeout = 10_000
                val input = BufferedReader(InputStreamReader(client.getInputStream()))
                val requestLine = input.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val fullPath = parts[1]
                val path = fullPath.substringBefore('?')

                var contentLength = 0
                val headers = mutableMapOf<String, String>()
                while (true) {
                    val line = input.readLine() ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx).trim().lowercase()
                        val value = line.substring(idx + 1).trim()
                        headers[key] = value
                        if (key == "content-length") contentLength = value.toIntOrNull() ?: 0
                    }
                }

                if (contentLength > 0) {
                    val body = CharArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val n = input.read(body, read, contentLength - read)
                        if (n <= 0) break
                        read += n
                    }
                }

                route(client, method, path)
            } catch (e: Exception) {
                Log.w(TAG, "Client request failed: ${e.message}")
            }
        }
    }

    private fun route(socket: Socket, method: String, path: String) {
        when {
            method == "GET" && path == "/" -> sendJson(socket, 200, apiMetadata())
            method == "GET" && path == "/authserver" -> sendJson(socket, 200, apiMetadata())
            method == "GET" && path.startsWith("/api/profiles/minecraft/") -> {
                val username = path.substringAfterLast('/')
                val char = charactersByName[username.lowercase()]
                if (char != null) {
                    val obj = JsonObject().apply {
                        addProperty("id", char.uuid)
                        addProperty("name", char.username)
                    }
                    sendJson(socket, 200, obj)
                } else sendJson(socket, 204, null)
            }
            method == "POST" && path == "/api/profiles/minecraft" -> {
                val arr = JsonArray()
                charactersByUuid.values.distinctBy { it.uuid }.forEach { char ->
                    arr.add(JsonObject().apply {
                        addProperty("id", char.uuid)
                        addProperty("name", char.username)
                    })
                }
                sendJson(socket, 200, arr)
            }
            method == "GET" && path.startsWith("/sessionserver/session/minecraft/profile/") -> {
                val uuid = path.substringAfterLast('/').substringBefore('?').replace("-", "").lowercase()
                val char = charactersByUuid[uuid]
                if (char != null) sendJson(socket, 200, profileResponse(char)) else sendJson(socket, 204, null)
            }
            method == "GET" && path.startsWith("/textures/") -> serveTexture(socket, path)
            method == "POST" && (path.contains("/join") || path.contains("/hasJoined")) -> {
                sendJson(socket, 204, null)
            }
            else -> sendJson(socket, 404, JsonObject().apply { addProperty("error", "Not Found") })
        }
    }

    private fun apiMetadata(): JsonObject {
        val signaturePublicKey = Base64.getEncoder().encodeToString(keyPair.public.encoded)
        return JsonObject().apply {
            addProperty("skinDomains", "127.0.0.1")
            addProperty("signaturePublickey", signaturePublicKey)
            add("meta", JsonObject().apply {
                addProperty("serverName", "NUX Offline")
                addProperty("implementationName", "NUX Offline Yggdrasil")
                addProperty("implementationVersion", "1.0")
            })
        }
    }

    private fun profileResponse(char: Character): JsonObject {
        val textures = JsonObject().apply {
            addProperty("timestamp", System.currentTimeMillis())
            addProperty("profileId", char.uuid)
            addProperty("profileName", char.username)
            addProperty("signatureRequired", true)
            val texturesObj = JsonObject()
            if (char.skinFile?.exists() == true) {
                texturesObj.add("SKIN", JsonObject().apply {
                    addProperty("url", "$baseUrl/textures/${char.uuid}/skin")
                })
            }
            if (char.capeFile?.exists() == true) {
                texturesObj.add("CAPE", JsonObject().apply {
                    addProperty("url", "$baseUrl/textures/${char.uuid}/cape")
                })
            }
            add("textures", texturesObj)
        }

        val encoded = Base64.getEncoder().encodeToString(gson.toJson(textures).toByteArray(Charsets.UTF_8))
        val signer = Signature.getInstance("SHA1withRSA")
        signer.initSign(keyPair.private)
        signer.update(encoded.toByteArray(Charsets.UTF_8))
        val signature = Base64.getEncoder().encodeToString(signer.sign())

        return JsonObject().apply {
            addProperty("id", char.uuid)
            addProperty("name", char.username)
            add("properties", JsonArray().apply {
                add(JsonObject().apply {
                    addProperty("name", "textures")
                    addProperty("value", encoded)
                    addProperty("signature", signature)
                })
            })
        }
    }

    private fun serveTexture(socket: Socket, path: String) {
        val segments = path.split('/').filter { it.isNotBlank() }
        if (segments.size < 3) {
            sendJson(socket, 404, null)
            return
        }
        val uuid = segments[1].replace("-", "").lowercase()
        val type = segments[2]
        val char = charactersByUuid[uuid]
        val file = if (type.equals("skin", true)) char?.skinFile else char?.capeFile
        if (file == null || !file.exists()) {
            sendJson(socket, 404, null)
            return
        }
        val bytes = file.readBytes()
        val out = BufferedOutputStream(socket.getOutputStream())
        out.write("HTTP/1.1 200 OK\r\n".toByteArray())
        out.write("Content-Type: image/png\r\n".toByteArray())
        out.write("Content-Length: ${bytes.size}\r\n".toByteArray())
        out.write("Connection: close\r\n\r\n".toByteArray())
        out.write(bytes)
        out.flush()
    }

    private fun sendJson(socket: Socket, status: Int, element: Any?) {
        val statusText = when (status) {
            200 -> "OK"
            204 -> "No Content"
            404 -> "Not Found"
            else -> "OK"
        }
        val body = when (element) {
            null -> ByteArray(0)
            is JsonObject -> gson.toJson(element).toByteArray(Charsets.UTF_8)
            is JsonArray -> gson.toJson(element).toByteArray(Charsets.UTF_8)
            is JsonPrimitive -> gson.toJson(element).toByteArray(Charsets.UTF_8)
            else -> gson.toJson(element).toByteArray(Charsets.UTF_8)
        }
        val out = BufferedOutputStream(socket.getOutputStream())
        out.write("HTTP/1.1 $status $statusText\r\n".toByteArray())
        out.write("Content-Type: application/json; charset=utf-8\r\n".toByteArray())
        out.write("Content-Length: ${body.size}\r\n".toByteArray())
        out.write("Access-Control-Allow-Origin: *\r\n".toByteArray())
        out.write("Connection: close\r\n\r\n".toByteArray())
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }

    fun getTextureHash(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
