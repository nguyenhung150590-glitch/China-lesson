package com.hskflashcard.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.ui.theme.extendedColors

@Composable
fun TtsStatusBanner(
    ttsStatus: TtsStatus,
    modifier: Modifier = Modifier,
) {
    val shouldShow = ttsStatus == TtsStatus.MISSING_DATA ||
        ttsStatus == TtsStatus.NOT_SUPPORTED ||
        ttsStatus == TtsStatus.ERROR
    if (!shouldShow) return

    val context = LocalContext.current
    val extendedColors = MaterialTheme.extendedColors

    val message = when (ttsStatus) {
        TtsStatus.MISSING_DATA ->
            "Thiết bị chưa tải gói giọng đọc Tiếng Trung (Trung Quốc). Hãy vào Cài đặt TTS để tải về."
        TtsStatus.NOT_SUPPORTED ->
            "Bộ đọc hiện tại chưa hỗ trợ Tiếng Trung (Trung Quốc). Hãy chọn Google TTS và tải gói giọng zh-CN."
        TtsStatus.ERROR ->
            "Không thể khởi tạo phát âm. Bạn vẫn có thể học bình thường hoặc kiểm tra Cài đặt TTS."
        else -> return
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = extendedColors.warningContainer,
        contentColor = extendedColors.onWarningContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                    tint = extendedColors.warning,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Chưa sẵn sàng phát âm tiếng Trung",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = { openTtsSettingsSafely(context) }) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = extendedColors.onWarningContainer,
                    )
                    Text(
                        text = "  Mở Cài đặt TTS",
                        style = MaterialTheme.typography.labelLarge,
                        color = extendedColors.onWarningContainer,
                    )
                }
            }
        }
    }
}

private fun openTtsSettingsSafely(context: Context) {
    try {
        val ttsIntent = Intent("com.android.settings.TTS_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(ttsIntent)
    } catch (_: ActivityNotFoundException) {
        try {
            val fallbackIntent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallbackIntent)
        } catch (_: Exception) {
            // Device cannot open settings screen; ignore gracefully without crashing.
        }
    } catch (_: Exception) {
        // Ignore unexpected platform errors when launching external settings.
    }
}
