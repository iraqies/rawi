package com.iraqies.rawi

import android.content.Context
import com.iraqies.rawi.audio.VoskEngine
import com.iraqies.rawi.data.RawiDatabase
import com.iraqies.rawi.data.SettingsRepository
import com.iraqies.rawi.data.TranscriptionRepository
import com.iraqies.rawi.translate.TranslationManager

/** Manual dependency container - small app, no DI framework needed. */
class AppContainer(val context: Context) {
    val database: RawiDatabase by lazy { RawiDatabase.build(context) }
    val repository: TranscriptionRepository by lazy { TranscriptionRepository(database.transcriptionDao()) }
    val settings: SettingsRepository by lazy { SettingsRepository(context) }
    val vosk: VoskEngine by lazy { VoskEngine(context) }
    val translator: TranslationManager by lazy { TranslationManager(context) }
}
