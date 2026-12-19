package com.example.gl

import android.opengl.GLES20
import android.util.Log

/**
 * GLSL ES 1.00 Shader Suite for Phonolith's Celestial Observatory Engine.
 * Compatible with all Android GPUs and emulators (minSdk 24–37).
 */
object CelestialShaders {

    private const val TAG = "CelestialShaders"

    // ---------------------------------------------------------------------------------------------
    // 1. VOLUMETRIC CELESTIAL NEBULA + PARALLAX STARFIELD + DIFFRACTION SPIKES + METEORS
    // ---------------------------------------------------------------------------------------------
    const val NEBULA_VERT = """
        attribute vec2 aPosition;
        varying vec2 vUv;
        void main() {
            vUv = aPosition * 0.5 + 0.5;
            gl_Position = vec4(aPosition, 0.0, 1.0);
        }
    """

    const val NEBULA_FRAG = """
        precision highp float;
        varying vec2 vUv;
        uniform float uTime;
        uniform vec2 uResolution;
        uniform vec2 uTilt;
        uniform vec3 uPrimaryColor;
        uniform vec3 uSecondaryColor;
        uniform float uEnergy;
        uniform float uBackdropMode; // 0=Nebula, 1=Solar Corona, 2=Lunar Basalt, 3=Abyssal Void
        uniform float uFlash;

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float noise(vec2 p) {
            vec2 i = floor(p);
            vec2 f = fract(p);
            vec2 u = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + vec2(1.0, 0.0));
            float c = hash21(i + vec2(0.0, 1.0));
            float d = hash21(i + vec2(1.0, 1.0));
            return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
        }

        float fbm(vec2 p) {
            float v = 0.0;
            float amp = 0.5;
            mat2 rot = mat2(0.80, -0.60, 0.60, 0.80);
            for (int i = 0; i < 4; i++) {
                v += amp * noise(p);
                p = rot * p * 2.05 + vec2(3.1, 1.7);
                amp *= 0.5;
            }
            return v;
        }

        vec3 starLayer(vec2 uv, float scale, float seed, float speed) {
            vec2 gv = fract(uv * scale) - 0.5;
            vec2 id = floor(uv * scale) + seed;
            float h = hash21(id);
            vec3 col = vec3(0.0);
            if (h > 0.86) {
                vec2 offs = vec2(hash21(id + 11.3), hash21(id + 27.9)) - 0.5;
                vec2 d = gv - offs * 0.65;
                float dist = length(d);
                float twinkle = 0.62 + 0.38 * sin(uTime * speed + h * 42.0);
                float core = smoothstep(0.09, 0.0, dist);
                float rays = 0.0;
                if (h > 0.965) {
                    // JWST diffraction spikes
                    float rx = max(0.0, 1.0 - abs(d.x) * 28.0) * max(0.0, 1.0 - abs(d.y) * 3.8);
                    float ry = max(0.0, 1.0 - abs(d.y) * 28.0) * max(0.0, 1.0 - abs(d.x) * 3.8);
                    rays = (rx + ry) * 0.85;
                }
                vec3 starTint = mix(vec3(0.65, 0.85, 1.0), vec3(1.0, 0.82, 0.58), fract(h * 17.3));
                col += starTint * (core * core * 1.4 + rays) * twinkle;
            }
            return col;
        }

        void main() {
            float aspect = uResolution.x / max(1.0, uResolution.y);
            vec2 p = (vUv - 0.5) * vec2(aspect, 1.0);
            vec2 parallax = uTilt * 0.08;
            float r = length(p);

            // Gravitational subtle lensing warp around crystal center on resonance
            float lensStrength = (0.04 + uEnergy * 0.08) / (0.18 + r * r * 3.2);
            vec2 warpedP = p - normalize(p + 0.0001) * lensStrength * 0.09;

            // Multi-octave volumetric nebula coordinates
            vec2 nCoord = warpedP * 2.2 + parallax * 1.4 + vec2(uTime * 0.018, -uTime * 0.012);
            float f1 = fbm(nCoord);
            float f2 = fbm(nCoord * 1.85 + vec2(f1 * 1.4, -uTime * 0.025));
            float dustBand = exp(-abs(warpedP.y + warpedP.x * 0.45 + f1 * 0.25) * 4.2);

            vec3 bgBase = vec3(0.015, 0.020, 0.036);
            vec3 nebulaA = uPrimaryColor;
            vec3 nebulaB = uSecondaryColor;

            if (uBackdropMode > 0.5 && uBackdropMode < 1.5) {
                // Solar Corona mode
                bgBase = vec3(0.035, 0.014, 0.010);
                nebulaA = vec3(1.0, 0.48, 0.12);
                nebulaB = vec3(0.95, 0.82, 0.35);
            } else if (uBackdropMode > 1.5 && uBackdropMode < 2.5) {
                // Lunar Basalt mode
                bgBase = vec3(0.016, 0.020, 0.026);
                nebulaA = vec3(0.32, 0.44, 0.56);
                nebulaB = vec3(0.16, 0.26, 0.34);
            } else if (uBackdropMode > 2.5) {
                // Abyssal Void mode
                bgBase = vec3(0.004, 0.005, 0.009);
                nebulaA = uPrimaryColor * 0.35;
                nebulaB = vec3(0.08, 0.10, 0.20);
            }

            float cloudIntensity = (uBackdropMode > 2.5) ? 0.18 : 0.42;
            vec3 col = bgBase;
            col += nebulaA * pow(max(0.0, f2), 1.9) * cloudIntensity * (0.75 + dustBand * 0.9);
            col += nebulaB * pow(max(0.0, f1 * f2), 1.5) * cloudIntensity * 0.65;

            // Central resonant celestial corona aura behind crystal
            float aura = exp(-r * (2.6 - uEnergy * 0.65)) * (0.28 + uEnergy * 0.55);
            float godRays = 0.5 + 0.5 * sin(atan(p.y, p.x) * 12.0 + uTime * 0.6);
            col += mix(uPrimaryColor, uSecondaryColor, 0.35) * aura * (0.75 + godRays * 0.35 * uEnergy);

            // 3 Parallax deep-space starfields
            col += starLayer(warpedP + parallax * 0.5, 9.0, 1.0, 1.8);
            col += starLayer(warpedP + parallax * 1.1, 16.0, 7.3, 2.7) * 0.72;
            col += starLayer(warpedP + parallax * 1.8, 28.0, 19.7, 3.6) * 0.45;

            // Occasional diagonal shooting meteor streak
            float meteorCycle = mod(uTime * 0.32, 4.5);
            if (meteorCycle < 0.75) {
                float t = meteorCycle / 0.75;
                vec2 mPos = vec2(-0.85 + t * 1.85, 0.58 - t * 1.15);
                vec2 dir = normalize(vec2(1.85, -1.15));
                vec2 rel = p - mPos;
                float proj = dot(rel, dir);
                float perp = length(rel - dir * proj);
                float trail = smoothstep(0.012, 0.0, perp) * smoothstep(-0.34, 0.0, proj) * smoothstep(0.03, 0.0, proj);
                col += vec3(0.82, 0.96, 1.0) * trail * (1.0 - t) * 1.3;
            }

            // Soft vignette + supernova flash boost
            col *= 1.0 - smoothstep(0.55, 1.35, r) * 0.55;
            col += mix(uPrimaryColor, vec3(1.0), 0.6) * uFlash * exp(-r * 1.8) * 0.85;

            gl_FragColor = vec4(col, 1.0);
        }
    """

