package com.wallosapp.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp

// Small monochrome glyphs, drawn locally. Names and aliases never leave the device.
internal enum class Service(val tint: Long, vararg val aliases: String) {
    GPT(0xFF147967, "chatgpt", "openai", "gpt", "codex"),
    GEMINI(0xFF4468D6, "gemini", "googleai", "双子座", "谷歌ai"),
    CLAUDE(0xFFB95436, "claude", "anthropic", "克劳德"),
    GROK(0xFF232A35, "grok", "xai"),
    DEEPSEEK(0xFF3468EB, "deepseek", "深度求索"),
    COPILOT(0xFF6659BD, "copilot", "github"),
    PERPLEXITY(0xFF127383, "perplexity"),
    DOUBAO(0xFF3C76AC, "豆包", "doubao"),
    MUSE(0xFF6854BA, "muse", "metaai"),
    PROXY(0xFF345997, "vpn", "代理", "机场", "proxy", "clash", "hiddify", "节点", "加速器"),
    VIDEO(0xFF2664C8, "腾讯视频", "优酷", "爱奇艺", "youtube", "netflix", "哔哩", "bilibili", "视频"),
    MUSIC(0xFFB44664, "音乐", "spotify", "music"),
    CLOUD(0xFF4379A4, "云盘", "网盘", "icloud", "坚果云", "onedrive", "googleone"),
    OTHER(0xFF566987);

    companion object {
        fun match(name: String): Service {
            val key = name.lowercase().filter { it.isLetterOrDigit() }
            return entries.firstOrNull { service -> service.aliases.any { key.contains(it) } } ?: OTHER
        }
    }
}

@Composable
internal fun ServiceIcon(name: String, modifier: Modifier = Modifier, size: Dp) {
    val icon = remember(name) { Service.match(name) }
    Box(modifier.size(size).background(Color(icon.tint), RoundedCornerShape(27)), contentAlignment = Alignment.Center) {
        if (icon == Service.OTHER) {
            Text(name.trim().take(1).uppercase().ifBlank { "+" }, style = MaterialTheme.typography.titleMedium,
                color = Color.White, maxLines = 1)
        } else {
            Canvas(Modifier.fillMaxSize()) {
                val white = Color.White
                val stroke = Stroke(1.65f, cap = StrokeCap.Round)
                val mid = Offset(16f, 16f)
                fun line(x: Float, y: Float, u: Float, v: Float) =
                    drawLine(white, Offset(x,y), Offset(u,v), 1.8f, StrokeCap.Round)
                scale(this.size.minDimension / 32f, pivot = Offset.Zero) {
                    when (icon) {
                        Service.GPT -> repeat(6) { rotate(it * 60f, mid) {
                            drawArc(white, 175f, 210f, false, Offset(11f,6f), Size(10f,10f), style = stroke)
                            line(11f,11f,11f,18.8f)
                        } }
                        Service.GEMINI -> drawPath(Path().apply {
                            moveTo(16f,5f); quadraticTo(17f,15f,27f,16f); quadraticTo(17f,17f,16f,27f)
                            quadraticTo(15f,17f,5f,16f); quadraticTo(15f,15f,16f,5f)
                        }, white)
                        Service.CLAUDE -> repeat(13) { rotate(it * 360f/13f, mid) { line(16f,16f,16f,6.8f + it%3) } }
                        Service.GROK -> {
                            drawArc(white, -25f, 295f, false, Offset(8f,8f), Size(16f,16f), style = stroke)
                            line(13f,19f,25f,7f)
                        }
                        Service.DEEPSEEK -> {
                            drawPath(Path().apply {
                                moveTo(6f,13f); quadraticTo(12f,11f,20f,17f); lineTo(26f,11f)
                                lineTo(25f,19f); quadraticTo(10f,29f,6f,13f)
                            }, white)
                            drawCircle(Color(icon.tint),1f,Offset(11f,16f))
                        }
                        Service.PROXY -> {
                            drawCircle(white,9f,mid,style=stroke)
                            drawOval(white,Offset(12f,7f),Size(8f,18f),style=stroke)
                            line(7f,16f,25f,16f)
                        }
                        Service.VIDEO -> drawPath(Path().apply {
                            moveTo(12f,8f); lineTo(24f,16f); lineTo(12f,24f); close()
                        },white,style=stroke)
                        Service.MUSIC -> {
                            drawCircle(white,3.7f,Offset(13f,21f)); line(16f,21f,16f,8f); line(16f,8f,22f,10f)
                        }
                        Service.CLOUD -> {
                            drawCircle(white,5f,Offset(11f,18f));drawCircle(white,6f,Offset(16f,15f))
                            drawCircle(white,4f,Offset(22f,19f));line(11f,22f,22f,22f)
                        }
                        Service.DOUBAO -> {
                            drawOval(white, Offset(7f,8f),Size(18f,15f),style=stroke)
                            line(10f,24f,13f,22f); line(13f,15f,13f,16f); line(19f,15f,19f,16f)
                        }
                        Service.PERPLEXITY -> repeat(4) { rotate(it*90f, mid) { line(16f,16f,16f,6f);line(16f,16f,9f,9f) } }
                        Service.MUSE, Service.COPILOT -> rotate(if (icon == Service.MUSE) 0f else -40f, mid) {
                            drawCircle(white,4.8f,Offset(11.4f,16f),style=stroke)
                            drawCircle(white,4.8f,Offset(20.6f,16f),style=stroke)
                        }
                        Service.OTHER -> Unit
                    }
                }
            }
        }
    }
}
