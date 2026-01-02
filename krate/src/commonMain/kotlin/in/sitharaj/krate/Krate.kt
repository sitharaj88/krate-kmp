package `in`.sitharaj.krate

import kotlinx.coroutines.flow.Flow

/**
 * Krate - Enterprise-grade file system API for Kotlin Multiplatform.
 * 
 * Provides unified file operations across Android, iOS, Desktop, and Web.
 */
public interface Krate {

    // ==================== Read Operations ====================

    /**
     * Reads a file as a byte array.
     * @param path The path to the file.
     * @return The file contents as bytes.
     * @throws KrateException if the file doesn't exist or can't be read.
     */
    public suspend fun read(path: KratePath): ByteArray

    /**
     * Reads a file as a UTF-8 string.
     * @param path The path to the file.
     * @return The file contents as a string.
     */
    public suspend fun readText(path: KratePath): String

    /**
     * Reads a file as a byte array, returning null if it doesn't exist.
     */
    public suspend fun readOrNull(path: KratePath): ByteArray?

    // ==================== Write Operations ====================

    /**
     * Writes data to a file, creating parent directories if needed.
     * @param path The path to the file.
     * @param data The data to write.
     * @param append If true, appends to existing file instead of overwriting.
     */
    public suspend fun write(path: KratePath, data: ByteArray, append: Boolean = false)

    /**
     * Writes a string to a file as UTF-8.
     */
    public suspend fun writeText(path: KratePath, text: String, append: Boolean = false)

    /**
     * Opens a source for reading.
     * @param path The path to the file.
     * @return A [kotlinx.io.Source] for reading.
     */
    public suspend fun source(path: KratePath): kotlinx.io.Source

    /**
     * Opens a sink for writing.
     * @param path The path to the file.
     * @param append If true, appends to existing file.
     * @return A [kotlinx.io.Sink] for writing.
     */
    public suspend fun sink(path: KratePath, append: Boolean = false): kotlinx.io.Sink

    // ==================== File Operations ====================

    /**
     * Checks if a file or directory exists.
     */
    public suspend fun exists(path: KratePath): Boolean

    /**
     * Deletes a file.
     * @return true if the file was deleted, false if it didn't exist.
     */
    public suspend fun delete(path: KratePath): Boolean

    /**
     * Copies a file to a new location.
     * @param source The source file path.
     * @param destination The destination path.
     * @param overwrite If true, overwrites existing destination.
     */
    public suspend fun copy(source: KratePath, destination: KratePath, overwrite: Boolean = false)

    /**
     * Moves a file to a new location.
     */
    public suspend fun move(source: KratePath, destination: KratePath, overwrite: Boolean = false)

    /**
     * Gets metadata for a file or directory.
     * @throws KrateException if the path doesn't exist.
     */
    public suspend fun metadata(path: KratePath): FileMetadata

    // ==================== Directory Operations ====================

    /**
     * Creates a directory, including parent directories if needed.
     */
    public suspend fun createDirectory(path: KratePath)

    /**
     * Lists entries in a directory.
     * @param path The directory path.
     * @return List of files and subdirectories.
     */
    public suspend fun list(path: KratePath): List<KrateEntry>

    /**
     * Deletes a directory.
     * @param recursive If true, deletes contents recursively.
     */
    public suspend fun deleteDirectory(path: KratePath, recursive: Boolean = false)

    // ==================== Observation ====================

    /**
     * Observes changes to a file or directory.
     * @param path The path to observe.
     * @return A flow of file events.
     */
    public fun observe(path: KratePath): Flow<FileEvent>
}

/**
 * Platform-aware storage locations.
 */
public expect object KrateLocation {
    /**
     * App-private data directory. Safe for sensitive data.
     */
    public val appData: KratePath

    /**
     * Cache directory. May be cleared by the system.
     */
    public val cache: KratePath

    /**
     * Documents directory. User-accessible on some platforms.
     */
    public val documents: KratePath

    /**
     * Temporary directory. Cleared on app restart.
     */
    public val temp: KratePath

    /**
     * Downloads directory. User-accessible.
     * Android: Requires WRITE_EXTERNAL_STORAGE permission.
     */
    public val downloads: KratePath

    /**
     * Pictures directory. For image files.
     * Android: Requires storage permission for shared access.
     */
    public val pictures: KratePath

    /**
     * Music directory. For audio files.
     */
    public val music: KratePath

    /**
     * Movies/Videos directory. For video files.
     */
    public val movies: KratePath

    /**
     * User's home directory.
     * Desktop: ~ (user home)
     * Mobile: App container root
     * Web: OPFS root
     */
    public val home: KratePath
}
