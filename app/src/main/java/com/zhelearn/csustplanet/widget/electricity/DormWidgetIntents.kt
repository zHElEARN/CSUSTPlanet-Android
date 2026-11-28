package com.zhelearn.csustplanet.widget.electricity

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.zhelearn.csustplanet.MainActivity

private const val OPEN_DORM_WIDGET = "com.zhelearn.csustplanet.OPEN_DORM_WIDGET"
private const val DORM_HOST = "dorm-electricity"

internal fun dormWidgetIntent(context: Context, dormId: Long? = null): Intent =
    Intent(context, MainActivity::class.java).apply {
        action = OPEN_DORM_WIDGET
        data = Uri.Builder().scheme("csustplanet").authority(DORM_HOST)
            .appendPath((dormId ?: 0).toString()).build()
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

internal fun dormWidgetRequest(intent: Intent): Long? = intent.data
    ?.takeIf { intent.action == OPEN_DORM_WIDGET && it.scheme == "csustplanet" && it.authority == DORM_HOST }
    ?.pathSegments?.singleOrNull()?.toLongOrNull()?.takeIf { it >= 0 }
