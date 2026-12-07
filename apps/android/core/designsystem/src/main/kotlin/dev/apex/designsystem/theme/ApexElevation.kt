package dev.apex.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import dev.apex.designsystem.generated.ApexShadowLayer

/** Ink-tinted shadow levels (brand.md §7). Tonal surfaces come first; shadows only for floating layers. */
public enum class ApexElevation { None, Xs, Sm, Md, Lg, Xl }

@Composable
internal fun layersFor(level: ApexElevation): List<ApexShadowLayer> {
    val s = ApexTheme.shadows
    return when (level) {
        ApexElevation.None -> emptyList()
        ApexElevation.Xs -> s.xs
        ApexElevation.Sm -> s.sm
        ApexElevation.Md -> s.md
        ApexElevation.Lg -> s.lg
        ApexElevation.Xl -> s.xl
    }
}

/** Draws the token shadow layers behind [shape]; no Material tonal tint is involved. */
public fun Modifier.apexShadow(level: ApexElevation, shape: Shape): Modifier = composed {
    var result: Modifier = Modifier
    for (layer in layersFor(level).filterNot { it.inset }) {
        result = result.dropShadow(
            shape,
            Shadow(radius = layer.blur, color = layer.color, spread = layer.spread, offset = DpOffset(layer.x, layer.y))
        )
    }
    this.then(result)
}
