package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.HardwareTestId
import com.example.data.model.HardwareTestStatus
import com.example.ui.DeviceInfoUiState
import com.example.ui.components.MetricProgressBar
import com.example.ui.components.StatusPillBadge
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.localizedLabel
import com.example.ui.i18n.localizedSubtitle
import com.example.ui.i18n.localizedTitle
import com.example.ui.i18n.tr
import com.example.ui.i18n.trText
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.StatusFail
import com.example.ui.theme.StatusPass
import com.example.ui.theme.StatusWarn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin

@Composable
fun HardwareTestsScreen(
    uiState: DeviceInfoUiState,
    onOpenStorageTab: () -> Unit,
    onSetTestStatus: (HardwareTestId, HardwareTestStatus) -> Unit,
    observeSensor: (Int) -> Flow<FloatArray>,
    hasSensor: (Int) -> Boolean,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val results = uiState.preferences.testResults

    var activeDialogTest by remember { mutableStateOf<HardwareTestId?>(null) }
    var showDisplayFullscreenTest by remember { mutableStateOf(false) }

    if (showDisplayFullscreenTest) {
        FullscreenDisplayTest(
            onFinish = { passed ->
                showDisplayFullscreenTest = false
                onSetTestStatus(
                    HardwareTestId.DISPLAY,
                    if (passed) HardwareTestStatus.PASSED else HardwareTestStatus.FAILED
                )
            },
            onCancel = { showDisplayFullscreenTest = false }
        )
        return
    }

    activeDialogTest?.let { testId ->
        HardwareTestInteractiveDialog(
            testId = testId,
            context = context,
            observeSensor = observeSensor,
            hasSensor = hasSensor,
            onDismiss = { activeDialogTest = null },
            onMarkResult = { status ->
                onSetTestStatus(testId, status)
                activeDialogTest = null
            },
            onShowMessage = onShowMessage
        )
    }

    val passedCount = results.values.count { it == HardwareTestStatus.PASSED }
    val failedCount = results.values.count { it == HardwareTestStatus.FAILED }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(tr("Kiểm tra phần cứng thiết bị", "Device Hardware Tests"), style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = tr(
                                "Các mục chưa thử sẽ ở trạng thái chờ kiểm tra, không đồng nghĩa với lỗi phần cứng.",
                                "Untested items indicate pending verification, not a hardware fault."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPillBadge("${tr("Đạt", "Passed")}: $passedCount", StatusPass)
                            StatusPillBadge("${tr("Không đạt", "Failed")}: $failedCount", StatusFail)
                            StatusPillBadge(
                                "${tr("Chưa thử", "Untested")}: ${HardwareTestId.entries.size - passedCount - failedCount}",
                                StatusWarn
                            )
                        }
                    }
                }
            }

            items(HardwareTestId.entries) { testId ->
                val status = results[testId] ?: HardwareTestStatus.UNTESTED
                val icon = testIconFor(testId)
                val statusColor = when (status) {
                    HardwareTestStatus.PASSED -> StatusPass
                    HardwareTestStatus.FAILED -> StatusFail
                    HardwareTestStatus.UNTESTED -> StatusWarn
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when (testId) {
                                HardwareTestId.STORAGE -> {
                                    onSetTestStatus(HardwareTestId.STORAGE, HardwareTestStatus.PASSED)
                                    onOpenStorageTab()
                                }
                                HardwareTestId.DISPLAY -> showDisplayFullscreenTest = true
                                else -> activeDialogTest = testId
                            }
                        }
                        .testTag("hardware_test_${testId.name.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = testId.localizedTitle(lang), tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(testId.localizedTitle(lang), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = testId.localizedSubtitle(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPillBadge(text = status.localizedLabel(lang), color = statusColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullscreenDisplayTest(
    onFinish: (Boolean) -> Unit,
    onCancel: () -> Unit
) {
    BackHandler { onCancel() }
    val testColors = listOf(
        Color.Red to tr("Đỏ (Red)", "Red"),
        Color.Green to tr("Xanh lá (Green)", "Green"),
        Color.Blue to tr("Xanh dương (Blue)", "Blue"),
        Color.White to tr("Trắng (White)", "White"),
        Color.Black to tr("Đen (Black)", "Black"),
        Color.Gray to tr("Xám (Gray)", "Gray")
    )
    var step by remember { mutableIntStateOf(0) }

    if (step < testColors.size) {
        val (bgColor, label) = testColors[step]
        val textColor = if (bgColor == Color.Black || bgColor == Color.Blue) Color.White else Color.Black
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .clickable { step++ }
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${tr("Kiểm tra màu", "Color Check")}: $label",
                    style = MaterialTheme.typography.titleLarge,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tr(
                        "Quan sát điểm ảnh chết hoặc ám màu. Chạm vào màn hình để tiếp tục (${step + 1}/${testColors.size}).",
                        "Inspect for dead pixels or tinting. Tap anywhere to continue (${step + 1}/${testColors.size})."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor.copy(alpha = 0.85f)
                )
            }
        }
    } else {
        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text(tr("Kết quả kiểm tra màn hình", "Display Test Result")) },
            text = {
                Text(
                    tr(
                        "Màn hình có hiển thị đồng đều, không có điểm ảnh chết hay sọc màu bất thường không?",
                        "Did the display look uniform without dead pixels or color banding?"
                    )
                )
            },
            confirmButton = {
                Button(onClick = { onFinish(true) }) { Text(tr("Đạt", "Pass")) }
            },
            dismissButton = {
                TextButton(onClick = { onFinish(false) }) { Text(tr("Không đạt", "Fail"), color = StatusFail) }
            }
        )
    }
}

