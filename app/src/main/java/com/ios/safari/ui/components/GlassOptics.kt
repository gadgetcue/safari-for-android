package com.ios.safari.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi

/*
 * The edge of clear glass as Liquid Glass UI draws it, rewritten in AGSL.
 * https://github.com/bilalgursen/liquid-glass (MIT, Copyright (c) 2026 Bilal Abdullah Gürşen).
 * The bezel bend there is Glisse's optics (MIT). Full notice: THIRD_PARTY_NOTICES.md.
 */

/** Sizes are in pixels. `content` is the glass as drawn so far: blur and tint. */
private const val GLASS_OPTICS = """
uniform shader content;
uniform float2 origin;
uniform float2 size;
uniform float radius;
uniform float bezel;
uniform float pull;
uniform float split;
uniform float rimWidth;
uniform float rim;
uniform float sidesOnly;

// Distance to the rounded outline, then the direction pointing out of it
float3 roundBox(float2 p, float2 halfSize, float r) {
    float2 side = float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
    float2 q = abs(p) - halfSize + r;
    if (q.x > 0.0 && q.y > 0.0) {
        float l = length(q);
        return float3(l - r, q / l * side);
    }
    float2 g = q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
    return float3(max(q.x, q.y) - r, g * side);
}

half4 main(float2 at) {
    float2 p = at - origin;
    float2 local = p - size * 0.5;
    float3 f = roundBox(local, size * 0.5, radius);
    float cover = clamp(0.5 - f.x, 0.0, 1.0);
    if (cover <= 0.0) return half4(0.0);

    // The way in turns smoothly round each corner: that of a shape at least as round as the bezel is wide
    float rounder = min(max(radius, bezel), min(size.x, size.y) * 0.5);
    float2 way = roundBox(local, size * 0.5, rounder).yz;
    float x = clamp(-f.x / bezel, 0.0, 1.0);
    float bend = pull * (1.0 - sqrt((2.0 - x) * x));
    // A held lens bends only at its rounded ends, as on iOS: nothing along the top and bottom
    bend *= mix(1.0, way.x * way.x, sidesOnly);

    // Red is read a little nearer than green and blue a little further, so the colours part at the rim
    half4 color = content.eval(at - way * bend);
    color.r = content.eval(at - way * bend * (1.0 - split)).r;
    color.b = content.eval(at - way * bend * (1.0 + split)).b;

    // The rim is lit from the sides: most on the right, then the left, a little from below
    float2 dir = f.yz;
    float line = 1.0 - smoothstep(0.0, rimWidth * 1.6, abs(f.x + rimWidth * 1.8));
    float right = max(dir.x, 0.0);
    float left = max(-dir.x, 0.0);
    float down = max(dir.y, 0.0);
    float ly = local.y / max(size.y * 0.25, 1.0);
    float light = right * right * exp(-ly * ly) * 0.9 + down * down * 0.2 + left * left * 0.55;
    color.rgb = mix(color.rgb, half3(color.a), half(clamp(line * light * rim, 0.0, 1.0)));
    return color * half(cover);
}
"""

/** True where the optics can run: AGSL arrived in Android 13. */
val glassOpticsSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun glassShader() = RuntimeShader(GLASS_OPTICS)

/**
 * The effect for one piece of glass, with the kit's numbers for clear glass: a bezel 0.36 of the
 * shorter side and no wider than 20dp, a pull that eases off on glass taller than 92dp, and
 * colours parted by 0.22. [shine] is 0 where the app already draws a rim. [origin] is where the
 * glass begins inside the picture it bends.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
fun glassOptics(
    width: Float,
    height: Float,
    cornerRadius: Float,
    density: Float,
    shine: Float,
    origin: Float = 0f,
    shader: RuntimeShader = glassShader(),
    sidesOnly: Boolean = false
): RenderEffect {
    val short = minOf(width, height).coerceAtLeast(1f)
    shader.apply {
        setFloatUniform("origin", origin, origin)
        setFloatUniform("size", width, height)
        setFloatUniform("radius", cornerRadius.coerceIn(0f, short / 2f))
        setFloatUniform("bezel", minOf(20f * density, short * 0.36f).coerceAtLeast(0.5f))
        setFloatUniform("pull", short / 2f * minOf(1.3f, 120f * density / short) * if (sidesOnly) 0.5f else 1f)
        setFloatUniform("split", 0.22f)
        setFloatUniform("rimWidth", 1.1f)
        setFloatUniform("rim", 0.55f * shine)
        setFloatUniform("sidesOnly", if (sidesOnly) 1f else 0f)
    }
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}
