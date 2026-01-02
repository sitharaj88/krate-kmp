package `in`.sitharaj.krate

/**
 * File metadata information.
 */
public data class FileMetadata(
    /**
     * The file or directory name.
     */
    public val name: String,
    
    /**
     * The full path to the file.
     */
    public val path: KratePath,
    
    /**
     * File size in bytes. -1 for directories.
     */
    public val size: Long,
    
    /**
     * Last modified timestamp in milliseconds.
     */
    public val lastModified: Long,
    
    /**
     * Whether this is a directory.
     */
    public val isDirectory: Boolean,
    
    /**
     * Whether the file is readable.
     */
    public val isReadable: Boolean = true,
    
    /**
     * Whether the file is writable.
     */
    public val isWritable: Boolean = true
)

/**
 * Represents an entry in a directory listing.
 */
public sealed class KrateEntry {
    public abstract val path: KratePath
    public abstract val name: String

    /**
     * A file entry.
     */
    public data class File(
        override val path: KratePath,
        override val name: String,
        public val size: Long,
        public val lastModified: Long
    ) : KrateEntry()

    /**
     * A directory entry.
     */
    public data class Directory(
        override val path: KratePath,
        override val name: String
    ) : KrateEntry()
}

/**
 * File system events for observation.
 */
public sealed class FileEvent {
    public abstract val path: KratePath

    /**
     * A file or directory was created.
     */
    public data class Created(override val path: KratePath) : FileEvent()

    /**
     * A file or directory was modified.
     */
    public data class Modified(override val path: KratePath) : FileEvent()

    /**
     * A file or directory was deleted.
     */
    public data class Deleted(override val path: KratePath) : FileEvent()
}

/**
 * Result of a file operation.
 */
public sealed class KrateResult<out T> {
    /**
     * Successful operation with a value.
     */
    public data class Success<T>(public val value: T) : KrateResult<T>()

    /**
     * Failed operation with an error.
     */
    public data class Failure(public val error: KrateError) : KrateResult<Nothing>()

    public fun getOrNull(): T? = (this as? Success)?.value

    public fun getOrThrow(): T = when (this) {
        is Success -> value
        is Failure -> throw error.toException()
    }
}

/**
 * Krate file system errors.
 */
public enum class KrateError {
    FILE_NOT_FOUND,
    PERMISSION_DENIED,
    ALREADY_EXISTS,
    NOT_A_FILE,
    NOT_A_DIRECTORY,
    DIRECTORY_NOT_EMPTY,
    IO_ERROR,
    UNKNOWN;

    public fun toException(): KrateException = KrateException(this)
}

/**
 * Exception wrapper for Krate errors.
 */
public class KrateException(
    public val error: KrateError,
    message: String? = null
) : Exception(message ?: "Krate error: $error")
