package com.zhelearn.csustplanet.ui.auth

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zhelearn.csustplanet.R
import com.zhelearn.csustplanet.data.auth.ReloginCaptcha

@Composable
internal fun ReloginCaptchaDialog(
    state: ReloginCaptcha,
    onSubmit: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val bitmap = rememberCaptchaBitmap(state.image)
    var answer by remember(state.image) { mutableStateOf("") }
    val canSubmit = !state.isRefreshing && bitmap != null && answer.isNotEmpty()
    val submit = { if (canSubmit) onSubmit(answer) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.auth_captcha_required)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.auth_relogin_captcha_hint))
                CaptchaFields(bitmap, answer, !state.isRefreshing, { answer = it }, onRefresh, submit)
            }
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = canSubmit) {
                Text(stringResource(R.string.auth_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.auth_cancel)) }
        },
    )
}

@Composable
internal fun rememberCaptchaBitmap(image: ByteArray?): ImageBitmap? = remember(image) {
    image?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
}

@Composable
internal fun CaptchaFields(
    bitmap: ImageBitmap?,
    answer: String,
    canEdit: Boolean,
    onAnswerChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onSubmit: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = stringResource(R.string.auth_captcha_image),
                modifier = Modifier.height(48.dp).weight(1f, fill = false),
            )
        } else {
            Text(
                text = stringResource(R.string.auth_captcha_refresh_prompt),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        TextButton(onClick = onRefresh, enabled = canEdit) {
            Text(stringResource(R.string.auth_refresh_captcha))
        }
    }
    OutlinedTextField(
        value = answer,
        onValueChange = onAnswerChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.auth_captcha)) },
        singleLine = true,
        enabled = canEdit && bitmap != null,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onSubmit() }),
    )
}
