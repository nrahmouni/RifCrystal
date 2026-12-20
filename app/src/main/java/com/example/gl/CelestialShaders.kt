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
        uniform float uBackdropMode; // 0=Astralis, 1=Ignis, 2=Lunaria, 3=Borealis, 4=Eden, 5=Aqualis, 6=Aurea, 7=Nativus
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
                float core = (1.-smoothstep(0.,0.09,dist));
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

            if(uBackdropMode>2.5 && uBackdropMode<3.5) {
                float curtain=exp(-abs(p.y-.20-.12*sin(6.*p.x+f1*3.+uTime*.15))*10.);
                col+=mix(vec3(.03,1.,.72),vec3(.39,.2,.96),f2)*curtain*(.26+f1*.7);
            } else if(uBackdropMode>3.5 && uBackdropMode<4.5) {
                col+=vec3(.05,.61,.42)*f1*(.36+f2);
                for(int i=0;i<6;i++) {
                    float id=float(i);
                    vec2 q=vec2(abs(p.x)-aspect*(.26+.032*id),p.y+.52);
                    q.x+=.12*q.y*sin(uTime*.4+id)+.26*q.y;
                    float h=.26+.10*id;
                    float leaf=fract(q.y*22.-abs(q.x)*14.);
                    float w=.094*max(0.,1.-q.y/h);
                    float shape=1.-smoothstep(.0,.012,abs(q.x)-w*sin(leaf*3.14159));
                    col=mix(col,vec3(.035,.2+.044*id,.12)+.08*leaf,shape*.78*step(q.y,h));
                }
            } else if(uBackdropMode>4.5 && uBackdropMode<5.5) {
                float water=sin(57.*p.y+f1*25.+uTime+sin(13.*p.x+uTime*.6));
                col+=vec3(.025,.52,.86)*(.24+f2*.6+pow(max(0.,water),12.)*.32);
            } else if(uBackdropMode>5.5 && uBackdropMode<6.5) {
                float sand=sin(r*105.+f2*6.-uTime*.3);
                col+=vec3(.76,.44,.13)*(.10+f1*.42+.058*sand);
            } else if(uBackdropMode>6.5 && uBackdropMode<7.5) {
                col+=vec3(.48,.16,.51)*exp(-abs(p.y-.6*p.x+f1*.2)*7.)*(f2+.19);
            } else if(uBackdropMode>7.5 && uBackdropMode<8.5) {
                // 8: Basalt & Water Mirror Chamber with concentric resonance ripples
                bgBase = vec3(0.012, 0.014, 0.022);
                col = bgBase + vec3(0.04, 0.05, 0.08) * f1;
                float pillars = smoothstep(0.65, 0.92, abs(sin(p.x * 11.0 + 0.4))) * smoothstep(-0.18, 0.38, p.y);
                col = mix(col, vec3(0.032, 0.030, 0.045) + uPrimaryColor * 0.04, pillars * 0.85);
                if (p.y < -0.14) {
                    float depth = (-0.14 - p.y);
                    float wDist = length(vec2(p.x * 0.85, depth * 2.4));
                    float ripple = sin(wDist * 42.0 - uTime * (1.8 + uEnergy * 3.0)) * exp(-wDist * 2.2);
                    float spec = smoothstep(0.35, 0.95, f2) * exp(-abs(p.x) * 3.2);
                    col += (uPrimaryColor * 0.22 + vec3(0.18, 0.26, 0.34) * spec) * (0.45 + 0.55 * ripple * (0.35 + uEnergy));
                    col += vec3(0.95, 0.80, 0.56) * pow(max(0.0, ripple), 5.0) * (0.12 + uEnergy * 0.25);
                }
            } else if(uBackdropMode>8.5 && uBackdropMode<9.5) {
                // 9: Selenite & Moss Greenhouse with crepuscular rays and golden spores
                col = vec3(0.020, 0.036, 0.032) + vec3(0.08, 0.24, 0.18) * f1 * 0.8;
                float beam1 = exp(-abs(p.x * 0.72 + p.y * 0.48 - 0.12 + f1 * 0.1) * 5.6);
                float beam2 = exp(-abs(p.x * 0.78 + p.y * 0.44 + 0.26 + f2 * 0.12) * 7.2);
                col += vec3(0.98, 0.84, 0.56) * (beam1 * 0.34 + beam2 * 0.20) * smoothstep(-0.52, 0.52, p.y);
                float moss = smoothstep(-0.22, -0.52, p.y + 0.05 * sin(p.x * 8.0));
                col = mix(col, vec3(0.04, 0.14, 0.09) + vec3(0.14, 0.36, 0.22) * f2, moss * 0.75);
            } else if(uBackdropMode>9.5 && uBackdropMode<10.5) {
                // 10: Golden Dawn Observatory with rotating brass celestial arcs
                float horiz = smoothstep(-0.45, 0.45, p.y);
                col = mix(vec3(0.24, 0.12, 0.08), vec3(0.03, 0.04, 0.11), horiz);
                col += vec3(0.96, 0.62, 0.26) * exp(-abs(p.y + 0.14) * 5.5) * 0.55;
                float arcA = abs(length(p - vec2(0.0, -0.06)) - 0.44);
                float arcB = abs(length(p - vec2(0.0, -0.06)) - 0.62);
                float dashA = smoothstep(0.008, 0.0, arcA) * (0.5 + 0.5 * sin(atan(p.y + 0.06, p.x) * 6.0 + uTime * 0.12));
                float dashB = smoothstep(0.006, 0.0, arcB) * (0.35 + 0.65 * sin(atan(p.y + 0.06, p.x) * 4.0 - uTime * 0.08));
                col += vec3(0.92, 0.72, 0.42) * (dashA * 0.42 + dashB * 0.26);
            } else if(uBackdropMode>10.5 && uBackdropMode<11.5) {
                // 11: Bioluminescent Opal Grotto
                col = vec3(0.015, 0.016, 0.034);
                float wave1 = sin(p.x * 7.5 + f1 * 4.8 + uTime * 0.22);
                float wave2 = cos(p.y * 6.5 + f2 * 4.2 - uTime * 0.18);
                vec3 opal = mix(vec3(0.14, 0.78, 0.86), vec3(0.76, 0.42, 0.96), 0.5 + 0.5 * wave1);
                opal = mix(opal, vec3(0.96, 0.76, 0.54), pow(max(0.0, wave2), 4.0) * 0.45);
                col += opal * (0.14 + 0.28 * f2 + 0.16 * uEnergy);
            } else if(uBackdropMode>11.5 && uBackdropMode<12.5) {
                // 12: Zen Garden under Crystal Rain
                col = vec3(0.018, 0.024, 0.036) + vec3(0.08, 0.13, 0.18) * f1 * 0.6;
                for (int rIdx = 0; rIdx < 3; rIdx++) {
                    float rf = float(rIdx);
                    vec2 uvRain = p * vec2(18.0 + rf * 9.0, 2.8 + rf * 1.4) + vec2(rf * 3.7, uTime * (3.2 + rf * 1.5));
                    float cell = hash21(floor(uvRain));
                    vec2 gv = fract(uvRain) - 0.5;
                    float drop = smoothstep(0.045, 0.0, abs(gv.x)) * smoothstep(0.46, 0.0, abs(gv.y)) * step(0.84, cell);
                    col += vec3(0.68, 0.84, 0.98) * drop * (0.28 - rf * 0.06);
                }
                float mistPool = smoothstep(-0.18, -0.50, p.y);
                col += vec3(0.28, 0.40, 0.54) * mistPool * (0.18 + 0.12 * sin(p.x * 16.0 + uTime));
            } else if(uBackdropMode>12.5) {
                // 13: Silent OLED Nebula for deep night & sleep
                col = vec3(0.004, 0.004, 0.007);
                float halo = exp(-abs(r - 0.48) * 14.0) * (0.14 + 0.08 * sin(uTime * 0.4));
                col += vec3(0.82, 0.58, 0.30) * halo + uPrimaryColor * f2 * 0.08 * exp(-r * 2.0);
            }
            if(uBackdropMode>1.5 && uBackdropMode<2.5) {
                float moon=length(p-vec2(aspect*.274,.26));
                col+=vec3(.76,.84,1.)*((1.-smoothstep(.09,.092,moon))*(.32+.54*f2)+.32*exp(-moon*7.));
            }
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
                float trail = (1.-smoothstep(0.,0.012,perp)) * smoothstep(-0.34, 0.0, proj) * (1.-smoothstep(0.,0.03,proj));
                col += vec3(0.82, 0.96, 1.0) * trail * (1.0 - t) * 1.3;
            }

            // Soft vignette + supernova flash boost
            vec2 frame = smoothstep(vec2(0.),vec2(0.135),min(vUv,1.-vUv));
            col = mix(vec3(0.02745,0.02353,0.03529),col*0.68,frame.x*frame.y);
            col += mix(uPrimaryColor, vec3(1.0), 0.6) * uFlash * exp(-r * 1.8) * 0.85;

            gl_FragColor = vec4(col, 1.0);
        }
    """

    // ---------------------------------------------------------------------------------------------
    // 2. PHOTOREALISTIC 3D CRYSTAL SHADER: FRESNEL + STUDIO LIGHTS + INCLUSIONS + CHLADNI
    // ---------------------------------------------------------------------------------------------
    const val CRYSTAL_VERT = """
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec3 aBarycentric;
        attribute float aGrowth;
        uniform float uBirth;

        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        uniform float uTime;
        uniform float uEnergy;
        uniform float uChladniM;
        uniform float uChladniN;
        uniform float uElevation;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec3 vLocalPos;
        varying vec3 vBary;
        varying float vWave;
        varying float vGrowth;

        void main() {
            // Live 3D Chladni standing-wave micro-displacement synced with audio energy
            float wave = sin(aPosition.y * uChladniM * 3.2 + uTime * 7.5)
                       * cos(atan(aPosition.z, aPosition.x) * uChladniN - uTime * 4.2);
            vGrowth = aGrowth;
            vec3 displaced = aPosition;
            if (aGrowth >= 0.0) {
                float start = aGrowth * 0.46;
                float rise = smoothstep(start,start+0.84,uBirth);
                displaced.y = mix(-0.82,aPosition.y,rise);
                displaced *= 1.0 + wave * 0.009 * uEnergy;
            }
            displaced.y += uElevation;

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
        varying float vGrowth;

        uniform vec3 uCameraPos;
        uniform vec3 uLightDir;
        uniform vec3 uPrimaryColor;
        uniform vec3 uSecondaryColor;
        uniform float uTime;
        uniform float uEnergy;
        uniform float uMohs;
        uniform float uOpacity;
        uniform vec4 uPalm;
        uniform sampler2D uInlay;
        uniform float uHasInlay;
        uniform float uTomography;
        uniform float uHeatGlow;
        uniform float uKintsugi;
        uniform float uClarity;
        uniform float uDispersion;

        uniform mat4 uModelMatrix;
        // Layered inclusions in object space, sampled along a bent view ray.
        float grain(vec3 p) {
            p = fract(p * vec3(0.1031,0.1137,0.1379));
            p += dot(p,p.yzx+19.19);
            return fract((p.x+p.y)*p.z);
        }

        float cloud(vec3 p) {
            vec3 q = floor(p);
            vec3 u = fract(p);
            u = u*u*(3.0-2.0*u);
            vec3 x = vec3(1.,0.,0.);
            vec3 y = x.zxy;
            vec3 z = x.yzx;
            return mix(
                mix(mix(grain(q),grain(q+x),u.x),mix(grain(q+y),grain(q+x+y),u.x),u.y),
                mix(mix(grain(q+z),grain(q+z+x),u.x),mix(grain(q+z+y),grain(q+x+y+z),u.x),u.y),u.z);
        }

        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCameraPos - vWorldPos);
            vec3 L = normalize(uLightDir);
            float ndv = clamp(abs(dot(N, V)), 0.0, 1.0);
            // Schlick Fresnel tuned to dielectric mineral luster
            float f0 = mix(0.04, 0.17, clamp((uMohs - 3.8) / 6.0, 0.0, 1.0));
            float fresnel = f0 + (1.0 - f0) * pow(1.0 - ndv, 4.0);
            float rim = pow(1.0 - ndv, 2.8);
            float grit = grain(floor(vLocalPos * 240.0));
            float key = max(dot(N, L), 0.0);
            vec3 fillDir = normalize(vec3(-L.x * 0.8, 0.35, -0.45));
            float fill = max(dot(N, fillDir), 0.0);
            vec3 R = reflect(-V, N);
            float strip = 1.0 - smoothstep(0.014, 0.088, abs(R.x + 0.50 + 0.24 * R.y));
            float stripRight = 1.0 - smoothstep(0.020, 0.11, abs(R.x - 0.62 - 0.18 * R.y));
            float top = smoothstep(0.70, 0.94, R.y);
            vec3 softbox = vec3(0.78, 0.88, 1.0) * (strip + top * 0.72)
                         + vec3(1.0, 0.80, 0.58) * (stripRight * 0.55 + smoothstep(0.92, 0.99, R.x));

            // Bismuth oxide film on the terraces. Hue shifts with viewing angle.
            if (vGrowth < -3.5) {
                float oxide = cloud(vLocalPos * 3.8) + .09 * cloud(vLocalPos * 39.0);
                float phase = 7.8 * oxide + 5.5 * ndv + vLocalPos.y * 3.0;
                vec3 film = 0.46 + 0.31 * cos(phase + vec3(0.,2.1,4.2));
                float line = 1.0 - smoothstep(.0,.068,min(vBary.x,min(vBary.y,vBary.z)));
                vec3 metal = film * (.18 + .37*key + .19*abs(R.y) + .28*oxide + .36*uEnergy);
                metal += softbox * (.38 + .47*film) + (.12 + .45*key)*line*vec3(1.,.84,.56);
                gl_FragColor = vec4(metal, uOpacity);
                return;
            }
            if (vGrowth < -2.5) {
                float band = 0.5 + 0.5 * sin(R.y * 12.0 + R.x * 6.0 + vLocalPos.y * 1.8);
                float brushed = cloud(vLocalPos * vec3(48.0, 8.0, 48.0));
                vec3 metal = mix(vec3(0.20, 0.068, 0.018), vec3(1.0, 0.74, 0.28), band * 0.72 + 0.24 * key + brushed * 0.14);
                gl_FragColor = vec4(metal + softbox * vec3(1.0, 0.90, 0.54) * (0.75 + fresnel * 0.6) + vec3(1.0, 0.90, 0.65) * pow(max(0.0, band), 16.0) * 0.62, 1.0);
                return;
            }
            if (vGrowth < -1.5) {
                // Conchoidal freshly cleaved inner face with crystalline sheen & edge heat
                float shear = cloud(vLocalPos * 16.0) * 0.65 + cloud(vLocalPos * 42.0) * 0.35;
                float ridge = pow(max(0.0, 1.0 - abs(fract(shear * 4.2) - 0.5) * 2.0), 10.0);
                float spark = smoothstep(0.84, 1.0, grit) * shear;
                vec3 cutBase = mix(uPrimaryColor, vec3(1.0, 0.82, 0.48), 0.36 + ridge * 0.34 + grit * 0.16);
                vec3 cutCol = cutBase * (0.58 + 0.58 * key + 0.24 * fill + uEnergy * 0.55 + uHeatGlow * 0.45);
                cutCol += softbox * (0.22 + fresnel * 0.55) + vec3(1.0, 0.95, 0.88) * spark * 0.9;
                gl_FragColor = vec4(cutCol, 1.0);
                return;
            }
            if (vGrowth < 0.0) {
                float stoneMacro = cloud(vLocalPos * 14.0);
                float stoneFine = cloud(vLocalPos * 38.0);
                float stone = stoneMacro * 0.55 + stoneFine * 0.28 + grit * 0.17;
                float ao = smoothstep(-1.18, -0.60, vLocalPos.y);
                vec3 basalt = vec3(0.12, 0.11, 0.16) * (0.20 + key * 0.92 + fill * 0.22) * stone * (0.55 + 0.45 * ao)
                            + softbox * stone * stone * (0.34 + fresnel * 0.32)
                            + mix(uPrimaryColor, vec3(0.95, 0.75, 0.55), 0.28) * rim * 0.14;
                float pores = cloud(vLocalPos*90.);
                basalt = basalt*(.48+pores)+vec3(.33,.31,.29)*key*(.06+.35*pores+.38*smoothstep(.72,.88,pores));
                basalt += vec3(.41,.34,.28)*smoothstep(.94,1.,grit)*pores;
                gl_FragColor = vec4(basalt, 1.0);
                return;
            }

            // Chromatic prismatic dispersion (RGB rays bent with slightly offset IOR, scaled by emotional mirror)
            float disp = (0.028 + clamp((uMohs - 4.0) / 6.0, 0.0, 1.0) * 0.032) * clamp(uDispersion, 0.35, 1.85);
            vec3 rayR = refract(-V, N, 0.64 - disp);
            vec3 rayG = refract(-V, N, 0.64);
            vec3 rayB = refract(-V, N, 0.64 + disp);
            vec3 basisX = uModelMatrix[0].xyz;
            vec3 basisY = uModelMatrix[1].xyz;
            vec3 basisZ = uModelMatrix[2].xyz;
            vec3 offsetR = vec3(dot(rayR, basisX), dot(rayR, basisY), dot(rayR, basisZ)) * 0.24;
            vec3 offsetG = vec3(dot(rayG, basisX), dot(rayG, basisY), dot(rayG, basisZ)) * 0.24;
            vec3 offsetB = vec3(dot(rayB, basisX), dot(rayB, basisY), dot(rayB, basisZ)) * 0.24;

            vec3 p = vLocalPos + offsetG;
            float mistR = cloud((vLocalPos + offsetR) * 5.2);
            float mistG = cloud(p * 4.8) * 0.55 + cloud(p * 15.0) * 0.30 + cloud(p * 52.0) * 0.15;
            float mistB = cloud((vLocalPos + offsetB) * 5.6);
            float mist = mistG;
            vec3 fire = vec3(mistR, mistG, mistB);

            float plane = dot(p, vec3(3.2, 5.1, -2.3) + uPalm.xyz * 2.0) + sin(p.x * 8.0) * uPalm.w + mist * 1.35;
            float fault = pow(max(0.0, 1.0 - abs(fract(plane) - 0.5) * 2.0), 18.0);
            float kintsugiVein = pow(max(0.0, 1.0 - abs(fract(plane * 1.35 + mist * 0.72) - 0.5) * 2.0), 28.0);
            float sparkle = smoothstep(0.84, 1.0, grit) * smoothstep(0.50, 0.86, mist);
            float core = smoothstep(0.24, 0.80, mist + 0.14 * R.y);
            // Internal backlight scatter gives translucent jewel volume
            float backLight = pow(clamp(dot(V, -L), 0.0, 1.0), 3.0) * (0.35 + 0.65 * (1.0 - core));
            float clarityBoost = mix(0.84, 1.16, clamp(uClarity, 0.0, 1.0));

            vec3 tint = mix(uPrimaryColor, uSecondaryColor, 0.52 * smoothstep(0.46, 0.94, mist));
            vec3 gem = mix(tint * tint * 0.26, tint * 1.16 * clarityBoost, core);
            gem *= (0.30 + key * 0.52 + fill * 0.26 + 0.38 * abs(R.x) + 0.42 * rim);
            // Prismatic dispersion shimmer stronger along grazing facets
            gem += (fire - vec3(mist)) * (0.58 + fresnel * 1.15) * mix(vec3(1.0), tint, 0.25) * clarityBoost;
            gem += tint * (fault * 0.14 + sparkle * .63 + backLight * 0.46 + uEnergy * (0.30 + core * 0.44) + uHeatGlow * 0.55);
            gem += vec3(1.0, 0.72, 0.28) * smoothstep(0.70, 1.0, fault) * uPalm.x;
            // Golden Kintsugi mirror veins earned quietly through heavy -> calm transitions
            float veinPulse = 0.72 + 0.28 * sin(uTime * 1.3 + p.y * 5.0);
            gem += vec3(1.0, 0.78, 0.36) * kintsugiVein * clamp(uKintsugi, 0.0, 1.0) * (1.15 + uEnergy * 0.65) * veinPulse;
            gem += softbox * (0.24 + fresnel * 0.92 + 0.22 * mist);
            gem += vec3(1.0, 0.95, 0.86) * pow(max(0.0, dot(R, L)), 26.0 + uMohs * 7.5);
            // Secondary warm glint on opposite facet edges
            gem += mix(uSecondaryColor, vec3(1.0, 0.85, 0.62), 0.45) * pow(max(0.0, dot(R, fillDir)), 18.0) * 0.38;

            // Internal breaks on three oblique planes, viewed through the refracted ray.
            vec3 q = vLocalPos + offsetG*.54;
            float veil = cloud(q*vec3(7.,13.,8.));
            float chips = cloud(q*43.)*.7 + cloud(q*104.)*.3;
            vec3 planes = vec3(dot(q,vec3(2.1,3.8,-1.7)),dot(q,vec3(-3.4,1.9,2.4)),
                               dot(q,vec3(.8,5.1,2.))) + (veil-.5)*.24 + (chips-.5)*.092;
            vec3 gap = abs(fract(planes)-.5);
            float cracks = (1.-smoothstep(.0,.018,min(gap.x,min(gap.y,gap.z))))*smoothstep(.46,.79,chips);
            float shard = grain(floor(planes+.5));
            float ice = smoothstep(.49,.85,veil*.62+chips*.38);
            float zone = smoothstep(.34,1.02,p.y+.5*(mist-.45));
            float base = 1.-smoothstep(-.73,-.13,p.y+.24*(mist-.5));
            vec3 smoke = mix(vec3(.64,.58,.54),uSecondaryColor,.31);
            float clarity = max(zone,base);
            gem *= (.46+.57*shard+.24*ice);
            gem = mix(gem,smoke*(.05+.43*core+.28*key+.47*ice)+gem*.28,clarity*.93);
            float glimmer = smoothstep(.97,.999,grit)*(.21+.88*ice);
            gem += vec3(1.,.90,.81)*(cracks*.61+ice*(.08+.39*base)+glimmer);
            // Narrow white reflection cards and striations on the outer polish.
            float card = 1.-smoothstep(.019,.038,abs(R.x+.28*R.y-.25));
            float silk = cloud(vLocalPos*vec3(7.,230.,7.));
            gem += vec3(.87,.93,1.)*(card*.76+softbox.b*.22)*(.72+.42*silk);
            gem += vec3(.95,.88,.79)*smoothstep(.75,.95,silk)*(.09+.26*rim);
            gem = gem*1.14/(1.+.33*gem);
            float edge = min(vBary.x, min(vBary.y, vBary.z));
            float glint = 1.0 - smoothstep(0.0, 0.009, edge);
            gem += mix(tint, vec3(1.0), 0.72) * glint * (0.09 + key * 0.32 + fresnel * 0.58);
            if (uHasInlay > .5) {
                vec2 palmUV = vec2(.5 + vLocalPos.x / 1.84, (.84 - vLocalPos.y) / 1.35);
                float ink = texture2D(uInlay,palmUV).a;
                gem = mix(gem,vec3(1.,.69,.23)*(.96+.32*key+.4*uEnergy),ink*.94);
            }
            float contour = 1.0 - smoothstep(0.0, 0.075, abs(vWave));
            gem += uTomography * (contour * 0.68 + glint * 0.48) * vec3(0.72, 0.94, 1.0);
            gl_FragColor = vec4(gem, clamp(uOpacity - uTomography * 0.30, 0.35, 1.0));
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