    // ---------------------------------------------------------------------------------------------
    // 2. PHOTOREALISTIC 3D CRYSTAL SHADER: FRESNEL + GGX BRDF + IRIDESCENCE + DISPERSION + CHLADNI
    // ---------------------------------------------------------------------------------------------
    const val CRYSTAL_VERT = """
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec3 aBarycentric;

        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        uniform float uTime;
        uniform float uEnergy;
        uniform float uChladniM;
        uniform float uChladniN;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vLocalPos;
        varying vec3 vBary;
        varying float vWave;

        void main() {
            // Live 3D Chladni standing-wave micro-displacement synced with audio energy
            float wave = sin(aPosition.y * uChladniM * 3.2 + uTime * 7.5)
                       * cos(atan(aPosition.z, aPosition.x) * uChladniN - uTime * 4.2);
            vec3 displaced = aPosition + aNormal * wave * (0.008 + uEnergy * 0.048);

            vec4 worldPos = uModelMatrix * vec4(displaced, 1.0);
            vWorldPos = worldPos.xyz;
            vWorldNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
            vLocalPos = aPosition;
            vBary = aBarycentric;
            vWave = wave;

            gl_Position = uMvpMatrix * vec4(displaced, 1.0);
        }
    """

    const val CRYSTAL_FRAG = """
        precision highp float;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vLocalPos;
        varying vec3 vBary;
        varying float vWave;

        uniform vec3 uCameraPos;
        uniform vec3 uLightDir;
        uniform vec3 uPrimaryColor;
        uniform vec3 uSecondaryColor;
        uniform float uTime;
        uniform float uEnergy;
        uniform float uMohs;
        uniform float uOpacity;
        uniform float uTomography;
        uniform float uHeatGlow;

        // Thin-film interference spectral rainbow (bismuth / labradorite optics)
        vec3 thinFilmSpectrum(float phase) {
            vec3 a = vec3(0.5);
            vec3 b = vec3(0.5);
            vec3 c = vec3(1.0);
            vec3 d = vec3(0.00, 0.33, 0.67);
            return a + b * cos(6.28318 * (c * phase + d));
        }

        // GGX Microfacet Specular Approximation
        float specGGX(vec3 n, vec3 h, float roughness) {
            float a = roughness * roughness;
            float a2 = a * a;
            float ndh = max(dot(n, h), 0.0);
            float denom = ndh * ndh * (a2 - 1.0) + 1.0;
            return a2 / max(0.001, 3.14159 * denom * denom);
        }

        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCameraPos - vWorldPos);
            float ndv = abs(dot(N, V));

            // Schlick Fresnel reflection (strong grazing rim glow)
            float fresnel = pow(max(0.0, 1.0 - ndv), 2.8);
            float roughness = clamp(0.42 - (uMohs - 3.8) * 0.048, 0.08, 0.42);

            // 3-point celestial lighting rig (Key, Cool Rim, Warm Fill)
            vec3 L1 = normalize(uLightDir);
            vec3 L2 = normalize(vec3(-0.75, 0.45, -0.6));
            vec3 L3 = normalize(vec3(0.35, -0.85, 0.45));
            vec3 H1 = normalize(L1 + V);
            vec3 H2 = normalize(L2 + V);

            float diff1 = max(dot(N, L1), 0.0);
            float diff2 = max(dot(N, L2), 0.0) * 0.55;
            float spec1 = specGGX(N, H1, roughness);
            float spec2 = specGGX(N, H2, roughness * 1.4) * 0.6;

            // Chromatic prism dispersion along facet edges
            float anglePhase = dot(N, vec3(0.6, 0.7, 0.4)) + ndv * 1.85 + uTime * 0.14;
            vec3 iridescence = thinFilmSpectrum(anglePhase);
            vec3 refractedCore = mix(uPrimaryColor, uSecondaryColor, smoothstep(-0.9, 0.9, vLocalPos.y + vLocalPos.x * 0.4));

            // Internal stratified mineral veins
            float veinPattern = abs(sin(vLocalPos.y * 9.5 + sin(vLocalPos.x * 4.5) * 0.7));
            float veinMask = smoothstep(0.84, 0.99, veinPattern);

            // Beer-Lambert internal depth absorption
            float thickness = clamp(1.0 - ndv * 0.55, 0.25, 1.0);
            vec3 bodyColor = mix(refractedCore * 0.22, refractedCore * 0.85, thickness);
            bodyColor += iridescence * (fresnel * 0.75 + 0.14);

            // Subsurface internal scattering pulse synced with acoustic energy
            float sss = pow(max(0.0, dot(-L1, V)), 2.5) * 0.45;
            vec3 glowCore = mix(uPrimaryColor, vec3(1.0, 0.96, 0.9), 0.4) * (0.28 + uEnergy * 0.95 + sss);

            // Sharp specular + chamfered crystal edge highlights
            float minBary = min(vBary.x, min(vBary.y, vBary.z));
            float edgeWire = smoothstep(0.06, 0.0, minBary);
            vec3 edgeColor = mix(vec3(0.95, 1.0, 1.0), iridescence, 0.45);

            // Standing-wave Chladni nodal glowing bands on facet surface
            float chladniContour = smoothstep(0.16, 0.0, abs(vWave)) * uTomography * (0.30 + uEnergy * 0.95);

            // Thermal Forge blackbody incandescence when heating
            vec3 thermal = vec3(1.0, 0.45, 0.12) * uHeatGlow * 1.4;

            vec3 color = bodyColor * (0.35 + diff1 * 0.85 + diff2 * 0.45)
                       + glowCore * (0.30 + veinMask * 0.65)
                       + vec3(1.0, 0.98, 0.95) * (spec1 * 1.6 + spec2 * 0.7)
                       + edgeColor * edgeWire * (0.58 + uEnergy * 0.95 + fresnel * 0.4)
                       + mix(uPrimaryColor, uSecondaryColor, 0.5) * chladniContour
                       + thermal;

            float alpha = clamp(uOpacity * (0.58 + fresnel * 0.40 + edgeWire * 0.35 + uEnergy * 0.18), 0.0, 0.98);
            gl_FragColor = vec4(color, alpha);
        }
    """

