package com.stormdream.emulator.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import com.stormdream.emulator.R
import com.stormdream.emulator.StormDreamApplication
import com.stormdream.emulator.model.RomEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import ru.stormgames.dream.NativeCore
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

object RomRepository {
    private val ROM_EXTENSIONS = setOf("cdi", "chd", "gdi", "cue", "m3u", "vms", "vmu", "dci", "lst", "bin")
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")
    private val DISC_SHEET_EXTENSIONS = setOf("gdi", "cue", "m3u")
    private val SINGLE_DISC_EXTENSIONS = setOf("cdi", "chd")
    private val VMU_EXTENSIONS = setOf("vms", "vmu", "dci")
    private val AUTO_DISCOVERY_SUBDIRS = listOf(
        "CONSOLES/Sega Dreamcast",
        "HANDHELDS/Sega VMU",
        "ARCADES/Sega Naomi",
        "ARCADES/Sega Naomi 2",
        "ARCADES/Sammy Atomiswave",
        "ARCADES/Sega Hikaru",
        "ARCADES/Sega System SP",
        "CONSOLES/Sega VMU",
        "CONSOLES/Sega Naomi",
        "CONSOLES/Sega Naomi 2",
        "CONSOLES/Sammy Atomiswave",
        "CONSOLES/Sega Hikaru",
        "CONSOLES/Sega System SP",
        "Dreamcast",
        "VMU",
        "Naomi",
        "Naomi 2",
        "Atomiswave",
        "Hikaru",
        "System SP",
    )
    private val VALID_PLATFORMS = setOf(
        NativeCore.PLATFORM_DREAMCAST,
        NativeCore.PLATFORM_VMU,
        NativeCore.PLATFORM_NAOMI,
        NativeCore.PLATFORM_NAOMI2,
        NativeCore.PLATFORM_ATOMISWAVE,
        NativeCore.PLATFORM_HIKARU,
        NativeCore.PLATFORM_SYSTEM_SP,
    )

    fun getDefaultFallbackRomsDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "roms").apply { mkdirs() }

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (!dir.isDirectory) return false
        return dir.listFiles()?.any { f ->
            f.isFile && f.extension.lowercase() in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS)
        } == true
    }

    fun getAutoDiscoveredDirs(): List<File> {
        val gamesRoots = buildList {
            add(File("/storage/emulated/0/GAMES"))
            runCatching { Environment.getExternalStorageDirectory() }.getOrNull()?.let { ext ->
                add(File(ext, "GAMES"))
            }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }

        val out = mutableListOf<File>()
        val seenPaths = HashSet<String>()
        for (root in gamesRoots) {
            if (!root.isDirectory || !root.canRead()) continue
            for (rel in AUTO_DISCOVERY_SUBDIRS) {
                val dir = File(root, rel)
                if (dir.isDirectory && dir.canRead()) {
                    val key = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (seenPaths.add(key)) {
                        out.add(dir)
                    }
                }
            }
        }
        return out
    }

    fun hasAnyScanSource(context: Context): Boolean =
        DreamPrefs.getRomFolders().isNotEmpty() ||
            hasLocalFallbackRoms(context) ||
            getAutoDiscoveredDirs().isNotEmpty()

    suspend fun scanFolders(context: Context, forceRescan: Boolean = false): List<RomEntry> = withContext(Dispatchers.IO) {
        val existingList = DreamPrefs.getCachedRoms().filterNot { it.isCloudSgw || it.uriString.startsWith("sgw://") }
        val existingByUri = existingList.associateBy { it.uriString }
        val result = mutableListOf<RomEntry>()
        val folders = DreamPrefs.getRomFolders()
        val unreachableFolders = mutableListOf<String>()
        val scannedLocalDirKeys = HashSet<String>()

        for (folderStr in folders) {
            val treeUri = runCatching { Uri.parse(folderStr) }.getOrNull() ?: continue
            if (treeUri.scheme == "file") {
                val dir = treeUri.path?.let { File(it) }
                if (dir != null && dir.isDirectory && dir.canRead()) {
                    val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
                    if (scannedLocalDirKeys.add(canonical)) {
                        scanLocalDir(context, dir, existingByUri, result, depth = 0, forceRescan = forceRescan)
                    }
                } else {
                    unreachableFolders.add(folderStr)
                }
                continue
            }
            val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            if (rootDoc == null || !rootDoc.exists() || !rootDoc.isDirectory) {
                unreachableFolders.add(folderStr)
                continue
            }
            scanDocumentDir(
                context = context,
                dir = rootDoc,
                existingByUri = existingByUri,
                out = result,
                depth = 0,
                forceRescan = forceRescan,
            )
        }

        // Preserve cached ROMs belonging to temporarily detached MicroSD / USB OTG volumes
        if (unreachableFolders.isNotEmpty()) {
            for (prev in existingList) {
                if (RomDeletionHelper.belongsToUnreachableFolder(prev.uriString, unreachableFolders)) {
                    result.add(prev)
                }
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (fallbackDir.isDirectory && fallbackDir.canRead()) {
            val canonical = runCatching { fallbackDir.canonicalPath }.getOrDefault(fallbackDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, fallbackDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        for (autoDir in getAutoDiscoveredDirs()) {
            val canonical = runCatching { autoDir.canonicalPath }.getOrDefault(autoDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, autoDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
            }
        }

        val seenUris = HashSet<String>(result.size)
        val seenPhysicalKeys = HashSet<String>(result.size)
        val deduped = ArrayList<RomEntry>(result.size)
        for (entry in result) {
            if (!seenUris.add(entry.uriString)) continue
            val physicalKey = resolvePhysicalPathKey(entry.uriString)
            if (physicalKey != null && !seenPhysicalKeys.add(physicalKey)) continue
            deduped.add(entry)
        }
        DreamPrefs.saveCachedRoms(deduped)
        deduped
    }

    private fun resolvePhysicalPathKey(uriString: String): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme == "file") {
            val p = uri.path ?: return null
            return runCatching { File(p).canonicalPath }.getOrDefault(p)
        }
        if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
            val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return null
            if (docId.startsWith("primary:")) {
                val rel = docId.removePrefix("primary:").trimStart('/')
                val f = File("/storage/emulated/0", rel)
                return runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            }
        }
        return null
    }

    private fun scanLocalDir(
        context: Context,
        dir: File,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (child.isDirectory) {
                scanLocalDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }
            val inspected = inspectUri(context, uri, name)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else {
                    fresh
                }
            }
            if (inspected != null) {
                out.add(inspected)
            }
        }
    }

    private fun scanDocumentDir(
        context: Context,
        dir: DocumentFile,
        existingByUri: Map<String, RomEntry>,
        out: MutableList<RomEntry>,
        depth: Int,
        forceRescan: Boolean,
    ) {
        if (depth > 8) return
        val children = dir.listFiles()
        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                scanDocumentDir(context, child, existingByUri, out, depth + 1, forceRescan)
                continue
            }
            val ext = childName.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue

            val uriStr = child.uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }

            val inspected = inspectUri(context, child.uri, childName)?.let { fresh ->
                if (prev != null) {
                    fresh.copy(
                        isFavorite = prev.isFavorite,
                        coreOverride = prev.coreOverride,
                        softPatchUri = prev.softPatchUri,
                        customName = prev.customName,
                        lastPlayedEpochMs = prev.lastPlayedEpochMs,
                        totalPlaySeconds = prev.totalPlaySeconds,
                    )
                } else {
                    fresh
                }
            }
            if (inspected != null) {
                out.add(inspected)
            }
        }
    }

    fun inspectUri(
        context: Context,
        uri: Uri,
        fileNameHint: String? = null,
    ): RomEntry? {
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        val info = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            NativeCore.inspectRomFile(uri.path!!)
        } else {
            val romBytesPair = runCatching { extractRomBytes(context, uri, name, ext) }.getOrNull() ?: return null
            val (bytes, innerName) = romBytesPair
            NativeCore.inspectRomBuffer(bytes, "${uri.path ?: ""}/$innerName")
        } ?: return null
        if (info.platform == NativeCore.PLATFORM_NONE) return null

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = info.title.ifBlank { name.substringBeforeLast('.') },
            platform = info.platform,
            gameCode = info.gameCode,
            region = resolveNormalizedRomRegion(info.region, name),
            crc32 = info.crc32,
            md5 = info.md5,
            romSize = info.romSize,
            hwFlags = info.hwFlags,
            discIndex = info.discIndex,
            discCount = info.discCount,
            vmuAttached = info.vmuAttached,
        )
    }

    fun resolveFileName(context: Context, uri: Uri): String {
        DocumentFile.fromSingleUri(context, uri)?.name?.let { return it }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "disc.chd"
    }

    suspend fun materializeRomToCache(context: Context, rom: RomEntry): File? = withContext(Dispatchers.IO) {
        val isArcade = rom.platform in setOf(
            NativeCore.PLATFORM_NAOMI,
            NativeCore.PLATFORM_NAOMI2,
            NativeCore.PLATFORM_ATOMISWAVE,
            NativeCore.PLATFORM_HIKARU,
            NativeCore.PLATFORM_SYSTEM_SP,
        )
        val uri = Uri.parse(rom.uriString)
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val localFile = File(uri.path!!)
            if (localFile.isFile && localFile.canRead()) {
                val localExt = localFile.extension.lowercase()
                if (localExt in ARCHIVE_EXTENSIONS && rom.platform == NativeCore.PLATFORM_DREAMCAST) {
                    val unpacked = unpackDreamcastArchiveToDir(context, Uri.fromFile(localFile), localFile.name, localExt)
                    if (unpacked != null) return@withContext unpacked
                }
                if (isArcade) {
                    val targetDir = localFile.parentFile ?: File(context.cacheDir, "active_roms").apply { mkdirs() }
                    stageArcadeParentAndBiosZips(context, uri, targetDir)
                }
                return@withContext localFile
            }
        }
        val ext = rom.fileName.substringAfterLast('.', "").lowercase()
        val cacheDir = File(context.cacheDir, "active_roms").apply { mkdirs() }
        val safeBase = rom.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        if (ext !in ARCHIVE_EXTENSIONS && uri.scheme == "content") {
            val outFile = File(cacheDir, safeBase)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return@withContext null
            return@withContext outFile
        }
        // Arcade platforms (Naomi, Naomi 2, Atomiswave, Hikaru, System SP) use full multi-ROM .zip/.7z intact
        if (isArcade) {
            val outFile = File(cacheDir, safeBase)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return@withContext null
            stageArcadeParentAndBiosZips(context, uri, cacheDir)
            return@withContext outFile
        }
        if (rom.platform == NativeCore.PLATFORM_DREAMCAST) {
            val unpacked = unpackDreamcastArchiveToDir(context, uri, rom.fileName, ext)
            if (unpacked != null) return@withContext unpacked
        }
        val pair = runCatching { extractRomBytes(context, uri, rom.fileName, ext) }.getOrNull() ?: return@withContext null
        val (bytes, innerName) = pair
        val safeName = innerName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(cacheDir, safeName)
        FileOutputStream(outFile).use { it.write(bytes) }
        outFile
    }

    private val ARCADE_BIOS_ZIPS = listOf(
        "awbios.zip",
        "naomi.zip",
        "naomi2.zip",
        "hikaru.zip",
        "mie.zip",
        "jvs13551.zip",
        "segasp.zip",
        "airlbios.zip",
        "f355bios.zip",
        "f355dlx.zip",
        "hod2bios.zip",
    )

    internal fun stageArcadeParentAndBiosZips(context: Context, romUri: Uri?, targetDir: File) {
        val biosRoots = buildList {
            val cfgBios = DreamPrefs.coreConfigState.value.biosDcDir.trim()
            if (cfgBios.isNotEmpty()) {
                add(File(cfgBios))
                add(File(cfgBios, "dc"))
            }
            val bundled = File(context.filesDir, "bios")
            add(bundled)
            add(File(bundled, "dc"))
        }.filter { it.isDirectory }

        for (biosName in ARCADE_BIOS_ZIPS) {
            val dst = File(targetDir, biosName)
            if (dst.isFile && dst.length() > 0L) continue
            val src = biosRoots.asSequence()
                .map { File(it, biosName) }
                .firstOrNull { it.isFile && it.length() > 0L }
            if (src != null) {
                runCatching { src.copyTo(dst, overwrite = true) }
            }
        }

        // Also stage any sibling BIOS/parent zips from the ROM's SAF folder if present
        if (romUri != null && romUri.scheme == "content") {
            val parentDoc = runCatching {
                com.stormdream.emulator.sgw.RomFileReplacementManager.findSafParentDirectory(context, romUri)
            }.getOrNull()
            if (parentDoc != null) {
                val needed = ARCADE_BIOS_ZIPS.mapTo(HashSet()) { it.lowercase() }
                for (child in runCatching { parentDoc.listFiles().toList() }.getOrDefault(emptyList())) {
                    val cname = child.name ?: continue
                    if (cname.lowercase() !in needed) continue
                    val dst = File(targetDir, cname)
                    if (dst.isFile && dst.length() > 0L) continue
                    runCatching {
                        context.contentResolver.openInputStream(child.uri)?.use { input ->
                            FileOutputStream(dst).use { output -> input.copyTo(output) }
                        }
                        val dcBiosDir = File(File(context.filesDir, "bios"), "dc").apply { mkdirs() }
                        val biosDst = File(dcBiosDir, cname)
                        if (!biosDst.isFile || biosDst.length() == 0L) {
                            dst.copyTo(biosDst, overwrite = true)
                        }
                    }
                }
            }
        }
    }

    internal fun parseCueReferencedFiles(cueText: String): List<String> {
        val quoted = Regex("""(?i)\bFILE\s+"([^"]+)"\s+""")
        val unquoted = Regex("""(?i)\bFILE\s+(\S+)\s+""")
        val out = LinkedHashSet<String>()
        for (line in cueText.lineSequence()) {
            val trimmed = line.trim()
            val m1 = quoted.find(trimmed)
            if (m1 != null) {
                out.add(m1.groupValues[1].trim())
            } else {
                val m2 = unquoted.find(trimmed)
                if (m2 != null) out.add(m2.groupValues[1].trim())
            }
        }
        return out.toList()
    }

    internal fun parseM3uReferencedFiles(m3uText: String): List<String> =
        m3uText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .distinct()
            .toList()

    private fun unpackDreamcastArchiveToDir(
        context: Context,
        uri: Uri,
        archiveName: String,
        ext: String,
    ): File? = runCatching {
        val stem = archiveName.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9._-]"), "_")
        val unpackDir = File(File(context.cacheDir, "active_roms"), stem).apply { mkdirs() }
        var primaryFile: File? = null
        var fallbackDisc: File? = null

        fun considerCandidate(outFile: File) {
            val e = outFile.extension.lowercase()
            if (e in DISC_SHEET_EXTENSIONS && primaryFile == null) {
                primaryFile = outFile
            } else if (e in SINGLE_DISC_EXTENSIONS && fallbackDisc == null) {
                fallbackDisc = outFile
            }
        }

        if (ext == "zip") {
            var hasDiscEntry = false
            context.contentResolver.openInputStream(uri)?.use { s ->
                ZipInputStream(s).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        if (eExt in DISC_SHEET_EXTENSIONS || eExt in SINGLE_DISC_EXTENSIONS) {
                            hasDiscEntry = true
                            break
                        }
                    }
                }
            }
            if (!hasDiscEntry) return@runCatching null
            context.contentResolver.openInputStream(uri)?.use { s ->
                ZipInputStream(s).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val cleanName = File(entry.name).name
                        if (cleanName.isBlank()) continue
                        val outFile = File(unpackDir, cleanName)
                        FileOutputStream(outFile).use { zis.copyTo(it) }
                        considerCandidate(outFile)
                    }
                }
            }
            return@runCatching primaryFile ?: fallbackDisc
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_dream_dc_", ".7z", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output) }
                } ?: return@runCatching null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    val entries = sz.entries.toList()
                    val hasDiscEntry = entries.any { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in (DISC_SHEET_EXTENSIONS + SINGLE_DISC_EXTENSIONS) }
                    if (!hasDiscEntry) return@runCatching null
                }
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val cleanName = File(entry.name).name
                        if (cleanName.isBlank()) continue
                        val outFile = File(unpackDir, cleanName)
                        FileOutputStream(outFile).use { fos ->
                            var rem = entry.size
                            while (rem > 0) {
                                val rd = sz.read(buf, 0, minOf(buf.size.toLong(), rem).toInt())
                                if (rd <= 0) break
                                fos.write(buf, 0, rd)
                                rem -= rd
                            }
                        }
                        considerCandidate(outFile)
                    }
                }
                return@runCatching primaryFile ?: fallbackDisc
            } finally {
                tmpArchive.delete()
            }
        }
        null
    }.getOrNull()

    suspend fun materializeUriToCache(context: Context, uri: Uri, prefix: String): File? = withContext(Dispatchers.IO) {
        val name = resolveFileName(context, uri).replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dir = File(context.cacheDir, prefix).apply { mkdirs() }
        val outFile = File(dir, name)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            } ?: return@withContext null
            outFile
        }.getOrNull()
    }

    private fun extractRomBytes(context: Context, uri: Uri, name: String, ext: String): Pair<ByteArray, String>? {
        if (ext == "zip") {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    var entryCount = 0
                    var singleBinBytes: ByteArray? = null
                    var singleBinName: String? = null
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        entryCount++
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        val innerBase = entry.name.substringAfterLast('/')
                        if (eExt in VMU_EXTENSIONS || eExt in SINGLE_DISC_EXTENSIONS || eExt in DISC_SHEET_EXTENSIONS) {
                            return zis.readBytes() to innerBase
                        }
                        if (entryCount == 1 && eExt == "bin" && entry.size in 1..(256 * 1024)) {
                            singleBinBytes = zis.readBytes()
                            singleBinName = innerBase
                        }
                    }
                    if (entryCount == 1 && singleBinBytes != null && singleBinName != null &&
                        !singleBinName.lowercase().contains("dc_")
                    ) {
                        return singleBinBytes to singleBinName
                    }
                }
            }
            // Arcade multi-ROM zip (Naomi / Naomi 2 / Atomiswave / Hikaru / System SP): return full zip intact
            context.contentResolver.openInputStream(uri)?.use { stream ->
                return stream.readBytes() to name
            }
            return null
        }

        if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_dream_", ".7z", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output) }
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    var entryCount = 0
                    var singleBinBytes: ByteArray? = null
                    var singleBinName: String? = null
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        entryCount++
                        val eExt = entry.name.substringAfterLast('.', "").lowercase()
                        val innerBase = entry.name.substringAfterLast('/')
                        if (eExt in VMU_EXTENSIONS || eExt in SINGLE_DISC_EXTENSIONS || eExt in DISC_SHEET_EXTENSIONS) {
                            val bytes = ByteArray(entry.size.toInt())
                            var offset = 0
                            while (offset < bytes.size) {
                                val rd = sz.read(bytes, offset, bytes.size - offset)
                                if (rd <= 0) break
                                offset += rd
                            }
                            return bytes to innerBase
                        }
                        if (entryCount == 1 && eExt == "bin" && entry.size in 1..(256 * 1024)) {
                            val bytes = ByteArray(entry.size.toInt())
                            var offset = 0
                            while (offset < bytes.size) {
                                val rd = sz.read(bytes, offset, bytes.size - offset)
                                if (rd <= 0) break
                                offset += rd
                            }
                            singleBinBytes = bytes
                            singleBinName = innerBase
                        }
                    }
                    if (entryCount == 1 && singleBinBytes != null && singleBinName != null &&
                        !singleBinName.lowercase().contains("dc_")
                    ) {
                        return singleBinBytes to singleBinName
                    }
                }
                // Arcade multi-ROM .7z fallback: return full archive intact
                return tmpArchive.readBytes() to name
            } finally {
                tmpArchive.delete()
            }
        }

        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        return bytes to name
    }

    fun getRomStorageKey(rom: RomEntry): String {
        val seed = if (rom.md5.isNotBlank()) rom.md5 else rom.uriString
        val md = MessageDigest.getInstance("SHA-1").digest(seed.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    fun getSaveDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "saves").apply { mkdirs() }

    fun getStateDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "states").apply { mkdirs() }

    fun getSramFile(context: Context, rom: RomEntry): File =
        File(getSaveDir(context), "${getRomStorageKey(rom)}.sav")

    fun getStateFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.ss")

    fun getStateThumbFile(context: Context, rom: RomEntry, slot: Int): File =
        File(getStateDir(context), "${getRomStorageKey(rom)}_slot$slot.png")

    fun updateRomInCache(uriString: String, transform: (RomEntry) -> RomEntry): List<RomEntry> {
        val current = DreamPrefs.getCachedRoms()
        val updated = current.map { entry ->
            if (entry.uriString == uriString) transform(entry) else entry
        }
        DreamPrefs.saveCachedRoms(updated)
        return updated
    }

    @StringRes
    fun regionRes(rawRegion: String): Int? = when (rawRegion.trim().lowercase()) {
        "usa", "us", "u" -> R.string.region_usa
        "europe", "eur", "eu", "e" -> R.string.region_europe
        "japan", "jpn", "jp", "j" -> R.string.region_japan
        "russia", "rus", "ru" -> R.string.region_russia
        "world", "ww", "wld", "w" -> R.string.region_world
        else -> null
    }

    private fun canonicalRegionCode(rawRegion: String): String = when (rawRegion.trim().uppercase()) {
        "USA", "US", "U" -> "USA"
        "EUROPE", "EUR", "EU", "E" -> "EUR"
        "JAPAN", "JPN", "JP", "J" -> "JPN"
        "RUSSIA", "RUS", "RU", "R" -> "RUS"
        "KOREA", "KOR", "KR" -> "KOR"
        "CHINA", "CHN", "CN" -> "CHN"
        "GERMANY", "GER", "DE" -> "GER"
        "FRANCE", "FRA", "FR" -> "FRA"
        "ITALY", "ITA", "IT" -> "ITA"
        "SPAIN", "SPA", "ES" -> "SPA"
        "AUSTRALIA", "AUS", "AU" -> "AUS"
        "TAIWAN", "TWN", "TW" -> "TWN"
        "WORLD", "WW", "WLD", "W", "" -> "WW"
        else -> rawRegion.trim().uppercase()
    }

    fun localizeRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion)
        return if (resId != null) StormDreamApplication.appString(resId) else canonicalRegionCode(rawRegion)
    }

    @Composable
    fun localizedRegion(rawRegion: String): String {
        val resId = regionRes(rawRegion)
        return if (resId != null) stringResource(resId) else canonicalRegionCode(rawRegion)
    }

    internal fun resolveNormalizedRomRegion(headerRegion: String, fileName: String): String {
        val u = fileName.uppercase()
        if ("[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUSSIA)" in u) {
            return "RUS"
        }
        val clean = headerRegion.trim()
        if (clean.isBlank() || clean.equals("WW", ignoreCase = true) ||
            clean.equals("WLD", ignoreCase = true) || clean.equals("World", ignoreCase = true)
        ) {
            return detectRegionFallback(fileName)
        }
        return clean
    }

    private fun detectRegionFallback(fileName: String): String {
        val u = fileName.uppercase()
        return when {
            "[RUS]" in u || "[M. RUS]" in u || "(RU)" in u || "[RU]" in u || "(RUS" in u || "(RUSSIA" in u -> "RUS"
            "(USA" in u || "(U)" in u || "[U]" in u || "[US]" in u -> "USA"
            "(EUR" in u || "(E)" in u || "[E]" in u || "[EU]" in u || "(EUROPE" in u -> "EUR"
            "(JPN" in u || "(JAPAN" in u || "(J)" in u || "[J]" in u || "[JP]" in u -> "JPN"
            "(AUS" in u || "(AUSTRALIA" in u || "(A)" in u -> "AUS"
            "(GER" in u || "(GERMANY" in u -> "GER"
            "(FRA" in u || "(FRANCE" in u -> "FRA"
            "(ITA" in u || "(ITALY" in u -> "ITA"
            "(SPA" in u || "(SPAIN" in u -> "SPA"
            else -> "WW"
        }
    }
}
