package app.beam.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.beam.R

/** Instrument Sans, for the interface. Bundled, like every Beam font. */
val InstrumentSans = FontFamily(
    Font(R.font.instrument_sans_400, FontWeight.Normal),
    Font(R.font.instrument_sans_500, FontWeight.Medium),
    Font(R.font.instrument_sans_600, FontWeight.SemiBold)
)

/** Martian Mono, for readouts (codes, speeds, sizes) and uppercase labels. */
val MartianMono = FontFamily(
    Font(R.font.martian_mono_400, FontWeight.Normal),
    Font(R.font.martian_mono_500, FontWeight.Medium),
    Font(R.font.martian_mono_600, FontWeight.SemiBold)
)

private val sans = TextStyle(fontFamily = InstrumentSans, lineHeight = 1.45.em)
private val mono = TextStyle(fontFamily = MartianMono, fontWeight = FontWeight.Medium)

/** Beam's text styles outside Material's set. */
@Immutable
data class BeamType(
    /** Uppercase mono labels above a section or a value. Uppercase the text yourself. */
    val label: TextStyle,
    /** Small mono readouts in a row: sizes, times, counts. */
    val readout: TextStyle,
    /** The six-digit verification code, big enough to compare across a desk. */
    val code: TextStyle
)

val beamType = BeamType(
    label = mono.copy(fontSize = 10.5.sp, letterSpacing = 0.08.em, lineHeight = 1.3.em),
    readout = mono.copy(fontSize = 13.sp, lineHeight = 1.4.em),
    code = mono.copy(fontSize = 46.sp, letterSpacing = (-0.03).em, lineHeight = 1.15.em)
)

private val material = Typography()

/** Material's styles in Beamline type (docs/design.md, Type), all in Instrument Sans. */
val beamTypography = Typography(
    displayMedium = material.displayMedium.copy(fontFamily = InstrumentSans),
    displaySmall = material.displaySmall.copy(fontFamily = InstrumentSans),
    headlineLarge = material.headlineLarge.copy(fontFamily = InstrumentSans),
    headlineSmall = material.headlineSmall.copy(fontFamily = InstrumentSans),
    titleSmall = material.titleSmall.copy(fontFamily = InstrumentSans),
    displayLarge = sans.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 44.sp,
        letterSpacing = (-0.045).em,
        lineHeight = 1.em
    ),
    headlineMedium = sans.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        letterSpacing = (-0.03).em,
        lineHeight = 1.2.em
    ),
    titleLarge = sans.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    titleMedium = sans.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyLarge = sans.copy(fontSize = 16.sp),
    bodyMedium = sans.copy(fontSize = 15.sp),
    bodySmall = sans.copy(fontSize = 14.sp),
    labelLarge = sans.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    labelMedium = sans.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelSmall = sans.copy(fontSize = 13.sp)
)
