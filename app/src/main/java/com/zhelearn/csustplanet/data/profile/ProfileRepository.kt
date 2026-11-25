package com.zhelearn.csustplanet.data.profile

import com.zhelearn.csustkit.EduHelperInterface
import com.zhelearn.csustkit.MoocHelperInterface
import com.zhelearn.csustkit.SsoHelperInterface
import com.zhelearn.csustplanet.data.auth.AuthRepository

internal class ProfileRepository(
    private val auth: AuthRepository,
    sso: Lazy<SsoHelperInterface>,
    edu: Lazy<EduHelperInterface>,
    mooc: Lazy<MoocHelperInterface>,
) {
    private val sso by sso
    private val edu by edu
    private val mooc by mooc

    suspend fun getSsoProfile() = auth.withSsoSession { sso.getProfile() }
    suspend fun getEduProfile() = auth.withEducationSession { edu.getProfile() }
    suspend fun getMoocProfile() = auth.withMoocSession { mooc.getProfile() }
}
