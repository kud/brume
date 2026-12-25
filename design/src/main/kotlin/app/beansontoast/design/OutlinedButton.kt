package app.beansontoast.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Material's outlined button with its outline and ink set here: a full `outline` edge and `primary`
 * words. Material 1.5 moved both to paler roles, too faint for a control like "Too loud" to rest on.
 */
@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.OutlinedButton(
        onClick = onClick, modifier = modifier, contentPadding = contentPadding,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.primary),
        border = BorderStroke(1.dp, scheme.outline), content = content,
    )
}
