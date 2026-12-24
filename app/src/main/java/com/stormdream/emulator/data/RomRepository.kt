package com.stormdream.emulator.data

import com.stormdream.emulator.utils.StormUserStorage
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
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

object RomRepository {
    private const val HEADER_INSPECT_BYTES = 65536
    private const val VMU_INSPECT_MAX_BYTES = 256 * 1024
    private val ROM_EXTENSIONS = setOf(
        "cdi", "chd", "gdi", "cue", "m3u", "m3u8", "vms", "vmu", "dci", "lst", "bin",
        "dat", "elf", "iso", "mds", "mdf", "cso", "ccd", "nrg", "img",
    )
    private val ARCHIVE_EXTENSIONS = setOf("zip", "7z")
    private val DISC_SHEET_EXTENSIONS = setOf("gdi", "cue", "m3u", "m3u8")
    private val SINGLE_DISC_EXTENSIONS = setOf("cdi", "chd", "elf", "iso", "mds", "mdf", "cso", "ccd", "nrg", "img")
    private val VMU_EXTENSIONS = setOf("vms", "vmu", "dci")
    private val TRACK_DATA_EXTENSIONS = setOf("bin", "raw", "img", "iso")
    private val GENERIC_ROM_BASENAMES = setOf(
        "disc", "disk", "game", "rom", "image", "boot", "eboot", "title", "track01", "track1",
    )
    private val GENERIC_PARENT_FOLDERS = setOf(
        "atomiswave", "sammy atomiswave", "dreamcast", "sega dreamcast",
        "naomi", "naomi 2", "naomi2", "hikaru", "system sp", "sega system sp",
        "vmu", "sega vmu", "emulator_games", "roms", "games", "consoles", "arcades", "handhelds",
        "primary", "download", "downloads", "dc", "gdi", "cue", "iso", "chd",
    )
    private val IGNORED_BIOS_FILES = setOf(
        "dc_boot.bin", "dc_flash.bin", "vmu_bios.bin",
        "naomi.zip", "naomi2.zip", "awbios.zip", "hikaru.zip", "segasp.zip",
        "airlbios.zip", "f355bios.zip", "f355dlx.zip", "hod2bios.zip", "mie.zip", "jvs13551.zip",
        "naomi.7z", "naomi2.7z", "awbios.7z", "hikaru.7z", "segasp.7z",
    )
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
        StormUserStorage.resolveSubdir(context, "roms")

    fun hasLocalFallbackRoms(context: Context): Boolean {
        val dir = StormUserStorage.resolveSubdir(context, "roms")
        val legacyDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "roms")
        if (legacyDir.isDirectory && legacyDir.listFiles()?.any { f -> f.isFile && f.extension.lowercase() in (ROM_EXTENSIONS + ARCHIVE_EXTENSIONS) } == true) return true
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

