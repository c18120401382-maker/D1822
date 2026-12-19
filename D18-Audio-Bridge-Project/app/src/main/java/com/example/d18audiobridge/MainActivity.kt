package com.example.d18audiobridge

import android.app.Activity
import android.os.Bundle
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioFormat
import android.content.Context
import android.graphics.Typeface
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var audioManager: AudioManager
    private lateinit var reportView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 24)
        }
        val title = TextView(this).apply {
            text = "D18 Audio Bridge"
            textSize = 25f
            setTypeface(null, Typeface.BOLD)
        }
        val subtitle = TextView(this).apply {
            text = "诊断版 0.1 | 读取 USB DAC 能力，不修改 Apple Music"
            textSize = 13f
            setPadding(0, 8, 0, 18)
        }
        reportView = TextView(this).apply {
            textSize = 14f
            setTextIsSelectable(true)
            typeface = Typeface.MONOSPACE
        }
        val refresh = Button(this).apply {
            text = "重新检测 USB DAC"
            setOnClickListener { runDiagnostic() }
        }
        outer.addView(title)
        outer.addView(subtitle)
        outer.addView(refresh)
        outer.addView(ScrollView(this).apply { addView(reportView) },
            LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
        runDiagnostic()
    }

    private fun runDiagnostic() {
        val sb = StringBuilder()
        sb.appendLine("D18 AUDIO BRIDGE - DIAGNOSTIC")
        sb.appendLine("Android API: ${android.os.Build.VERSION.SDK_INT}")
        sb.appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        sb.appendLine("OS: ${android.os.Build.VERSION.RELEASE}")
        sb.appendLine()
        sb.appendLine("== 当前输出设备 ==")

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val usbOutputs = outputs.filter {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }

        if (usbOutputs.isEmpty()) {
            sb.appendLine("未发现 USB 音频输出设备。请连接并解锁 DAC 后重新检测。")
        } else {
            usbOutputs.forEachIndexed { index, device ->
                sb.appendLine()
                sb.appendLine("[USB DAC ${index + 1}]")
                sb.appendLine("产品名: ${device.productName}")
                sb.appendLine("设备 ID: ${device.id}")
                sb.appendLine("设备类型: ${device.type}")
                sb.appendLine("采样率列表: ${device.sampleRates?.joinToString() ?: "系统未提供"}")
                sb.appendLine("声道掩码: ${device.channelMasks?.joinToString() ?: "系统未提供"}")
                sb.appendLine("编码格式: ${device.encodings?.joinToString() ?: "系统未提供"}")

                if (android.os.Build.VERSION.SDK_INT >= 34) {
                    try {
                        val attrs = audioManager.getSupportedMixerAttributes(device)
                        sb.appendLine("系统报告的 Mixer 配置数: ${attrs.size}")
                        attrs.forEachIndexed { i, attr ->
                            val f = attr.format
                            sb.appendLine("  配置 ${i + 1}: sampleRate=${f.sampleRate}, encoding=${f.encoding}, channelMask=${f.channelMask}, behavior=${attr.mixerBehavior}")
                        }
                        if (attrs.isEmpty()) {
                            sb.appendLine("系统没有向此 App 暴露可配置的 Mixer Attributes。")
                        }
                    } catch (t: Throwable) {
                        sb.appendLine("Mixer 查询失败: ${t.javaClass.simpleName}: ${t.message}")
                    }
                } else {
                    sb.appendLine("Preferred Mixer API 需要 Android 14 / API 34 及以上。")
                }
            }
        }

        sb.appendLine()
        sb.appendLine("== 重要限制 ==")
        sb.appendLine("本 App 只能查询 USB Mixer 能力。")
        sb.appendLine("本 App 无法替 Apple Music 设置其 UID 音频配置，也不能强制它切换采样率。")
        sb.appendLine("此版本不会独占 DAC，不会修改系统音频设置。")
        sb.appendLine()
        sb.appendLine("请复制完整报告发回，用于判断 ColorOS 16 是否开放动态 USB Mixer。")
        reportView.text = sb.toString()
    }
}
