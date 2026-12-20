package com.hptunnel.vpn.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Native Liquid Glass renderer for Minimal and Dark Glass only.
 *
 * The AGSL material combines the supplied Compose implementation with the optical
 * model and tuning vocabulary from HM-dev3/liquid-glass (IOR, Snell refraction,
 * chromatic dispersion, Fresnel rim and frost). The upstream WebGL file is a
 * reference implementation; its browser runtime is intentionally not embedded.
 */
private const val MAX_GLASS_SURFACES = 32

data class LiquidGlassProfile(
    val refraction: Dp,
    val dispersion: Float,
    val thickness: Dp,
    val ior: Float,
    val frost: Float,
    val rimStrength: Float,
    val gloss: Float = 0.72f,
    val brightness: Float = 1f,
    val lensZoom: Float = 1.18f,
    val causticStrength: Float = 1.0f,
    val rippleStrength: Float = 0.72f,
    val motion: Float = 0.35f
) {
    companion object {
        // Soft daylight-like material for Minimal.
        val Minimal = LiquidGlassProfile(
            refraction = 6.dp,
            dispersion = 0.35f,
            thickness = 24.dp,
            ior = 1.72f,
            frost = 0.16f,
            rimStrength = 0.34f,
            lensZoom = 1.12f,
            causticStrength = 0.85f,
            rippleStrength = 0.42f,
            motion = 0.22f
        )

        // Obsidian-inspired material for Dark Glass.
        val Dark = LiquidGlassProfile(
            refraction = 13.dp,
            dispersion = 1.00f,
            thickness = 40.dp,
            ior = 2.40f,
            frost = 0.11f,
            rimStrength = 0.78f,
            lensZoom = 1.24f,
            causticStrength = 1.50f,
            rippleStrength = 1.0f,
            motion = 0.48f
        )
    }
}

internal data class GlassItem(val rect: Rect, val radius: Float, val lift: Float, val pressed: Float, val tiltX: Float, val tiltY: Float, val stretch: Float)

class GlassState {
    internal val items = mutableStateMapOf<Any, GlassItem>()
    internal var host by mutableStateOf<LayoutCoordinates?>(null)
}

val LocalLiquidGlassState = staticCompositionLocalOf<GlassState?> { null }

private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform int count;
uniform float4 rects[32];
uniform float radii[32];
uniform float lifts[32];
uniform float presses[32];
uniform float tiltXs[32];
uniform float tiltYs[32];
uniform float stretches[32];
uniform float refraction;
uniform float dispersion;
uniform float thickness;
uniform float density;
uniform float ior;
uniform float frost;
uniform float rimStrength;
uniform float gloss;
uniform float brightness;
uniform float time;
uniform float lensZoom;
uniform float causticStrength;
uniform float rippleStrength;
uniform float motion;

float sdRoundBox(float2 p, float4 r, float rad) {
    float2 halfSize = r.zw * 0.5;
    float2 q = abs(p - r.xy - halfSize) - halfSize + rad;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - rad;
}

float sceneDistance(float2 p) {
    float d = 100000.0;
    for (int i = 0; i < 32; i++) {
        if (i >= count) break;
        d = min(d, sdRoundBox(p, rects[i], radii[i]));
    }
    return d;
}