        val userRomsDir = StormUserStorage.resolveSubdir(context, "roms")
        if (userRomsDir.isDirectory && userRomsDir.canRead()) {
            val canonical = runCatching { userRomsDir.canonicalPath }.getOrDefault(userRomsDir.absolutePath)
            if (scannedLocalDirKeys.add(canonical)) {
                scanLocalDir(context, userRomsDir, existingByUri, result, depth = 0, forceRescan = forceRescan)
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

    private fun collectLocalSheetReferencedTracks(files: List<File>): Pair<Set<String>, Boolean> {
        val refs = HashSet<String>()
        var hasDiscSheet = false
        for (f in files) {
            val ext = f.extension.lowercase()
            if (ext !in setOf("gdi", "cue", "m3u", "m3u8", "ccd", "mds")) continue
            if (ext == "gdi" || ext == "cue") hasDiscSheet = true
            val text = runCatching { f.readText() }.getOrNull() ?: continue
            val parsed = when (ext) {
                "cue" -> parseCueReferencedFiles(text)
                "gdi" -> parseGdiReferencedFiles(text)
                "m3u", "m3u8" -> parseM3uReferencedFiles(text)
                "ccd" -> listOf(f.nameWithoutExtension + ".img", f.nameWithoutExtension + ".sub")
                "mds" -> listOf(f.nameWithoutExtension + ".mdf")
                else -> emptyList()
            }
            for (r in parsed) {
                val base = r.replace('\\', '/').substringAfterLast('/').lowercase()
                if (base.isNotBlank()) refs.add(base)
            }
        }
        return refs to hasDiscSheet
    }

    private fun collectDocumentSheetReferencedTracks(context: Context, namedFiles: List<Pair<DocumentFile, String>>): Pair<Set<String>, Boolean> {
        val refs = HashSet<String>()
        var hasDiscSheet = false
        for ((doc, cname) in namedFiles) {
            val ext = cname.substringAfterLast('.', "").lowercase()
            if (ext !in setOf("gdi", "cue", "m3u", "m3u8", "ccd", "mds")) continue
            if (ext == "gdi" || ext == "cue") hasDiscSheet = true
            if (ext == "ccd") {
                val stem = cname.substringBeforeLast('.').lowercase()
                refs.add("$stem.img")
                refs.add("$stem.sub")
                continue
            }
            if (ext == "mds") {
                val stem = cname.substringBeforeLast('.').lowercase()
                refs.add("$stem.mdf")
                continue
            }
            val text = runCatching {
                context.contentResolver.openInputStream(doc.uri)?.use { readHeaderBytes(it, HEADER_INSPECT_BYTES).toString(Charsets.UTF_8) }
            }.getOrNull() ?: continue
            val parsed = when (ext) {
                "cue" -> parseCueReferencedFiles(text)
                "gdi" -> parseGdiReferencedFiles(text)
                "m3u", "m3u8" -> parseM3uReferencedFiles(text)
                else -> emptyList()
            }
            for (r in parsed) {
                val base = r.replace('\\', '/').substringAfterLast('/').lowercase()
                if (base.isNotBlank()) refs.add(base)
            }
        }
        return refs to hasDiscSheet
    }

    private fun isSuppressedTrackOrBios(fileName: String, ext: String, referencedTracks: Set<String>, hasDiscSheet: Boolean): Boolean {
        val lowName = fileName.lowercase()
        if (lowName in IGNORED_BIOS_FILES) return true
        if (ext != "m3u" && ext != "m3u8" && lowName in referencedTracks) return true
        if (ext in TRACK_DATA_EXTENSIONS && lowName in referencedTracks) return true
        if (hasDiscSheet && (ext == "raw" || (ext in TRACK_DATA_EXTENSIONS && TRACK_FILE_NAME_REGEX.matches(lowName)))) return true
        return false
    }

    private val TRACK_FILE_NAME_REGEX = Regex("""(?i).*(?:track\s*\d+|_track\d+)\.(bin|raw|iso|img)$""")

    fun isGenericRomTitle(raw: String?): Boolean {
        val t = raw?.trim().orEmpty()
        if (t.isEmpty()) return true
        val clean = t.substringAfterLast('/').substringAfterLast('\\')
            .lowercase()
            .replace(Regex("""\.(?:gdi|cue|chd|cdi|iso|bin|raw|img|mds|mdf|ccd|nrg|cso|m3u|lst|elf|dat|vms|vmu|dci|zip|7z|tmd)$"""), "")
            .replace('_', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (clean.isEmpty() || clean in GENERIC_ROM_BASENAMES) return true
        return Regex("""^(?:disc|disk|track)\s*0*\d+$""").matches(clean)
    }

    private fun isGenericParentFolder(folder: String?): Boolean {
        val rawLow = folder?.trim()?.lowercase().orEmpty()
        val clean = rawLow.replace('_', ' ').replace(Regex("""\s+"""), " ").trim()
        return clean.isEmpty() || clean in GENERIC_PARENT_FOLDERS || rawLow in GENERIC_PARENT_FOLDERS
    }

    private fun extractParentFolderFromUri(uri: Uri, fileName: String): String? {
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            return File(uri.path!!).parentFile?.name
        }
        val decoded = runCatching { Uri.decode(uri.lastPathSegment ?: uri.toString()) }.getOrNull().orEmpty()
        val normalized = decoded.substringAfterLast(':').replace('\\', '/')
        val parts = normalized.split('/').filter { it.isNotBlank() }
        if (parts.size >= 2) {
            val last = parts.last()
            val candidate = if (last.equals(fileName, ignoreCase = true)) parts[parts.size - 2] else parts.last()
            return candidate.takeIf { it.isNotBlank() }
        }
        return null
    }

    fun resolveGenericRomTitle(
        uri: Uri,
        fileName: String,
        candidateTitle: String?,
        parentFolderHint: String? = null,
    ): String {
        com.stormdream.emulator.model.ArcadeTitleResolver.resolveOrNull(fileName)?.let { return it }
        val trimmedCandidate = candidateTitle?.trim().orEmpty()
        if (!isGenericRomTitle(trimmedCandidate) && !isGenericRomTitle(fileName)) {
            return trimmedCandidate
        }
        val fromHint = parentFolderHint?.trim()?.takeIf { !isGenericParentFolder(it) }
        if (fromHint != null) return fromHint
        val fromUri = extractParentFolderFromUri(uri, fileName)?.trim()?.takeIf { !isGenericParentFolder(it) }
        if (fromUri != null) return fromUri
        if (!isGenericRomTitle(trimmedCandidate)) return trimmedCandidate
        return fileName.substringBeforeLast('.').replace('_', ' ').replace(Regex("""\s+"""), " ").trim().ifBlank { fileName }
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
        val files = children.filter { it.isFile }
        val dirs = children.filter { it.isDirectory }
        val archiveStems = files
            .filter { it.extension.lowercase() in ARCHIVE_EXTENSIONS }
            .mapTo(HashSet()) { it.nameWithoutExtension.lowercase() }
        val (referencedTracks, hasDiscSheet) = collectLocalSheetReferencedTracks(files)

        for (sub in dirs) {
            // Skip MAME CHD subfolders belonging to a parent arcade .zip/.7z in this directory
            if (sub.name.lowercase() in archiveStems) continue
            scanLocalDir(context, sub, existingByUri, out, depth + 1, forceRescan)
        }
        for (child in files) {
            val name = child.name
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (isSuppressedTrackOrBios(name, ext, referencedTracks, hasDiscSheet)) continue
            val uri = Uri.fromFile(child)
            val uriStr = uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && !isGenericRomTitle(prev.internalTitle) && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }
            val inspected = inspectUri(context, uri, name, parentFolderHint = dir.name)?.let { fresh ->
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
        val namedFiles = ArrayList<Pair<DocumentFile, String>>()
        val namedDirs = ArrayList<Pair<DocumentFile, String>>()
        for (child in children) {
            val childName = child.name ?: continue
            if (child.isDirectory) {
                namedDirs.add(child to childName)
            } else {
                namedFiles.add(child to childName)
            }
        }
        val archiveStems = namedFiles
            .filter { (_, n) -> n.substringAfterLast('.', "").lowercase() in ARCHIVE_EXTENSIONS }
            .mapTo(HashSet()) { (_, n) -> n.substringBeforeLast('.').lowercase() }
        val (referencedTracks, hasDiscSheet) = collectDocumentSheetReferencedTracks(context, namedFiles)

        for ((sub, subName) in namedDirs) {
            if (subName.lowercase() in archiveStems) continue
            scanDocumentDir(context, sub, existingByUri, out, depth + 1, forceRescan)
        }
        for ((child, childName) in namedFiles) {
            val ext = childName.substringAfterLast('.', "").lowercase()
            if (ext !in ROM_EXTENSIONS && ext !in ARCHIVE_EXTENSIONS) continue
            if (isSuppressedTrackOrBios(childName, ext, referencedTracks, hasDiscSheet)) continue

            val uriStr = child.uri.toString()
            val isArchive = ext in ARCHIVE_EXTENSIONS
            val childSize = child.length()
            val prev = existingByUri[uriStr]
            if (!forceRescan && prev != null && prev.platform in VALID_PLATFORMS && prev.md5.isNotBlank() && !isGenericRomTitle(prev.internalTitle) && (isArchive || childSize <= 0L || prev.romSize == childSize)) {
                out.add(prev)
                continue
            }

            val inspected = inspectUri(context, child.uri, childName, parentFolderHint = dir.name)?.let { fresh ->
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
        parentFolderHint: String? = null,
    ): RomEntry? {
        val name = fileNameHint ?: resolveFileName(context, uri)
        val ext = name.substringAfterLast('.', "").lowercase()
        var reportedSize = 0L
        val info = (if (ext in ARCHIVE_EXTENSIONS) {
            val inspectedArchive = runCatching { inspectArchiveHeader(context, uri, name, ext) }.getOrNull() ?: return null
            val (bytes, innerName, archSize) = inspectedArchive
            reportedSize = archSize
            val decodedPath = runCatching { Uri.decode(uri.path ?: "") }.getOrDefault(uri.path ?: "")
            val virtualName = if (innerName.equals(name, ignoreCase = true)) {
                "$decodedPath/$name"
            } else {
                "$decodedPath/$name/$innerName"
            }
            NativeCore.inspectRomBuffer(bytes, virtualName)
        } else if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val localFile = File(uri.path!!)
            reportedSize = localFile.length()
            NativeCore.inspectRomFile(localFile.absolutePath)
        } else {
            reportedSize = runCatching { DocumentFile.fromSingleUri(context, uri)?.length() ?: 0L }.getOrDefault(0L)
            val head = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    readHeaderBytes(stream, HEADER_INSPECT_BYTES)
                }
            }.getOrNull() ?: return null
            if (head.isEmpty()) return null
            val decodedPath = runCatching { Uri.decode(uri.path ?: "") }.getOrDefault(uri.path ?: "")
            NativeCore.inspectRomBuffer(head, "$decodedPath/$name")
        }) ?: return null
        if (info.platform == NativeCore.PLATFORM_NONE) return null

        val rawCandidate = if (ext in ARCHIVE_EXTENSIONS) {
            name.substringBeforeLast('.').ifBlank { info.title }
        } else {
            info.title
        }
        val finalTitle = resolveGenericRomTitle(uri, name, rawCandidate, parentFolderHint)

        return RomEntry(
            uriString = uri.toString(),
            fileName = name,
            internalTitle = finalTitle,
            platform = info.platform,
            gameCode = info.gameCode,
            region = resolveNormalizedRomRegion(info.region, name),
            crc32 = info.crc32,
            md5 = info.md5,
            romSize = if (reportedSize > 0L) reportedSize else info.romSize,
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
                FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
            } ?: return@withContext null
            if (ext in setOf("gdi", "cue", "m3u", "lst")) {
                stageSafSheetSiblings(context, uri, outFile, ext, cacheDir)
            }
            return@withContext outFile
        }
        // Arcade platforms (Naomi, Naomi 2, Atomiswave, Hikaru, System SP) use full multi-ROM .zip/.7z intact
        if (isArcade) {
            val outFile = File(cacheDir, safeBase)
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
            } ?: return@withContext null
            stageArcadeParentAndBiosZips(context, uri, cacheDir)
            return@withContext outFile
        }
        if (rom.platform == NativeCore.PLATFORM_DREAMCAST) {
            val unpacked = unpackDreamcastArchiveToDir(context, uri, rom.fileName, ext)
            if (unpacked != null) return@withContext unpacked
        }
        extractSingleArchiveEntryToDir(context, uri, rom.fileName, ext, cacheDir)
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

    internal fun parseGdiReferencedFiles(gdiText: String): List<String> {
        val out = LinkedHashSet<String>()
        val quoted = Regex(""""([^"]+)"""")
        for (line in gdiText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            val parts = trimmed.split(Regex("""\s+"""))
            if (parts.size < 5) continue
            val q = quoted.find(trimmed)
            val fileToken = if (q != null) q.groupValues[1].trim() else parts[4].trim()
            if (fileToken.isNotEmpty()) out.add(fileToken)
        }
        return out.toList()
    }

    internal fun parseLstReferencedFiles(lstText: String): List<String> {
        val out = LinkedHashSet<String>()
        for (line in lstText.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("[")) continue
            val cand = trimmed.substringAfter('=', trimmed).trim().trim('"')
            val ext = cand.substringAfterLast('.', "").lowercase()
            if (ext in setOf("bin", "dat", "rom", "ic", "chd")) {
                out.add(cand)
            }
        }
        return out.toList()
    }

    private fun stageSafSheetSiblings(
        context: Context,
        sheetUri: Uri,
        sheetFile: File,
        sheetExt: String,
        targetDir: File,
        visitedNames: MutableSet<String> = HashSet(),
    ) {
        if (!visitedNames.add(sheetFile.name.lowercase())) return
        val parentDoc = runCatching {
            com.stormdream.emulator.sgw.RomFileReplacementManager.findSafParentDirectory(context, sheetUri)
        }.getOrNull() ?: return
        val text = runCatching { sheetFile.readText() }.getOrNull() ?: return
        val refs = when (sheetExt) {
            "cue" -> parseCueReferencedFiles(text)
            "gdi" -> parseGdiReferencedFiles(text)
            "m3u" -> parseM3uReferencedFiles(text)
            "lst" -> parseLstReferencedFiles(text)
            else -> emptyList()
        }
        if (refs.isEmpty()) return

        val wantedByBase = refs.map { it.replace('\\', '/').substringAfterLast('/') }.associateBy { it.lowercase() }
        val siblings = runCatching { parentDoc.listFiles().toList() }.getOrDefault(emptyList())
        for (child in siblings) {
            val cname = child.name ?: continue
            if (child.isDirectory) continue
            val low = cname.lowercase()
            if (low !in wantedByBase) continue
            val dst = File(targetDir, cname)
            if (!dst.isFile || dst.length() == 0L) {
                runCatching {
                    context.contentResolver.openInputStream(child.uri)?.use { input ->
                        FileOutputStream(dst).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
                    }
                }
            }
            val childExt = cname.substringAfterLast('.', "").lowercase()
            if (childExt in setOf("gdi", "cue") && dst.isFile) {
                stageSafSheetSiblings(context, child.uri, dst, childExt, targetDir, visitedNames)
            }
        }
    }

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
            val directZip = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                File(uri.path!!).takeIf { it.isFile && it.canRead() }
            } else if (uri.scheme == "content" && uri.authority == "com.android.externalstorage.documents") {
                val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                if (docId != null && docId.startsWith("primary:")) {
                    File("/storage/emulated/0", docId.removePrefix("primary:").trimStart('/')).takeIf { it.isFile && it.canRead() }
                } else null
            } else null

