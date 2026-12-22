package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.data.GraphicsPreset
import com.example.data.TrackId
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.NitroAmber
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time 3D perspective-projected Compose Canvas renderer for ICE SKATING RUSH 3D.
 * Respects GraphicsPreset live with zero scene reload:
 *  - LOW: simplified flat shaders, no real-time shadows, minimal snow
 *  - MEDIUM: balanced gradients, soft oval shadows, standard particles
 *  - HIGH: dynamic ice reflections, aurora/floodlight bloom, crisp shadows, dense particles
 */
@Composable
fun IceTrackCanvas3D(
    track: TrackId,
    graphicsPreset: GraphicsPreset,
    localRacer: RacerBody,
    rivals: List<RacerBody>,
    camera: CameraRigState,
    engine: SkatingPhysicsEngine,
    particles: List<SnowParticle>,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val horizonY = (h * (0.37f + camera.orbitalPitch * 0.28f)).coerceIn(h * 0.22f, h * 0.52f)
        val camYawPx = camera.smoothedYaw * w * 0.34f
        val fov = w * (0.92f / (camera.smoothedDistance / 6.5f).coerceIn(0.65f, 1.45f))

        // 1. Sky & Environment Backdrop
        drawSkyAndMountains(track, graphicsPreset, w, h, horizonY, camYawPx, localRacer.trackS)

        // 2. Projected 3D Ice Track Segments (back-to-front painter's algorithm)
        val segCount = when (graphicsPreset) {
            GraphicsPreset.LOW -> 26
            GraphicsPreset.MEDIUM -> 36
            GraphicsPreset.HIGH -> 44
        }
        val segStep = 3.2f
        val baseS = localRacer.trackS
        val camHeight = camera.smoothedY
        val trackHalfWidth = 6.2f

        for (i in segCount downTo 1) {
            val zNear = i * segStep
            val zFar = (i + 1) * segStep
            val sNear = baseS + zNear
            val sFar = baseS + zFar

            val scaleNear = (fov / (zNear + 6.5f))
            val scaleFar = (fov / (zFar + 6.5f))

            val curveNear = engine.trackCurvatureAt(track, sNear) * zNear * zNear * 0.0085f
            val curveFar = engine.trackCurvatureAt(track, sFar) * zFar * zFar * 0.0085f

            val xCenterNear = w * 0.5f - camYawPx * 0.35f + curveNear * w * 0.14f - localRacer.lateralOffset * trackHalfWidth * scaleNear * 0.55f
            val xCenterFar = w * 0.5f - camYawPx * 0.35f + curveFar * w * 0.14f - localRacer.lateralOffset * trackHalfWidth * scaleFar * 0.55f

            val yNear = horizonY + (camHeight * scaleNear * 0.85f)
            val yFar = horizonY + (camHeight * scaleFar * 0.85f)
            if (yNear > h + 90f && yFar > h + 90f) continue

            val hwNear = trackHalfWidth * scaleNear
            val hwFar = trackHalfWidth * scaleFar

            val stripeAlt = ((sNear / 6.4f).toInt() and 1) == 0
            val boostPad = engine.isBoostPadAt(track, sNear)

            val iceColor = when (graphicsPreset) {
                GraphicsPreset.LOW -> if (stripeAlt) Color(0xFF16324B) else Color(0xFF1B3A57)
                GraphicsPreset.MEDIUM -> if (stripeAlt) Color(0xFF123759) else Color(0xFF1A4B73)
                GraphicsPreset.HIGH -> if (stripeAlt) Color(0xFF0E3A60) else Color(0xFF17517E)
            }

            // Road surface quad
            val roadPath = Path().apply {
                moveTo(xCenterFar - hwFar, yFar)
                lineTo(xCenterFar + hwFar, yFar)
                lineTo(xCenterNear + hwNear, yNear)
                lineTo(xCenterNear - hwNear, yNear)
                close()
            }
            drawPath(roadPath, color = iceColor)

            // High-preset dynamic specular ice reflection streak
            if (graphicsPreset == GraphicsPreset.HIGH && i % 2 == 0) {
                val reflPath = Path().apply {
                    moveTo(xCenterFar - hwFar * 0.42f, yFar)
                    lineTo(xCenterFar + hwFar * 0.12f, yFar)
                    lineTo(xCenterNear + hwNear * 0.28f, yNear)
                    lineTo(xCenterNear - hwNear * 0.22f, yNear)
                    close()
                }
                val reflColor = when (track) {
                    TrackId.AURORA -> AuroraEmerald.copy(alpha = 0.13f)
                    TrackId.FROSTPEAK -> Color(0xFFCFFAFE).copy(alpha = 0.14f)
                    TrackId.GLACIER -> GlacierCyan.copy(alpha = 0.13f)
                }
                drawPath(reflPath, color = reflColor)
            }

            // Boost pad chevron strips
            if (boostPad) {
                val bpPath = Path().apply {
                    moveTo(xCenterFar - hwFar * 0.42f, yFar)
                    lineTo(xCenterFar + hwFar * 0.42f, yFar)
                    lineTo(xCenterNear + hwNear * 0.42f, yNear)
                    lineTo(xCenterNear - hwNear * 0.42f, yNear)
                    close()
                }
                drawPath(bpPath, color = NitroAmber.copy(alpha = 0.65f))
            }

            // Outer glowing barriers
            val railColor = if (stripeAlt) GlacierCyan else Color(0xFFE0F7FF)
            val railWidth = (scaleNear * 0.24f).coerceIn(1.5f, 8f)
            drawLine(
                color = railColor.copy(alpha = if (graphicsPreset == GraphicsPreset.LOW) 0.65f else 0.92f),
                start = Offset(xCenterFar - hwFar, yFar),
                end = Offset(xCenterNear - hwNear, yNear),
                strokeWidth = railWidth,
            )
            drawLine(
                color = railColor.copy(alpha = if (graphicsPreset == GraphicsPreset.LOW) 0.65f else 0.92f),
                start = Offset(xCenterFar + hwFar, yFar),
                end = Offset(xCenterNear + hwNear, yNear),
                strokeWidth = railWidth,
            )

            // Center racing lane guide line
            if (stripeAlt) {
                drawLine(
                    color = GlacierCyan.copy(alpha = 0.45f),
                    start = Offset(xCenterFar, yFar),
                    end = Offset(xCenterNear, yNear),
                    strokeWidth = (scaleNear * 0.08f).coerceIn(1f, 3.5f),
                )
            }

            // Overhead neon track arch every ~45m
            if (graphicsPreset != GraphicsPreset.LOW && ((sNear / 3.2f).toInt() % 14 == 0)) {
                val archHeight = hwNear * 0.72f
                val archColor = if ((sNear.toInt() / 44) % 2 == 0) NitroAmber else GlacierCyan
                drawLine(
                    color = archColor.copy(alpha = 0.75f),
                    start = Offset(xCenterNear - hwNear * 0.98f, yNear),
                    end = Offset(xCenterNear - hwNear * 0.98f, yNear - archHeight),
                    strokeWidth = (scaleNear * 0.26f).coerceIn(2f, 9f),
                )
                drawLine(
                    color = archColor.copy(alpha = 0.75f),
                    start = Offset(xCenterNear + hwNear * 0.98f, yNear),
                    end = Offset(xCenterNear + hwNear * 0.98f, yNear - archHeight),
                    strokeWidth = (scaleNear * 0.26f).coerceIn(2f, 9f),
                )
                drawLine(
                    color = archColor.copy(alpha = 0.85f),
                    start = Offset(xCenterNear - hwNear * 0.98f, yNear - archHeight),
                    end = Offset(xCenterNear + hwNear * 0.98f, yNear - archHeight),
                    strokeWidth = (scaleNear * 0.22f).coerceIn(2f, 8f),
                )
            }

            // Track Start / Finish banner stripe
            val lapMod = sNear % track.lapLengthMeters
            if (lapMod < 5.5f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(xCenterNear - hwNear, yNear),
                    end = Offset(xCenterNear + hwNear, yNear),
                    strokeWidth = (scaleNear * 0.4f).coerceIn(2f, 10f),
                )
            }
        }

        // 3. Render Rivals (sorted far-to-near)
        val visibleRivals = rivals
            .map { it to (it.trackS - localRacer.trackS) }
            .filter { it.second in 1f..110f }
            .sortedByDescending { it.second }

        for ((rival, dz) in visibleRivals) {
            val scale = (fov / (dz + 6.5f))
            val curveOffset = engine.trackCurvatureAt(track, rival.trackS) * dz * dz * 0.0085f
            val xCenter = w * 0.5f - camYawPx * 0.35f + curveOffset * w * 0.14f - localRacer.lateralOffset * trackHalfWidth * scale * 0.55f
            val sx = xCenter + rival.lateralOffset * trackHalfWidth * scale * 0.85f
            val sy = horizonY + (camHeight * scale * 0.85f)
            val racerSize = (scale * 2.1f).coerceIn(10f, 120f)
            drawSkater3D(
                body = rival,
                footCenter = Offset(sx, sy),
                heightPx = racerSize,
                graphicsPreset = graphicsPreset,
                textMeasurer = textMeasurer,
                distanceTag = "${dz.toInt()}m",
            )
        }

        // 4. Local Player Skater (foreground hero)
        val playerScreenX = w * 0.5f + localRacer.lateralOffset * (w * 0.08f) - camYawPx * 0.08f
        val playerFootY = h * 0.83f - (localRacer.heightY * h * 0.085f)
        val playerHeight = (h * 0.22f * (6.5f / camera.smoothedDistance.coerceIn(3.5f, 11f))).coerceIn(85f, 165f)
        drawSkater3D(
            body = localRacer,
            footCenter = Offset(playerScreenX, playerFootY),
            heightPx = playerHeight,
            graphicsPreset = graphicsPreset,
            textMeasurer = textMeasurer,
            distanceTag = null,
            groundShadowY = h * 0.83f,
        )

        // 5. Snow & Drift Spark Particles
        val maxParticles = when (graphicsPreset) {
            GraphicsPreset.LOW -> 10
            GraphicsPreset.MEDIUM -> 28
            GraphicsPreset.HIGH -> particles.size
        }
        for (idx in 0 until maxParticles.coerceAtMost(particles.size)) {
            val p = particles[idx]
            val px = p.x * w
            val py = p.y * h
            val color = if (p.isSpark) NitroAmber else Color(0xFFE6FAFF)
            val alpha = if (p.isSpark) 0.9f else (0.28f + (1f / p.z) * 0.35f).coerceIn(0.18f, 0.72f)
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = p.size * (if (graphicsPreset == GraphicsPreset.HIGH) 1.25f else 0.95f),
                center = Offset(px, py),
            )
        }

        // 6. Subtle drift / speed vignette lines at high speed
        if (localRacer.speedKmh > 92f && graphicsPreset != GraphicsPreset.LOW) {
            val intensity = ((localRacer.speedKmh - 92f) / 40f).coerceIn(0f, 0.65f)
            for (k in 0..7) {
                val angle = (k / 8f) * 360f + (localRacer.trackS * 3f % 45f)
                val rad = Math.toRadians(angle.toDouble())
                val startR = w * 0.38f
                val endR = w * 0.65f
                val cx = w * 0.5f
                val cy = h * 0.5f
                drawLine(
                    color = GlacierCyan.copy(alpha = intensity * 0.38f),
                    start = Offset(cx + cos(rad).toFloat() * startR, cy + sin(rad).toFloat() * startR),
                    end = Offset(cx + cos(rad).toFloat() * endR, cy + sin(rad).toFloat() * endR),
                    strokeWidth = 2.2f,
                )
            }
        }
    }
}

