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
            } else if(uBackdropMode>6.5) {
                col+=vec3(.48,.16,.51)*exp(-abs(p.y-.6*p.x+f1*.2)*7.)*(f2+.19);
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
        uniform float uTomography;
        uniform float uHeatGlow;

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
            float ndv = abs(dot(N,V));
            float rim = pow(1.0-min(ndv,1.0),3.0);
            float grit = grain(floor(vLocalPos*240.0));
            float key = max(dot(N,L),0.0);
            vec3 R = reflect(-V,N);
            float strip = 1.0-smoothstep(0.015,0.095,abs(R.x+0.52+0.25*R.y));
            float top = smoothstep(0.72,0.95,R.y);
            vec3 softbox = vec3(0.76,0.86,1.)*(strip+top*0.68)
                         + vec3(1.,0.78,0.56)*smoothstep(0.93,0.99,R.x);
            if (vGrowth < -2.5) {
                float band=0.5+0.5*sin(R.y*10.0+R.x*5.0+vLocalPos.y*1.5);
                vec3 metal=mix(vec3(.21,.072,.018),vec3(1.,.72,.25),band*.74+.24*key);
                gl_FragColor=vec4(metal+softbox*vec3(1.,.89,.51)+vec3(1.,.88,.6)*pow(band,18.)*.56,1.);
                return;
            }
            if (vGrowth < -1.5) {
                gl_FragColor=vec4(mix(uPrimaryColor,vec3(1.,0.78,0.4),0.38+grit*0.32)*(0.65+0.55*key+uEnergy),1.);
                return;
            }
            if (vGrowth < 0.0) {
                float stone = cloud(vLocalPos*23.0)*0.68+grit*0.32;
                vec3 basalt = vec3(0.14,0.13,0.17)*(0.25+key)*stone
                            + softbox*stone*stone*0.38 + uPrimaryColor*rim*0.09;
                gl_FragColor = vec4(basalt,1.);
                return;
            }

            vec3 ray = refract(-V,N,0.64);
            vec3 p = vLocalPos + vec3(dot(ray,uModelMatrix[0].xyz),
                dot(ray,uModelMatrix[1].xyz),dot(ray,uModelMatrix[2].xyz))*0.23;
            float mist = cloud(p*4.8)*0.55 + cloud(p*15.)*0.30 + cloud(p*52.)*0.15;
            float plane = dot(p,vec3(3.2,5.1,-2.3)+uPalm.xyz*2.)+sin(p.x*8.)*uPalm.w + mist*1.35;
            float fault = pow(max(0.,1.-abs(fract(plane)-0.5)*2.),18.);
            float sparkle = smoothstep(0.85,1.,grit)*smoothstep(0.53,0.85,mist);
            float core = smoothstep(0.26,0.79,mist+0.12*R.y);
            vec3 tint = mix(uPrimaryColor,uSecondaryColor,0.52*smoothstep(0.5,0.94,mist));
            vec3 gem = mix(tint*tint*tint*0.27,tint*1.14,core);
            gem *= (0.32+key*0.5+0.42*abs(R.x)+0.4*rim);
            gem += tint*(fault*0.42+sparkle+uEnergy*(0.30+core*0.42)+uHeatGlow);
            gem += vec3(1.,.68,.22)*smoothstep(.72,1.,fault)*uPalm.x;
            gem += softbox*(0.25+rim*0.65+0.24*mist);
            gem += vec3(1.,0.94,0.85)*pow(max(0.,dot(R,L)),24.+uMohs*7.);
            float edge = min(vBary.x,min(vBary.y,vBary.z));
            float glint = 1.-smoothstep(0.,0.016,edge);
            gem += mix(tint,vec3(1.),0.65)*glint*(0.15+key*0.45+rim);
            float contour = 1.-smoothstep(0.,0.075,abs(vWave));
            gem += uTomography*(contour*0.65+glint*0.46)*vec3(0.7,0.92,1.);
            gl_FragColor = vec4(gem,uOpacity-uTomography*0.31);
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
