package com.zhelearn.csustplanet.ui.features.webvpn

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.zhelearn.csustkit.WebVpnException
import com.zhelearn.csustkit.webvpnDecryptUrl
import com.zhelearn.csustkit.webvpnEncryptUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal enum class WebVpnMode { Convert, Restore }

internal data class WebVpnConverterState(
    val mode: WebVpnMode = WebVpnMode.Convert,
    val input: String = "",
    val output: String = "",
    val isError: Boolean = false,
)

internal class WebVpnConverterViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(WebVpnConverterState())
    val state = mutableState.asStateFlow()

    fun selectMode(mode: WebVpnMode) {
        if (mode != mutableState.value.mode) mutableState.value = WebVpnConverterState(mode = mode)
    }

    fun setInput(input: String) {
        val mode = mutableState.value.mode
        if (input.isBlank()) {
            mutableState.update { it.copy(input = input, output = "", isError = false) }
            return
        }

        val parsed = Uri.parse(input)
        val normalized = if (parsed.scheme == null) {
            if (input.startsWith("//")) "http:$input" else "http://$input"
        } else input
        val uri = Uri.parse(normalized)
        if (uri.scheme == null || uri.host.isNullOrEmpty()) {
            mutableState.update { it.copy(input = input, output = "无效的 URL 或无法获取主机名/协议", isError = true) }
            return
        }

        try {
            val output = when (mode) {
                WebVpnMode.Convert -> webvpnEncryptUrl(normalized)
                WebVpnMode.Restore -> webvpnDecryptUrl(normalized)
            }
            mutableState.update { it.copy(input = input, output = output, isError = false) }
        } catch (error: WebVpnException) {
            val action = if (mode == WebVpnMode.Convert) "转换" else "还原"
            mutableState.update { it.copy(input = input, output = "${action}失败: ${error.localizedMessage}", isError = true) }
        }
    }
}