private fun DrawScope.drawSkyAndMountains(
    track: TrackId,
    preset: GraphicsPreset,
    w: Float,
    h: Float,
    horizonY: Float,
    camYawPx: Float,
    distanceS: Float,
) {
    val skyColors = when (track) {
        TrackId.GLACIER -> listOf(Color(0xFF050B16), Color(0xFF0C2340), Color(0xFF1A4B6E))
        TrackId.AURORA -> listOf(Color(0xFF040A12), Color(0xFF07282A), Color(0xFF0E4745))
        TrackId.FROSTPEAK -> listOf(Color(0xFF0A0E1C), Color(0xFF1E2B4A), Color(0xFF394E72))
    }
    drawRect(brush = Brush.verticalGradient(skyColors, startY = 0f, endY = horizonY + 18f))

    // Lower glacial floor below horizon
    val floorColors = when (track) {
        TrackId.GLACIER -> listOf(Color(0xFF0D2840), Color(0xFF061320))
        TrackId.AURORA -> listOf(Color(0xFF082128), Color(0xFF041016))
        TrackId.FROSTPEAK -> listOf(Color(0xFF152236), Color(0xFF080E18))
    }
    drawRect(
        brush = Brush.verticalGradient(floorColors, startY = horizonY, endY = h),
        topLeft = Offset(0f, horizonY),
        size = Size(w, h - horizonY),
    )

    // Northern lights ribbons for Aurora Valley (and subtle glow on HIGH preset)
    if (track == TrackId.AURORA || preset == GraphicsPreset.HIGH) {
        val wave = sin(distanceS * 0.015f) * 28f
        val auroraPath = Path().apply {
            moveTo(0f, horizonY * 0.35f)
            cubicTo(
                w * 0.32f, horizonY * 0.08f + wave,
                w * 0.65f, horizonY * 0.55f - wave,
                w, horizonY * 0.22f,
            )
            lineTo(w, horizonY * 0.58f)
            lineTo(0f, horizonY * 0.65f)
            close()
        }
        val glowColor = if (track == TrackId.AURORA) AuroraEmerald.copy(alpha = 0.22f) else GlacierCyan.copy(alpha = 0.10f)
        drawPath(auroraPath, color = glowColor)
    }

    // Parallax mountain / iceberg peaks
    val shift = -(camYawPx * 0.45f) % w
    val peakColor = when (track) {
        TrackId.GLACIER -> Color(0xFF0A1D33)
        TrackId.AURORA -> Color(0xFF071B20)
        TrackId.FROSTPEAK -> Color(0xFF141E33)
    }
    val peaks = Path().apply {
        moveTo(0f, horizonY + 4f)
        val count = 9
        for (i in 0..count) {
            val px = ((i.toFloat() / count) * w * 1.2f) + shift * 0.25f - w * 0.1f
            val ph = when (i % 4) {
                0 -> horizonY * 0.52f
                1 -> horizonY * 0.32f
                2 -> horizonY * 0.62f
                else -> horizonY * 0.40f
            }
            lineTo(px, horizonY - ph)
            lineTo(px + w * 0.09f, horizonY + 4f)
        }
        lineTo(w, horizonY + 4f)
        close()
    }
    drawPath(peaks, color = peakColor)

    // Soft horizon mist line on Medium/High
    if (preset != GraphicsPreset.LOW) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, GlacierCyan.copy(alpha = 0.16f), Color.Transparent),
                startY = horizonY - 24f,
                endY = horizonY + 26f,
            ),
            topLeft = Offset(0f, horizonY - 24f),
            size = Size(w, 50f),
        )
    }
}

