package com.example.comexempletvremote

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.comexempletvremote.model.TvKeys
import com.example.comexempletvremote.ui.RemoteScreen
import com.example.comexempletvremote.ui.TvRemoteViewModel
import com.example.comexempletvremote.ui.theme.TvRemoteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TvRemoteViewModel by viewModels {
        TvRemoteViewModel.factory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            TvRemoteTheme {
                val state by viewModel.uiState.collectAsState()
                RemoteScreen(
                    state = state,
                    onIpChange = viewModel::onIpChanged,
                    onConnect = { viewModel.connect() },
                    onFindTv = viewModel::findTv,
                    onSendKey = viewModel::sendKey,
                    onLaunchApp = viewModel::launchApp,
                )
            }
        }
    }

    // Botões de volume do celular controlam o volume da TV (com o app aberto)
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> {
            viewModel.sendKey(TvKeys.VOL_UP)
            true
        }

        KeyEvent.KEYCODE_VOLUME_DOWN -> {
            viewModel.sendKey(TvKeys.VOL_DOWN)
            true
        }

        else -> super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> true
        else -> super.onKeyUp(keyCode, event)
    }

    override fun onResume() {
        super.onResume()
        // Ao abrir o app, reconecta sozinho se a conexão caiu.
        viewModel.onResume()
    }
}
