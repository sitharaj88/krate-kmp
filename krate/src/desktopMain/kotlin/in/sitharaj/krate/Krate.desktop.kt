package `in`.sitharaj.krate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withContext
import kotlinx.io.*
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

@Composable
public actual fun rememberKrate(): Krate {
    return remember { KrateDesktop() }
}

public actual object KrateLocation {
    private val userHome: String = System.getProperty("user.home")
    
    public actual val appData: KratePath
        get() = KratePath.parse("$userHome/.krate/data")

    public actual val cache: KratePath
        get() = KratePath.parse("$userHome/.krate/cache")

    public actual val documents: KratePath
        get() = KratePath.parse("$userHome/Documents")

    public actual val temp: KratePath
        get() = KratePath.parse(System.getProperty("java.io.tmpdir"))

    public actual val downloads: KratePath
        get() = KratePath.parse("$userHome/Downloads")

    public actual val pictures: KratePath
        get() = KratePath.parse("$userHome/Pictures")

    public actual val music: KratePath
        get() = KratePath.parse("$userHome/Music")

    public actual val movies: KratePath
        get() = KratePath.parse("$userHome/Movies")

    public actual val home: KratePath
        get() = KratePath.parse(userHome)
}

internal class KrateDesktop : Krate {

    private fun resolvePath(path: KratePath): File {
        return File(path.toPathString())
    }

    override suspend fun read(path: KratePath): ByteArray = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (!file.exists()) throw KrateException(KrateError.FILE_NOT_FOUND)
        file.readBytes()
    }

    override suspend fun readText(path: KratePath): String = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (!file.exists()) throw KrateException(KrateError.FILE_NOT_FOUND)
        file.readText(Charsets.UTF_8)
    }

    override suspend fun readOrNull(path: KratePath): ByteArray? = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (file.exists()) file.readBytes() else null
    }

    override suspend fun write(path: KratePath, data: ByteArray, append: Boolean) = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        file.parentFile?.mkdirs()
        if (append) file.appendBytes(data) else file.writeBytes(data)
    }

    override suspend fun writeText(path: KratePath, text: String, append: Boolean) = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        file.parentFile?.mkdirs()
        if (append) file.appendText(text) else file.writeText(text)
    }

    override suspend fun source(path: KratePath): kotlinx.io.Source = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (!file.exists()) throw KrateException(KrateError.FILE_NOT_FOUND, "File not found: $path")
        java.io.FileInputStream(file).asSource().buffered()
    }

    override suspend fun sink(path: KratePath, append: Boolean): kotlinx.io.Sink = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        file.parentFile?.mkdirs()
        java.io.FileOutputStream(file, append).asSink().buffered()
    }

    override suspend fun exists(path: KratePath): Boolean = withContext(Dispatchers.IO) {
        resolvePath(path).exists()
    }

    override suspend fun delete(path: KratePath): Boolean = withContext(Dispatchers.IO) {
        resolvePath(path).delete()
    }

    override suspend fun copy(source: KratePath, destination: KratePath, overwrite: Boolean) {
        withContext(Dispatchers.IO) {
            val srcFile = resolvePath(source)
            val destFile = resolvePath(destination)
            
            if (!srcFile.exists()) throw KrateException(KrateError.FILE_NOT_FOUND)
            if (destFile.exists() && !overwrite) throw KrateException(KrateError.ALREADY_EXISTS)
            
            destFile.parentFile?.mkdirs()
            Files.copy(srcFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    override suspend fun move(source: KratePath, destination: KratePath, overwrite: Boolean) {
        withContext(Dispatchers.IO) {
            val srcFile = resolvePath(source)
            val destFile = resolvePath(destination)
            
            if (!srcFile.exists()) throw KrateException(KrateError.FILE_NOT_FOUND)
            if (destFile.exists() && !overwrite) throw KrateException(KrateError.ALREADY_EXISTS)
            
            destFile.parentFile?.mkdirs()
            Files.move(srcFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    override suspend fun metadata(path: KratePath): FileMetadata = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (!file.exists()) throw KrateException(KrateError.FILE_NOT_FOUND)
        
        FileMetadata(
            name = file.name,
            path = path,
            size = if (file.isDirectory) -1 else file.length(),
            lastModified = file.lastModified(),
            isDirectory = file.isDirectory,
            isReadable = file.canRead(),
            isWritable = file.canWrite()
        )
    }

    override suspend fun createDirectory(path: KratePath) = withContext(Dispatchers.IO) {
        val dir = resolvePath(path)
        Files.createDirectories(dir.toPath())
        Unit
    }

    override suspend fun list(path: KratePath): List<KrateEntry> = withContext(Dispatchers.IO) {
        val dir = resolvePath(path)
        if (!dir.exists()) throw KrateException(KrateError.FILE_NOT_FOUND)
        if (!dir.isDirectory) throw KrateException(KrateError.NOT_A_DIRECTORY)
        
        dir.listFiles()?.map { file ->
            val entryPath = path / file.name
            if (file.isDirectory) {
                KrateEntry.Directory(entryPath, file.name)
            } else {
                KrateEntry.File(entryPath, file.name, file.length(), file.lastModified())
            }
        } ?: emptyList()
    }

    override suspend fun deleteDirectory(path: KratePath, recursive: Boolean) = withContext(Dispatchers.IO) {
        val dir = resolvePath(path)
        if (!dir.exists()) return@withContext
        
        if (recursive) {
            dir.deleteRecursively()
        } else {
            if (!dir.delete()) {
                throw KrateException(KrateError.DIRECTORY_NOT_EMPTY)
            }
        }
    }

    override fun observe(path: KratePath): Flow<FileEvent> {
        // WatchService implementation can be added for production
        return MutableSharedFlow()
    }
}
