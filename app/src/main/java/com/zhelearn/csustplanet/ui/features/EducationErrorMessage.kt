package com.zhelearn.csustplanet.ui.features

import androidx.annotation.StringRes
import com.zhelearn.csustkit.EduException
import com.zhelearn.csustkit.SessionInitException
import com.zhelearn.csustkit.SsoException
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.SessionStorageException

@StringRes
internal fun Exception.educationErrorMessage(
    @StringRes requestError: Int,
    @StringRes signInRequired: Int,
): Int = when (this) {
    is EduException.SessionRequest, is SessionInitException,
    is SsoException.Network, is SsoException.SessionRequest -> R.string.education_network_error
    is SessionStorageException -> R.string.auth_storage_error
    is EduException.NotLoggedIn, is SsoException.NotLoggedIn -> signInRequired
    is SsoException.LoginFailed -> R.string.auth_credentials_rejected
    is EduException, is SsoException -> requestError
    else -> throw this
}
