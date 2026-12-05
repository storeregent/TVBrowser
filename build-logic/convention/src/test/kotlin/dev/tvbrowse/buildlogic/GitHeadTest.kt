package dev.tvbrowse.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GitHeadTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val sha = "0123456789abcdef0123456789abcdef01234567"

    @Test
    fun resolvesLooseRef() {
        val git = temp.newFolder(".git")
        File(git, "HEAD").writeText("ref: refs/heads/main\n")
        File(git, "refs/heads").mkdirs()
        File(git, "refs/heads/main").writeText("$sha\n")
        assertEquals(sha, GitHead.resolve(git))
    }

    @Test
    fun resolvesPackedRef() {
        val git = temp.newFolder(".git")
        File(git, "HEAD").writeText("ref: refs/heads/feature\n")
        File(git, "packed-refs").writeText("# pack-refs with: peeled\n$sha refs/heads/feature\n")
        assertEquals(sha, GitHead.resolve(git))
    }

    @Test
    fun resolvesDetachedHeadAndMissingRepository() {
        val git = temp.newFolder(".git")
        File(git, "HEAD").writeText("$sha\n")
        assertEquals(sha, GitHead.resolve(git))
        assertNull(GitHead.resolve(temp.newFolder("empty")))
    }
}
