@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package `in`.sitharaj.krate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.io.*
import kotlinx.cinterop.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import platform.Foundation.*
import platform.posix.memcpy

@Composable
public actual fun rememberKrate(): Krate {
    return remember { KrateIos() }
}

public actual object KrateLocation {
    private val fileManager = NSFileManager.defaultManager
    
    public actual val appData: KratePath
        get() {
            val urls = fileManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask)
            val url = urls.firstOrNull() as? NSURL
            return KratePath.parse(url?.path ?: "")
        }

    public actual val cache: KratePath
        get() {
            val urls = fileManager.URLsForDirectory(NSCachesDirectory, NSUserDomainMask)
            val url = urls.firstOrNull() as? NSURL
            return KratePath.parse(url?.path ?: "")
        }

    public actual val documents: KratePath
        get() {
            val urls = fileManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask)
            val url = urls.firstOrNull() as? NSURL
            return KratePath.parse(url?.path ?: "")
        }

    public actual val temp: KratePath
        get() = KratePath.parse(NSTemporaryDirectory())

    public actual val downloads: KratePath
        get() {
            val urls = fileManager.URLsForDirectory(NSDownloadsDirectory, NSUserDomainMask)
            val url = urls.firstOrNull() as? NSURL
            return KratePath.parse(url?.path ?: documents.toPathString())
        }

    public actual val pictures: KratePath
        get() {
            val urls = fileManager.URLsForDirectory(NSPicturesDirectory, NSUserDomainMask)
            val url = urls.firstOrNull() as? NSURL
            return KratePath.parse(url?.path ?: documents.toPathString())
        }

    public actual val music: KratePath
        get() {
            val urls = fileManager.URLsForDirectory(NSMusicDirectory, NSUserDomainMask)
            val url = urls.firstOrNull() as? NSURL
            return KratePath.parse(url?.path ?: documents.toPathString())
        }

    public actual val movies: KratePath
        get() {
            val urls = fileManager.URLsForDirectory(NSMoviesDirectory, NSUserDomainMask)
            val url = urls.firstOrNull() as? NSURL
            return KratePath.parse(url?.path ?: documents.toPathString())
        }

    public actual val home: KratePath
        get() = KratePath.parse(NSHomeDirectory())
}

internal class KrateIos : Krate {
    private val fileManager = NSFileManager.defaultManager

    private fun resolvePath(path: KratePath): String {
        val pathString = path.toPathString()
        return if (pathString.startsWith("/")) {
            pathString
        } else {
            val urls = fileManager.URLsForDirectory(NSDocumentDirectory, NSUserDomainMask)
            val baseUrl = urls.firstOrNull() as? NSURL
            "${baseUrl?.path ?: ""}/$pathString"
        }
    }

    override suspend fun read(path: KratePath): ByteArray {
        val fullPath = resolvePath(path)
        val data = NSData.dataWithContentsOfFile(fullPath)
            ?: throw KrateException(KrateError.FILE_NOT_FOUND, "File not found: $path")
        return data.toByteArray()
    }

    override suspend fun readText(path: KratePath): String {
        val bytes = read(path)
        return bytes.decodeToString()
    }

    override suspend fun readOrNull(path: KratePath): ByteArray? {
        return try {
            read(path)
        } catch (e: KrateException) {
            null
        }
    }

    override suspend fun write(path: KratePath, data: ByteArray, append: Boolean) {
        val fullPath = resolvePath(path)
        
        // Create parent directories
        val parentPath = fullPath.substringBeforeLast('/')
        fileManager.createDirectoryAtPath(parentPath, withIntermediateDirectories = true, attributes = null, error = null)
        
        val nsData = data.toNSData()
        if (append && fileManager.fileExistsAtPath(fullPath)) {
            val handle = NSFileHandle.fileHandleForWritingAtPath(fullPath)
            handle?.seekToEndOfFile()
            handle?.writeData(nsData)
            handle?.closeFile()
        } else {
            nsData.writeToFile(fullPath, atomically = true)
        }
    }

