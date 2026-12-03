package com.mhyddnn.mubarokappmobile.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.composeunstyled.UnstyledButton
import com.mhyddnn.mubarokappmobile.ui.theme.AppTheme

private val ButtonPadding = PaddingValues(horizontal = 16.dp)
private val ButtonArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)

/**
 * Tombol primer lebar-penuh (Biru) dengan dukungan state loading.
 * Saat [loading] true, tombol dinonaktifkan dan menampilkan spinner.
 */
@Composable
fun AppPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val colors = AppTheme.colors
    val backgroundColor = if (enabled) colors.actionPrimary else colors.outlineVariant
    val contentColor = if (enabled) colors.onActionPrimary else colors.onSurfaceVariant
    UnstyledButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = CardShape,
        backgroundColor = backgroundColor,
        contentColor = contentColor,
        contentPadding = ButtonPadding,
        horizontalArrangement = ButtonArrangement,
        modifier = modifier.fillMaxWidth().height(50.dp),
    ) {
        ButtonContent(text = text, loading = loading, color = contentColor)
    }
}

/** Tombol sekunder (kombinasi Rose & Blue) lebar-penuh. */
@Composable
fun AppSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    contentColor: Color? = null,
) {
    val colors = AppTheme.colors
    val backgroundColor = if (enabled) colors.actionSecondary else colors.outlineVariant
    val defaultContentColor = if (enabled) colors.onActionSecondary else colors.onSurfaceVariant
    val finalContentColor = contentColor ?: defaultContentColor
    UnstyledButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = CardShape,
        backgroundColor = backgroundColor,
        contentColor = finalContentColor,
        contentPadding = ButtonPadding,
        horizontalArrangement = ButtonArrangement,
        modifier = modifier.fillMaxWidth().height(50.dp),
    ) {
        ButtonContent(text = text, loading = loading, color = finalContentColor)
    }
}

/** Tombol teks polos (tanpa latar/border). */
@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = AppTheme.colors.actionPrimary,
) {
    val contentColor = if (enabled) color else AppTheme.colors.onSurfaceVariant
    UnstyledButton(
        onClick = onClick,
        enabled = enabled,
        shape = FieldShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier,
    ) {
        AppText(text = text, style = AppTheme.typography.labelLarge, color = contentColor)
    }
}

@Composable
private fun ButtonContent(text: String, loading: Boolean, color: Color) {
    if (loading) {
        AppSpinner(color = color, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
    }
    AppText(text = text, color = color, style = AppTheme.typography.labelLarge)
}
