package com.example.ui.survival

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.model.BiomeType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal data class BiomeDungeonPalette(
    val canopyDark: Color,
    val canopyMid: Color,
    val canopyHighlight: Color,
    val wingWall: Color,
    val wingWallShade: Color,
    val wingTrim: Color,
    val facadeBase: Color,
    val facadeShade: Color,
    val facadePillar: Color,
    val stepTread: Color,
    val stepRiser: Color,
    val portholeOuter: Color,
    val portholeGlow: Color,
    val portholeCore: Color,
    val outline: Color,
    val moteColor: Color
)

internal fun paletteForBiomeDungeon(biome: BiomeType): BiomeDungeonPalette = when (biome) {
    BiomeType.MUSHROOM_WASTES -> BiomeDungeonPalette(
        canopyDark = Color(0xFF7D3B68),
        canopyMid = Color(0xFF9C4D82),
        canopyHighlight = Color(0xFFC96BA8),
        wingWall = Color(0xFFDF6FB2),
        wingWallShade = Color(0xFFB84E90),
        wingTrim = Color(0xFFFF9BD6),
        facadeBase = Color(0xFF964878),
        facadeShade = Color(0xFF6B2E56),
        facadePillar = Color(0xFFE97EC0),
        stepTread = Color(0xFFF08CC8),
        stepRiser = Color(0xFFBD5596),
        portholeOuter = Color(0xFF8C3608),
        portholeGlow = Color(0xFFFF8F24),
        portholeCore = Color(0xFFFFE57F),
        outline = Color(0xFF471B37),
        moteColor = Color(0xFFFFC7EA)
    )
    BiomeType.GREEN_PLAINS -> BiomeDungeonPalette(
        canopyDark = Color(0xFF2D663C),
        canopyMid = Color(0xFF438C55),
        canopyHighlight = Color(0xFF6BB576),
        wingWall = Color(0xFF7C8F7E),
        wingWallShade = Color(0xFF566659),
        wingTrim = Color(0xFFA2BA9E),
        facadeBase = Color(0xFF5D6B62),
        facadeShade = Color(0xFF3E4A42),
        facadePillar = Color(0xFF8BA18E),
        stepTread = Color(0xFFB7C2B2),
        stepRiser = Color(0xFF768576),
        portholeOuter = Color(0xFF5E3A14),
        portholeGlow = Color(0xFFFFB740),
        portholeCore = Color(0xFFFFF2A6),
        outline = Color(0xFF223326),
        moteColor = Color(0xFFB8F29C)
    )
    BiomeType.DESERT -> BiomeDungeonPalette(
        canopyDark = Color(0xFFA86A2E),
        canopyMid = Color(0xFFCE8942),
        canopyHighlight = Color(0xFFEBBA6A),
        wingWall = Color(0xFFE3B162),
        wingWallShade = Color(0xFFBA863D),
        wingTrim = Color(0xFFFFDE99),
        facadeBase = Color(0xFFC28E49),
        facadeShade = Color(0xFF8C5D2B),
        facadePillar = Color(0xFFEDC477),
        stepTread = Color(0xFFF2D391),
        stepRiser = Color(0xFFBC8A46),
        portholeOuter = Color(0xFF4A3114),
        portholeGlow = Color(0xFF38D4CF),
        portholeCore = Color(0xFFC2FFF9),
        outline = Color(0xFF4F2F12),
        moteColor = Color(0xFFFFE5A1)
    )
    BiomeType.ENCHANTED_FOREST -> BiomeDungeonPalette(
        canopyDark = Color(0xFF311B5C),
        canopyMid = Color(0xFF4E2D8A),
        canopyHighlight = Color(0xFF8258CC),
        wingWall = Color(0xFF704BA8),
        wingWallShade = Color(0xFF4C2F7A),
        wingTrim = Color(0xFFBD96FF),
        facadeBase = Color(0xFF462B73),
        facadeShade = Color(0xFF2A184A),
        facadePillar = Color(0xFF9F70E8),
        stepTread = Color(0xFFAC84EB),
        stepRiser = Color(0xFF6642A3),
        portholeOuter = Color(0xFF2B134D),
        portholeGlow = Color(0xFFD57BFF),
        portholeCore = Color(0xFFFFE6FF),
        outline = Color(0xFF1D0E36),
        moteColor = Color(0xFFE4B8FF)
    )
    BiomeType.ICE_LANDS -> BiomeDungeonPalette(
        canopyDark = Color(0xFF397AA8),
        canopyMid = Color(0xFF5CA6D6),
        canopyHighlight = Color(0xFFA8E2FA),
        wingWall = Color(0xFF87C6EB),
        wingWallShade = Color(0xFF5695BF),
        wingTrim = Color(0xFFD6F3FF),
        facadeBase = Color(0xFF4783B0),
        facadeShade = Color(0xFF2D597D),
        facadePillar = Color(0xFF9AD6FA),
        stepTread = Color(0xFFC2ECFF),
        stepRiser = Color(0xFF66A7CF),
        portholeOuter = Color(0xFF1E4C6E),
        portholeGlow = Color(0xFF6CF2FF),
        portholeCore = Color(0xFFFFFFFF),
        outline = Color(0xFF1A3A54),
        moteColor = Color(0xFFE3F8FF)
    )
    BiomeType.FIRE_LANDS -> BiomeDungeonPalette(
        canopyDark = Color(0xFF2B191B),
        canopyMid = Color(0xFF4A2524),
        canopyHighlight = Color(0xFF8A3828),
        wingWall = Color(0xFF66322C),
        wingWallShade = Color(0xFF421D1A),
        wingTrim = Color(0xFFB55038),
        facadeBase = Color(0xFF3A2122),
        facadeShade = Color(0xFF211214),
        facadePillar = Color(0xFF9C3E2A),
        stepTread = Color(0xFF7D4539),
        stepRiser = Color(0xFF42211E),
        portholeOuter = Color(0xFF5C170B),
        portholeGlow = Color(0xFFFF6D24),
        portholeCore = Color(0xFFFFF08A),
        outline = Color(0xFF1A0C0E),
        moteColor = Color(0xFFFF9A4D)
    )
    BiomeType.SKY_ISLANDS -> BiomeDungeonPalette(
        canopyDark = Color(0xFF5BA8B8),
        canopyMid = Color(0xFF8ED3DE),
        canopyHighlight = Color(0xFFE3FAFF),
        wingWall = Color(0xFFDCF0F5),
        wingWallShade = Color(0xFFA6C9D4),
        wingTrim = Color(0xFFFFFFFF),
        facadeBase = Color(0xFF9BC6D4),
        facadeShade = Color(0xFF6E9AA8),
        facadePillar = Color(0xFFF2FCFF),
        stepTread = Color(0xFFF5FCFF),
        stepRiser = Color(0xFF9BC0CC),
        portholeOuter = Color(0xFF9C6D14),
        portholeGlow = Color(0xFFFFC94D),
        portholeCore = Color(0xFFFFFCE0),
        outline = Color(0xFF355E6B),
        moteColor = Color(0xFFFFF5C2)
    )
    BiomeType.CRYSTAL_CAVES -> BiomeDungeonPalette(
        canopyDark = Color(0xFF13334F),
        canopyMid = Color(0xFF1F547A),
        canopyHighlight = Color(0xFF46A3C9),
        wingWall = Color(0xFF2F7EA6),
        wingWallShade = Color(0xFF1C4E6B),
        wingTrim = Color(0xFF79EBF0),
        facadeBase = Color(0xFF224B6E),
        facadeShade = Color(0xFF122C45),
        facadePillar = Color(0xFF49C2DC),
        stepTread = Color(0xFF6AD9EB),
        stepRiser = Color(0xFF2B6F8F),
        portholeOuter = Color(0xFF0B3042),
        portholeGlow = Color(0xFF3AF7EB),
        portholeCore = Color(0xFFE6FFFF),
        outline = Color(0xFF091B2B),
        moteColor = Color(0xFF9EFFF9)
    )
    BiomeType.AUTUMN_FOREST -> BiomeDungeonPalette(
        canopyDark = Color(0xFF7A2D1E),
        canopyMid = Color(0xFFBA4E27),
        canopyHighlight = Color(0xFFEB903B),
        wingWall = Color(0xFFD17A42),
        wingWallShade = Color(0xFF995126),
        wingTrim = Color(0xFFF7B46D),
        facadeBase = Color(0xFF7D4B34),
        facadeShade = Color(0xFF522D1E),
        facadePillar = Color(0xFFC47A45),
        stepTread = Color(0xFFDCA16C),
        stepRiser = Color(0xFF945D35),
        portholeOuter = Color(0xFF5E260A),
        portholeGlow = Color(0xFFFFA62B),
        portholeCore = Color(0xFFFFF0A1),
        outline = Color(0xFF36190F),
        moteColor = Color(0xFFFFC966)
    )
    BiomeType.TOXIC_SWAMPS -> BiomeDungeonPalette(
        canopyDark = Color(0xFF28381A),
        canopyMid = Color(0xFF3E5927),
        canopyHighlight = Color(0xFF6A9436),
        wingWall = Color(0xFF5C7838),
        wingWallShade = Color(0xFF3C5222),
        wingTrim = Color(0xFF9BD94A),
        facadeBase = Color(0xFF3D4F2A),
        facadeShade = Color(0xFF243018),
        facadePillar = Color(0xFF79A33E),
        stepTread = Color(0xFF839E52),
        stepRiser = Color(0xFF495E2C),
        portholeOuter = Color(0xFF28470B),
        portholeGlow = Color(0xFFA8F238),
        portholeCore = Color(0xFFF0FFBA),
        outline = Color(0xFF17210E),
        moteColor = Color(0xFFC8FF6B)
    )
    BiomeType.LAVENDER_FIELDS -> BiomeDungeonPalette(
        canopyDark = Color(0xFF55358C),
        canopyMid = Color(0xFF7B54BA),
        canopyHighlight = Color(0xFFB596EB),
        wingWall = Color(0xFFAC8BE3),
        wingWallShade = Color(0xFF7D5EB5),
        wingTrim = Color(0xFFE0CEFF),
        facadeBase = Color(0xFF6B4BA3),
        facadeShade = Color(0xFF482F75),
        facadePillar = Color(0xFFBFA1F2),
        stepTread = Color(0xFFD5BFFA),
        stepRiser = Color(0xFF8B6CC2),
        portholeOuter = Color(0xFF593818),
        portholeGlow = Color(0xFFFFC14F),
        portholeCore = Color(0xFFFFF5C2),
        outline = Color(0xFF301C52),
        moteColor = Color(0xFFECDFFF)
    )
    BiomeType.DARK_WASTES -> BiomeDungeonPalette(
        canopyDark = Color(0xFF1E222B),
        canopyMid = Color(0xFF333947),
        canopyHighlight = Color(0xFF545E73),
        wingWall = Color(0xFF4A5366),
        wingWallShade = Color(0xFF2D3340),
        wingTrim = Color(0xFF7C8AA6),
        facadeBase = Color(0xFF2C313D),
        facadeShade = Color(0xFF191C24),
        facadePillar = Color(0xFF616D85),
        stepTread = Color(0xFF6E7991),
        stepRiser = Color(0xFF3C4352),
        portholeOuter = Color(0xFF18273B),
        portholeGlow = Color(0xFF70BAFF),
        portholeCore = Color(0xFFE0F4FF),
        outline = Color(0xFF0E1017),
        moteColor = Color(0xFF9ED0FF)
    )
    BiomeType.CHERRY_BLOSSOM -> BiomeDungeonPalette(
        canopyDark = Color(0xFF9C3E67),
        canopyMid = Color(0xFFD46493),
        canopyHighlight = Color(0xFFFFB5D4),
        wingWall = Color(0xFFF29CC0),
        wingWallShade = Color(0xFFC96F96),
        wingTrim = Color(0xFFFFDCEB),
        facadeBase = Color(0xFF7D3B56),
        facadeShade = Color(0xFF522236),
        facadePillar = Color(0xFFE06C98),
        stepTread = Color(0xFFE8CAD7),
        stepRiser = Color(0xFFA88394),
        portholeOuter = Color(0xFF5E2B14),
        portholeGlow = Color(0xFFFFB84D),
        portholeCore = Color(0xFFFFF3C2),
        outline = Color(0xFF3D1727),
        moteColor = Color(0xFFFFCCE3)
    )
    BiomeType.CORAL_REEF -> BiomeDungeonPalette(
        canopyDark = Color(0xFF176B6B),
        canopyMid = Color(0xFF249C98),
        canopyHighlight = Color(0xFF6EE0D6),
        wingWall = Color(0xFFE8849B),
        wingWallShade = Color(0xFFBA566E),
        wingTrim = Color(0xFFFFC2CF),
        facadeBase = Color(0xFF1F7A7D),
        facadeShade = Color(0xFF124F52),
        facadePillar = Color(0xFF6CE0DB),
        stepTread = Color(0xFFB3F0EA),
        stepRiser = Color(0xFF4CA8A3),
        portholeOuter = Color(0xFF7D482B),
        portholeGlow = Color(0xFFFFDC73),
        portholeCore = Color(0xFFFFFAE0),
        outline = Color(0xFF0E3B3D),
        moteColor = Color(0xFFC2FFF9)
    )
    BiomeType.HONEY_HIVE -> BiomeDungeonPalette(
        canopyDark = Color(0xFF9C5E11),
        canopyMid = Color(0xFFD68E1E),
        canopyHighlight = Color(0xFFFFCE54),
        wingWall = Color(0xFFF0B43E),
        wingWallShade = Color(0xFFBD801E),
        wingTrim = Color(0xFFFFE48C),
        facadeBase = Color(0xFFAD6C18),
        facadeShade = Color(0xFF75430B),
        facadePillar = Color(0xFFF5BF42),
        stepTread = Color(0xFFFCE083),
        stepRiser = Color(0xFFC48E29),
        portholeOuter = Color(0xFF5C3108),
        portholeGlow = Color(0xFFFFE04A),
        portholeCore = Color(0xFFFFFFD6),
        outline = Color(0xFF4A2807),
        moteColor = Color(0xFFFFF099)
    )
    BiomeType.BAMBOO_GROVE -> BiomeDungeonPalette(
        canopyDark = Color(0xFF1B4F30),
        canopyMid = Color(0xFF2D7A4B),
        canopyHighlight = Color(0xFF63BA7E),
        wingWall = Color(0xFF609C68),
        wingWallShade = Color(0xFF3E6E46),
        wingTrim = Color(0xFFC7DEC2),
        facadeBase = Color(0xFF366942),
        facadeShade = Color(0xFF1E4228),
        facadePillar = Color(0xFF83B87F),
        stepTread = Color(0xFFB5CFAF),
        stepRiser = Color(0xFF6B8A68),
        portholeOuter = Color(0xFF5E3F16),
        portholeGlow = Color(0xFFFFCE5C),
        portholeCore = Color(0xFFFFF8D6),
        outline = Color(0xFF122E1A),
        moteColor = Color(0xFFC8F7C5)
    )
    BiomeType.SULFUR_SPRINGS -> BiomeDungeonPalette(
        canopyDark = Color(0xFF8C7938),
        canopyMid = Color(0xFFBFA854),
        canopyHighlight = Color(0xFFEBDA8A),
        wingWall = Color(0xFF75C9C4),
        wingWallShade = Color(0xFF459691),
        wingTrim = Color(0xFFC4FFF8),
        facadeBase = Color(0xFF998443),
        facadeShade = Color(0xFF6B5A28),
        facadePillar = Color(0xFFE0CC77),
        stepTread = Color(0xFFEDE0A8),
        stepRiser = Color(0xFFA89658),
        portholeOuter = Color(0xFF1C5E5C),
        portholeGlow = Color(0xFF4FF5E9),
        portholeCore = Color(0xFFE8FFFD),
        outline = Color(0xFF3D3316),
        moteColor = Color(0xFFEAFFAB)
    )
}

