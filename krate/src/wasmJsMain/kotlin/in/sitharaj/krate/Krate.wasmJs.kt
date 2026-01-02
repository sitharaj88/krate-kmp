package `in`.sitharaj.krate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.io.*

@Composable
public actual fun rememberKrate(): Krate {
    return remember { KrateWasm() }
}

public actual object KrateLocation {
    public actual val appData: KratePath = KratePath.of("appData")
    public actual val cache: KratePath = KratePath.of("cache")
    public actual val documents: KratePath = KratePath.of("documents")
    public actual val temp: KratePath = KratePath.of("temp")
    public actual val downloads: KratePath = KratePath.of("downloads")
    public actual val pictures: KratePath = KratePath.of("pictures")
    public actual val music: KratePath = KratePath.of("music")
    public actual val movies: KratePath = KratePath.of("movies")
    public actual val home: KratePath = KratePath.of("")
}

/**
 * WASM implementation - delegates to in-memory storage.
 * Full OPFS support requires JS interop which is limited in WASM currently.
 */
internal class KrateWasm : Krate {
    private val storage = mutableMapOf<String, ByteArray>()
    private val directories = mutableSetOf<String>()

    private fun normalizePath(path: KratePath): String = path.toPathString()

    override suspend fun read(path: KratePath): ByteArray {
        return storage[normalizePath(path)]
            ?: throw KrateException(KrateError.FILE_NOT_FOUND)
    }

    override suspend fun readText(path: KratePath): String {
        return read(path).decodeToString()
    }

    override suspend fun readOrNull(path: KratePath): ByteArray? {
        return storage[normalizePath(path)]
    }

    override suspend fun write(path: KratePath, data: ByteArray, append: Boolean) {
        val key = normalizePath(path)
        if (append && storage.containsKey(key)) {
            storage[key] = storage[key]!! + data
        } else {
            storage[key] = data
        }
    }

    override suspend fun writeText(path: KratePath, text: String, append: Boolean) {
        write(path, text.encodeToByteArray(), append)
    }

    override suspend fun source(path: KratePath): kotlinx.io.Source {
        val bytes = read(path)
        val buffer = Buffer()
        buffer.write(bytes)
        return buffer
    }

    override suspend fun sink(path: KratePath, append: Boolean): kotlinx.io.Sink {
        return WasmSink(this, path, append).buffered()
    }

    override suspend fun exists(path: KratePath): Boolean {
        val key = normalizePath(path)
        return storage.containsKey(key) || directories.contains(key)
    }

    override suspend fun delete(path: KratePath): Boolean {
        return storage.remove(normalizePath(path)) != null
    }

    override suspend fun copy(source: KratePath, destination: KratePath, overwrite: Boolean) {
        val data = read(source)
        if (!overwrite && exists(destination)) {
            throw KrateException(KrateError.ALREADY_EXISTS)
        }
        write(destination, data)
    }

    override suspend fun move(source: KratePath, destination: KratePath, overwrite: Boolean) {
        copy(source, destination, overwrite)
        delete(source)
    }

    override suspend fun metadata(path: KratePath): FileMetadata {
        val key = normalizePath(path)
        val data = storage[key] ?: throw KrateException(KrateError.FILE_NOT_FOUND)
        
        return FileMetadata(
            name = path.name,
            path = path,
            size = data.size.toLong(),
            lastModified = 0L,
            isDirectory = false,
            isReadable = true,
            isWritable = true
        )
    }

    override suspend fun createDirectory(path: KratePath) {
        directories.add(normalizePath(path))
    }

    override suspend fun list(path: KratePath): List<KrateEntry> {
        val prefix = normalizePath(path) + "/"
        return storage.keys
            .filter { it.startsWith(prefix) }
            .mapNotNull { key ->
                val relativePath = key.removePrefix(prefix)
                if (!relativePath.contains("/")) {
                    val entryPath = path / relativePath
                    KrateEntry.File(entryPath, relativePath, storage[key]?.size?.toLong() ?: 0, 0L)
                } else {
                    null
                }
            }
    }

    override suspend fun deleteDirectory(path: KratePath, recursive: Boolean) {
        val prefix = normalizePath(path)
        directories.remove(prefix)
        if (recursive) {
            storage.keys.filter { it.startsWith("$prefix/") }.forEach { storage.remove(it) }
        }
    }

    override fun observe(path: KratePath): Flow<FileEvent> {
        return MutableSharedFlow()
    }

    internal suspend fun writeDirect(path: KratePath, data: ByteArray, append: Boolean) {
        write(path, data, append)
    }
}

private class WasmSink(
    private val krate: KrateWasm,
    private val path: KratePath,
    private val append: Boolean
) : RawSink {
    private val buffer = Buffer()

    override fun write(source: Buffer, byteCount: Long) {
        source.readAtMostTo(buffer, byteCount)
    }

    override fun flush() {}

    override fun close() {
        val bytes = buffer.readByteArray()
        // Wasm can't use GlobalScope easily or maybe it can?
        // Actually for WASM we can use GlobalScope too or just run runBlocking if supported? 
        // No runBlocking in JS/WASM.
        // We'll use GlobalScope-ish equivalent or just launch.
        kotlinx.coroutines.GlobalScope.launch {
            krate.writeDirect(path, bytes, append)
        }
    }

}
