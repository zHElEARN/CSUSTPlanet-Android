package com.zhelearn.csustplanet.ui.features.eval

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONException
import org.json.JSONObject

internal data class EvalState(
    val available: Boolean = false,
    val filling: Boolean = false,
    val sheet: Boolean = false,
    val score: String = "99.99",
    val error: String? = null,
    val success: String? = null,
) {
    val targetCents: Int? get() {
        val parts = score.trim().split('.')
        if (parts.size !in 1..2 || parts[0].isEmpty() || parts[0].any { it !in '0'..'9' }) return null
        val whole = parts[0].toIntOrNull()?.takeIf { it <= 99 } ?: return null
        val fraction = if (parts.size == 2) {
            val part = parts[1]
            if (part.isEmpty() || part.length > 2 || part.any { it !in '0'..'9' }) return null
            part.toInt() * if (part.length == 1) 10 else 1
        } else 0
        return (whole * 100 + fraction).takeIf { it in 1..9999 }
    }
}
internal class EvalViewModel : ViewModel() {
    private val mutable = MutableStateFlow(EvalState())
    val state = mutable.asStateFlow()
    fun navigationStarted() = mutable.update {
        it.copy(available = false, sheet = if (it.filling) it.sheet else false,
            filling = false, error = if (it.filling) "调用页面填写功能失败：页面已发生跳转" else it.error)
    }
    fun onMessage(raw: String) {
        try {
            val json = JSONObject(raw)
            when (json.getString("type")) {
                "availability" -> {
                    val available = json.getBoolean("isAvailable")
                    mutable.update { it.copy(available = available, sheet = if (!available && !it.filling) false else it.sheet) }
                }
                "result" -> {
                    if (!mutable.value.filling) return
                    val result = json.optJSONObject("result")
                    if (result == null || !result.has("success") || !result.has("message")) {
                        mutable.update { it.copy(filling = false, error = "页面未返回有效的填写结果，请重新打开评教弹窗后重试。") }
                    } else if (result.getBoolean("success")) {
                        mutable.update { it.copy(filling = false, sheet = false, success = result.getString("message")) }
                    } else mutable.update { it.copy(filling = false, error = result.getString("message")) }
                }
            }
        } catch (_: JSONException) {
            if (mutable.value.filling) mutable.update { it.copy(filling = false, error = "页面未返回有效的填写结果，请重新打开评教弹窗后重试。") }
        }
    }
    fun openSheet() = mutable.update { if (it.available && !it.filling) it.copy(sheet = true, score = "99.99", error = null) else it }
    fun closeSheet() = mutable.update { if (!it.filling) it.copy(sheet = false) else it }
    fun setScore(score: String) = mutable.update { it.copy(score = score) }
    fun startFill(): Int? {
        val current = mutable.value
        val cents = current.targetCents ?: return null
        if (current.filling) return null
        mutable.update { it.copy(filling = true) }
        return cents
    }
    fun unavailable() = mutable.update { it.copy(filling = false, error = "评教页面尚未准备完成，请稍后重试。") }
    fun clearError() = mutable.update { it.copy(error = null) }
    fun clearSuccess() = mutable.update { it.copy(success = null) }
}