/**
 * Draws the biome-themed twin guardian pillars flanking the left and right edges of the dungeon staircase.
 * Directly inspired by the user's sketch (e.g. twin spotted mushroom caps guarding the pink steps in Mushroom Wastes).
 */
internal fun DrawScope.drawBiomeDungeonGuardian(
    biome: BiomeType,
    palette: BiomeDungeonPalette,
    cx: Float,
    baseY: Float,
    cell: Float,
    time: Float,
    isRight: Boolean
) {
    val sw = (cell * 0.045f).coerceAtLeast(1.4f)
    val pulse = 0.78f + 0.22f * sin(time * 2.6f + if (isRight) 1.5f else 0f)

    // Ground contact shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.26f),
        topLeft = Offset(cx - cell * 0.44f, baseY - cell * 0.14f),
        size = Size(cell * 0.88f, cell * 0.30f)
    )

    when (biome) {
        BiomeType.MUSHROOM_WASTES -> {
            // Chunky spotted mushroom pillar flanking the stairs (matching user's sketch)
            val stemW = cell * 0.48f
            val stemH = cell * 0.40f
            drawRoundRect(
                color = Color(0xFFF5EAF0),
                topLeft = Offset(cx - stemW * 0.5f, baseY - stemH * 0.78f),
                size = Size(stemW, stemH * 0.84f),
                cornerRadius = CornerRadius(cell * 0.14f)
            )
            drawRoundRect(
                color = Color(0xFFD9C0D0),
                topLeft = Offset(cx + stemW * 0.06f, baseY - stemH * 0.72f),
                size = Size(stemW * 0.40f, stemH * 0.74f),
                cornerRadius = CornerRadius(cell * 0.12f)
            )
            drawRoundRect(
                color = palette.outline,
                topLeft = Offset(cx - stemW * 0.5f, baseY - stemH * 0.78f),
                size = Size(stemW, stemH * 0.84f),
                cornerRadius = CornerRadius(cell * 0.14f),
                style = Stroke(width = sw * 0.85f)
            )
            // Under-cap shadow gills
            val capW = cell * 0.88f
            val capH = cell * 0.56f
            val capTop = baseY - cell * 0.74f
            drawOval(
                color = Color(0xFF9C3D7A),
                topLeft = Offset(cx - capW * 0.48f, capTop + capH * 0.24f),
                size = Size(capW * 0.96f, capH * 0.76f)
            )
            // Plump spotted pink-magenta cap
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF07BC2), Color(0xFFBA458D)),
                    startY = capTop,
                    endY = capTop + capH
                ),
                topLeft = Offset(cx - capW * 0.5f, capTop),
                size = Size(capW, capH)
            )
            // White spots matching biome mushroom style
            drawCircle(Color(0xFFFFF5FA), cell * 0.085f, Offset(cx - cell * 0.20f, capTop + cell * 0.20f))
            drawCircle(Color(0xFFFFF5FA), cell * 0.095f, Offset(cx + cell * 0.14f, capTop + cell * 0.16f))
            drawCircle(Color(0xFFFFE6F5), cell * 0.068f, Offset(cx + cell * 0.02f, capTop + cell * 0.34f))
            drawCircle(Color(0xFFFFE6F5), cell * 0.062f, Offset(cx - cell * 0.26f, capTop + cell * 0.36f))
            drawOval(
                color = palette.outline,
                topLeft = Offset(cx - capW * 0.5f, capTop),
                size = Size(capW, capH),
                style = Stroke(width = sw)
            )
        }
        BiomeType.DESERT -> {
            // Mini carved sandstone obelisk with turquoise band & golden cap
            val ob = Path().apply {
                moveTo(cx - cell * 0.28f, baseY)
                lineTo(cx - cell * 0.18f, baseY - cell * 0.72f)
                lineTo(cx, baseY - cell * 0.96f)
                lineTo(cx + cell * 0.18f, baseY - cell * 0.72f)
                lineTo(cx + cell * 0.28f, baseY)
                close()
            }
            drawPath(ob, palette.wingWall)
            drawPath(ob, palette.outline, style = Stroke(width = sw, join = StrokeJoin.Round))
            drawRoundRect(Color(0xFF28C2B8), Offset(cx - cell * 0.22f, baseY - cell * 0.42f), Size(cell * 0.44f, cell * 0.11f), CornerRadius(cell * 0.04f))
            val tip = Path().apply {
                moveTo(cx - cell * 0.18f, baseY - cell * 0.72f)
                lineTo(cx, baseY - cell * 0.96f)
                lineTo(cx + cell * 0.18f, baseY - cell * 0.72f)
                close()
            }
            drawPath(tip, Color(0xFFFFDC66))
        }
        BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> {
            // Twin faceted crystal / frost spire bollard
            val side = if (isRight) 1f else -1f
            val main = Path().apply {
                moveTo(cx - cell * 0.26f, baseY)
                lineTo(cx - cell * 0.20f, baseY - cell * 0.58f)
                lineTo(cx, baseY - cell * 0.94f)
                lineTo(cx + cell * 0.22f, baseY - cell * 0.54f)
                lineTo(cx + cell * 0.26f, baseY)
                close()
            }
            val sub = Path().apply {
                moveTo(cx + side * cell * 0.10f, baseY)
                lineTo(cx + side * cell * 0.34f, baseY - cell * 0.48f)
                lineTo(cx + side * cell * 0.42f, baseY - cell * 0.08f)
                close()
            }
            drawPath(sub, palette.facadePillar)
            drawPath(sub, palette.outline, style = Stroke(width = sw * 0.75f, join = StrokeJoin.Round))
            drawPath(
                main,
                Brush.verticalGradient(listOf(palette.portholeCore, palette.portholeGlow, palette.canopyDark))
            )
            drawPath(main, palette.outline, style = Stroke(width = sw, join = StrokeJoin.Round))
            drawCircle(palette.portholeGlow.copy(alpha = 0.50f * pulse), cell * 0.34f, Offset(cx, baseY - cell * 0.48f))
        }
        BiomeType.FIRE_LANDS -> {
            // Forged obsidian brazier burning with warm animated flames
            drawRoundRect(Color(0xFF281D1F), Offset(cx - cell * 0.32f, baseY - cell * 0.40f), Size(cell * 0.64f, cell * 0.40f), CornerRadius(cell * 0.10f))
            drawRoundRect(Color(0xFF593834), Offset(cx - cell * 0.36f, baseY - cell * 0.50f), Size(cell * 0.72f, cell * 0.16f), CornerRadius(cell * 0.06f))
            drawRoundRect(palette.outline, Offset(cx - cell * 0.32f, baseY - cell * 0.40f), Size(cell * 0.64f, cell * 0.40f), CornerRadius(cell * 0.10f), style = Stroke(width = sw * 0.85f))
            val sway = sin(time * 7f + if (isRight) 1.2f else 0f) * cell * 0.06f
            drawCircle(Color(0xFFFF6D24).copy(alpha = 0.45f * pulse), cell * 0.44f, Offset(cx, baseY - cell * 0.68f))
            val flame = Path().apply {
                moveTo(cx - cell * 0.24f, baseY - cell * 0.46f)
                quadraticTo(cx - cell * 0.18f, baseY - cell * 0.82f, cx + sway, baseY - cell * 0.98f)
                quadraticTo(cx + cell * 0.22f, baseY - cell * 0.80f, cx + cell * 0.24f, baseY - cell * 0.46f)
                close()
            }
            drawPath(flame, Color(0xFFFF6D24))
            drawCircle(Color(0xFFFFE66D), cell * 0.13f, Offset(cx + sway * 0.4f, baseY - cell * 0.58f))
        }
        BiomeType.CHERRY_BLOSSOM -> {
            // Stone Toro lantern with blush-pink roof & warm glowing paper core
            drawRoundRect(Color(0xFFBDAAB3), Offset(cx - cell * 0.24f, baseY - cell * 0.24f), Size(cell * 0.48f, cell * 0.24f), CornerRadius(cell * 0.06f))
            drawRoundRect(Color(0xFFD6C3CC), Offset(cx - cell * 0.14f, baseY - cell * 0.46f), Size(cell * 0.28f, cell * 0.24f), CornerRadius(cell * 0.04f))
            drawRoundRect(Color(0xFFFFD173).copy(alpha = pulse), Offset(cx - cell * 0.22f, baseY - cell * 0.68f), Size(cell * 0.44f, cell * 0.24f), CornerRadius(cell * 0.06f))
            drawRoundRect(palette.outline, Offset(cx - cell * 0.22f, baseY - cell * 0.68f), Size(cell * 0.44f, cell * 0.24f), CornerRadius(cell * 0.06f), style = Stroke(width = sw * 0.75f))
            val cap = Path().apply {
                moveTo(cx - cell * 0.42f, baseY - cell * 0.66f)
                quadraticTo(cx, baseY - cell * 0.96f, cx + cell * 0.42f, baseY - cell * 0.66f)
                close()
            }
            drawPath(cap, Color(0xFF9C5473))
            drawPath(cap, palette.outline, style = Stroke(width = sw * 0.85f, join = StrokeJoin.Round))
            drawCircle(Color(0xFFFFB5D4), cell * 0.11f, Offset(cx - cell * 0.18f, baseY - cell * 0.74f))
        }
        BiomeType.BAMBOO_GROVE -> {
            // Segmented jade bamboo lantern post
            val bw = cell * 0.36f
            drawRoundRect(Color(0xFF3E8C56), Offset(cx - bw * 0.5f, baseY - cell * 0.72f), Size(bw, cell * 0.72f), CornerRadius(cell * 0.08f))
            drawRoundRect(Color(0xFFCFF0CA), Offset(cx - bw * 0.56f, baseY - cell * 0.42f), Size(bw * 1.12f, cell * 0.09f), CornerRadius(cell * 0.04f))
            drawRoundRect(palette.outline, Offset(cx - bw * 0.5f, baseY - cell * 0.72f), Size(bw, cell * 0.72f), CornerRadius(cell * 0.08f), style = Stroke(width = sw * 0.85f))
            // Paper glow cap
            drawCircle(palette.portholeGlow.copy(alpha = 0.42f * pulse), cell * 0.34f, Offset(cx, baseY - cell * 0.62f))
            drawRoundRect(Color(0xFFFFEBA1).copy(alpha = pulse), Offset(cx - cell * 0.22f, baseY - cell * 0.82f), Size(cell * 0.44f, cell * 0.26f), CornerRadius(cell * 0.10f))
            drawRoundRect(palette.outline, Offset(cx - cell * 0.22f, baseY - cell * 0.82f), Size(cell * 0.44f, cell * 0.26f), CornerRadius(cell * 0.10f), style = Stroke(width = sw * 0.75f))
        }
        BiomeType.HONEY_HIVE -> {
            // Golden wax honeycomb pedestal overflowing with amber nectar
            drawRoundRect(Color(0xFFD99521), Offset(cx - cell * 0.34f, baseY - cell * 0.58f), Size(cell * 0.68f, cell * 0.58f), CornerRadius(cell * 0.18f))
            drawRoundRect(Color(0xFFFFD859), Offset(cx - cell * 0.36f, baseY - cell * 0.70f), Size(cell * 0.72f, cell * 0.22f), CornerRadius(cell * 0.10f))
            drawCircle(Color(0xFFFFF5B3).copy(alpha = pulse), cell * 0.14f, Offset(cx, baseY - cell * 0.66f))
            drawRoundRect(palette.outline, Offset(cx - cell * 0.34f, baseY - cell * 0.58f), Size(cell * 0.68f, cell * 0.58f), CornerRadius(cell * 0.18f), style = Stroke(width = sw * 0.85f))
            drawCircle(Color(0xFFFFC133), cell * 0.08f, Offset(cx - cell * 0.16f, baseY - cell * 0.38f))
        }
        BiomeType.TOXIC_SWAMPS -> {
            // Glowing toxic spore pod on mossy gnarled stump
            drawRoundRect(Color(0xFF3E4F26), Offset(cx - cell * 0.28f, baseY - cell * 0.38f), Size(cell * 0.56f, cell * 0.38f), CornerRadius(cell * 0.12f))
            drawCircle(Color(0xFFA8F238).copy(alpha = 0.42f * pulse), cell * 0.40f, Offset(cx, baseY - cell * 0.54f))
            drawOval(Color(0xFF8FD932), Offset(cx - cell * 0.32f, baseY - cell * 0.78f), Size(cell * 0.64f, cell * 0.46f))
            drawCircle(Color(0xFFE8FFAB), cell * 0.09f, Offset(cx - cell * 0.10f, baseY - cell * 0.60f))
            drawCircle(Color(0xFFE8FFAB), cell * 0.06f, Offset(cx + cell * 0.12f, baseY - cell * 0.50f))
            drawOval(palette.outline, Offset(cx - cell * 0.32f, baseY - cell * 0.78f), Size(cell * 0.64f, cell * 0.46f), style = Stroke(width = sw * 0.85f))
        }
        BiomeType.AUTUMN_FOREST -> {
            // Carved glowing harvest lantern pumpkin on wooden stump
            drawRoundRect(Color(0xFF6B4226), Offset(cx - cell * 0.26f, baseY - cell * 0.26f), Size(cell * 0.52f, cell * 0.26f), CornerRadius(cell * 0.06f))
            drawOval(Color(0xFFEB7D28), Offset(cx - cell * 0.34f, baseY - cell * 0.72f), Size(cell * 0.68f, cell * 0.50f))
            drawOval(Color(0xFFFFB24D), Offset(cx - cell * 0.16f, baseY - cell * 0.70f), Size(cell * 0.32f, cell * 0.46f))
            drawCircle(Color(0xFFFFEE88).copy(alpha = pulse), cell * 0.08f, Offset(cx - cell * 0.11f, baseY - cell * 0.48f))
            drawCircle(Color(0xFFFFEE88).copy(alpha = pulse), cell * 0.08f, Offset(cx + cell * 0.11f, baseY - cell * 0.48f))
            drawOval(palette.outline, Offset(cx - cell * 0.34f, baseY - cell * 0.72f), Size(cell * 0.68f, cell * 0.50f), style = Stroke(width = sw * 0.85f))
        }
        BiomeType.CORAL_REEF -> {
            // Pearl pedestal framed by rosy branching coral horns
            val side = if (isRight) 1f else -1f
            drawLine(Color(0xFFED6D8C), Offset(cx, baseY - cell * 0.18f), Offset(cx + side * cell * 0.28f, baseY - cell * 0.68f), cell * 0.15f, StrokeCap.Round)
            drawLine(Color(0xFFFF9EB3), Offset(cx, baseY - cell * 0.24f), Offset(cx - side * cell * 0.22f, baseY - cell * 0.62f), cell * 0.13f, StrokeCap.Round)
            drawCircle(Color(0xFFFFF5D6).copy(alpha = pulse), cell * 0.20f, Offset(cx, baseY - cell * 0.34f))
            drawCircle(palette.outline, cell * 0.20f, Offset(cx, baseY - cell * 0.34f), style = Stroke(width = sw * 0.7f))
            drawCircle(Color.White, cell * 0.07f, Offset(cx - cell * 0.06f, baseY - cell * 0.40f))
        }
        else -> {
            // Ornate carved stone lantern pedestal matched to the biome palette
            drawRoundRect(palette.facadeShade, Offset(cx - cell * 0.30f, baseY - cell * 0.24f), Size(cell * 0.60f, cell * 0.24f), CornerRadius(cell * 0.08f))
            drawRoundRect(palette.facadePillar, Offset(cx - cell * 0.22f, baseY - cell * 0.62f), Size(cell * 0.44f, cell * 0.42f), CornerRadius(cell * 0.08f))
            drawRoundRect(palette.outline, Offset(cx - cell * 0.22f, baseY - cell * 0.62f), Size(cell * 0.44f, cell * 0.42f), CornerRadius(cell * 0.08f), style = Stroke(width = sw * 0.8f))
            drawCircle(palette.portholeGlow.copy(alpha = 0.42f * pulse), cell * 0.36f, Offset(cx, baseY - cell * 0.74f))
            drawCircle(palette.portholeGlow.copy(alpha = 0.92f * pulse), cell * 0.22f, Offset(cx, baseY - cell * 0.74f))
            drawCircle(palette.portholeCore, cell * 0.10f, Offset(cx - cell * 0.05f, baseY - cell * 0.78f))
            drawCircle(palette.outline, cell * 0.22f, Offset(cx, baseY - cell * 0.74f), style = Stroke(width = sw * 0.7f))
        }
    }
}

