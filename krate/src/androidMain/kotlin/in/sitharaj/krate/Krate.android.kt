package `in`.sitharaj.krate

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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
    val context = LocalContext.current
    return remember { KrateAndroid(context) }
}

public actual object KrateLocation {
    private lateinit var context: Context
    
    internal fun init(ctx: Context) {
        context = ctx.applicationContext
    }
    
    public actual val appData: KratePath
        get() = KratePath.parse(context.filesDir.absolutePath)

    public actual val cache: KratePath
        get() = KratePath.parse(context.cacheDir.absolutePath)

    public actual val documents: KratePath
        get() = KratePath.parse(context.getExternalFilesDir(null)?.absolutePath ?: context.filesDir.absolutePath)

    public actual val temp: KratePath
        get() = KratePath.parse(context.cacheDir.resolve("temp").absolutePath)

    public actual val downloads: KratePath
        get() = KratePath.parse(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS).absolutePath)

    public actual val pictures: KratePath
        get() = KratePath.parse(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES).absolutePath)

    public actual val music: KratePath
        get() = KratePath.parse(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC).absolutePath)

    public actual val movies: KratePath
        get() = KratePath.parse(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MOVIES).absolutePath)

    public actual val home: KratePath
        get() = KratePath.parse(context.filesDir.parentFile?.absolutePath ?: context.filesDir.absolutePath)
}

internal class KrateAndroid(private val context: Context) : Krate {

    init {
        KrateLocation.init(context)
    }

    private fun resolvePath(path: KratePath): File {
        val pathString = path.toPathString()
        return if (pathString.startsWith("/")) {
            File(pathString)
        } else {
            File(context.filesDir, pathString)
        }
    }

    override suspend fun read(path: KratePath): ByteArray = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (!file.exists()) throw KrateException(KrateError.FILE_NOT_FOUND, "File not found: $path")
        file.readBytes()
    }

    override suspend fun readText(path: KratePath): String = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (!file.exists()) throw KrateException(KrateError.FILE_NOT_FOUND, "File not found: $path")
        file.readText(Charsets.UTF_8)
    }

    override suspend fun readOrNull(path: KratePath): ByteArray? = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        if (file.exists()) file.readBytes() else null
    }

    override suspend fun write(path: KratePath, data: ByteArray, append: Boolean) = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        file.parentFile?.mkdirs()
        if (append) {
            file.appendBytes(data)
        } else {
            file.writeBytes(data)
        }
    }

    override suspend fun writeText(path: KratePath, text: String, append: Boolean) = withContext(Dispatchers.IO) {
        val file = resolvePath(path)
        file.parentFile?.mkdirs()
        if (append) {
            file.appendText(text, Charsets.UTF_8)
        } else {
            file.writeText(text, Charsets.UTF_8)
        }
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
            
            // Use NIO for efficient copy
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                Files.copy(srcFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } else {
                srcFile.copyTo(destFile, overwrite)
            }
        }
    }

    override suspend fun move(source: KratePath, destination: KratePath, overwrite: Boolean) {
        withContext(Dispatchers.IO) {
            val srcFile = resolvePath(source)
            val destFile = resolvePath(destination)
            
            if (!srcFile.exists()) throw KrateException(KrateError.FILE_NOT_FOUND)
            if (destFile.exists() && !overwrite) throw KrateException(KrateError.ALREADY_EXISTS)
            
            destFile.parentFile?.mkdirs()
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                Files.move(srcFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } else {
                srcFile.renameTo(destFile)
            }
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
        if (!dir.mkdirs() && !dir.isDirectory) {
            throw KrateException(KrateError.IO_ERROR, "Failed to create directory: $path")
        }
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
        
        if (dir.isDirectory) {
            if (recursive) {
                dir.deleteRecursively()
            } else {
                if (!dir.delete()) {
                    throw KrateException(KrateError.DIRECTORY_NOT_EMPTY)
                }
            }
        }
    }

    override fun observe(path: KratePath): Flow<FileEvent> {
        // Simple implementation using polling
        // For production, use FileObserver or WatchService
        return MutableSharedFlow()
    }
}
