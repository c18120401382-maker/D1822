package com.example.d18audiobridge

import android.app.Activity
import android.os.Bundle
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioFormat
import android.media.AudioAttributes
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
            text = "测试版 0.2 | USB Mixer 配置实验"
            textSize = 13f
            setPadding(0, 8, 0, 12)
        }
        reportView = TextView(this).apply {
            textSize = 14f
            setTextIsSelectable(true)
            typeface = Typeface.MONOSPACE
        }
        val apply48k = Button(this).apply {
            text = "申请 48kHz / PCM16 / 双声道"
            setOnClickListener {
                val result = request48kForThisApp()
                runDiagnostic(result)
            }
        }
        val clear = Button(this).apply {
            text = "撤销本 App 的 Mixer 请求"
            setOnClickListener {
                val result = clearMixerRequest()
                runDiagnostic(result)
            }
        }
        val refresh = Button(this).apply {
            text = "重新检测 USB DAC"
            setOnClickListener { runDiagnostic() }
        }
        outer.addView(title)
        outer.addView(subtitle)
        outer.addView(apply48k)
        outer.addView(clear)
        outer.addView(refresh)
        outer.addView(ScrollView(this).apply { addView(reportView) },
            LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
        runDiagnostic()
    }

    private fun findD18(): AudioDeviceInfo? {
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            (it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET) &&
                (it.productName?.toString()?.contains("D18", ignoreCase = true) == true)
        } ?: audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
    }

    private fun mediaAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .build()
    }

    private fun request48kForThisApp(): String {
        if (android.os.Build.VERSION.SDK_INT < 34) {
            return "失败：Preferred Mixer API 需要 Android 14 / API 34 及以上。"
        }
        return try {
            val device = findD18()
                ?: return "失败：没有检测到 USB DAC，请连接 D18 后重试。"
            val supported = audioManager.getSupportedMixerAttributes(device)
            val match = supported.firstOrNull {
                val f = it.format
                f.sampleRate == 48000 &&
                    f.encoding == AudioFormat.ENCODING_PCM_16BIT &&
                    f.channelMask == AudioFormat.CHANNEL_OUT_STEREO
            } ?: return "未申请：D18 当前没有向系统报告 48kHz / PCM16 / 双声道这一精确 Mixer 配置。"
            val accepted = audioManager.setPreferredMixerAttributes(
                mediaAttributes(), device, match
            )
            if (accepted) {
                "系统接受了 48kHz Mixer 请求（仅对 D18 Bridge 自身 UID 生效）。"
            } else {
                "系统拒绝了 48kHz Mixer 请求。"
            }
        } catch (t: Throwable) {
            "申请异常：${t.javaClass.simpleName}: ${t.message}"
        }
    }

    private fun clearMixerRequest(): String {
        if (android.os.Build.VERSION.SDK_INT < 34) {
            return "失败：Preferred Mixer API 需要 Android 14 / API 34 及以上。"
        }
        return try {
            val device = findD18()
                ?: return "失败：没有检测到 USB DAC。"
            val cleared = audioManager.clearPreferredMixerAttributes(mediaAttributes(), device)
            if (cleared) "已撤销本 App 的 Mixer 请求。" else "系统未确认撤销（可能此前没有请求）。"
        } catch (t: Throwable) {
            "撤销异常：${t.javaClass.simpleName}: ${t.message}"
        }
    }

    private fun runDiagnostic(actionResult: String? = null) {
        val sb = StringBuilder()
        sb.appendLine("D18 AUDIO BRIDGE - DIAGNOSTIC 0.2")
        sb.appendLine("Android API: ${android.os.Build.VERSION.SDK_INT}")
        sb.appendLine("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        sb.appendLine("OS: ${android.os.Build.VERSION.RELEASE}")
        if (actionResult != null) {
            sb.appendLine()
            sb.appendLine("== 最近操作 ==")
            sb.appendLine(actionResult)
        }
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
                        val preferred = audioManager.getPreferredMixerAttributes(mediaAttributes(), device)
                        if (preferred == null) {
                            sb.appendLine("本 App 当前 Preferred Mixer: 未设置")
                        } else {
                            val f = preferred.format
                            sb.appendLine("本 App 当前 Preferred Mixer: sampleRate=${f.sampleRate}, encoding=${f.encoding}, channelMask=${f.channelMask}, behavior=${preferred.mixerBehavior}")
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
        sb.appendLine("Preferred Mixer Attributes 按调用应用 UID 归属。")
        sb.appendLine("本 App 的 48kHz 请求只作用于本 App 自己的 USAGE_MEDIA 播放。")
        sb.appendLine("它不能修改 Apple Music 的 UID 音频配置，也不能强制 Apple Music 切换采样率。")
        sb.appendLine("D18 显示 48kHz 只代表当前 USB 输出协商结果，不代表歌曲源文件采样率。")
        sb.appendLine("此版本不申请 USB 独占访问，不会中断或接管 Apple Music。")
        sb.appendLine()
        sb.appendLine("测试步骤：保持 D18 连接，点击申请按钮，再看最近操作与 Preferred Mixer 状态。")
        sb.appendLine("如需验证 Apple Music 是否变化，仍需单独观察 DAC 屏幕；本接口本身不控制 Apple Music。")
        reportView.text = sb.toString()
    }
}