            if (directZip != null) {
                java.util.zip.ZipFile(directZip).use { zf ->
                    val fileEntries = zf.entries().asSequence().filter { !it.isDirectory }.toList()
                    val hasDiscEntry = fileEntries.any {
                        it.name.substringAfterLast('.', "").lowercase() in (DISC_SHEET_EXTENSIONS + SINGLE_DISC_EXTENSIONS)
                    }
                    if (!hasDiscEntry) return@runCatching null
                    for (entry in fileEntries) {
                        val cleanName = File(entry.name).name
                        if (cleanName.isBlank()) continue
                        val outFile = File(unpackDir, cleanName)
                        if (outFile.isFile && entry.size > 0L && outFile.length() == entry.size) {
                            considerCandidate(outFile)
                            continue
                        }
                        val tmpFile = File(unpackDir, "$cleanName.tmp")
                        runCatching {
                            zf.getInputStream(entry).use { input ->
                                FileOutputStream(tmpFile).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
                            }
                            if (outFile.exists()) outFile.delete()
                            if (!tmpFile.renameTo(outFile)) {
                                tmpFile.copyTo(outFile, overwrite = true)
                                tmpFile.delete()
                            }
                        }.onFailure {
                            tmpFile.delete()
                            throw it
                        }
                        considerCandidate(outFile)
                    }
                }
                return@runCatching primaryFile ?: fallbackDisc
            }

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
                        val tmpFile = File(unpackDir, "$cleanName.tmp")
                        runCatching {
                            FileOutputStream(tmpFile).use { zis.copyTo(it, bufferSize = 256 * 1024) }
                            if (outFile.exists()) outFile.delete()
                            if (!tmpFile.renameTo(outFile)) {
                                tmpFile.copyTo(outFile, overwrite = true)
                                tmpFile.delete()
                            }
                        }.onFailure {
                            tmpFile.delete()
                            throw it
                        }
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