@Composable
private fun HardwareTestInteractiveDialog(
    testId: HardwareTestId,
    context: Context,
    observeSensor: (Int) -> Flow<FloatArray>,
    hasSensor: (Int) -> Boolean,
    onDismiss: () -> Unit,
    onMarkResult: (HardwareTestStatus) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val lang = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    var torchOn by remember { mutableStateOf(false) }
    var audioPlaying by remember { mutableStateOf(false) }
    var micDb by remember { mutableFloatStateOf(-60f) }
    var micRecording by remember { mutableStateOf(false) }
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionGranted = granted
        if (granted) micRecording = true
        else onShowMessage(trText(lang, "Cần quyền Micro để thực hiện kiểm tra thu âm.", "Microphone permission is required for audio testing."))
    }

    var sensorValue by remember { mutableFloatStateOf(0f) }
    val sensorType = when (testId) {
        HardwareTestId.PROXIMITY -> Sensor.TYPE_PROXIMITY
        HardwareTestId.LIGHT -> Sensor.TYPE_LIGHT
        else -> null
    }

    if (sensorType != null && hasSensor(sensorType)) {
        LaunchedEffect(sensorType) {
            observeSensor(sensorType).collect { vals ->
                if (vals.isNotEmpty()) sensorValue = vals[0]
            }
        }
    }

    if (testId == HardwareTestId.MICROPHONE && micPermissionGranted && micRecording) {
        LaunchedEffect(Unit) {
            withContext(Dispatchers.IO) {
                val sampleRate = 16000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                @Suppress("MissingPermission")
                val recorder = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf
                    )
                }.getOrNull()

                if (recorder != null && recorder.state == AudioRecord.STATE_INITIALIZED) {
                    val buf = ShortArray(minBuf / 2)
                    runCatching {
                        recorder.startRecording()
                        while (isActive && micRecording) {
                            val read = recorder.read(buf, 0, buf.size)
                            if (read > 0) {
                                var peak = 1.0
                                for (i in 0 until read) {
                                    val a = abs(buf[i].toDouble())
                                    if (a > peak) peak = a
                                }
                                val db = (20.0 * log10(peak / 32767.0)).toFloat().coerceIn(-60f, 0f)
                                micDb = db
                            }
                        }
                    }
                    runCatching { recorder.stop() }
                    runCatching { recorder.release() }
                }
            }
        }
    }

    DisposableEffect(testId) {
        onDispose {
            if (testId == HardwareTestId.FLASHLIGHT && torchOn) {
                setTorchState(context, false)
            }
            micRecording = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(testId.localizedTitle(lang)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(testId.localizedSubtitle(lang), style = MaterialTheme.typography.bodySmall)

                when (testId) {
                    HardwareTestId.FLASHLIGHT -> {
                        Button(
                            onClick = {
                                val next = !torchOn
                                val ok = setTorchState(context, next)
                                if (ok) torchOn = next
                                else onShowMessage(
                                    trText(
                                        lang,
                                        "Thiết bị không có đèn Flash hoặc đang bị ứng dụng khác chiếm dụng.",
                                        "Device has no Flash LED or camera torch is in use."
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.FlashlightOn, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (torchOn) tr("Tắt đèn pin", "Turn Off Flashlight") else tr("Bật đèn pin", "Turn On Flashlight"))
                        }
                    }

                    HardwareTestId.SPEAKER, HardwareTestId.EARPIECE -> {
                        val isEarpiece = testId == HardwareTestId.EARPIECE
                        Button(
                            onClick = {
                                if (!audioPlaying) {
                                    audioPlaying = true
                                    scope.launch(Dispatchers.IO) {
                                        playDiagnosticTone(context, isEarpiece)
                                        audioPlaying = false
                                    }
                                }
                            },
                            enabled = !audioPlaying,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                if (isEarpiece) Icons.Rounded.PhoneInTalk else Icons.Rounded.VolumeUp,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (audioPlaying) tr("Đang phát âm thanh kiểm tra...", "Playing test tone...")
                                else tr("Phát âm thanh kiểm tra", "Play Test Tone")
                            )
                        }
                    }

                    HardwareTestId.MICROPHONE -> {
                        if (!micPermissionGranted) {
                            Button(
                                onClick = { micPermLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(tr("Cấp quyền & Bắt đầu thu âm", "Grant Permission & Record"))
                            }
                        } else {
                            val norm = ((micDb + 60f) / 60f).coerceIn(0f, 1f)
                            Text(
                                text = "${tr("Mức âm lượng", "Input Level")}: ${micDb.toInt()} dBFS",
                                style = MonoMetricLarge
                            )
                            MetricProgressBar(progress = norm, height = 10.dp)
                            OutlinedButton(
                                onClick = { micRecording = !micRecording },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (micRecording) tr("Tạm dừng micro", "Pause Mic") else tr("Bắt đầu đo micro", "Start Mic Meter"))
                            }
                        }
                    }

                    HardwareTestId.PROXIMITY -> {
                        if (!hasSensor(Sensor.TYPE_PROXIMITY)) {
                            Text(tr("Thiết bị không trang bị cảm biến tiệm cận.", "No proximity sensor available."), color = StatusFail)
                        } else {
                            val isNear = sensorValue < 5f
                            Text(
                                text = if (isNear) tr("TRẠNG THÁI: GẦN ($sensorValue cm)", "STATE: NEAR ($sensorValue cm)")
                                else tr("TRẠNG THÁI: XA ($sensorValue cm)", "STATE: FAR ($sensorValue cm)"),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isNear) StatusPass else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                tr("Đưa tay lại gần phần trên màn hình để kiểm tra phản hồi.", "Move your hand near the top bezel to test response."),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    HardwareTestId.LIGHT -> {
                        if (!hasSensor(Sensor.TYPE_LIGHT)) {
                            Text(tr("Thiết bị không trang bị cảm biến ánh sáng.", "No ambient light sensor available."), color = StatusFail)
                        } else {
                            Text("${sensorValue.toInt()} Lux", style = MonoMetricLarge)
                            MetricProgressBar(
                                progress = (sensorValue / 1000f).coerceIn(0.02f, 1f),
                                height = 10.dp
                            )
                            Text(
                                tr("Che hoặc chiếu sáng vào cạnh trên điện thoại để quan sát sự thay đổi.", "Cover or shine light onto top bezel to observe changes."),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    HardwareTestId.VIBRATION -> {
                        Button(
                            onClick = { triggerTestVibration(context) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Vibration, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(tr("Kích hoạt rung thử", "Trigger Vibration"))
                        }
                    }

                    HardwareTestId.STORAGE, HardwareTestId.DISPLAY -> Unit
                }
            }
        },
        confirmButton = {
            Button(onClick = { onMarkResult(HardwareTestStatus.PASSED) }) {
                Text(tr("Đạt", "Pass"))
            }
        },
        dismissButton = {
            TextButton(onClick = { onMarkResult(HardwareTestStatus.FAILED) }) {
                Text(tr("Không đạt", "Fail"), color = StatusFail)
            }
        }
    )
}

private fun setTorchState(context: Context, enabled: Boolean): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val flashCameraId = cm.cameraIdList.firstOrNull { id ->
            val chars = cm.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        cm.setTorchMode(flashCameraId, enabled)
        true
    }.getOrDefault(false)
}

private fun playDiagnosticTone(context: Context, earpiece: Boolean) {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val prevMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
    runCatching {
        if (earpiece && audioManager != null) {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
        }

        val sampleRate = 22050
        val durationSec = 1.4
        val count = (sampleRate * durationSec).toInt()
        val buffer = ShortArray(count)
        val freq = if (earpiece) 587.33 else 880.0
        for (i in 0 until count) {
            val env = if (i < 1500) i / 1500.0 else if (i > count - 1500) (count - i) / 1500.0 else 1.0
            buffer[i] = (sin(2.0 * PI * freq * i / sampleRate) * 16000.0 * env).toInt().toShort()
        }

        val usage = if (earpiece) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_MEDIA
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(buffer, 0, buffer.size)
        track.play()
        Thread.sleep(1500L)
        track.stop()
        track.release()
    }
    if (earpiece && audioManager != null) {
        runCatching { audioManager.mode = prevMode }
    }
}

private fun triggerTestVibration(context: Context) {
    runCatching {
        val pattern = longArrayOf(0, 180, 100, 260)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(pattern, -1)
            }
        }
    }
}

private fun testIconFor(id: HardwareTestId): ImageVector = when (id) {
    HardwareTestId.STORAGE -> Icons.Rounded.SdStorage
    HardwareTestId.DISPLAY -> Icons.Rounded.Screenshot
    HardwareTestId.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    HardwareTestId.SPEAKER -> Icons.Rounded.VolumeUp
    HardwareTestId.EARPIECE -> Icons.Rounded.Hearing
    HardwareTestId.MICROPHONE -> Icons.Rounded.Mic
    HardwareTestId.PROXIMITY -> Icons.Rounded.Sensors
    HardwareTestId.LIGHT -> Icons.Rounded.LightMode
    HardwareTestId.VIBRATION -> Icons.Rounded.Vibration
}