    override suspend fun writeText(path: KratePath, text: String, append: Boolean) {
        write(path, text.encodeToByteArray(), append)
    }

    override suspend fun source(path: KratePath): kotlinx.io.Source {
        val fullPath = resolvePath(path)
        if (!fileManager.fileExistsAtPath(fullPath)) throw KrateException(KrateError.FILE_NOT_FOUND, "File not found: $path")
        val handle = NSFileHandle.fileHandleForReadingAtPath(fullPath)
            ?: throw KrateException(KrateError.IO_ERROR, "Cannot open file for reading: $path")
        return NSFileHandleSource(handle).buffered()
    }

    override suspend fun sink(path: KratePath, append: Boolean): kotlinx.io.Sink {
        val fullPath = resolvePath(path)
        val parentPath = fullPath.substringBeforeLast('/')
        fileManager.createDirectoryAtPath(parentPath, withIntermediateDirectories = true, attributes = null, error = null)
        
        if (!fileManager.fileExistsAtPath(fullPath)) {
            fileManager.createFileAtPath(fullPath, contents = null, attributes = null)
        }
        
        val handle = NSFileHandle.fileHandleForWritingAtPath(fullPath)
            ?: throw KrateException(KrateError.IO_ERROR, "Cannot open file for writing: $path")
        
        if (append) {
            handle.seekToEndOfFile()
        } else {
            handle.truncateFileAtOffset(0UL)
        }
        
        return NSFileHandleSink(handle).buffered()
    }

    override suspend fun exists(path: KratePath): Boolean {
        return fileManager.fileExistsAtPath(resolvePath(path))
    }

    override suspend fun delete(path: KratePath): Boolean {
        val fullPath = resolvePath(path)
        return if (fileManager.fileExistsAtPath(fullPath)) {
            fileManager.removeItemAtPath(fullPath, error = null)
        } else {
            false
        }
    }

    override suspend fun copy(source: KratePath, destination: KratePath, overwrite: Boolean) {
        val srcPath = resolvePath(source)
        val destPath = resolvePath(destination)
        
        if (!fileManager.fileExistsAtPath(srcPath)) {
            throw KrateException(KrateError.FILE_NOT_FOUND)
        }
        
        if (fileManager.fileExistsAtPath(destPath)) {
            if (overwrite) {
                fileManager.removeItemAtPath(destPath, error = null)
            } else {
                throw KrateException(KrateError.ALREADY_EXISTS)
            }
        }
        
        // Create parent directories
        val parentPath = destPath.substringBeforeLast('/')
        fileManager.createDirectoryAtPath(parentPath, withIntermediateDirectories = true, attributes = null, error = null)
        
        fileManager.copyItemAtPath(srcPath, destPath, error = null)
    }

    override suspend fun move(source: KratePath, destination: KratePath, overwrite: Boolean) {
        val srcPath = resolvePath(source)
        val destPath = resolvePath(destination)
        
        if (!fileManager.fileExistsAtPath(srcPath)) {
            throw KrateException(KrateError.FILE_NOT_FOUND)
        }
        
        if (fileManager.fileExistsAtPath(destPath)) {
            if (overwrite) {
                fileManager.removeItemAtPath(destPath, error = null)
            } else {
                throw KrateException(KrateError.ALREADY_EXISTS)
            }
        }
        
        fileManager.moveItemAtPath(srcPath, destPath, error = null)
    }

