package app.beam.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The Beamline palette: monochrome with one accent, the laser. Mirrors `colors` in
 * `packages/ui/src/tokens.ts` (a test keeps them equal); docs/design.md says what each is for.
 */
@Immutable
data class BeamColors(
    /** Background behind every panel. */
    val ground: Color,
    /** Cards, sheets and the top bar. */
    val paper: Color,
    /** Recessed areas inside a card: wells, tracks. */
    val sunken: Color,
    /** Dividers and card outlines. */
    val hairline: Color,
    /** Outlines of ghost buttons. */
    val border: Color,
    /** Outlines that identify a control on their own: text fields, an off switch. */
    val control: Color,
    /** Dashed outlines for things that are not there yet. */
    val borderStrong: Color,
    /** Headlines, body text and primary buttons. */
    val ink: Color,
    /** Text and icons on an ink fill. */
    val onInk: Color,
    /** Secondary text. */
    val text2: Color,
    /** Hints and captions. */
    val muted: Color,
    /** Uppercase mono labels. */
    val label: Color,
    /** The beam itself and laser-filled buttons. */
    val laser: Color,
    /** Text and icons on a laser fill. */
    val onLaser: Color,
    /** Laser-coloured text on paper or on [laserTint]. */
    val laserText: Color,
    /** Tinted backgrounds behind laser text. */
    val laserTint: Color,
    /** The bright head of a pulse travelling along the beam. */
    val bead: Color,
    /** Errors and destructive actions. */
    val danger: Color,
    /** Tinted backgrounds behind danger text. */
    val dangerTint: Color,
    /** Keyboard focus rings. */
    val focus: Color
)

val LightBeamColors = BeamColors(
    ground = Color(0xFFF4F5F7),
    paper = Color(0xFFFFFFFF),
    sunken = Color(0xFFF7F8FA),
    hairline = Color(0xFFE4E6EA),
    border = Color(0xFFD5D8DE),
    control = Color(0xFF868C98),
    borderStrong = Color(0xFFAEB3BD),
    ink = Color(0xFF0C0D10),
    onInk = Color(0xFFFFFFFF),
    text2 = Color(0xFF3C4150),
    muted = Color(0xFF5C6270),
    label = Color(0xFF636A78),
    laser = Color(0xFFFF4A1C),
    onLaser = Color(0xFF0C0D10),
    laserText = Color(0xFFC2360B),
    laserTint = Color(0xFFFFF1EB),
    bead = Color(0xFFE02F00),
    danger = Color(0xFFB42318),
    dangerTint = Color(0xFFFEF3F2),
    focus = Color(0xFF0C0D10)
)

val DarkBeamColors = BeamColors(
    ground = Color(0xFF0B0C0F),
    paper = Color(0xFF14161A),
    sunken = Color(0xFF101215),
    hairline = Color(0xFF23262D),
    border = Color(0xFF2E323A),
    control = Color(0xFF6E7480),
    borderStrong = Color(0xFF4A505B),
    ink = Color(0xFFF2F3F5),
    onInk = Color(0xFF0C0D10),
    text2 = Color(0xFFC5C9D1),
    muted = Color(0xFF9AA0AB),
    label = Color(0xFF8D93A0),
    laser = Color(0xFFFF5A2E),
    onLaser = Color(0xFF0C0D10),
    laserText = Color(0xFFFF7A52),
    laserTint = Color(0xFF2A1610),
    bead = Color(0xFFFF8A66),
    danger = Color(0xFFF97066),
    dangerTint = Color(0xFF2B1312),
    focus = Color(0xFFF2F3F5)
)
