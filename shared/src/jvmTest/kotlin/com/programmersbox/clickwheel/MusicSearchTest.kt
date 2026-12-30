package com.programmersbox.clickwheel

import com.programmersbox.clickwheel.data.findMusic
import com.programmersbox.clickwheel.data.withoutCloudOnly
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MusicSearchTest {
  private val root = Files.createTempDirectory("search").toFile()

  private fun file(path: String) = root.resolve(path).apply { parentFile.mkdirs(); writeText("x") }

  @AfterTest fun clean() {
    root.deleteRecursively()
  }

  @Test fun findsMusicAnywhereButSkipsProgramsAndHiddenFolders() {
    val wanted = setOf(file("a.mp3"), file("Documents/deep/er/B.FLAC"), file("Downloads/c.ogg"))
    listOf(
      "notes.txt", ".hidden/x.mp3", "Game.app/Contents/x.wav", "code/node_modules/x.mp3", "Program Files/x.wav", "._a.mp3",
    ).forEach(::file)
    assertEquals(wanted, findMusic(listOf(root)))
  }

  @Test fun survivesLinksThatLoopAndMissingFolders() {
    file("a.mp3")
    Files.createSymbolicLink(root.resolve("loop").toPath(), root.toPath())
    assertEquals(1, findMusic(listOf(root, File(root, "missing"))).size)
  }

  @Test fun ordinaryFilesAreNotCloudOnly() {
    val files = listOf(file("a.mp3"), file("b.mp3"))
    assertEquals(files, withoutCloudOnly(files))
  }
}