    override suspend fun metadata(path: KratePath): FileMetadata {
        val fullPath = resolvePath(path)
        
        if (!fileManager.fileExistsAtPath(fullPath)) {
            throw KrateException(KrateError.FILE_NOT_FOUND)
        }
        
        val attributes = fileManager.attributesOfItemAtPath(fullPath, error = null)
        val isDir = (attributes?.get(NSFileType) == NSFileTypeDirectory)
        val size = (attributes?.get(NSFileSize) as? NSNumber)?.longValue ?: 0L
        val modDate = attributes?.get(NSFileModificationDate) as? NSDate
        
        return FileMetadata(
            name = fullPath.substringAfterLast('/'),
            path = path,
            size = if (isDir) -1 else size,
            lastModified = (modDate?.timeIntervalSince1970?.toLong() ?: 0L) * 1000,
            isDirectory = isDir,
            isReadable = fileManager.isReadableFileAtPath(fullPath),
            isWritable = fileManager.isWritableFileAtPath(fullPath)
        )
    }

    override suspend fun createDirectory(path: KratePath) {
        val fullPath = resolvePath(path)
        fileManager.createDirectoryAtPath(fullPath, withIntermediateDirectories = true, attributes = null, error = null)
    }

    override suspend fun list(path: KratePath): List<KrateEntry> {
        val fullPath = resolvePath(path)
        
        if (!fileManager.fileExistsAtPath(fullPath)) {
            throw KrateException(KrateError.FILE_NOT_FOUND)
        }
        
        val contents = fileManager.contentsOfDirectoryAtPath(fullPath, error = null) ?: return emptyList()
        
        return contents.mapNotNull { name ->
            val fileName = name as? String ?: return@mapNotNull null
            val filePath = "$fullPath/$fileName"
            val entryPath = path / fileName
            
            val attrs = fileManager.attributesOfItemAtPath(filePath, error = null)
            val isDirectory = attrs?.get(NSFileType) == NSFileTypeDirectory
            
            if (isDirectory) {
                KrateEntry.Directory(entryPath, fileName)
            } else {
                val size = (attrs?.get(NSFileSize) as? NSNumber)?.longValue ?: 0L
                val modDate = attrs?.get(NSFileModificationDate) as? NSDate
                val lastMod = (modDate?.timeIntervalSince1970?.toLong() ?: 0L) * 1000
                KrateEntry.File(entryPath, fileName, size, lastMod)
            }
        }
    }

    override suspend fun deleteDirectory(path: KratePath, recursive: Boolean) {
        val fullPath = resolvePath(path)
        
        if (!fileManager.fileExistsAtPath(fullPath)) return
        
        if (recursive) {
            fileManager.removeItemAtPath(fullPath, error = null)
        } else {
            val contents = fileManager.contentsOfDirectoryAtPath(fullPath, error = null)
            if (contents?.isNotEmpty() == true) {
                throw KrateException(KrateError.DIRECTORY_NOT_EMPTY)
            }
            fileManager.removeItemAtPath(fullPath, error = null)
        }
    }

    override fun observe(path: KratePath): Flow<FileEvent> {
        return MutableSharedFlow()
    }
}

// Extension functions for NSData conversion
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    
    val bytes = ByteArray(size)
    bytes.usePinned { pinned ->
        memcpy(pinned.addressOf(0), this.bytes, length)
    }
    return bytes
}

private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}

private class NSFileHandleSource(private val handle: NSFileHandle) : RawSource {
    override fun readAtMostTo(sink: Buffer, byteCount: Long): Long {
        if (byteCount == 0L) return 0L
        val data = handle.readDataOfLength(byteCount.toULong())
        if (data.length == 0UL) return -1L // EOF
        
        val bytes = data.toByteArray()
        sink.write(bytes)
        return bytes.size.toLong()
    }

    override fun close() {
        handle.closeFile()
    }
}

private class NSFileHandleSink(private val handle: NSFileHandle) : RawSink {
    override fun write(source: Buffer, byteCount: Long) {
        if (byteCount == 0L) return
        val bytes = ByteArray(byteCount.toInt())
        source.readAtMostTo(bytes)
        val data = bytes.toNSData()
        handle.writeData(data)
    }

    override fun flush() {
        handle.synchronizeFile()
    }

    override fun close() {
        handle.closeFile()
    }
}