/**
 * Draws the subtle carved biome emblem on the left side of the central facade to balance the glowing right porthole.
 */
internal fun DrawScope.drawBiomeFacadeCrest(
    biome: BiomeType,
    palette: BiomeDungeonPalette,
    cx: Float,
    cy: Float,
    r: Float
) {
    val lineCol = palette.facadePillar.copy(alpha = 0.58f)
    when (biome) {
        BiomeType.MUSHROOM_WASTES -> {
            drawCircle(palette.wingTrim.copy(alpha = 0.42f), r * 0.42f, Offset(cx - r * 0.38f, cy - r * 0.18f))
            drawCircle(palette.wingTrim.copy(alpha = 0.34f), r * 0.28f, Offset(cx + r * 0.34f, cy + r * 0.24f))
        }
        BiomeType.DESERT -> {
            val tri = Path().apply {
                moveTo(cx, cy - r * 0.75f)
                lineTo(cx + r * 0.70f, cy + r * 0.55f)
                lineTo(cx - r * 0.70f, cy + r * 0.55f)
                close()
            }
            drawPath(tri, lineCol, style = Stroke(width = r * 0.22f, join = StrokeJoin.Round))
        }
        BiomeType.CRYSTAL_CAVES, BiomeType.ICE_LANDS -> {
            val d = Path().apply {
                moveTo(cx, cy - r * 0.85f)
                lineTo(cx + r * 0.55f, cy)
                lineTo(cx, cy + r * 0.85f)
                lineTo(cx - r * 0.55f, cy)
                close()
            }
            drawPath(d, lineCol, style = Stroke(width = r * 0.20f, join = StrokeJoin.Round))
        }
        BiomeType.HONEY_HIVE -> {
            val hex = Path().apply {
                for (i in 0 until 6) {
                    val a = i * (PI / 3.0) - PI / 6.0
                    val px = cx + (cos(a) * r * 0.72f).toFloat()
                    val py = cy + (sin(a) * r * 0.72f).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(hex, lineCol, style = Stroke(width = r * 0.20f, join = StrokeJoin.Round))
        }
        else -> {
            drawCircle(lineCol, r * 0.58f, Offset(cx, cy), style = Stroke(width = r * 0.18f))
            drawCircle(lineCol.copy(alpha = 0.45f), r * 0.22f, Offset(cx, cy))
        }
    }
}

/**
 * Draws a few subtle floating atmospheric motes drifting softly in front of the monumental dungeon facade.
 */
internal fun DrawScope.drawDungeonAmbientMotes(
    biome: BiomeType,
    color: Color,
    cx: Float,
    cy: Float,
    cell: Float,
    time: Float,
    seed: Int
) {
    val count = 5
    for (i in 0 until count) {
        val phase = seed * 0.7f + i * 1.37f
        val driftX = sin(time * (0.65f + (i % 2) * 0.25f) + phase) * cell * (1.2f + i * 0.55f)
        val cycle = ((time * (0.18f + (i % 3) * 0.05f) + phase * 0.23f) % 1f + 1f) % 1f
        val yOffset = if (biome == BiomeType.CHERRY_BLOSSOM || biome == BiomeType.AUTUMN_FOREST) {
            -cell * 3.8f + cycle * cell * 4.5f
        } else {
            cell * 0.6f - cycle * cell * 4.2f
        }
        val alpha = sin(cycle * PI.toFloat()).coerceIn(0f, 1f) * 0.68f
        val r = cell * (0.065f + (i % 2) * 0.028f)
        if (biome == BiomeType.CHERRY_BLOSSOM || biome == BiomeType.AUTUMN_FOREST) {
            rotate(degrees = time * 45f + i * 60f, pivot = Offset(cx + driftX, cy + yOffset)) {
                drawOval(color.copy(alpha = alpha), Offset(cx + driftX - r * 1.4f, cy + yOffset - r * 0.8f), Size(r * 2.8f, r * 1.6f))
            }
        } else {
            drawCircle(color.copy(alpha = alpha), r, Offset(cx + driftX, cy + yOffset))
        }
    }
}