private fun DrawScope.drawSkater3D(
    body: RacerBody,
    footCenter: Offset,
    heightPx: Float,
    graphicsPreset: GraphicsPreset,
    textMeasurer: TextMeasurer,
    distanceTag: String?,
    groundShadowY: Float = footCenter.y,
) {
    val suitColor = parseHexColor(body.colorHex, GlacierCyan)
    val shadowW = heightPx * 0.68f
    val shadowH = heightPx * 0.14f

    // Real-time contact shadow (disabled on LOW preset!)
    if (graphicsPreset != GraphicsPreset.LOW) {
        val alpha = if (graphicsPreset == GraphicsPreset.HIGH) 0.48f else 0.30f
        drawOval(
            color = Color.Black.copy(alpha = alpha * (1f - (body.heightY * 0.2f).coerceIn(0f, 0.55f))),
            topLeft = Offset(footCenter.x - shadowW * 0.5f, groundShadowY - shadowH * 0.5f),
            size = Size(shadowW, shadowH),
        )
    }

    // Dynamic ice reflection silhouette (HIGH preset only!)
    if (graphicsPreset == GraphicsPreset.HIGH && body.heightY < 0.8f) {
        drawOval(
            color = suitColor.copy(alpha = 0.18f),
            topLeft = Offset(footCenter.x - shadowW * 0.38f, groundShadowY + 2f),
            size = Size(shadowW * 0.76f, heightPx * 0.35f),
        )
    }

    // Pose modifiers derived from blended SkaterAnimState
    val crouchFactor = when (body.animState) {
        SkaterAnimState.SLIDE_CROUCH -> 0.72f
        SkaterAnimState.BOOST_TUCK -> 0.80f
        SkaterAnimState.MID_AIR_TUCK -> 0.76f
        SkaterAnimState.LANDING_RECOVERY -> 0.84f
        else -> 1.0f
    }
    val leanDeg = body.leanAngle * 20f
    val swing = sin(body.stridePhase) * heightPx * 0.14f
    val torsoH = heightPx * 0.38f * crouchFactor
    val legH = heightPx * 0.34f * crouchFactor
    val headR = heightPx * 0.12f

    rotate(degrees = leanDeg, pivot = footCenter) {
        val hip = Offset(footCenter.x, footCenter.y - legH)
        val shoulder = Offset(footCenter.x, hip.y - torsoH)

        // Left & right legs + glowing skate blades
        val leftFoot = Offset(footCenter.x - heightPx * 0.14f, footCenter.y - if (swing > 0) swing * 0.25f else 0f)
        val rightFoot = Offset(footCenter.x + heightPx * 0.14f, footCenter.y - if (swing < 0) -swing * 0.25f else 0f)

        drawLine(Color(0xFF0A1622), hip, leftFoot, strokeWidth = heightPx * 0.11f, cap = StrokeCap.Round)
        drawLine(Color(0xFF0A1622), hip, rightFoot, strokeWidth = heightPx * 0.11f, cap = StrokeCap.Round)
        drawLine(GlacierCyan, Offset(leftFoot.x - 6f, leftFoot.y), Offset(leftFoot.x + 8f, leftFoot.y), strokeWidth = 3f)
        drawLine(GlacierCyan, Offset(rightFoot.x - 6f, rightFoot.y), Offset(rightFoot.x + 8f, rightFoot.y), strokeWidth = 3f)

        // Drift sparks when carving hard corners
        if (body.driftSlip > 0.34f && body.heightY <= 0.05f && graphicsPreset != GraphicsPreset.LOW) {
            drawCircle(NitroAmber.copy(alpha = 0.85f), radius = heightPx * 0.055f, center = leftFoot)
            drawCircle(Color.White.copy(alpha = 0.8f), radius = heightPx * 0.04f, center = rightFoot)
        }

        // Torso racing jacket
        val torsoW = heightPx * 0.28f
        drawRoundRect(
            color = suitColor,
            topLeft = Offset(shoulder.x - torsoW * 0.5f, shoulder.y),
            size = Size(torsoW, torsoH),
            cornerRadius = CornerRadius(torsoW * 0.3f, torsoW * 0.3f),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(shoulder.x - torsoW * 0.16f, shoulder.y + torsoH * 0.15f),
            size = Size(torsoW * 0.32f, torsoH * 0.72f),
            cornerRadius = CornerRadius(6f, 6f),
        )

        // Arms swinging with speed
        val leftHand = Offset(shoulder.x - heightPx * 0.26f, shoulder.y + torsoH * 0.65f + swing * 0.45f)
        val rightHand = Offset(shoulder.x + heightPx * 0.26f, shoulder.y + torsoH * 0.65f - swing * 0.45f)
        drawLine(suitColor.copy(alpha = 0.9f), Offset(shoulder.x - torsoW * 0.4f, shoulder.y + torsoH * 0.2f), leftHand, strokeWidth = heightPx * 0.08f, cap = StrokeCap.Round)
        drawLine(suitColor.copy(alpha = 0.9f), Offset(shoulder.x + torsoW * 0.4f, shoulder.y + torsoH * 0.2f), rightHand, strokeWidth = heightPx * 0.08f, cap = StrokeCap.Round)

        // Aero Helmet + Visor
        val headCenter = Offset(shoulder.x, shoulder.y - headR * 0.95f)
        drawCircle(color = Color(0xFFF0F9FF), radius = headR, center = headCenter)
        drawArc(
            color = suitColor,
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = true,
            topLeft = Offset(headCenter.x - headR, headCenter.y - headR),
            size = Size(headR * 2f, headR * 2f),
        )
        drawCircle(
            color = Color(0xFF060E16),
            radius = headR,
            center = headCenter,
            style = Stroke(width = 2f),
        )

        // Boost thruster trail
        if (body.animState == SkaterAnimState.BOOST_TUCK) {
            drawOval(
                color = NitroAmber.copy(alpha = 0.52f),
                topLeft = Offset(hip.x - torsoW * 0.65f, hip.y - torsoH * 0.1f),
                size = Size(torsoW * 1.3f, torsoH * 0.55f),
            )
        }
    }

    // Distance tag above rivals
    if (distanceTag != null && heightPx >= 26f) {
        val label = "${body.displayName.take(9)} $distanceTag"
        val measured = textMeasurer.measure(
            text = label,
            style = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold),
        )
        val tagX = (footCenter.x - measured.size.width * 0.5f).coerceIn(4f, size.width - measured.size.width - 4f)
        val tagY = (footCenter.y - heightPx - measured.size.height - 6f).coerceAtLeast(8f)
        drawRoundRect(
            color = Color(0xB8060E16),
            topLeft = Offset(tagX - 6f, tagY - 2f),
            size = Size(measured.size.width + 12f, measured.size.height + 4f),
            cornerRadius = CornerRadius(6f, 6f),
        )
        drawText(measured, topLeft = Offset(tagX, tagY))
    }
}

fun parseHexColor(hex: String, fallback: Color): Color = try {
    val clean = hex.trim().removePrefix("#")
    val parsed = clean.toLong(16)
    when (clean.length) {
        6 -> Color((0xFF000000L or parsed).toInt())
        8 -> Color(parsed.toInt())
        else -> fallback
    }
} catch (_: Exception) {
    fallback
}
