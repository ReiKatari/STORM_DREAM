package com.stormdream.emulator.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import java.io.File
import java.util.Locale

enum class StorageVolumeKind {
    INTERNAL,
    MICRO_SD,
    USB_OTG,
}

data class StorageVolumeDescriptor(
    val kind: StorageVolumeKind,
    val label: String,
    val path: String?,
    val uuid: String?,
    val rootTreeUri: Uri?,
    val openTreeIntent: Intent? = null,
)

object RemovableStorageHelper {

    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val VOLUME_CACHE_TTL_MS = 10_000L

    private val pathCache = mutableMapOf<String, String?>()

    @Volatile
    private var lastScanElapsedMs: Long = 0L

    @Synchronized
    fun invalidateCache() {
        lastScanElapsedMs = 0L
        pathCache.clear()
    }

    internal fun resolveVolumeKey(
        uuid: String?,
        mediaStoreVolumeName: String? = null,
        directoryPath: String? = null,
        description: String? = null,
        fallbackIndex: Int = 0,
    ): String {
        val cleanUuid = uuid?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanUuid != null) return cleanUuid
        val cleanMedia = mediaStoreVolumeName?.trim()?.takeIf { it.isNotEmpty() && !it.equals("external_primary", ignoreCase = true) }
        if (cleanMedia != null) return cleanMedia
        val dirLeaf = directoryPath?.trim()?.trimEnd('/', '\\')?.substringAfterLast('/')?.takeIf { it.isNotEmpty() }
        if (dirLeaf != null) return dirLeaf
        val cleanDesc = description?.trim()?.replace(Regex("[^A-Za-z0-9._-]"), "_")?.takeIf { it.isNotEmpty() }
        if (cleanDesc != null) return "usb_$cleanDesc"
        return "usb_otg_$fallbackIndex"
    }

    internal fun classifyVolumeKind(description: String, path: String?): StorageVolumeKind {
        val lower = "$description ${path.orEmpty()}".lowercase(Locale.ROOT)
        return if ("usb" in lower || "otg" in lower || "mass" in lower) {
            StorageVolumeKind.USB_OTG
        } else {
            StorageVolumeKind.MICRO_SD
        }
    }

    internal fun buildFallbackTreeUri(uuid: String?): Uri? {
        val clean = uuid?.trim()?.takeIf { it.isNotEmpty() && !it.startsWith("usb_") } ?: return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                DocumentsContract.buildRootUri(EXTERNAL_STORAGE_AUTHORITY, clean)
            } else {
                DocumentsContract.buildTreeDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "$clean:")
            }
        }.getOrNull()
    }

    @Synchronized
    private fun scanVolumesIfNeeded(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (lastScanElapsedMs > 0L && now - lastScanElapsedMs < VOLUME_CACHE_TTL_MS && pathCache.isNotEmpty()) {
            return
        }
        pathCache.clear()

        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            ?: return

        storageManager.storageVolumes.forEachIndexed { idx, volume ->
            if (!volume.isRemovable) return@forEachIndexed
            val state = volume.state
            if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                return@forEachIndexed
            }
            val dir = resolveVolumeDirectory(volume)
            val mediaName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { volume.mediaStoreVolumeName }.getOrNull()
            } else {
                null
            }
            val desc = runCatching { volume.getDescription(context) }.getOrNull().orEmpty()
            val key = resolveVolumeKey(volume.uuid, mediaName, dir?.absolutePath, desc, idx)
            if (dir != null) {
                pathCache[key.uppercase(Locale.ROOT)] = dir.absolutePath
            }
        }

        lastScanElapsedMs = now
    }

    private fun resolveVolumeDirectory(volume: android.os.storage.StorageVolume): File? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            volume.directory
        } else {
            runCatching {
                val m = volume.javaClass.getMethod("getPathFile")
                m.invoke(volume) as? File
            }.getOrNull()
        }
    }

    fun getRemovableStoragePath(context: Context, idString: String): String? {
        val key = idString.uppercase(Locale.ROOT)
        scanVolumesIfNeeded(context)
        return pathCache[key]
    }

    fun listStorageVolumes(context: Context, forceRefresh: Boolean = false): List<StorageVolumeDescriptor> {
        if (forceRefresh) invalidateCache()
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
        val result = mutableListOf<StorageVolumeDescriptor>()
        val internalDir = Environment.getExternalStorageDirectory()
        val primaryTreeIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { storageManager?.primaryStorageVolume?.createOpenDocumentTreeIntent() }.getOrNull()
                ?.apply {
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                    )
                }
        } else {
            null
        }
        val primaryUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                @Suppress("DEPRECATION")
                primaryTreeIntent?.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI)
            }.getOrNull() ?: buildFallbackTreeUri("primary")
        } else {
            DocumentsContract.buildTreeDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:")
        }
        result += StorageVolumeDescriptor(
            kind = StorageVolumeKind.INTERNAL,
            label = "Internal Storage",
            path = internalDir?.absolutePath,
            uuid = "primary",
            rootTreeUri = primaryUri,
            openTreeIntent = primaryTreeIntent,
        )

        if (storageManager != null) {
            storageManager.storageVolumes.forEachIndexed { idx, volume ->
                if (!volume.isRemovable) return@forEachIndexed
                val state = volume.state
                if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    return@forEachIndexed
                }
                val dir = resolveVolumeDirectory(volume)
                val mediaName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    runCatching { volume.mediaStoreVolumeName }.getOrNull()
                } else {
                    null
                }
                val desc = runCatching { volume.getDescription(context) }.getOrNull().orEmpty()
                val volUuid = volume.uuid
                val volKey = resolveVolumeKey(volUuid, mediaName, dir?.absolutePath, desc, idx)
                val kind = classifyVolumeKind(desc, dir?.absolutePath)

                val volTreeIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching { volume.createOpenDocumentTreeIntent() }.getOrNull()?.apply {
                        addFlags(
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
                        )
                    }
                } else {
                    null
                }

                val extraInitialUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        volTreeIntent?.getParcelableExtra<Uri>(DocumentsContract.EXTRA_INITIAL_URI)
                    }.getOrNull()
                } else {
                    null
                }

                val treeUri = extraInitialUri ?: buildFallbackTreeUri(volUuid)

                result += StorageVolumeDescriptor(
                    kind = kind,
                    label = desc.ifBlank { if (kind == StorageVolumeKind.USB_OTG) "USB OTG" else "MicroSD" },
                    path = dir?.absolutePath,
                    uuid = volKey,
                    rootTreeUri = treeUri,
                    openTreeIntent = volTreeIntent,
                )
            }
        }
        return result
    }
}
