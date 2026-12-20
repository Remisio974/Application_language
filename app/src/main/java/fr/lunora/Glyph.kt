package fr.lunora
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.*
import androidx.compose.ui.unit.dp

private val symbols=mapOf(
    "home" to "M3 10L12 3 21 10V21H15V14H9V21H3Z",
    "book" to "M12 6Q7 3 2 5V20Q7 18 12 21Q17 18 22 20V5Q17 3 12 6V21",
    "gear" to "M10 2H14L15 5 18 6 21 6 23 10 20 12 21 16 19 19 16 18 14 22H10L8 18 5 19 2 16 4 12 1 10 3 6 6 6 9 5Z M16 12A4 4 0 1 1 8 12A4 4 0 1 1 16 12",
    "moon" to "M21 15A10 10 0 0 1 9 3A9 9 0 0 0 21 15Z",
    "sun" to "M17 12A5 5 0 1 1 7 12A5 5 0 1 1 17 12M12 1V4M12 20V23M1 12H4M20 12H23M4 4L6 6M18 18L20 20M4 20L6 18M18 6L20 4",
    "play" to "M6 3L20 12 6 21Z",
    "check" to "M4 12L9 17 20 6",
    "pen" to "M3 21L5 15 17 3 21 7 9 19Z M14 6L18 10",
    "audio" to "M3 16V12A9 9 0 0 1 21 12V16M3 13H7V21H3Z M21 13H17V21H21Z",
    "cards" to "M4 8H17V21H4Z M8 4H21V17",
    "plus" to "M4 12H20M12 4V20",
    "arrow" to "M5 12H19M13 6L19 12 13 18",
    "repeat" to "M3 11A9 9 0 1 1 5 18M3 4V11H10",
)

@Composable internal fun Glyph(name:String,description:String?=null,modifier:Modifier=Modifier) {
    val vector=remember(name) {
        ImageVector.Builder(name,22.dp,22.dp,24f,24f).apply {
            addPath(PathParser().parsePathString(symbols.getValue(name)).toNodes(),
                stroke=SolidColor(Color.Black),strokeLineWidth=1.75f,
                strokeLineCap=StrokeCap.Round,strokeLineJoin=StrokeJoin.Round)
        }.build()
    }
    Icon(vector,description,modifier)
}
