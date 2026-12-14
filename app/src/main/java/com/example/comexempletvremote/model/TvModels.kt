package com.example.comexempletvremote.model

data class InstalledApp(
    val appId: String,
    val appType: Int = 2,
)

data class ResolvedApp(
    val name: String,
    val appId: String,
    val fromTvList: Boolean,
)

data class TvAppShortcut(
    val label: String,
    val fallbackId: String,
    val colorHex: Long,
)

data class AppLaunchInfo(
    val appName: String,
    val appId: String,
    val fromTvList: Boolean,
)

sealed interface TvStatus {
    data object Disconnected : TvStatus
    data object Searching : TvStatus
    data object Connecting : TvStatus
    data object Connected : TvStatus
    data object ConnectionFailed : TvStatus
    data object NotFound : TvStatus
    data class LaunchingApp(val info: AppLaunchInfo) : TvStatus
    data class TvFeedback(val snippet: String, val info: AppLaunchInfo) : TvStatus
    data class WebApiResult(val statusCode: Int, val info: AppLaunchInfo) : TvStatus
    data class WebApiFailed(val errorName: String, val info: AppLaunchInfo) : TvStatus
}

object TvKeys {
    const val POWER = "KEY_POWER"
    const val SOURCE = "KEY_SOURCE"
    const val EXIT = "KEY_EXIT"
    const val VOL_UP = "KEY_VOLUP"
    const val VOL_DOWN = "KEY_VOLDOWN"
    const val CH_UP = "KEY_CHUP"
    const val CH_DOWN = "KEY_CHDOWN"
    const val UP = "KEY_UP"
    const val DOWN = "KEY_DOWN"
    const val LEFT = "KEY_LEFT"
    const val RIGHT = "KEY_RIGHT"
    const val ENTER = "KEY_ENTER"
    const val RETURN = "KEY_RETURN"
    const val HOME = "KEY_HOME"
    const val MENU = "KEY_MENU"
    const val REWIND = "KEY_REWIND"
    const val PLAY = "KEY_PLAY"
    const val FAST_FORWARD = "KEY_FF"
    const val NUM_0 = "KEY_0"
    const val NUM_1 = "KEY_1"
    const val NUM_2 = "KEY_2"
    const val NUM_3 = "KEY_3"
    const val NUM_4 = "KEY_4"
    const val NUM_5 = "KEY_5"
    const val NUM_6 = "KEY_6"
    const val NUM_7 = "KEY_7"
    const val NUM_8 = "KEY_8"
    const val NUM_9 = "KEY_9"
}
