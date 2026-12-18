package com.stormdream.emulator.ui.library

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.widget.Toast
import androidx.compose.runtime.MutableState
import com.stormdream.emulator.R
import com.stormdream.emulator.model.RomEntry
import com.stormdream.emulator.sgw.SgwDirectPlayManager
import com.stormdream.emulator.ui.emulator.EmulatorActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean

internal data class CloudStreamProgressState(
    val rom: RomEntry,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
)

internal class SgwCloudLaunchController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val json: Json,
) {
    val streamState = androidx.compose.runtime.mutableStateOf<CloudStreamProgressState?>(null)
    private var activeJob: Job? = null
    private val cancelRequested = AtomicBoolean(false)

    fun launch(rom: RomEntry) {
        if (!rom.isCloudSgw && !rom.uriString.startsWith("sgw://")) {
            val intent = Intent(context, EmulatorActivity::class.java).apply {
                putExtra(EmulatorActivity.EXTRA_ROM_JSON, json.encodeToString(rom))
            }
            context.startActivity(intent)
            return
        }

        if (activeJob?.isActive == true) return
        cancelRequested.set(false)
        streamState.value = CloudStreamProgressState(rom = rom, totalBytes = rom.romSize)
        activeJob = scope.launch {
            val res = SgwDirectPlayManager.streamAndMaterializeCloudRom(
                context = context,
                rom = rom,
                onProgress = { dl, tot ->
                    if (!cancelRequested.get()) {
                        streamState.value = CloudStreamProgressState(rom, dl, tot)
                    }
                },
                isCancelled = { cancelRequested.get() },
            )
            streamState.value = null
            if (cancelRequested.get()) return@launch
            res.onSuccess { cachedFile ->
                val intent = Intent(context, EmulatorActivity::class.java).apply {
                    putExtra(EmulatorActivity.EXTRA_ROM_JSON, json.encodeToString(rom))
                    putExtra(EmulatorActivity.EXTRA_STREAMED_ROM_PATH, cachedFile.absolutePath)
                }
                context.startActivity(intent)
            }.onFailure { err ->
                val msg = err.message?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.err_download_failed)
                showTopCenterToast(context, msg)
            }
        }
    }

    fun cancel() {
        cancelRequested.set(true)
        activeJob?.cancel()
        activeJob = null
        streamState.value = null
    }
}

internal fun showTopCenterToast(
    context: Context,
    message: String,
    bannerState: MutableState<String?>? = null,
) {
    bannerState?.value = message
    runCatching {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).apply {
            setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL, 0, 120)
            show()
        }
    }
}
