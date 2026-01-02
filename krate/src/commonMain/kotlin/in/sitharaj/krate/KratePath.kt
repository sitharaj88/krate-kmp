package `in`.sitharaj.krate

/**
 * Type-safe path representation for file system operations.
 * Provides platform-agnostic path handling.
 */
public class KratePath private constructor(
    public val segments: List<String>
) {
    /**
     * The name of the file or directory (last segment).
     */
    public val name: String
        get() = segments.lastOrNull() ?: ""

    /**
     * The file extension, if any.
     */
    public val extension: String?
        get() = name.substringAfterLast('.', "").takeIf { it.isNotEmpty() && it != name }

    /**
     * The parent path, or null if this is the root.
     */
    public val parent: KratePath?
        get() = if (segments.size > 1) KratePath(segments.dropLast(1)) else null

    /**
     * Whether this path is absolute (starts from root).
     */
    public val isAbsolute: Boolean
        get() = segments.firstOrNull()?.startsWith("/") == true

    /**
     * Creates a child path by appending a segment.
     */
    public operator fun div(child: String): KratePath {
        return KratePath(segments + child.split("/").filter { it.isNotEmpty() })
    }

    /**
     * Creates a sibling path by replacing the last segment.
     */
    public fun sibling(name: String): KratePath {
        return parent?.div(name) ?: of(name)
    }

    /**
     * Resolves this path relative to another path.
     */
    public fun resolve(other: KratePath): KratePath {
        return KratePath(segments + other.segments)
    }

    /**
     * Returns the path as a platform-specific string.
     */
    public fun toPathString(separator: String = "/"): String {
        return segments.joinToString(separator)
    }

    override fun toString(): String = toPathString()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is KratePath) return false
        return segments == other.segments
    }

    override fun hashCode(): Int = segments.hashCode()

    public companion object {
        /**
         * Creates a path from segments.
         */
        public fun of(vararg segments: String): KratePath {
            val allSegments = segments.flatMap { it.split("/") }.filter { it.isNotEmpty() }
            return KratePath(allSegments)
        }

        /**
         * Parses a path string into a KratePath.
         */
        public fun parse(path: String): KratePath {
            return of(path)
        }

        /**
         * The root path.
         */
        public val ROOT: KratePath = KratePath(emptyList())
    }
}
