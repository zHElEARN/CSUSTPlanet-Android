package com.zhelearn.csustplanet.ui.appupdate

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhelearn.csustplanet.BuildConfig
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.UserPreferencesRepository
import com.zhelearn.csustplanet.data.appupdate.AppUpdateRepository
import com.zhelearn.csustplanet.data.appupdate.AppVersion
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal data class AppUpdatePrompt(
    val version: AppVersion,
    val forceUpdate: Boolean,
    val manual: Boolean = false,
) {
    val downloadPageUrl: String? = try {
        URI(BuildConfig.APP_UPDATE_PAGE_URL.trim()).takeIf { uri ->
            (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true)) &&
                !uri.host.isNullOrBlank()
        }?.toASCIIString()
    } catch (_: URISyntaxException) {
        null
    }
}

internal data class AppUpdateState(
    val latestVersion: AppVersion? = null,
    val prompt: AppUpdatePrompt? = null,
    val checking: Boolean = false,
    val savingIgnore: Boolean = false,
    @param:StringRes val error: Int? = null,
    val upToDateNotice: Boolean = false,
)

internal class AppUpdateViewModel(
    private val repository: AppUpdateRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow(AppUpdateState())
    val state = combine(mutableState, preferences.ignoredAppUpdateVersionCode) { current, ignoredCode ->
        val prompt = current.prompt
        if (prompt != null && !prompt.manual && !prompt.forceUpdate && prompt.version.versionCode == ignoredCode) {
            current.copy(prompt = null, savingIgnore = false, error = null)
        } else current
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AppUpdateState())

    init {
        check()
    }

    fun check(manual: Boolean = false) {
        if (mutableState.value.checking) return
        mutableState.update { it.copy(checking = true, upToDateNotice = false) }
        viewModelScope.launch {
            try {
                val result = repository.check(BuildConfig.VERSION_CODE)
                if (!result.hasUpdate) {
                    mutableState.update {
                        it.copy(latestVersion = null, prompt = null, checking = false, upToDateNotice = manual)
                    }
                    return@launch
                }
                val version = result.latestVersion
                if (version == null) {
                    Log.w(TAG, "Update check returned hasUpdate without latestVersion")
                    mutableState.update { it.copy(checking = false) }
                    return@launch
                }
                mutableState.update {
                    it.copy(
                        latestVersion = version,
                        prompt = AppUpdatePrompt(version, result.isForceUpdate, manual),
                        checking = false,
                        savingIgnore = false,
                        error = null,
                        upToDateNotice = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w(TAG, "App update check failed", error)
                mutableState.update { it.copy(checking = false) }
            }
        }
    }

    fun clearUpToDateNotice() = mutableState.update { it.copy(upToDateNotice = false) }

    fun dismiss() = mutableState.update { current ->
        if (current.prompt?.forceUpdate == false && !current.savingIgnore) {
            current.copy(prompt = null, error = null)
        } else current
    }

    fun downloadOpened() {
        dismiss()
        mutableState.update { it.copy(error = null) }
    }

    fun downloadOpenFailed() = mutableState.update { it.copy(error = R.string.app_update_open_failed) }

    fun ignore() {
        val current = mutableState.value
        val prompt = current.prompt ?: return
        if (prompt.forceUpdate || current.savingIgnore) return
        mutableState.value = current.copy(savingIgnore = true, error = null)
        viewModelScope.launch {
            try {
                preferences.ignoreAppUpdate(prompt.version.versionCode)
                mutableState.update { it.copy(prompt = null, savingIgnore = false, error = null) }
            } catch (error: IOException) {
                Log.w(TAG, "Saving ignored app update failed", error)
                mutableState.update { it.copy(savingIgnore = false, error = R.string.app_update_ignore_failed) }
            }
        }
    }

    private companion object {
        const val TAG = "AppUpdate"
    }
}
