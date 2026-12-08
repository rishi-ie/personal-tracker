package app.mosaic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.mosaic.ui.theme.M

/** A small set of rounded line icons drawn on a 24-unit grid, so they match the type weight. */
enum class Ic { Plus, Minus, Check, Close, Back, Chevron, Today, History, You, Drop, Food, Moon, Scale, Bolt, Flame, List, Trash, Edit, Bell, Play, Stop, Up, Down, Timer, Star }

@Composable
fun Icon(icon: Ic, modifier: Modifier = Modifier, tint: Color = M.c.text, size: Dp = 22.dp, weight: Float = 1.9f) {
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / 24f
        val st = Stroke(width = weight * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, p(x1, y1), p(x2, y2), st.width, StrokeCap.Round)
        fun path(block: Path.() -> Unit) = drawPath(Path().apply(block), tint, style = st)
        fun Path.m(x: Float, y: Float) = moveTo(x * u, y * u)
        fun Path.l(x: Float, y: Float) = lineTo(x * u, y * u)
        fun Path.q(cx: Float, cy: Float, x: Float, y: Float) = quadraticTo(cx * u, cy * u, x * u, y * u)
        fun Path.c(x1: Float, y1: Float, x2: Float, y2: Float, x: Float, y: Float) =
            cubicTo(x1 * u, y1 * u, x2 * u, y2 * u, x * u, y * u)
        fun rect(x: Float, y: Float, w: Float, h: Float, r: Float, fill: Boolean = false) =
            drawRoundRect(tint, p(x, y), Size(w * u, h * u), CornerRadius(r * u), style = if (fill) Fill else st)
        fun circle(x: Float, y: Float, r: Float, fill: Boolean = false) =
            drawCircle(tint, r * u, p(x, y), style = if (fill) Fill else st)

        when (icon) {
            Ic.Plus -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
            Ic.Minus -> line(5f, 12f, 19f, 12f)
            Ic.Check -> path { m(5f, 12.5f); l(10f, 17.5f); l(19f, 7f) }
            Ic.Close -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
            Ic.Back -> path { m(15f, 5f); l(8f, 12f); l(15f, 19f) }
            Ic.Chevron -> path { m(9f, 5f); l(16f, 12f); l(9f, 19f) }
            Ic.Up -> path { m(6f, 15f); l(12f, 9f); l(18f, 15f) }
            Ic.Down -> path { m(6f, 9f); l(12f, 15f); l(18f, 9f) }
            Ic.Today -> { circle(12f, 12f, 8f); circle(12f, 12f, 3f, fill = true) }
            Ic.History -> { rect(4f, 4f, 7f, 7f, 2f); rect(13f, 4f, 7f, 7f, 2f, true); rect(4f, 13f, 7f, 7f, 2f, true); rect(13f, 13f, 7f, 7f, 2f) }
            Ic.You -> { circle(12f, 8.5f, 3.8f); path { m(4.5f, 20f); c(5.5f, 15.5f, 18.5f, 15.5f, 19.5f, 20f) } }
            Ic.Drop -> path { m(12f, 3.5f); c(12f, 3.5f, 5.5f, 10.5f, 5.5f, 14.5f); c(5.5f, 18.2f, 8.4f, 20.5f, 12f, 20.5f); c(15.6f, 20.5f, 18.5f, 18.2f, 18.5f, 14.5f); c(18.5f, 10.5f, 12f, 3.5f, 12f, 3.5f); close() }
            Ic.Food -> { path { m(4f, 11f); l(20f, 11f); c(20f, 16f, 16.5f, 19.5f, 12f, 19.5f); c(7.5f, 19.5f, 4f, 16f, 4f, 11f); close() }; line(9f, 4f, 9f, 8f); line(13f, 3.5f, 13f, 8f) }
            Ic.Moon -> path { m(19f, 14.5f); c(17.8f, 15.1f, 16.5f, 15.4f, 15f, 15.4f); c(10.5f, 15.4f, 8.6f, 11.4f, 8.6f, 9f); c(8.6f, 7.5f, 9f, 6.1f, 9.6f, 5f); c(6.3f, 6f, 4f, 9.1f, 4f, 12.6f); c(4f, 17f, 7.6f, 20.5f, 12f, 20.5f); c(15.2f, 20.5f, 18f, 18f, 19f, 14.5f); close() }
            Ic.Scale -> { rect(4f, 4f, 16f, 16f, 5f); path { m(8.5f, 10f); q(12f, 6.5f, 15.5f, 10f) }; line(12f, 10.5f, 13.3f, 8.6f) }
            Ic.Bolt -> path { m(13f, 3f); l(5.5f, 13.5f); l(11.5f, 13.5f); l(10.5f, 21f); l(18.5f, 10.5f); l(12.5f, 10.5f); close() }
            Ic.Flame -> path { m(12f, 21f); c(8f, 21f, 5.5f, 18.3f, 5.5f, 14.8f); c(5.5f, 10.5f, 9.5f, 8.5f, 10f, 3.5f); c(13f, 5.5f, 15f, 8.5f, 14.5f, 11.5f); c(15.5f, 10.8f, 16.2f, 9.8f, 16.4f, 8.8f); c(17.8f, 10.5f, 18.5f, 12.6f, 18.5f, 14.8f); c(18.5f, 18.3f, 16f, 21f, 12f, 21f); close() }
            Ic.List -> { line(9f, 7f, 19f, 7f); line(9f, 12f, 19f, 12f); line(9f, 17f, 19f, 17f); circle(5f, 7f, 1.1f, true); circle(5f, 12f, 1.1f, true); circle(5f, 17f, 1.1f, true) }
            Ic.Trash -> { line(4.5f, 6.5f, 19.5f, 6.5f); path { m(9f, 6.5f); l(9.5f, 4f); l(14.5f, 4f); l(15f, 6.5f) }; path { m(6.5f, 6.5f); l(7.5f, 20f); l(16.5f, 20f); l(17.5f, 6.5f) } }
            Ic.Edit -> path { m(5f, 19f); l(5.5f, 15.5f); l(15.5f, 5.5f); l(18.5f, 8.5f); l(8.5f, 18.5f); close() }
            Ic.Bell -> { path { m(6f, 17f); l(6f, 11f); c(6f, 7.5f, 8.7f, 5f, 12f, 5f); c(15.3f, 5f, 18f, 7.5f, 18f, 11f); l(18f, 17f); close() }; line(4.5f, 17f, 19.5f, 17f); line(10.5f, 20f, 13.5f, 20f) }
            Ic.Play -> path { m(8f, 5.5f); l(18.5f, 12f); l(8f, 18.5f); close() }
            Ic.Stop -> rect(6.5f, 6.5f, 11f, 11f, 2.5f, true)
            Ic.Timer -> { circle(12f, 13f, 7.5f); line(12f, 13f, 12f, 9f); line(10f, 3.5f, 14f, 3.5f) }
            Ic.Star -> path { m(12f, 4f); l(14.3f, 9f); l(19.5f, 9.5f); l(15.5f, 13f); l(16.8f, 18.5f); l(12f, 15.6f); l(7.2f, 18.5f); l(8.5f, 13f); l(4.5f, 9.5f); l(9.7f, 9f); close() }
        }
    }
}
