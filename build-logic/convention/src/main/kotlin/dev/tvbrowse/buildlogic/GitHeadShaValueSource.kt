package dev.tvbrowse.buildlogic

import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import java.io.File

/**
 * The commit SHA for BuildConfig when CI does not pass TVBROWSE_GIT_SHA.
 * It reads `.git/HEAD` as plain files: no `git` process and no timestamp (CR-31, ES-8.2).
 */
@Suppress("UnnecessaryAbstractClass") // Gradle instantiates ValueSource subclasses and injects `parameters`.
abstract class GitHeadShaValueSource : ValueSource<String, GitHeadShaValueSource.Parameters> {
    interface Parameters : ValueSourceParameters {
        val gitDir: DirectoryProperty
    }

    override fun obtain(): String = GitHead.resolve(parameters.gitDir.get().asFile) ?: GitHead.UNKNOWN
}

/**
 * Resolves the commit that `.git/HEAD` points to, from loose refs or `packed-refs`.
 *
 * In a git worktree or a submodule, `.git` is a file (`gitdir: ...`), not a directory, so this returns null
 * and the build uses [UNKNOWN]. CI is not affected: it passes TVBROWSE_GIT_SHA.
 */
object GitHead {
    const val UNKNOWN = "unknown"
    private const val REF_PREFIX = "ref: "

    fun resolve(gitDir: File): String? {
        val head = File(gitDir, "HEAD").takeIf { it.isFile }?.readText()?.trim().orEmpty()
        val ref = head.removePrefix(REF_PREFIX)
        val looseRef = File(gitDir, ref)
        return when {
            head.isEmpty() -> null
            !head.startsWith(REF_PREFIX) -> head
            looseRef.isFile -> looseRef.readText().trim()
            else -> packedRef(gitDir, ref)
        }
    }

    private fun packedRef(gitDir: File, ref: String): String? = File(gitDir, "packed-refs")
        .takeIf { it.isFile }
        ?.readLines()
        ?.map { it.trim() }
        ?.firstOrNull { it.endsWith(" $ref") }
        ?.substringBefore(' ')
}
