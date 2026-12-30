package com.programmersbox.clickwheel.data

import com.programmersbox.clickwheel.isMac
import com.programmersbox.clickwheel.isWindows
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.TimeUnit

/** What FFmpeg can play: everything Apple's player can, and Ogg. */
private val TYPES = AUDIO_TYPES + setOf("ogg", "oga", "opus")

/** Places that hold programs, caches and system files rather than someone's music. */
private val SKIPPED_NAMES = setOf(
  "node_modules", "appdata", "windows", "program files", "program files (x86)", "programdata", "\$recycle.bin",
  "system volume information", "lost+found",
)

/** Folders that macOS shows as a single file, such as apps and photo libraries. */
private val PACKAGE_TYPES = setOf(
  "app", "bundle", "framework", "photoslibrary", "band", "logicx", "fcpbundle", "imovielibrary", "tvlibrary", "backupdb",
)
private val NETWORK_DISKS = setOf("smbfs", "nfs", "nfs4", "afpfs", "webdav", "cifs", "sshfs", "fuse.sshfs")

/** Every user's folders and every attached drive. */
fun wholeComputer(): List<File> = when {
  isMac -> listOf(File("/Users"), File("/Volumes"))
  isWindows -> File.listRoots().toList()
  else -> listOf("/home", "/media", "/run/media", "/mnt").map(::File)
}

/** Goes by the name only. */
fun isAudio(file: Path): Boolean {
  val name = file.fileName.toString()
  return !name.startsWith('.') && name.substringAfterLast('.', "").lowercase() in TYPES
}

/** Finds the audio files below [roots]. Folders that cannot be read are passed over. */
fun findMusic(roots: List<File>): Set<File> {
  val found = mutableSetOf<File>()
  roots.filter(File::isDirectory).forEach { root ->
    Files.walkFileTree(root.toPath(), object : SimpleFileVisitor<Path>() {
      override fun preVisitDirectory(folder: Path, attributes: BasicFileAttributes) =
        if (folder == root.toPath() || worthSearching(folder)) FileVisitResult.CONTINUE else FileVisitResult.SKIP_SUBTREE

      override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
        if (attributes.isRegularFile && isAudio(file)) found += file.toFile()
        return FileVisitResult.CONTINUE
      }

      override fun visitFileFailed(file: Path, error: IOException) = FileVisitResult.CONTINUE
      override fun postVisitDirectory(folder: Path, error: IOException?) = FileVisitResult.CONTINUE
    })
  }
  return found
}

private fun worthSearching(folder: Path): Boolean {
  val name = folder.fileName?.toString()?.lowercase() ?: return true
  if (name.startsWith('.') || name in SKIPPED_NAMES || name.substringAfterLast('.', "") in PACKAGE_TYPES) return false
  // The Library folder in a Mac user's home belongs to apps.
  if (isMac && name == "library" && folder.parent?.parent == Path.of("/Users")) return false
  val isDrive = isMac && folder.parent == Path.of("/Volumes")
  return !isDrive || try {
    Files.getFileStore(folder).type() !in NETWORK_DISKS
  } catch (_: IOException) {
    false
  }
}

/** Leaves out files that exist only in iCloud, because reading one would download it. */
fun withoutCloudOnly(files: List<File>): List<File> {
  if (!isMac) return files
  return files.chunked(200).flatMap { some ->
    val flags = try {
      val process = ProcessBuilder(listOf("/usr/bin/stat", "-f", "%f") + some.map { it.path })
        .redirectError(ProcessBuilder.Redirect.DISCARD).start()
      val lines = process.inputStream.bufferedReader().readLines()
      process.waitFor(5, TimeUnit.SECONDS)
      lines.map { it.toLongOrNull() ?: 0 }
    } catch (_: IOException) {
      emptyList()
    }
    // A file that vanished meanwhile shifts the lines, so then trust none of them and keep every file.
    if (flags.size != some.size) some else some.filterIndexed { i, _ -> flags[i] and DATALESS == 0L }
  }
}

private const val DATALESS = 0x40000000L
