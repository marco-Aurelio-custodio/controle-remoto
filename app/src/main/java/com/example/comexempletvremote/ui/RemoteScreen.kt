package com.example.comexempletvremote.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.comexempletvremote.R
import com.example.comexempletvremote.model.AppLaunchInfo
import com.example.comexempletvremote.model.TvKeys
import com.example.comexempletvremote.model.TvStatus
import com.example.comexempletvremote.ui.theme.RemoteColors
import com.example.comexempletvremote.ui.theme.TvRemoteTheme

@Composable
fun RemoteScreen(
    state: RemoteUiState,
    onIpChange: (String) -> Unit,
    onConnect: () -> Unit,
    onFindTv: () -> Unit,
    onSendKey: (String) -> Unit,
    onLaunchApp: (name: String, fallbackId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RemoteColors.Background)
            .systemBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        StatusHeader(
            status = state.status,
            onClick = onFindTv,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        ) {
            IpInputField(
                value = state.ipInput,
                onValueChange = onIpChange,
                onDone = {
                    focusManager.clearFocus()
                    onConnect()
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            FindTvButton(
                isSearching = state.isSearching,
                onClick = {
                    focusManager.clearFocus()
                    onFindTv()
                },
            )
        }

        // Power / Source / Exit
        RemoteRow(weight = 1f) {
            PowerButton(
                onClick = { onSendKey(TvKeys.POWER) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = stringResource(R.string.btn_source),
                onClick = { onSendKey(TvKeys.SOURCE) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = stringResource(R.string.btn_exit),
                onClick = { onSendKey(TvKeys.EXIT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        // Streaming shortcuts
        RemoteRow(weight = 0.9f) {
            RemoteKeyButton(
                label = "YouTube",
                containerColor = RemoteColors.YouTube,
                onClick = { onLaunchApp("YouTube", "111299001912") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = "Netflix",
                containerColor = RemoteColors.Netflix,
                onClick = { onLaunchApp("Netflix", "3201907018807") },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        // Volume + D-Pad + Channel
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(3.4f),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                RemoteKeyButton(
                    label = stringResource(R.string.btn_vol_up),
                    onClick = { onSendKey(TvKeys.VOL_UP) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                RemoteKeyButton(
                    label = stringResource(R.string.btn_vol_down),
                    onClick = { onSendKey(TvKeys.VOL_DOWN) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }

            DPad(
                onSendKey = onSendKey,
                modifier = Modifier
                    .weight(2.2f)
                    .fillMaxHeight(),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                RemoteKeyButton(
                    label = stringResource(R.string.btn_ch_up),
                    fontSize = 14.sp,
                    onClick = { onSendKey(TvKeys.CH_UP) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
                RemoteKeyButton(
                    label = stringResource(R.string.btn_ch_down),
                    fontSize = 14.sp,
                    onClick = { onSendKey(TvKeys.CH_DOWN) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        }

        // Navigation
        RemoteRow(weight = 0.9f) {
            RemoteKeyButton(
                label = stringResource(R.string.btn_return),
                onClick = { onSendKey(TvKeys.RETURN) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = stringResource(R.string.btn_home),
                onClick = { onSendKey(TvKeys.HOME) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = stringResource(R.string.btn_menu),
                onClick = { onSendKey(TvKeys.MENU) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        // Media playback
        RemoteRow(weight = 0.9f) {
            RemoteKeyButton(
                label = "⏪",
                onClick = { onSendKey(TvKeys.REWIND) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = "⏯",
                onClick = { onSendKey(TvKeys.PLAY) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = "⏩",
                onClick = { onSendKey(TvKeys.FAST_FORWARD) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        // Number pad
        NumberRow(listOf("1" to TvKeys.NUM_1, "2" to TvKeys.NUM_2, "3" to TvKeys.NUM_3), onSendKey)
        NumberRow(listOf("4" to TvKeys.NUM_4, "5" to TvKeys.NUM_5, "6" to TvKeys.NUM_6), onSendKey)
        NumberRow(listOf("7" to TvKeys.NUM_7, "8" to TvKeys.NUM_8, "9" to TvKeys.NUM_9), onSendKey)
        RemoteRow(weight = 0.85f) {
            Spacer(modifier = Modifier.weight(1f))
            RemoteKeyButton(
                label = "0",
                onClick = { onSendKey(TvKeys.NUM_0) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatusHeader(
    status: TvStatus,
    onClick: () -> Unit,
) {
    val isConnectedStatus = status is TvStatus.Connected
    Text(
        text = formatStatus(status),
        color = if (isConnectedStatus) RemoteColors.ConnectedGreen else RemoteColors.MutedText,
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    )
}

@Composable
private fun formatStatus(status: TvStatus): String = when (status) {
    TvStatus.Disconnected -> stringResource(R.string.status_disconnected)
    TvStatus.Searching -> stringResource(R.string.status_searching)
    TvStatus.Connecting -> stringResource(R.string.status_connecting)
    TvStatus.Connected -> stringResource(R.string.status_connected)
    TvStatus.ConnectionFailed -> stringResource(R.string.status_connection_failed)
    TvStatus.NotFound -> stringResource(R.string.status_not_found)
    is TvStatus.LaunchingApp -> stringResource(R.string.status_launching_app, formatLaunchInfo(status.info))
    is TvStatus.TvFeedback -> stringResource(
        R.string.status_tv_feedback,
        status.snippet,
        formatLaunchInfo(status.info),
    )

    is TvStatus.WebApiResult -> stringResource(
        R.string.status_web_api_result,
        status.statusCode,
        formatLaunchInfo(status.info),
    )

    is TvStatus.WebApiFailed -> stringResource(
        R.string.status_web_api_failed,
        status.errorName,
        formatLaunchInfo(status.info),
    )
}

@Composable
private fun formatLaunchInfo(info: AppLaunchInfo): String {
    val source = stringResource(
        if (info.fromTvList) R.string.app_source_tv_list else R.string.app_source_fallback,
    )
    return "${info.appName} · $source · ${info.appId}"
}

@Composable
private fun IpInputField(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(RemoteColors.Card)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        if (value.isEmpty()) {
            Text(
                text = stringResource(R.string.ip_hint),
                color = RemoteColors.HintText,
                fontSize = 14.sp,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                color = Color.White,
                fontSize = 14.sp,
            ),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FindTvButton(
    isSearching: Boolean,
    onClick: () -> Unit,
) {
    val view = LocalView.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSearching) RemoteColors.Card else RemoteColors.Accent)
            .clickable(enabled = !isSearching, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = stringResource(if (isSearching) R.string.btn_finding_tv else R.string.btn_find_tv),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun ColumnScope.RemoteRow(
    weight: Float,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weight(weight),
        content = content,
    )
}

@Composable
private fun ColumnScope.NumberRow(
    buttons: List<Pair<String, String>>,
    onSendKey: (String) -> Unit,
) {
    RemoteRow(weight = 0.85f) {
        buttons.forEach { (label, key) ->
            RemoteKeyButton(
                label = label,
                onClick = { onSendKey(key) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun DPad(
    onSendKey: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Spacer(modifier = Modifier.weight(1f))
            RemoteKeyButton(
                label = "▲",
                fontSize = 20.sp,
                onClick = { onSendKey(TvKeys.UP) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            Spacer(modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            RemoteKeyButton(
                label = "◀",
                fontSize = 20.sp,
                onClick = { onSendKey(TvKeys.LEFT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = stringResource(R.string.btn_ok),
                containerColor = RemoteColors.Accent,
                fontSize = 18.sp,
                onClick = { onSendKey(TvKeys.ENTER) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            RemoteKeyButton(
                label = "▶",
                fontSize = 20.sp,
                onClick = { onSendKey(TvKeys.RIGHT) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Spacer(modifier = Modifier.weight(1f))
            RemoteKeyButton(
                label = "▼",
                fontSize = 20.sp,
                onClick = { onSendKey(TvKeys.DOWN) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun RemoteKeyButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = RemoteColors.Card,
    fontSize: TextUnit = 16.sp,
) {
    val view = LocalView.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .clickable(role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            },
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PowerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val powerDescription = stringResource(R.string.cd_power)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(RemoteColors.Red)
            .semantics { contentDescription = powerDescription }
            .clickable(role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            },
    ) {
        // Ícone de ligar desenhado à mão (o caractere ⏻ não aparece em todos os celulares).
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = minOf(size.width, size.height) * 0.26f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val strokeWidth = radius * 0.28f
            drawArc(
                color = Color.White,
                startAngle = -60f,
                sweepAngle = 300f,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            drawLine(
                color = Color.White,
                start = Offset(cx, cy - radius * 1.15f),
                end = Offset(cx, cy - radius * 0.05f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun RemoteScreenPreview() {
    TvRemoteTheme {
        RemoteScreen(
            state = RemoteUiState(
                ipInput = "192.168.0.20",
                status = TvStatus.Connected,
                isConnected = true,
            ),
            onIpChange = {},
            onConnect = {},
            onFindTv = {},
            onSendKey = {},
            onLaunchApp = { _, _ -> },
        )
    }
}
