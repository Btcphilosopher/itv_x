package com.example

import android.app.Application
import com.example.data.repository.VistaXRepository
import com.example.player.PlaybackController

class VistaXApplication : Application() {
    val repository: VistaXRepository by lazy { VistaXRepository(this) }
    val playbackController: PlaybackController by lazy { PlaybackController(this) }

    override fun onTerminate() {
        playbackController.release()
        super.onTerminate()
    }
}