    private fun readHeaderBytes(stream: InputStream, maxBytes: Int = HEADER_INSPECT_BYTES): ByteArray {
        val buf = ByteArray(maxBytes)
        var total = 0
        while (total < buf.size) {
            val rd = stream.read(buf, total, buf.size - total)
            if (rd <= 0) break
            total += rd
        }
        return if (total == buf.size) buf else buf.copyOf(total)
    }

    private fun openRomInputStream(context: Context, uri: Uri): InputStream? =
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            runCatching { FileInputStream(File(uri.path!!)) }.getOrNull()
        } else {
            context.contentResolver.openInputStream(uri)
        }

    private fun resolveArchiveFileSize(context: Context, uri: Uri): Long =
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            File(uri.path!!).length()
        } else {
            runCatching { DocumentFile.fromSingleUri(context, uri)?.length() ?: 0L }.getOrDefault(0L)
        }

    private fun inspectArchiveHeader(context: Context, uri: Uri, name: String, ext: String): Triple<ByteArray, String, Long>? {
        val archiveFileSize = resolveArchiveFileSize(context, uri)
        if (ext == "zip") {
            openRomInputStream(context, uri)?.use { stream ->
                ZipInputStream(stream.buffered()).use { zis ->
                    var entryCount = 0
                    var singleBinBytes: ByteArray? = null
                    var singleBinName: String? = null
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        entryCount++
                        val innerBase = entry.name.replace('\\', '/').substringAfterLast('/')
                        val eExt = innerBase.substringAfterLast('.', "").lowercase()
                        if (eExt in VMU_EXTENSIONS) {
                            val bytes = readHeaderBytes(zis, VMU_INSPECT_MAX_BYTES)
                            if (bytes.isNotEmpty()) return Triple(bytes, innerBase, entry.size.coerceAtLeast(bytes.size.toLong()))
                        }
                        if (eExt in DISC_SHEET_EXTENSIONS || eExt in SINGLE_DISC_EXTENSIONS) {
                            val header = readHeaderBytes(zis, HEADER_INSPECT_BYTES)
                            val payload = if (header.isNotEmpty()) header else innerBase.toByteArray()
                            val sz = entry.size.takeIf { it > 0L } ?: archiveFileSize
                            return Triple(payload, innerBase, sz)
                        }
                        if (entryCount == 1 && eExt == "bin" && entry.size in 1..VMU_INSPECT_MAX_BYTES) {
                            singleBinBytes = readHeaderBytes(zis, VMU_INSPECT_MAX_BYTES)
                            singleBinName = innerBase
                        }
                    }
                    if (entryCount == 1 && singleBinBytes != null && singleBinName != null &&
                        !singleBinName.lowercase().contains("dc_")
                    ) {
                        return Triple(singleBinBytes, singleBinName, singleBinBytes.size.toLong())
                    }
                }
            }
            val head = openRomInputStream(context, uri)?.use { readHeaderBytes(it, HEADER_INSPECT_BYTES) }
                ?: return null
            return if (head.isNotEmpty()) Triple(head, name, archiveFileSize) else null
        }

        if (ext == "7z") {
            var tmpArchive: File? = null
            var pfd: android.os.ParcelFileDescriptor? = null
            try {
                val szFile: SevenZFile? = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    SevenZFile.builder().setFile(File(uri.path!!)).get()
                } else {
                    pfd = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
                    if (pfd != null) {
                        runCatching {
                            SevenZFile.builder().setSeekableByteChannel(FileInputStream(pfd.fileDescriptor).channel).get()
                        }.getOrNull()
                    } else {
                        null
                    } ?: run {
                        val tmp = File.createTempFile("storm_dream_hdr_", ".7z", context.cacheDir).also { tmpArchive = it }
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(tmp).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
                        } ?: return null
                        SevenZFile.builder().setFile(tmp).get()
                    }
                }
                szFile?.use { sz ->
                    var entryCount = 0
                    var singleBinBytes: ByteArray? = null
                    var singleBinName: String? = null
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        entryCount++
                        val innerBase = entry.name.replace('\\', '/').substringAfterLast('/')
                        val eExt = innerBase.substringAfterLast('.', "").lowercase()
                        if (eExt in VMU_EXTENSIONS) {
                            val cap = entry.size.coerceIn(1L, VMU_INSPECT_MAX_BYTES.toLong()).toInt()
                            val bytes = readSevenZEntryBounded(sz, cap)
                            if (bytes.isNotEmpty()) return Triple(bytes, innerBase, entry.size.coerceAtLeast(bytes.size.toLong()))
                        }
                        if (eExt in DISC_SHEET_EXTENSIONS || eExt in SINGLE_DISC_EXTENSIONS) {
                            val cap = entry.size.coerceIn(1L, HEADER_INSPECT_BYTES.toLong()).toInt()
                            val header = readSevenZEntryBounded(sz, cap)
                            val payload = if (header.isNotEmpty()) header else innerBase.toByteArray()
                            val szLen = entry.size.takeIf { it > 0L } ?: archiveFileSize
                            return Triple(payload, innerBase, szLen)
                        }
                        if (entryCount == 1 && eExt == "bin" && entry.size in 1..VMU_INSPECT_MAX_BYTES) {
                            singleBinBytes = readSevenZEntryBounded(sz, entry.size.toInt())
                            singleBinName = innerBase
                        }
                    }
                    if (entryCount == 1 && singleBinBytes != null && singleBinName != null &&
                        !singleBinName.lowercase().contains("dc_")
                    ) {
                        return Triple(singleBinBytes, singleBinName, singleBinBytes.size.toLong())
                    }
                }
                val head = openRomInputStream(context, uri)?.use { readHeaderBytes(it, HEADER_INSPECT_BYTES) }
                    ?: return null
                return if (head.isNotEmpty()) Triple(head, name, archiveFileSize) else null
            } finally {
                runCatching { pfd?.close() }
                tmpArchive?.delete()
            }
        }

        val head = openRomInputStream(context, uri)?.use { readHeaderBytes(it, HEADER_INSPECT_BYTES) } ?: return null
        return if (head.isNotEmpty()) Triple(head, name, archiveFileSize) else null
    }

    private fun readSevenZEntryBounded(sz: SevenZFile, maxBytes: Int): ByteArray {
        val buf = ByteArray(maxBytes)
        var offset = 0
        while (offset < buf.size) {
            val rd = sz.read(buf, offset, buf.size - offset)
            if (rd <= 0) break
            offset += rd
        }
        return if (offset == buf.size) buf else buf.copyOf(offset)
    }

    private fun extractSingleArchiveEntryToDir(context: Context, uri: Uri, name: String, ext: String, destDir: File): File? {
        if (ext == "zip") {
            openRomInputStream(context, uri)?.use { stream ->
                ZipInputStream(stream.buffered()).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val innerBase = entry.name.replace('\\', '/').substringAfterLast('/')
                        val eExt = innerBase.substringAfterLast('.', "").lowercase()
                        if (eExt in VMU_EXTENSIONS || eExt in SINGLE_DISC_EXTENSIONS || eExt in DISC_SHEET_EXTENSIONS || eExt == "bin") {
                            val outFile = File(destDir, innerBase.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                            FileOutputStream(outFile).use { output -> zis.copyTo(output, bufferSize = 256 * 1024) }
                            return outFile
                        }
                    }
                }
            }
        } else if (ext == "7z") {
            val tmpArchive = File.createTempFile("storm_dream_ext_", ".7z", context.cacheDir)
            try {
                openRomInputStream(context, uri)?.use { input ->
                    FileOutputStream(tmpArchive).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
                } ?: return null
                SevenZFile.builder().setFile(tmpArchive).get().use { sz ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val entry = sz.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val innerBase = entry.name.replace('\\', '/').substringAfterLast('/')
                        val eExt = innerBase.substringAfterLast('.', "").lowercase()
                        if (eExt in VMU_EXTENSIONS || eExt in SINGLE_DISC_EXTENSIONS || eExt in DISC_SHEET_EXTENSIONS || eExt == "bin") {
                            val outFile = File(destDir, innerBase.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                            FileOutputStream(outFile).use { fos ->
                                while (true) {
                                    val rd = sz.read(buf)
                                    if (rd <= 0) break
                                    fos.write(buf, 0, rd)
                                }
                            }
                            return outFile
                        }
                    }
                }
            } finally {
                tmpArchive.delete()
            }
        }
        val safeBase = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(destDir, safeBase)
        openRomInputStream(context, uri)?.use { input ->
            FileOutputStream(outFile).use { output -> input.copyTo(output, bufferSize = 256 * 1024) }
        } ?: return null
        return outFile
    }

    fun getRomStorageKey(rom: RomEntry): String {
        val seed = if (rom.md5.isNotBlank()) rom.md5 else rom.uriString
        val md = MessageDigest.getInstance("SHA-1").digest(seed.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    fun getSaveDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "saves")

    fun getStateDir(context: Context): File =
        StormUserStorage.resolveSubdir(context, "states")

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
