package app.beam.core.app

import android.content.Context
import android.os.Build
import android.provider.Settings

/** The name the person gave this phone in Android's settings ("Galaxy S21 FE"). */
fun phoneName(context: Context): String =
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        ?.takeIf { it.isNotBlank() }
        ?: Build.MODEL
