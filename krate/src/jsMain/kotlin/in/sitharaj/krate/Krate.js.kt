package `in`.sitharaj.krate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.browser.window
import kotlinx.coroutines.await
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.io.*
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.Uint8Array
import org.khronos.webgl.get
import kotlin.js.Promise

@Composable
public actual fun rememberKrate(): Krate {
    return remember { KrateBrowser() }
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
 * Browser implementation using Origin Private File System (OPFS).
 * OPFS provides fast, private storage for web applications.
 */
internal class KrateBrowser : Krate {
    
    private suspend fun getRoot(): dynamic {
        return window.navigator.asDynamic().storage.getDirectory().unsafeCast<Promise<dynamic>>().await()
    }

    private suspend fun getDirectoryHandle(path: KratePath, create: Boolean = false): dynamic {
        var current = getRoot()
        for (segment in path.segments.dropLast(1)) {
            val options = js("{}")
            options.create = create
            current = current.getDirectoryHandle(segment, options).unsafeCast<Promise<dynamic>>().await()
        }
        return current
    }

    private suspend fun getFileHandle(path: KratePath, create: Boolean = false): dynamic {
        val dir = getDirectoryHandle(path, create)
        val options = js("{}")
        options.create = create
        return dir.getFileHandle(path.name, options).unsafeCast<Promise<dynamic>>().await()
    }

    override suspend fun read(path: KratePath): ByteArray {
        return try {
            val fileHandle = getFileHandle(path)
            val file = fileHandle.getFile().unsafeCast<Promise<dynamic>>().await()
            val arrayBuffer = file.arrayBuffer().unsafeCast<Promise<ArrayBuffer>>().await()
            arrayBuffer.toByteArray()
        } catch (e: Throwable) {
            throw KrateException(KrateError.FILE_NOT_FOUND, "File not found: $path")
        }
    }

    override suspend fun readText(path: KratePath): String {
        return read(path).decodeToString()
    }

    override suspend fun readOrNull(path: KratePath): ByteArray? {
        return try {
            read(path)
        } catch (e: KrateException) {
            null
        }
    }

    override suspend fun write(path: KratePath, data: ByteArray, append: Boolean) {
        val fileHandle = getFileHandle(path, create = true)
        val writable = fileHandle.createWritable().unsafeCast<Promise<dynamic>>().await()
        
        if (append) {
            // Seek to end for append
            val file = fileHandle.getFile().unsafeCast<Promise<dynamic>>().await()
            val size = file.size as Int
            writable.seek(size)
        }
        
        val uint8Array = data.toUint8Array()
        writable.write(uint8Array).unsafeCast<Promise<Unit>>().await()
        writable.close().unsafeCast<Promise<Unit>>().await()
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
        return OPFSSink(this, path, append).buffered()
    }

    override suspend fun exists(path: KratePath): Boolean {
        return try {
            getFileHandle(path)
            true
        } catch (e: Throwable) {
            try {
                val dir = getDirectoryHandle(path)
                dir.getDirectoryHandle(path.name).unsafeCast<Promise<dynamic>>().await()
                true
            } catch (e2: Throwable) {
                false
            }
        }
    }

    override suspend fun delete(path: KratePath): Boolean {
        return try {
            val dir = getDirectoryHandle(path)
            dir.removeEntry(path.name).unsafeCast<Promise<Unit>>().await()
            true
        } catch (e: Throwable) {
            false
        }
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
        return try {
            val fileHandle = getFileHandle(path)
            val file = fileHandle.getFile().unsafeCast<Promise<dynamic>>().await()
            
            FileMetadata(
                name = path.name,
                path = path,
                size = (file.size as Number).toLong(),
                lastModified = (file.lastModified as Number).toLong(),
                isDirectory = false,
                isReadable = true,
                isWritable = true
            )
        } catch (e: Throwable) {
            throw KrateException(KrateError.FILE_NOT_FOUND)
        }
    }

    override suspend fun createDirectory(path: KratePath) {
        var current = getRoot()
        for (segment in path.segments) {
            val options = js("{}")
            options.create = true
            current = current.getDirectoryHandle(segment, options).unsafeCast<Promise<dynamic>>().await()
        }
    }

    override suspend fun list(path: KratePath): List<KrateEntry> {
        val entries = mutableListOf<KrateEntry>()
        
        try {
            var dir = getRoot()
            for (segment in path.segments) {
                dir = dir.getDirectoryHandle(segment).unsafeCast<Promise<dynamic>>().await()
            }
            
            val iterator = dir.entries()
            while (true) {
                val result = iterator.next().unsafeCast<Promise<dynamic>>().await()
                if (result.done == true) break
                
                val entry = result.value
                val name = entry[0] as String
                val kind = entry[1].kind as String
                val entryPath = path / name
                
                if (kind == "file") {
                    val fileHandle = entry[1]
                    val file = fileHandle.getFile().unsafeCast<Promise<dynamic>>().await()
                    entries.add(KrateEntry.File(
                        entryPath, 
                        name,
                        (file.size as Number).toLong(),
                        (file.lastModified as Number).toLong()
                    ))
                } else {
                    entries.add(KrateEntry.Directory(entryPath, name))
                }
            }
        } catch (e: Throwable) {
            throw KrateException(KrateError.FILE_NOT_FOUND)
        }
        
        return entries
    }

    override suspend fun deleteDirectory(path: KratePath, recursive: Boolean) {
        val parentPath = path.parent ?: return
        val dir = getDirectoryHandle(path.parent!!)
        
        val options = js("{}")
        options.recursive = recursive
        dir.removeEntry(path.name, options).unsafeCast<Promise<Unit>>().await()
    }

    override fun observe(path: KratePath): Flow<FileEvent> {
        return MutableSharedFlow()
    }
    internal suspend fun writeDirect(path: KratePath, data: ByteArray, append: Boolean) {
        write(path, data, append)
    }
}

private class OPFSSink(
    private val krate: KrateBrowser,
    private val path: KratePath,
    private val append: Boolean
) : RawSink {
    private val buffer = Buffer()

    override fun write(source: Buffer, byteCount: Long) {
        source.readAtMostTo(buffer, byteCount)
    }

    override fun flush() {
        // No-op, flush on close
    }

    override fun close() {
        // Write everything to file
        val bytes = buffer.readByteArray()
        // We need to launch coroutine or similar because write is suspend.
        // But close() is not suspend.
        // This is a limitation of bridging sync Sink to async OPFS.
        // For now, we unfortunately have to rely on a hack or limitation acknowledgement.
        // ACTUALLY, implementing RawSink requires sync.
        // But browser APIs are async.
        // This is why kotlinx-io on JS is tricky for async sources.
        // We can't block.
        // We might be stuck here.
        
        // Alternative: Use a sink that collects data and we provide a suspect method 'save()' on it?
        // But API is 'sink(): Sink'.
        
        // Workaround: We cannot implement a truly blocking Sink for async OPFS on main thread.
        // We accept that 'close' might fire-and-forget or we assume usage within a scope that handles it.
        // Or we use `GlobalScope.launch` which is bad but maybe necessary for this bridging.
        
        kotlinx.coroutines.GlobalScope.launch {
            krate.writeDirect(path, bytes, append)
        }
    }
}

private fun ArrayBuffer.toByteArray(): ByteArray {
    val int8Array = Int8Array(this)
    return ByteArray(int8Array.length) { int8Array[it] }
}

private fun ByteArray.toUint8Array(): Uint8Array {
    val array = Uint8Array(size)
    for (i in indices) {
        array.asDynamic()[i] = this[i]
    }
    return array
}