    // ---------------------------------------------------------------------------------------------
    // 3. ADDITIVE HDR ROCKET PLASMA / SPARKS / CHLADNI DUST / SHOCKWAVE PARTICLE SHADER
    // ---------------------------------------------------------------------------------------------
    const val PARTICLE_VERT = """
        attribute vec3 aPosition;
        attribute vec4 aColor;
        attribute float aSize;

        uniform mat4 uMvpMatrix;
        uniform float uPixelRatio;

        varying vec4 vColor;

        void main() {
            vec4 clipPos = uMvpMatrix * vec4(aPosition, 1.0);
            float dist = max(0.6, clipPos.w);
            gl_PointSize = clamp((aSize * uPixelRatio * 42.0) / dist, 2.0, 96.0);
            vColor = aColor;
            gl_Position = clipPos;
        }
    """

    const val PARTICLE_FRAG = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            vec2 c = gl_PointCoord - 0.5;
            float d = length(c) * 2.0;
            if (d > 1.0) discard;
            float core = exp(-d * d * 4.2);
            float halo = (1.0 - d) * (1.0 - d) * 0.55;
            vec3 hot = mix(vColor.rgb, vec3(1.0), core * 0.72);
            gl_FragColor = vec4(hot * (core + halo) * vColor.a, vColor.a * (core + halo));
        }
    """

    // ---------------------------------------------------------------------------------------------
    // 4. ADDITIVE LINE SHADER (ORBITAL RINGS / LIGHTNING ARCS / LASER CLEAVE BLADE)
    // ---------------------------------------------------------------------------------------------
    const val LINE_VERT = """
        attribute vec3 aPosition;
        attribute vec4 aColor;
        uniform mat4 uMvpMatrix;
        varying vec4 vColor;
        void main() {
            vColor = aColor;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val LINE_FRAG = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            gl_FragColor = vColor;
        }
    """

    fun buildProgram(vertexSource: String, fragmentSource: String): Int {
        val vert = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        if (vert == 0) return 0
        val frag = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        if (frag == 0) {
            GLES20.glDeleteShader(vert)
            return 0
        }
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vert)
        GLES20.glAttachShader(program, frag)
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        GLES20.glDeleteShader(vert)
        GLES20.glDeleteShader(frag)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }
}
