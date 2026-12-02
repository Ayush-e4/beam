package app.beam.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Beamline's line icons, drawn on a 24 × 24 grid; [androidx.compose.material3.Icon] tints them. */
object BeamIcons {
    val Back = stroke("back", "M19 12H5M11 6l-6 6 6 6")
    val Close = stroke("close", "M6 6l12 12M18 6L6 18")
    val ArrowRight = stroke("arrow-right", "M4 12h15M13 6l6 6-6 6", width = 2.2f)
    val Check = stroke("check", "M5 12.5l4.5 4.5L19 7.5", width = 2.6f)
    val Torch = stroke("torch", "M7 3h10v4l-3 4v10h-4V11L7 7z", "M12 14v2", width = 1.8f)
    val Lock = stroke(
        "lock",
        "M6.5 11h11a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2h-11a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z",
        "M8 11V7.5a4 4 0 0 1 8 0V11"
    )
    val Phone = stroke(
        "phone",
        "M9.5 3h5A2.5 2.5 0 0 1 17 5.5v13a2.5 2.5 0 0 1-2.5 2.5h-5A2.5 2.5 0 0 1 7 18.5v-13A2.5 " +
            "2.5 0 0 1 9.5 3z",
        "M11 17.5h2",
        width = 1.7f
    )
    val Laptop = stroke(
        "laptop",
        "M6.3 5h11.4a1.8 1.8 0 0 1 1.8 1.8v6.4a1.8 1.8 0 0 1-1.8 1.8H6.3" +
            "a1.8 1.8 0 0 1-1.8-1.8V6.8A1.8 1.8 0 0 1 6.3 5z",
        "M2.5 19h19",
        width = 1.7f
    )
    val SwitchCamera = stroke(
        "switch-camera",
        "M4.5 10.5a7.5 7.5 0 0 1 13.4-3.4M19.5 13.5a7.5 7.5 0 0 1-13.4 3.4",
        "M18.5 3.5v4h-4M5.5 20.5v-4h4",
        width = 1.8f
    )
    val CameraOff = stroke("camera-off", "M3 3l18 18M9 5h6l1.5 2H20v10M4 7v12h13")
    val More = stroke("more", "M12 5.5v.01M12 12v.01M12 18.5v.01", width = 2.8f)
    val Settings = stroke(
        "settings",
        "M4 7h9M17 7h3M4 17h3M11 17h9",
        "M15 5a2 2 0 1 1 0 4a2 2 0 1 1 0-4zM9 15a2 2 0 1 1 0 4a2 2 0 1 1 0-4z",
        width = 1.8f
    )
    val Clipboard = stroke(
        "clipboard",
        "M9 4.5H7.5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h9a2 2 0 0 0 2-2v-12a2 2 0 0 0-2-2H15",
        "M9.5 3h5v3h-5z",
        "M9 11h6M9 15h4",
        width = 1.7f
    )

    private fun stroke(name: String, vararg paths: String, width: Float = 2f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            for (path in paths) {
                addPath(
                    pathData = PathParser().parsePathString(path).toNodes(),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()
}