half4 main(float2 fc) {
    float d = 100000.0;
    float lift = 0.0;
    float shadow = 0.0;
    float2 rippleCenter = float2(0.0, 0.0);
    float rippleActive = 0.0;
    float2 pointerTilt = float2(0.0, 0.0);
    float dragStretch = 0.0;

    for (int i = 0; i < 32; i++) {
        if (i >= count) break;
        float di = sdRoundBox(fc, rects[i], radii[i]);
        if (di < d) {
            d = di;
            lift = lifts[i];
        }
        if (presses[i] > 0.5) {
            rippleCenter = rects[i].xy + rects[i].zw * 0.5;
            rippleActive = 1.0;
            pointerTilt = float2(tiltXs[i], tiltYs[i]);
            dragStretch = stretches[i];
        }
        float ds = sdRoundBox(fc - float2(0.0, 10.0 * density), rects[i], radii[i]);
        shadow = max(shadow, lifts[i] * (1.0 - smoothstep(-5.0 * density, 22.0 * density, ds)));
    }

    half4 base = content.eval(fc);
    base.rgb *= half(1.0 - 0.34 * shadow);
    if (d > 1.5) return base;

    float depth = max(-d, 0.0);
    float edge = 1.0 - clamp(depth / max(thickness, 1.0), 0.0, 1.0);
    float bevel = edge * edge;

    float2 gradient = float2(
        sceneDistance(fc + float2(1.0, 0.0)) - sceneDistance(fc - float2(1.0, 0.0)),
        sceneDistance(fc + float2(0.0, 1.0)) - sceneDistance(fc - float2(0.0, 1.0))
    );
    float2 normal2 = normalize(gradient + float2(0.00001, 0.00001));

    // Port of HM-dev3/liquid-glass WebGL optical model:
    // analytical SDF gradient -> curved surface normal -> Snell refraction.
    float interiorFade = 1.0 - smoothstep(0.65, 1.0, edge);
    float slope = pow(max(1.0 - edge, 0.0), 1.35) * interiorFade * 0.90;
    float2 tiltedNormal = normal2 + pointerTilt * 0.22;
    float3 normal3 = normalize(float3(tiltedNormal * slope, sqrt(max(0.08, 1.0 - slope * slope))));
    float3 viewDir = normalize(float3(0.0, 0.0, 1.0));
    float dispersionIOR = dispersion * 0.055;
    float3 refrR = refract(-viewDir, normal3, 1.0 / max(1.01, ior - dispersionIOR));
    float3 refrG = refract(-viewDir, normal3, 1.0 / max(1.01, ior));
    float3 refrB = refract(-viewDir, normal3, 1.0 / max(1.01, ior + dispersionIOR));

    // Upstream uses normalized UVs; convert its refraction scale to host pixels.
    float direction = mix(1.0, -1.0, lift);
    float thicknessScale = thickness / max(16.0 * density, 1.0);
    float strength = refraction * 0.068 * thicknessScale * direction * density;
    float2 offsetR = refrR.xy * strength;
    float2 offsetG = refrG.xy * strength;
    float2 offsetB = refrB.xy * strength;

    // Lens magnification and a damped travelling ripple are evaluated in host pixels.
    float2 lensVector = fc - rippleCenter;
    float lensFalloff = exp(-dot(lensVector, lensVector) / max(1.0, thickness * thickness * 3.0));
    float zoom = 1.0 + (lensZoom - 1.0) * (0.22 + 0.18 * edge) * (0.35 + 0.65 * lift);
    float2 zoomOffset = (fc - (fc + offsetG)) * (zoom - 1.0);
    float rippleRadius = length(fc - rippleCenter);
    float rippleWave = sin(rippleRadius * 0.16 - time * 5.2) * exp(-rippleRadius * 0.018) * rippleActive;
    float2 rippleOffset = normalize(fc - rippleCenter + float2(0.001, 0.001)) * rippleWave * rippleStrength * motion * 2.2;
    float2 stretchAxis = normalize(pointerTilt + float2(0.001, 0.001));
    float2 stretchOffset = stretchAxis * dragStretch * 3.0 * (1.0 - edge) * rippleActive;
    offsetR += zoomOffset + rippleOffset + stretchOffset;
    offsetG += zoomOffset + rippleOffset + stretchOffset;
    offsetB += zoomOffset + rippleOffset + stretchOffset;

    half4 glass = half4(
        content.eval(fc + offsetR).r,
        content.eval(fc + offsetG).g,
        content.eval(fc + offsetB).b,
        1.0
    );

    // A restrained multi-tap frost approximation keeps text crisp outside the lens.
    float blurRadius = frost * bevel * density;
    half4 blur = (
        content.eval(fc + float2(blurRadius, 0.0)) +
        content.eval(fc - float2(blurRadius, 0.0)) +
        content.eval(fc + float2(0.0, blurRadius)) +
        content.eval(fc - float2(0.0, blurRadius))
    ) * 0.25;
    glass.rgb = mix(glass.rgb, blur.rgb, half(clamp(frost * (1.0 - 0.28 * gloss) * 0.18 * bevel, 0.0, 0.24)));

    float rim = 1.0 - smoothstep(0.0, 3.2 * density, depth);
    float lightDrift = sin(time * 0.42) * motion * 0.16;
    float3 lightDir = normalize(float3(-0.72 + lightDrift, -0.48 + cos(time * 0.31) * motion * 0.12, 0.50));
    float3 halfVector = normalize(lightDir + viewDir);
    float fresnel = pow(1.0 - max(dot(normal3, viewDir), 0.0), 5.0);
    float specular = pow(max(dot(normal3, halfVector), 0.0), 84.0) * 1.05
                   + 0.30 * pow(max(dot(normal3, normalize(float3(0.72, 0.38, 0.58))), 0.0), 34.0);
    float topLight = max(dot(normal2, float2(0.0, -1.0)), 0.0);
    float bottomLight = max(dot(normal2, float2(0.0, 1.0)), 0.0);

    glass.rgb = (glass.rgb * 0.94 + half(0.025)) * half(brightness);
    glass.rgb += half((specular * 0.38 + fresnel * 0.72) * rim * rimStrength * gloss);
    // A narrow caustic-like highlight makes the bevel read as a curved optical edge.
    float caustic = exp(-abs(d + thickness * 0.16) / max(1.0, 1.8 * density));
    float causticFlow = 0.78 + 0.22 * sin(time * 1.15 + normal2.x * 5.0 + normal2.y * 3.0);
    glass.rgb += half(caustic * causticStrength * causticFlow * rimStrength * gloss * 0.10);
    glass.rgb += half((topLight * 0.055 + bottomLight * 0.075) * rimStrength * edge * gloss);
    glass.rgb -= half(lift * 0.20 * bevel * topLight);
    glass.rgb += half(lift * (0.11 * bottomLight * bevel + 0.035));

    float mask = 1.0 - smoothstep(-1.0, 1.8, d);
    return mix(base, glass, half(mask));
}
"""

@Composable
fun LiquidGlassRoot(
    enabled: Boolean,
    state: GlassState,
    profile: LiquidGlassProfile,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    if (enabled) {
        GlassHost(state, profile, modifier, content)
    } else {
        Box(modifier, content = content)
    }
}

@Composable
private fun GlassHost(
    state: GlassState,
    profile: LiquidGlassProfile,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    // Shader creation/compilation is guarded so unsupported drivers fall back to the
    // normal Compose surface instead of crashing the entire UI.
    val shader = remember {
        if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(LIQUID_GLASS_AGSL) }.getOrNull() else null
    }
    val glassEffect = remember(shader) {
        shader?.let { runtimeShader ->
            runCatching {
                RenderEffect.createRuntimeShaderEffect(runtimeShader, "content").asComposeRenderEffect()
            }.getOrNull()
        }
    }
    val localDensity = LocalDensity.current
    val motionClock = rememberInfiniteTransition(label = "liquid-glass-motion")
    val time by motionClock.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "liquid-glass-time"
    )

    Box(
        modifier
            .onGloballyPositioned { state.host = it }
            .graphicsLayer {
                if (Build.VERSION.SDK_INT < 33 || shader == null || glassEffect == null) {
                    renderEffect = null
                    return@graphicsLayer
                }
                // Prefer raised/selected surfaces, then use geometry for stable ordering.
                val visibleItems = state.items.values
                    .sortedWith(compareByDescending<GlassItem> { it.lift }.thenBy { it.rect.top }.thenBy { it.rect.left })
                    .take(MAX_GLASS_SURFACES)
                val rects = FloatArray(MAX_GLASS_SURFACES * 4)
                val radii = FloatArray(MAX_GLASS_SURFACES)
                val lifts = FloatArray(MAX_GLASS_SURFACES)
                val presses = FloatArray(MAX_GLASS_SURFACES)
                val tiltXs = FloatArray(MAX_GLASS_SURFACES)
                val tiltYs = FloatArray(MAX_GLASS_SURFACES)
                val stretches = FloatArray(MAX_GLASS_SURFACES)

                visibleItems.forEachIndexed { index, item ->
                    rects[index * 4] = item.rect.left
                    rects[index * 4 + 1] = item.rect.top
                    rects[index * 4 + 2] = item.rect.width
                    rects[index * 4 + 3] = item.rect.height
                    radii[index] = item.radius
                    lifts[index] = item.lift
                    presses[index] = item.pressed
                    tiltXs[index] = item.tiltX
                    tiltYs[index] = item.tiltY
                    stretches[index] = item.stretch
                }

                shader.setIntUniform("count", visibleItems.size)
                shader.setFloatUniform("rects", rects)
                shader.setFloatUniform("radii", radii)
                shader.setFloatUniform("lifts", lifts)
                shader.setFloatUniform("presses", presses)
                shader.setFloatUniform("tiltXs", tiltXs)
                shader.setFloatUniform("tiltYs", tiltYs)
                shader.setFloatUniform("stretches", stretches)
                shader.setFloatUniform("refraction", with(localDensity) { profile.refraction.toPx() })
                shader.setFloatUniform("dispersion", profile.dispersion)
                shader.setFloatUniform("thickness", with(localDensity) { profile.thickness.toPx() })
                shader.setFloatUniform("density", localDensity.density)
                shader.setFloatUniform("ior", profile.ior)
                shader.setFloatUniform("frost", profile.frost)
                shader.setFloatUniform("rimStrength", profile.rimStrength)
                shader.setFloatUniform("gloss", profile.gloss.coerceIn(0f, 1f))
                shader.setFloatUniform("brightness", profile.brightness.coerceIn(0.65f, 1.35f))
                shader.setFloatUniform("time", time)
                shader.setFloatUniform("lensZoom", profile.lensZoom.coerceIn(1f, 1.45f))
                shader.setFloatUniform("causticStrength", profile.causticStrength.coerceIn(0f, 2f))
                shader.setFloatUniform("rippleStrength", profile.rippleStrength.coerceIn(0f, 1.5f))
                shader.setFloatUniform("motion", profile.motion.coerceIn(0f, 1f))
                renderEffect = if (visibleItems.isEmpty()) null else glassEffect
            },
        content = content
    )
}

@Composable
fun Modifier.liquidGlass(
    state: GlassState,
    id: Any,
    radius: Dp,
    selected: Boolean = false,
    pressed: Boolean = false,
    raise: Dp = 6.dp
): Modifier {
    val density = LocalDensity.current
    val raisePx = with(density) { raise.toPx() }
    val radiusPx = with(density) { radius.toPx() }
    val lift by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(0.55f, 500f),
        label = "liquid-glass-lift"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(0.70f, 800f),
        label = "liquid-glass-press"
    )
    var layoutRect by remember { mutableStateOf<Rect?>(null) }
    var pointerPosition by remember(id) { mutableStateOf<Offset?>(null) }
    val scale = (1f + 0.035f * lift) * pressScale
    val translationYpx = -raisePx * lift

    SideEffect {
        val rect = layoutRect
        if (rect != null) {
            val width = rect.width * scale
            val height = rect.height * scale
            val center = rect.center + Offset(0f, translationYpx)
            // GlassItem is a data class, and equal geometry is not re-published.
            // This prevents SideEffect -> snapshot write -> recomposition loops.
            val nextItem = GlassItem(
                rect = Rect(
                    center.x - width / 2f,
                    center.y - height / 2f,
                    center.x + width / 2f,
                    center.y + height / 2f
                ),
                radius = minOf(radiusPx * scale, width / 2f, height / 2f),
                lift = lift.coerceIn(0f, 1f),
                pressed = if (pressed || pointerPosition != null) 1f else 0f,
                tiltX = pointerPosition?.let { ((it.x / rect.width.coerceAtLeast(1f)) - 0.5f) * 2f }?.coerceIn(-1f, 1f) ?: 0f,
                tiltY = pointerPosition?.let { ((it.y / rect.height.coerceAtLeast(1f)) - 0.5f) * 2f }?.coerceIn(-1f, 1f) ?: 0f,
                stretch = if (pressed && pointerPosition != null) 1f else 0f
            )
            if (state.items[id] != nextItem) state.items[id] = nextItem
        }
    }

    DisposableEffect(id) {
        onDispose { state.items.remove(id) }
    }

    return this
        .pointerInput(id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pointerPosition = down.position
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    pointerPosition = change.position
                } while (event.changes.any { it.id == down.id && it.pressed })
                pointerPosition = null
            }
        }
        .onGloballyPositioned { coordinates ->
            val host = state.host
            if (host != null && host.isAttached) {
                layoutRect = host.localBoundingBoxOf(coordinates)
            }
        }
        .graphicsLayer {
            translationY = translationYpx
            scaleX = scale
            scaleY = scale
        }
}

@Composable
fun LiquidGlassButton(
    state: GlassState,
    id: Any,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    radius: Dp = 22.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Box(
        modifier
            .liquidGlass(state, id, radius, selected, pressed)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(radius))
            .padding(12.dp),
        content = content
    )
}
