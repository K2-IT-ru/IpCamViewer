package com.example.ipcamviewer.ui.components

import android.content.Context
import org.videolan.libvlc.LibVLC

/** One LibVLC for the whole app — fewer native instances, less lag in grid. */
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
                    "--network-caching=400",
                    "--live-caching=400",
                    "--rtsp-tcp",
                    "--drop-late-frames",
                    "--skip-frames",
                    "--no-audio",
                    "--no-video-title-show",
                    "--avcodec-skiploopfilter=4",
                    "--avcodec-skip-frame=0",
                    "--avcodec-skip-idct=0"
                )
            ).also { lib = it }
        }
    }
}
