package com.example.ipcamviewer.ui.components

import android.content.Context
import org.videolan.libvlc.LibVLC

/** Shared LibVLC instance — same options as working IpCamera app. */
object SharedLibVlc {
    @Volatile
    private var lib: LibVLC? = null

    fun get(context: Context): LibVLC {
        val existing = lib
        if (existing != null) return existing
        return synchronized(this) {
            lib ?: LibVLC(
                context.applicationContext,
                arrayListOf(
                    "--network-caching=600",
                    "--rtsp-tcp"
                )
            ).also { lib = it }
        }
    }
}
