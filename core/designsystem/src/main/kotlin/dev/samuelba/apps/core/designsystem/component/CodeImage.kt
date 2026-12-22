package dev.samuelba.apps.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.samuelba.apps.core.designsystem.R
import dev.samuelba.apps.core.domain.render.CodeLayout
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.CodeStyle
import kotlin.math.floor

@Composable
fun CodeImage(
    matrix: CodeMatrix,
    format: CodeFormat,
    style: CodeStyle,
    modifier: Modifier = Modifier,
    caption: String? = null,
) {
    val dark = Color(style.darkArgb)
    val light = Color(style.lightArgb)
    val rects = remember(matrix, format, style.moduleShape) { CodeLayout.rects(matrix, format, style.moduleShape) }
    val aspect = if (matrix.isLinear) 2.3f else matrix.width.toFloat() / matrix.height
    val description = stringResource(R.string.code_image_description, format.displayName)

    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Image
            }
            .background(light, RoundedCornerShape(24.dp))
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspect),
        ) {
            val unitX = size.width / matrix.width
            val unitY = if (matrix.isLinear) size.height else size.height / matrix.height
            rects.forEach { rect ->
                val snap = rect.cornerRadius == 0f
                val left = (rect.x * unitX).snapIf(snap)
                val top = (rect.y * unitY).snapIf(snap)
                val right = ((rect.x + rect.width) * unitX).snapIf(snap)
                val bottom = ((rect.y + rect.height) * unitY).snapIf(snap)
                drawRoundRect(
                    color = if (rect.isDark) dark else light,
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                    cornerRadius = CornerRadius(rect.cornerRadius * unitX),
                )
            }
        }
        if (!caption.isNullOrBlank()) {
            Text(
                text = caption,
                color = dark,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                ),
            )
        }
    }
}

private fun Float.snapIf(snap: Boolean): Float = if (snap) floor(this + 0.5f) else this
