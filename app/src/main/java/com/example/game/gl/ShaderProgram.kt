package com.example.game.gl

import android.opengl.GLES20
import android.util.Log

class ShaderProgram(vertexSrc: String, fragmentSrc: String) {
  val programId: Int

  init {
    while (GLES20.glGetError() != GLES20.GL_NO_ERROR) {}
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
    var linkedId = 0
    if (vs != 0 && fs != 0) {
      val candidate = GLES20.glCreateProgram()
      if (candidate != 0) {
        GLES20.glAttachShader(candidate, vs)
        GLES20.glAttachShader(candidate, fs)
        // Explicit universal ES 2.0/3.0 attribute locations matching Mesh.kt layout
        GLES20.glBindAttribLocation(candidate, 0, "aPos")
        GLES20.glBindAttribLocation(candidate, 1, "aNormal")
        GLES20.glBindAttribLocation(candidate, 2, "aUv")
        GLES20.glLinkProgram(candidate)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(candidate, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
          val log = GLES20.glGetProgramInfoLog(candidate)
          Log.e("ViceShader", "Link error: $log")
          GLES20.glDeleteProgram(candidate)
        } else {
          linkedId = candidate
        }
      }
    }
    programId = linkedId
    if (vs != 0) GLES20.glDeleteShader(vs)
    if (fs != 0) GLES20.glDeleteShader(fs)
  }

  private val uniformLocCache = HashMap<String, Int>(40)

  fun use() {
    if (programId != 0) GLES20.glUseProgram(programId)
  }

  fun loc(name: String): Int {
    if (programId == 0) return -1
    val cached = uniformLocCache[name]
    if (cached != null) return cached
    val resolved = GLES20.glGetUniformLocation(programId, name)
    uniformLocCache[name] = resolved
    return resolved
  }

  fun release() {
    uniformLocCache.clear()
    if (programId != 0) GLES20.glDeleteProgram(programId)
  }

  private fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    if (shader == 0) return 0
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
      Log.e("ViceShader", "Compile error ($type): ${GLES20.glGetShaderInfoLog(shader)}")
      GLES20.glDeleteShader(shader)
      return 0
    }
    return shader
  }
}

object ViceShaders {
  const val SHADOW_VERTEX =
    """attribute vec3 aPos;
uniform mat4 uLightMvp;
uniform float uTime;
uniform float uWind;
void main() {
  vec3 pos = aPos;
  if (uWind > 0.0) {
    float sway = sin(uTime * 2.1 + pos.z * 1.4) * 0.08 * uWind * clamp(pos.z * 0.4, 0.0, 1.0);
    pos.x += sway;
    pos.y += sway * 0.35;
  }
  gl_Position = uLightMvp * vec4(pos, 1.0);
}
"""

  const val SHADOW_FRAGMENT =
    """precision mediump float;
void main() {
  gl_FragColor = vec4(1.0);
}
"""

  const val SKY_VERTEX =
    """attribute vec3 aPos;
uniform mat4 uMvp;
varying vec3 vDir;
void main() {
  vDir = normalize(aPos);
  vec4 p = uMvp * vec4(aPos, 1.0);
  gl_Position = p.xyww;
}
"""

  const val SKY_FRAGMENT =
    """#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec3 vDir;
uniform vec3 uSunDir;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform vec3 uSunColor;
uniform float uTime;
uniform float uNightFactor;

vec3 toLinear(vec3 c) {
  return pow(max(c, vec3(0.0001)), vec3(2.2));
}

vec3 toSrgb(vec3 c) {
  return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
}

vec3 acesFilmicToneMap(vec3 x) {
  float a = 2.51;
  float b = 0.03;
  float c = 2.43;
  float d = 0.59;
  float e = 0.14;
  return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float hash21(vec2 p) {
  p = fract(p * vec2(123.34, 456.21));
  p += dot(p, p + 45.32);
  return fract(p.x * p.y);
}

float noise2(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  float a = hash21(i);
  float b = hash21(i + vec2(1.0, 0.0));
  float c = hash21(i + vec2(0.0, 1.0));
  float d = hash21(i + vec2(1.0, 1.0));
  return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbmClouds(vec2 p) {
  float sum = 0.0;
  float amp = 0.55;
  for (int i = 0; i < 3; i++) {
    sum += noise2(p) * amp;
    p = p * 2.13 + vec2(7.3, 4.1);
    amp *= 0.48;
  }
  return sum;
}

void main() {
  vec3 dir = normalize(vDir);
  vec3 sunDirN = normalize(uSunDir);
  vec3 skyZLin = toLinear(uSkyZenith);
  vec3 skyHLin = toLinear(uSkyHorizon);
  vec3 sunLin = toLinear(uSunColor);

  float h = clamp(dir.y, 0.0001, 1.0);
  // Crisp coastal daytime sky curve + airy bright blue-white horizon haze band
  vec3 sky = mix(skyHLin, skyZLin, pow(h, 0.54));
  float horizonBand = exp(-abs(dir.y) * 8.2);
  sky += skyHLin * horizonBand * 0.28;

  // Mie forward solar halo + HDR solar disc
  float sunDot = max(dot(dir, sunDirN), 0.0001);
  float mieHalo = pow(sunDot, 6.0) * 0.44 + pow(sunDot, 38.0) * 1.05;
  sky += sunLin * mieHalo * (1.0 - uNightFactor * 0.55);
  float sunDisc = smoothstep(0.9972, 0.9991, sunDot);
  sky = mix(sky, sunLin * 4.2 + vec3(1.1), sunDisc * (1.0 - uNightFactor * 0.72));

  // Below horizon ocean/mist bounce matching horizon seamlessly
  if (dir.y < 0.0) {
    vec3 lowerBounce = mix(skyHLin * 0.72, vec3(0.06, 0.14, 0.22), clamp(-dir.y * 2.4, 0.0, 1.0));
    sky = mix(sky, lowerBounce, clamp(-dir.y * 3.8, 0.0, 1.0));
  }

  // Airy high-altitude white cloud wisps & sunlit cumulus matching daytime coastal sky
  if (dir.y > 0.015) {
    vec2 cloudUv = dir.xz / (dir.y + 0.20) * 1.28 + vec2(uTime * 0.0085, uTime * 0.0038);
    float density = fbmClouds(cloudUv);
    float wisp = fbmClouds(cloudUv * 2.1 + vec2(3.7, -1.9));
    float combined = density * 0.72 + wisp * 0.28;
    float cloudMask = smoothstep(0.51, 0.80, combined) * smoothstep(0.015, 0.18, dir.y);
    float sunSilver = pow(sunDot, 3.0) * 0.70 + 0.30;
    vec3 cloudShadow = mix(skyHLin * 0.95, vec3(0.78, 0.86, 0.94), 0.58);
    vec3 cloudLit = sunLin * (1.42 * sunSilver) + skyHLin * 0.48 + vec3(0.32);
    vec3 nightCloud = mix(skyZLin * 0.95, skyHLin * 0.75, 0.45);
    vec3 dayCloud = mix(cloudShadow, cloudLit, smoothstep(0.46, 0.78, combined) * 0.76 + sunSilver * 0.24);
    vec3 cloudCol = mix(dayCloud, nightCloud, clamp(uNightFactor * 1.1, 0.0, 1.0));
    sky = mix(sky, cloudCol, cloudMask * mix(0.76, 0.52, uNightFactor));
  }

  // Twinkling stars & faint night sky glow
  if (uNightFactor > 0.12 && dir.y > 0.06) {
    vec2 starGrid = floor(dir.xz / (dir.y + 0.24) * 105.0);
    float s = hash21(starGrid);
    if (s > 0.991) {
      float twinkle = 0.60 + 0.40 * sin(uTime * 3.1 + s * 62.0);
      sky += vec3(0.85, 0.92, 1.0) * (1.45 * uNightFactor * twinkle * smoothstep(0.06, 0.35, dir.y));
    }
  }

  vec3 mapped = acesFilmicToneMap(sky * 0.86);
  gl_FragColor = vec4(toSrgb(mapped), 1.0);
}
"""

  const val WORLD_VERTEX =
    """attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform mat4 uLightViewProj;
uniform float uTime;
uniform float uWind;

varying vec3 vWorldPos;
varying vec3 vWorldNormal;
varying vec2 vUv;
varying vec4 vShadowCoord;

void main() {
  vec3 pos = aPos;
  if (uWind > 0.0) {
    // Sway arched palm fronds and canopy tips
    float tipWeight = (pos.y > 0.02 || pos.z > 0.45) ? clamp(max(pos.y * 1.65, pos.z * 0.34), 0.0, 1.0) : 0.0;
    float sway = sin(uTime * 2.3 + pos.z * 1.5 + pos.x * 1.3) * 0.075 * uWind * tipWeight;
    pos.x += sway;
    pos.y += sway * 0.22;
  } else if (uWind < 0.0) {
    // Root-pinned sway for 3D GLB grass cards (strictly 0 at ground contact pos.y <= 0.03)
    float tipWeight = clamp((pos.y - 0.03) * 1.65, 0.0, 1.0);
    float sway = sin(uTime * 2.1 + pos.x * 1.4 + pos.z * 1.2) * 0.055 * (-uWind) * tipWeight;
    pos.x += sway;
    pos.z += sway * 0.45;
  }
  vec4 wp = uModel * vec4(pos, 1.0);
  vWorldPos = wp.xyz;
  vec3 worldN = uModel[0].xyz * aNormal.x + uModel[1].xyz * aNormal.y + uModel[2].xyz * aNormal.z;
  vWorldNormal = normalize(worldN);
  vUv = aUv;
  vShadowCoord = uLightViewProj * wp;
  gl_Position = uViewProj * wp;
}
"""

  const val WORLD_FRAGMENT =
    """#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

varying vec3 vWorldPos;
varying vec3 vWorldNormal;
varying vec2 vUv;
varying vec4 vShadowCoord;

uniform vec3 uBaseColor;
uniform int uMaterialType;
uniform float uEmissive;
uniform float uMetallic;
uniform float uRoughness;
uniform float uAlpha;
uniform float uTime;

uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform float uNightFactor;

uniform vec3 uHeadlightPos;
uniform vec3 uHeadlightDir;
uniform float uHeadlightOn;

uniform float uHouseLightCount;
uniform vec3 uHouseLightPos[8];

uniform sampler2D uShadowMap;
uniform float uHasShadowMap;
uniform float uShadowTexelSize;
uniform sampler2D uBaseTex;
uniform float uUseBaseTex;
uniform float uMapId;
uniform float uHdTexture;
uniform float uGraphicsQuality;
uniform float uToneMappingExposure;
uniform vec3 uPlayerPos;
uniform float uCloseFogActive;

const float PI = 3.14159265;

vec3 toLinear(vec3 c) {
  return pow(max(c, vec3(0.0001)), vec3(2.2));
}

vec3 toSrgb(vec3 c) {
  return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
}

vec3 acesFilmicToneMap(vec3 x) {
  float a = 2.51;
  float b = 0.03;
  float c = 2.43;
  float d = 0.59;
  float e = 0.14;
  return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float hash21(vec2 p) {
  p = fract(p * vec2(127.1, 311.7));
  p += dot(p, p + 34.23);
  return fract(p.x * p.y);
}

float noise2(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(
    mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
    mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x),
    f.y
  );
}

// 9-tap rotated Poisson PCF soft shadow filtering (PCFSoftShadowMap equivalent)
float sampleShadowTap(vec2 uv, float compareZ) {
  float depth = texture2D(uShadowMap, clamp(uv, vec2(0.001), vec2(0.999))).r;
  return (compareZ <= depth) ? 1.0 : 0.0;
}

float computeSoftShadow(vec4 shadowCoord, vec3 n, vec3 l) {
  if (uHasShadowMap < 0.5) return 1.0;
  vec3 proj = shadowCoord.xyz / shadowCoord.w;
  proj = proj * 0.5 + 0.5;
  if (proj.z > 0.998 || proj.x < 0.002 || proj.x > 0.998 || proj.y < 0.002 || proj.y > 0.998) {
    return 1.0;
  }

  float ndotl = max(dot(n, l), 0.0);
  float bias = max(0.0019 * (1.0 - ndotl), 0.00042);
  float compareZ = proj.z - bias;
  float texel = (uShadowTexelSize > 0.00005) ? uShadowTexelSize : (1.0 / 2048.0);
  float radius = texel * 1.85;

  // Per-fragment noise rotation removes PCF grid pattern
  float angle = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) * 6.283185;
  float s = sin(angle);
  float c = cos(angle);
  mat2 rot = mat2(c, -s, s, c);

  float sum = 0.0;
  float pcf = 1.0;
  if (uGraphicsQuality >= 2.5) {
    // Ultra: full 9-tap rotated Poisson PCF soft shadow
    sum += sampleShadowTap(proj.xy + rot * vec2(-0.326, -0.405) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2(-0.840, -0.074) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2(-0.696,  0.457) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2(-0.203,  0.621) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2( 0.962, -0.195) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2( 0.473, -0.480) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2( 0.519,  0.767) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2( 0.185, -0.893) * radius, compareZ);
    sum += sampleShadowTap(proj.xy, compareZ);
    pcf = sum / 9.0;
  } else {
    // Free Fire Mobile Performance: fast 4-tap rotated PCF soft shadow (PCFSoftShadowMap)
    sum += sampleShadowTap(proj.xy + rot * vec2(-0.55, -0.55) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2( 0.55, -0.55) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2(-0.55,  0.55) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + rot * vec2( 0.55,  0.55) * radius, compareZ);
    pcf = sum * 0.25;
  }
  float edgeFadeX = smoothstep(0.0, 0.06, proj.x) * (1.0 - smoothstep(0.94, 1.0, proj.x));
  float edgeFadeY = smoothstep(0.0, 0.06, proj.y) * (1.0 - smoothstep(0.94, 1.0, proj.y));
  return mix(1.0, mix(0.40, 1.0, pcf), edgeFadeX * edgeFadeY);
}

// Cook-Torrance GGX PBR functions (MeshStandardMaterial)
float distributionGGX(float NdotH, float roughness) {
  float a = roughness * roughness;
  float a2 = a * a;
  float NdotH2 = NdotH * NdotH;
  float denom = NdotH2 * (a2 - 1.0) + 1.0;
  return a2 / max(PI * denom * denom, 0.0001);
}

float geometrySchlickGGX(float NdotV, float roughness) {
  float r = roughness + 1.0;
  float k = (r * r) * 0.125;
  return NdotV / max(NdotV * (1.0 - k) + k, 0.0001);
}

float geometrySmith(float NdotV, float NdotL, float roughness) {
  return geometrySchlickGGX(NdotV, roughness) * geometrySchlickGGX(NdotL, roughness);
}

vec3 fresnelSchlick(float cosTheta, vec3 F0) {
  return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

vec3 fresnelSchlickRoughness(float cosTheta, vec3 F0, float roughness) {
  return F0 + (max(vec3(1.0 - roughness), F0) - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

vec3 sampleEnvRadiance(vec3 R, float roughness, vec3 sunDirN, vec3 sunLin, vec3 skyZLin, vec3 skyHLin, float nightF) {
  float h = clamp(R.y, -1.0, 1.0);
  vec3 skyCol = mix(skyHLin, skyZLin, pow(clamp(h, 0.0, 1.0), 0.55));
  vec3 groundCol = mix(skyHLin * 0.36, vec3(0.07, 0.065, 0.055), clamp(-h * 2.0, 0.0, 1.0));
  vec3 env = (h >= 0.0) ? skyCol : mix(skyHLin * 0.72, groundCol, clamp(-h * 3.0, 0.0, 1.0));

  // Roughness-broadened sun reflection lobe from skybox
  float sunCos = max(dot(normalize(R), sunDirN), 0.0);
  float lobeExp = mix(110.0, 4.0, clamp(roughness * roughness, 0.0, 1.0));
  float lobeEnergy = mix(1.45, 0.14, roughness);
  env += sunLin * pow(sunCos, lobeExp) * lobeEnergy * (1.0 - nightF * 0.55);
  return env;
}

void computeSurfacePbr(
  vec3 base,
  int matType,
  vec3 wp,
  vec3 wn,
  float baseRough,
  float baseMetal,
  out vec3 outAlbedo,
  out float outRough,
  out float outMetal,
  out vec3 outNormal
) {
  vec2 worldXZ = wp.xz;
  outAlbedo = base;
  outRough = clamp(baseRough, 0.04, 1.0);
  outMetal = clamp(baseMetal, 0.0, 1.0);
  outNormal = wn;

  if (matType == 0) {
    float n1 = noise2(worldXZ * 0.45);
    float n2 = noise2(worldXZ * 2.2);
    outAlbedo = base * (0.82 + n1 * 0.26 + n2 * 0.12);
    outRough = clamp(mix(baseRough, 0.88 - n2 * 0.12, 0.65), 0.55, 0.96);
    outMetal = 0.0;
    outNormal = normalize(wn + vec3((n2 - 0.5) * 0.12, 0.0, (n1 - 0.5) * 0.12));
  } else if (matType == 1) {
    float grain = hash21(floor(worldXZ * 18.0));
    float patchN = noise2(worldXZ * 0.35);
    outAlbedo = base * (0.86 + grain * 0.16 + patchN * 0.08);
    outRough = clamp(mix(0.56, 0.80, patchN * 0.65 + grain * 0.35), 0.42, 0.90);
    outMetal = max(baseMetal, 0.04);
    outNormal = normalize(wn + vec3((grain - 0.5) * 0.08, 0.0, (patchN - 0.5) * 0.06));
  } else if (matType == 2) {
    float ripple = sin(worldXZ.y * 4.5 + noise2(worldXZ * 0.8) * 3.0) * 0.04;
    float grain = hash21(floor(worldXZ * 14.0)) * 0.06;
    outAlbedo = base + vec3(ripple + grain);
    outRough = clamp(0.84 + grain * 0.12, 0.70, 0.96);
    outMetal = 0.0;
  } else if (matType == 3) {
    // Building Stucco & Masonry Walls (MeshStandardMaterial roughness & subtle normal relief)
    vec2 wallUv = abs(wn.y) > 0.6 ? wp.xz : (abs(wn.x) > 0.6 ? wp.zy : wp.xy);
    float micro = noise2(wallUv * 5.5);
    float course = smoothstep(0.90, 0.98, abs(fract(wallUv.y * 0.72) - 0.5) * 2.0);
    outAlbedo = base * (0.93 + micro * 0.10) * (1.0 - course * 0.08);
    outRough = clamp(mix(baseRough, 0.84 + micro * 0.10, 0.55), 0.45, 0.96);
    outMetal = clamp(baseMetal, 0.0, 0.25);
    outNormal = normalize(wn + vec3((micro - 0.5) * 0.07, course * 0.04, (micro - 0.5) * 0.07));
  } else if (matType == 4) {
    // Timber / Gabled Wood Planks
    vec2 pUv = abs(wn.y) > 0.6 ? wp.xz : wp.xy;
    float plank = sin(pUv.x * 11.0 + noise2(pUv * 1.8) * 1.4);
    float seam = smoothstep(0.92, 1.0, abs(fract(pUv.x * 2.5) - 0.5) * 2.0);
    outAlbedo = base * (0.88 + plank * 0.08) * (1.0 - seam * 0.28);
    outRough = clamp(mix(baseRough, 0.64 + seam * 0.24 - plank * 0.05, 0.65), 0.40, 0.92);
    outMetal = 0.02;
    outNormal = normalize(wn + vec3(seam * 0.09, 0.0, plank * 0.04));
  } else if (matType == 5) {
    // Architectural Floor & Plaza Tiles (polished stone tiles + matte grout)
    vec2 g = abs(fract(worldXZ * 0.85) - 0.5);
    float grout = smoothstep(0.45, 0.50, max(g.x, g.y));
    float speckle = noise2(worldXZ * 3.8);
    outAlbedo = mix(base * (0.94 + speckle * 0.12), base * 0.70, grout * 0.68);
    outRough = clamp(mix(min(baseRough, 0.34), 0.86, grout), 0.18, 0.92);
    outMetal = mix(max(baseMetal, 0.06), 0.0, grout);
  } else if (matType == 7) {
    float leaf = noise2(wp.xz * 2.3 + wp.y * 1.4);
    float bladeTip = clamp(vUv.y, 0.0, 1.0);
    outAlbedo = base * (0.86 + leaf * 0.24 + bladeTip * 0.14);
    outRough = clamp(0.68 + leaf * 0.14, 0.50, 0.90);
    outMetal = 0.0;
  } else if (matType == 11) {
    // Architectural Slate / Brushed Metal Panels / Structural Steel
    vec2 panelUv = abs(wn.y) > 0.6 ? wp.xz : (abs(wn.x) > 0.6 ? wp.zy : wp.xy);
    float brush = noise2(panelUv * vec2(2.0, 12.0));
    float seam = smoothstep(0.94, 1.0, abs(fract(panelUv.x * 0.5) - 0.5) * 2.0);
    outAlbedo = base * (0.94 + brush * 0.10) * (1.0 - seam * 0.14);
    outRough = clamp(baseRough + (brush - 0.5) * 0.10 + seam * 0.18, 0.12, 0.94);
    outMetal = clamp(baseMetal * (1.0 - seam * 0.35), 0.0, 1.0);
  } else if (matType == 13) {
    float weave = sin(vUv.x * 90.0) * sin(vUv.y * 90.0) * 0.018 + (noise2(vUv * 18.0) - 0.5) * 0.03;
    outAlbedo = base * (1.0 + weave);
  } else if (matType == 14) {
    // Free Fire Bermuda-style Olive Grass + Warm Mitti Soil + Hillside Streaks on BOTH Maps
    float macro = noise2(worldXZ * 0.055);
    float mid = noise2(worldXZ * 0.24);
    float micro = noise2(worldXZ * 0.72);
    float detail = noise2(worldXZ * 2.4);
    float alt = wp.y;
    float slope = clamp(wn.y, 0.0, 1.0);
    float streak = noise2(vec2(worldXZ.x * 0.15 + alt * 0.32, worldXZ.y * 0.40 - alt * 0.24));

    vec3 sandCol = vec3(0.76, 0.69, 0.51) * (0.91 + detail * 0.15);
    vec3 oliveGrass = mix(vec3(0.34, 0.41, 0.17), vec3(0.44, 0.50, 0.21), mid) * (0.92 + detail * 0.14);
    vec3 mittiSoil = mix(vec3(0.50, 0.44, 0.31), vec3(0.41, 0.36, 0.25), mid) * (0.90 + detail * 0.16);
    float soilPatch = smoothstep(0.36, 0.70, macro * 0.55 + mid * 0.45);
    float slopeDirt = smoothstep(0.95, 0.73, slope) * 0.58;
    vec3 turfAndMitti = mix(oliveGrass, mittiSoil, clamp(soilPatch * 0.72 + slopeDirt + (streak - 0.5) * 0.18, 0.0, 1.0));

    vec3 grassCol = turfAndMitti;
    float grassRough = mix(0.84, 0.94, clamp(soilPatch * 0.65 + detail * 0.35, 0.0, 1.0));
    float indiaSnowMask = 0.0;

    if (uMapId >= 0.5) {
      // India Map shares identical mitti-olive Bermuda ground with regional Kashmir & Outer Himalayan snow + Thar sand
      if (wp.z < -162.0) {
        grassCol = mix(turfAndMitti, vec3(0.32, 0.41, 0.24), 0.40);
        float snowLine = wp.z < -310.0 ? smoothstep(14.0, 26.0, alt) : smoothstep(5.6, 9.6, alt);
        indiaSnowMask = snowLine * smoothstep(-162.0, -184.0, wp.z);
      } else if (wp.x < -86.0 && wp.z > -152.0 && wp.z < -66.0) {
        vec3 tharSand = mix(vec3(0.72, 0.62, 0.41), vec3(0.62, 0.52, 0.34), mid) * (0.92 + micro * 0.12);
        grassCol = mix(turfAndMitti, tharSand, 0.52);
        grassRough = 0.90;
      }
    } else if (wp.x > 110.0 && wp.z > -120.0 && wp.z < 88.0) {
      // Slightly sandier warm mitti earth around Mortar Ruins / East Quarry
      grassCol = mix(turfAndMitti, mittiSoil * 1.06, 0.42);
      grassRough = 0.90;
    }

    float grassBlend = smoothstep(0.16, 0.80, alt);
    vec3 col = mix(sandCol, grassCol, grassBlend);
    float terrainRough = mix(0.86, grassRough, grassBlend);

    // Damp tidal edge sand
    float dryFactor = smoothstep(-0.32, 0.24, alt);
    col = mix(vec3(0.40, 0.42, 0.34), col, dryFactor);
    terrainRough = mix(0.32, terrainRough, dryFactor);

    // Weathered grey-tan hillside rock streaks & rocky ridges (matching coastal hillside photo)
    float rockMask = clamp(smoothstep(0.82, 0.50, slope) + smoothstep(10.5, 22.0, alt) * 0.65, 0.0, 1.0);
    vec3 rockCol =
      (uMapId >= 0.5 && wp.z < -165.0)
        ? vec3(0.46, 0.50, 0.56) * (0.88 + micro * 0.18)
        : vec3(0.52, 0.51, 0.45) * (0.88 + streak * 0.20);
    float strata = sin(alt * 1.9 + streak * 2.2) * 0.048;
    rockCol += vec3(strata);
    col = mix(col, rockCol, rockMask);
    if (indiaSnowMask > 0.01) {
      vec3 snowCol = vec3(0.93, 0.96, 1.0) * (0.94 + micro * 0.08);
      float snowSlope = smoothstep(0.38, 0.76, slope);
      col = mix(col, snowCol, indiaSnowMask * (0.55 + 0.45 * snowSlope));
    }
    outAlbedo = col;
    outRough = clamp(mix(mix(terrainRough, 0.78 + detail * 0.12, rockMask), 0.36, indiaSnowMask * 0.65), 0.26, 0.96);
    outMetal = mix(0.01, 0.05, rockMask * 0.4 + (1.0 - dryFactor) * 0.2);

    vec3 cliffPerturb = vec3((detail - 0.5) * 0.16, 0.0, (micro - 0.5) * 0.16) * (0.45 + rockMask * 0.70);
    outNormal = normalize(wn + cliffPerturb);
  }

  if (uHdTexture > 0.5) {
    float hdA = noise2(worldXZ * 8.5 + vec2(wp.y * 3.5, -wp.y * 2.5));
    float hdB = noise2(worldXZ * 14.0 - vec2(wp.y * 2.0, wp.y * 4.0));
    float grain = (hdA * 0.65 + hdB * 0.35) - 0.5;
    outAlbedo = clamp(outAlbedo * (1.0 + grain * 0.16), vec3(0.02), vec3(1.0));
    outRough = clamp(outRough - grain * 0.10, 0.06, 0.96);
    outNormal = normalize(outNormal + vec3((hdA - 0.5) * 0.16, 0.0, (hdB - 0.5) * 0.16));
  }
}

void main() {
  vec3 rawN = normalize(vWorldNormal);
  vec3 V = normalize(uCamPos - vWorldPos);
  vec3 L = normalize(uSunDir);

  vec3 albedoSrgb;
  float roughness;
  float metallic;
  vec3 N;

  float fragAlpha = uAlpha;
  if (uMaterialType == 14 && uUseBaseTex > 0.5) {
    // Fast-path: Real photographic seamless ground texture from simple_grass_chunks-1.glb (ground_close_04)
    // Uses 2 rotated mipmapped samples only (zero wasted procedural noise2() calls) for smooth 60 FPS!
    vec2 gUvNear = vWorldPos.xz * 0.145;
    vec2 gUvMacro = vec2(vWorldPos.x * 0.036 - vWorldPos.z * 0.021, vWorldPos.x * 0.021 + vWorldPos.z * 0.036);
    vec3 texNear = texture2D(uBaseTex, gUvNear).rgb;
    vec3 texMacro = texture2D(uBaseTex, gUvMacro).rgb;
    vec3 texBlend = mix(texNear, texMacro, 0.36);
    vec3 realPhoto = clamp(texBlend * 1.48, vec3(0.06), vec3(0.98));
    float photoLum = dot(realPhoto, vec3(0.299, 0.587, 0.114));

    float alt = vWorldPos.y;
    float slope = clamp(rawN.y, 0.0, 1.0);
    // Drive grass-vs-soil variation straight from the macro photo sample (zero extra noise2 calls!)
    float macroLum = dot(texMacro, vec3(0.299, 0.587, 0.114));
    vec3 grassTone = realPhoto * vec3(0.76, 0.90, 0.52);
    vec3 soilTone = realPhoto * vec3(1.06, 0.92, 0.72);
    float soilMix = clamp(smoothstep(0.38, 0.54, macroLum) * 0.52 + smoothstep(0.94, 0.72, slope) * 0.58, 0.0, 1.0);
    if (vWorldPos.x > 110.0 && vWorldPos.z > -120.0 && vWorldPos.z < 88.0) {
      soilMix = clamp(soilMix + 0.30, 0.0, 1.0);
    }
    vec3 surfaceCol = mix(grassTone, soilTone, soilMix);

    float rockMask = clamp(smoothstep(0.80, 0.48, slope) + smoothstep(10.5, 22.0, alt) * 0.55, 0.0, 1.0);
    surfaceCol = mix(surfaceCol, realPhoto * vec3(0.96, 0.93, 0.86), rockMask * 0.72);
    float dryFactor = smoothstep(-0.28, 0.24, alt);
    surfaceCol = mix(realPhoto * vec3(0.74, 0.72, 0.62), surfaceCol, dryFactor);

    albedoSrgb = clamp(surfaceCol, vec3(0.04), vec3(1.0));
    roughness = clamp(mix(0.42, mix(0.84, 0.94, 1.0 - photoLum * 0.5), dryFactor), 0.28, 0.96);
    metallic = mix(0.02, 0.0, dryFactor);
    float grainDelta = photoLum - macroLum * 1.48;
    N = normalize(rawN + vec3(grainDelta * 0.34, 0.0, (photoLum - 0.55) * 0.28));
  } else {
    computeSurfacePbr(uBaseColor, uMaterialType, vWorldPos, rawN, uRoughness, uMetallic, albedoSrgb, roughness, metallic, N);
    if (uUseBaseTex > 0.5) {
      vec4 texel = texture2D(uBaseTex, vUv);
      if (uUseBaseTex > 1.5) {
        float texLum = dot(texel.rgb, vec3(0.299, 0.587, 0.114));
        float detail = clamp(texLum * 1.15 + 0.30, 0.28, 1.32);
        vec3 recolored = clamp(uBaseColor * detail, 0.0, 1.0);
        albedoSrgb = mix(texel.rgb * uBaseColor, recolored, 0.84);
      } else {
        albedoSrgb = texel.rgb * uBaseColor;
      }
      fragAlpha *= texel.a;
      float alphaCutoff = (uMaterialType == 15) ? 0.50 : ((uMaterialType == 7) ? 0.34 : 0.08);
      if (fragAlpha < alphaCutoff) {
        discard;
      }
      if (uMaterialType == 7 || uMaterialType == 15) {
        if (!gl_FrontFacing) N = -N;
        N = normalize(mix(N, vec3(0.0, 1.0, 0.0), 0.38));
      }
    }
  }

  vec3 albedoLin = toLinear(albedoSrgb);
  vec3 sunLin = toLinear(uSunColor);
  vec3 skyZLin = toLinear(uSkyZenith);
  vec3 skyHLin = toLinear(uSkyHorizon);

  float shadow = computeSoftShadow(vShadowCoord, N, L);
  float NdotV = max(dot(N, V), 0.001);
  float rawNdotL = dot(N, L);
  float NdotL = max(rawNdotL, 0.0);
  vec3 H = normalize(L + V);
  float NdotH = max(dot(N, H), 0.0);
  float HdotV = max(dot(H, V), 0.0);

  // Cook-Torrance GGX PBR Direct Sun Light
  vec3 F0 = mix(vec3(0.04), albedoLin, metallic);
  vec3 sunRadiance = sunLin * mix(2.75, 1.55, uNightFactor);

  vec3 directLight;
  if (uMaterialType == 12) {
    float wrap = clamp((rawNdotL + 0.42) / 1.42, 0.0, 1.0);
    float sssBand = smoothstep(-0.35, 0.20, rawNdotL) * (1.0 - smoothstep(0.08, 0.55, rawNdotL));
    vec3 skinBounce = albedoLin * vec3(0.95, 0.34, 0.22) * sssBand * 0.26;
    float NDF = distributionGGX(NdotH, max(roughness, 0.38));
    float G = geometrySmith(NdotV, max(wrap, 0.05), max(roughness, 0.38));
    vec3 F = fresnelSchlick(HdotV, vec3(0.032));
    vec3 spec = (NDF * G * F) / max(4.0 * NdotV * max(wrap, 0.12), 0.001);
    directLight = ((albedoLin / PI) * wrap * 1.15 + spec * 0.65 + skinBounce) * sunRadiance * mix(0.68, 1.0, shadow);
  } else {
    float NDF = distributionGGX(NdotH, roughness);
    float G = geometrySmith(NdotV, NdotL, roughness);
    vec3 F = fresnelSchlick(HdotV, F0);
    vec3 specular = (NDF * G * F) / max(4.0 * NdotV * NdotL, 0.001);
    vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
    directLight = (kD * albedoLin / PI + specular) * sunRadiance * NdotL * shadow;

    // Automotive clearcoat gloss lobe on sports cars (Bugatti Divo / Nissan GT-R GT1)
    if (uMaterialType == 10) {
      float ccNdf = distributionGGX(NdotH, 0.08);
      float ccF = 0.04 + 0.96 * pow(clamp(1.0 - HdotV, 0.0, 1.0), 5.0);
      directLight += sunRadiance * (ccNdf * ccF * 0.22) * NdotL * shadow;
    } else if (uMaterialType == 7 || uMaterialType == 15) {
      // Sunlit foliage subsurface translucency when backlit (palms, trees, 3D grass)
      float backLight = pow(clamp(dot(V, -L), 0.0, 1.0), 3.0) * 0.48 + max(dot(-N, L), 0.0) * 0.22;
      directLight += albedoLin * sunRadiance * backLight * mix(0.45, 1.0, shadow);
    }
  }

  // Bright Coastal Skybox Environment Lighting (Hemisphere Diffuse IBL + GGX Specular)
  float hemi = N.y * 0.5 + 0.5;
  vec3 groundBounceLin = mix(skyHLin * 0.34, vec3(0.14, 0.13, 0.10), 0.48);
  vec3 envIrradiance = mix(groundBounceLin, mix(skyHLin, skyZLin, 0.38), hemi) * mix(1.06, 0.42, uNightFactor);
  envIrradiance += vec3(0.025, 0.030, 0.052) * uNightFactor;

  vec3 F_env = fresnelSchlickRoughness(NdotV, F0, roughness);
  vec3 kD_env = (vec3(1.0) - F_env) * (1.0 - metallic);
  float cavityAO = (uMaterialType == 12) ? 1.14 : (0.84 + 0.16 * hemi);
  vec3 ambientDiffuse = kD_env * albedoLin * envIrradiance * cavityAO;

  vec3 R = reflect(-V, N);
  vec3 envRad = sampleEnvRadiance(R, roughness, L, sunLin, skyZLin, skyHLin, uNightFactor);
  float envSpecWeight = (uMaterialType == 10) ? 1.18 : mix(0.78, 0.16, roughness * roughness);
  vec3 ambientSpec = F_env * envRad * envSpecWeight * mix(0.45, 1.0, shadow * 0.4 + 0.6);

  // Subtle Free Fire-inspired Fresnel rim highlight for crisp character, weapon, and supercar silhouettes
  vec3 rimAdd = vec3(0.0);
  if (uMaterialType == 12 || uMaterialType == 13 || uMaterialType == 10 || uMaterialType == 11) {
    float rimPow = (uMaterialType == 10) ? 3.2 : 3.6;
    float rimStr = (uMaterialType == 12 || uMaterialType == 13) ? 0.26 : ((uMaterialType == 10) ? 0.34 : 0.16);
    float fresnelRim = pow(clamp(1.0 - NdotV, 0.0, 1.0), rimPow) * (0.35 + 0.65 * hemi);
    vec3 rimTint = mix(skyHLin, sunLin, 0.58);
    rimAdd = rimTint * fresnelRim * rimStr * mix(1.0, 0.55, uNightFactor);
  }

  if (uGraphicsQuality < 0.5) {
    ambientDiffuse *= 1.12;
  } else if (uGraphicsQuality >= 2.5) {
    ambientSpec *= 1.24;
    directLight *= 1.08;
  }

  vec3 headlightAdd = vec3(0.0);
  if (uHeadlightOn > 0.5) {
    vec3 toFrag = vWorldPos - uHeadlightPos;
    float dist = length(toFrag);
    if (dist < 30.0 && dist > 0.3) {
      vec3 dirToFrag = toFrag / dist;
      float cone = smoothstep(0.62, 0.94, dot(dirToFrag, normalize(uHeadlightDir)));
      float atten = 1.0 / (1.0 + 0.04 * dist + 0.014 * dist * dist);
      float beam = cone * atten * max(dot(N, -dirToFrag), 0.15);
      headlightAdd = albedoLin * vec3(0.62, 0.86, 1.0) * beam * (1.35 + uNightFactor * 1.85);
    }
  }

  vec3 houseLightAdd = vec3(0.0);
  if (uHouseLightCount > 0.5) {
    vec3 warmTint = vec3(1.0, 0.85, 0.63);
    for (int i = 0; i < 8; i++) {
      if (float(i) >= uHouseLightCount) break;
      vec3 toLight = uHouseLightPos[i] - vWorldPos;
      float dSq = dot(toLight, toLight);
      if (dSq < 120.0) {
        float dist = sqrt(max(dSq, 0.04));
        float atten = 1.0 / (1.0 + 0.14 * dist + 0.065 * dSq);
        float ndl = max(dot(N, toLight / dist), 0.25);
        houseLightAdd += albedoLin * warmTint * atten * ndl * (0.95 + uNightFactor * 1.15);
      }
    }
  }

  vec3 emissiveAdd = (uEmissive > 0.01) ? albedoLin * (1.1 + uEmissive * 2.2) : vec3(0.0);
  vec3 colorLin = ambientDiffuse + ambientSpec + directLight + rimAdd + headlightAdd + houseLightAdd + emissiveAdd;

  // Dynamic 50 m crystal-clear visibility bubble + smooth >50 m atmospheric mist/blur centered on player
  float distCam = length(uCamPos - vWorldPos);
  float viewSunCos = max(dot(-V, L), 0.0);
  vec3 fogColorLin = mix(skyHLin * 0.96, skyZLin * 0.84, 0.16) + sunLin * pow(viewSunCos, 6.0) * 0.12 * (1.0 - uNightFactor * 0.6);
  if (uCloseFogActive > 0.5) {
    float distP = length(vWorldPos.xz - uPlayerPos.xz);
    float fogNear = smoothstep(42.0, 50.0, distP) * 0.14;
    float fogFar = smoothstep(50.0, 64.0, distP) * 0.86;
    float fogBubble = clamp(fogNear + fogFar, 0.0, 1.0);
    float preLuma = dot(colorLin, vec3(0.2126, 0.7152, 0.0722));
    colorLin = mix(colorLin, vec3(preLuma), fogBubble * 0.42);
    colorLin = mix(colorLin, fogColorLin, fogBubble);
  } else {
    float fogD = distCam * 0.00115;
    float fog = 1.0 - exp(-(fogD * fogD));
    colorLin = mix(colorLin, fogColorLin, clamp(fog, 0.0, 0.78));
  }

  float exposure = (uToneMappingExposure > 0.01) ? uToneMappingExposure : 1.0;
  vec3 mapped = acesFilmicToneMap(colorLin * exposure);
  // Subtle vibrant color grading for crisp sunny battlefield readability
  float luma = dot(mapped, vec3(0.2126, 0.7152, 0.0722));
  mapped = clamp(mix(vec3(luma), mapped, 1.08), 0.0, 1.0);
  gl_FragColor = vec4(toSrgb(mapped), fragAlpha);
}
"""

  const val WATER_VERTEX =
    """attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;
uniform float uTime;
uniform float uWaveAmp;
uniform float uWeatherStorm;

varying vec3 vWorldPos;
varying vec2 vUv;

void main() {
  vec4 wp = uModel * vec4(aPos, 1.0);
  float amp = uWaveAmp * (1.0 + uWeatherStorm * 0.95);
  float w1 = sin(wp.x * 0.22 + uTime * 1.9) * cos(wp.z * 0.18 + uTime * 1.5);
  float w2 = sin((wp.x + wp.z) * 0.45 - uTime * 2.5);
  float w3 = cos((wp.x * 0.7 - wp.z * 0.5) * 0.36 + uTime * 3.1);
  wp.y += (w1 * 0.16 + w2 * 0.08 + w3 * 0.05) * amp;
  vWorldPos = wp.xyz;
  vUv = aUv;
  gl_Position = uViewProj * wp;
}
"""

  const val WATER_FRAGMENT =
    """#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

varying vec3 vWorldPos;
varying vec2 vUv;

uniform float uTime;
uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform vec3 uWaterTint;
uniform float uIsOcean;
uniform float uMapId;
uniform float uWeatherStorm;
uniform float uLightning;
uniform vec4 uRipple0;
uniform vec4 uRipple1;
uniform vec4 uRipple2;
uniform vec3 uPlayerPos;
uniform float uCloseFogActive;

vec3 toLinear(vec3 c) {
  return pow(max(c, vec3(0.0001)), vec3(2.2));
}

vec3 toSrgb(vec3 c) {
  return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
}

vec3 acesFilmicToneMap(vec3 x) {
  float a = 2.51;
  float b = 0.03;
  float c = 2.43;
  float d = 0.59;
  float e = 0.14;
  return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float rippleRing(vec2 p, vec4 r) {
  if (r.w <= 0.01) return 0.0;
  float d = length(p - r.xy);
  float band = abs(d - r.z);
  float ring = exp(-band * band * 2.8) * r.w;
  float inner = exp(-abs(d - r.z * 0.55) * 3.5) * r.w * 0.5;
  return ring + inner;
}

float boxEdgeDist(vec2 p, vec2 c, vec2 halfExt) {
  vec2 d = abs(p - c) - halfExt;
  return max(d.x, d.y);
}

void main() {
  float stormMul = 1.0 + uWeatherStorm * 0.65;
  float nx = (cos(vWorldPos.x * 0.55 + uTime * 2.1) * 0.15 + sin((vWorldPos.x - vWorldPos.z) * 1.2 + uTime * 2.9) * 0.09) * stormMul;
  float nz = (sin(vWorldPos.z * 0.48 + uTime * 1.8) * 0.15 + cos((vWorldPos.x + vWorldPos.z) * 1.1 - uTime * 2.4) * 0.09) * stormMul;

  float rip = rippleRing(vWorldPos.xz, uRipple0) + rippleRing(vWorldPos.xz, uRipple1) + rippleRing(vWorldPos.xz, uRipple2);
  nx += rip * 0.22 * sin(vWorldPos.x * 2.4 + uTime * 6.0);
  nz += rip * 0.22 * cos(vWorldPos.z * 2.4 + uTime * 6.0);

  vec3 N = normalize(vec3(nx, 1.0, nz));
  vec3 V = normalize(uCamPos - vWorldPos);
  vec3 L = normalize(uSunDir);
  vec3 R = reflect(-V, N);

  vec3 skyZLin = toLinear(uSkyZenith);
  vec3 skyHLin = toLinear(uSkyHorizon);
  vec3 sunLin = toLinear(uSunColor);

  float NdotV = max(dot(N, V), 0.001);
  float fresnel = 0.02 + 0.98 * pow(1.0 - NdotV, 5.0);
  vec3 skyReflect = mix(skyHLin, skyZLin, pow(clamp(R.y, 0.0, 1.0), 0.55)) + vec3(uLightning * 0.65);

  vec3 baseWater = toLinear(uWaterTint);
  if (uIsOcean > 0.5) {
    float distIsland;
    if (uMapId >= 0.5) {
      float dMain = boxEdgeDist(vWorldPos.xz, vec2(-46.0, -34.0), vec2(84.0, 114.0));
      float dGuj = boxEdgeDist(vWorldPos.xz, vec2(-156.0, -38.0), vec2(44.0, 32.0));
      float dSouth = boxEdgeDist(vWorldPos.xz, vec2(-54.0, 128.0), vec2(38.0, 74.0));
      float dAssam = boxEdgeDist(vWorldPos.xz, vec2(174.0, -68.0), vec2(52.0, 44.0));
      float dLak = boxEdgeDist(vWorldPos.xz, vec2(-170.0, 134.0), vec2(24.0, 18.0));
      float dAnd = boxEdgeDist(vWorldPos.xz, vec2(178.0, 154.0), vec2(22.0, 48.0));
      distIsland = min(min(dMain, dGuj), min(min(dSouth, dAssam), min(dLak, dAnd)));
    } else {
      float dBay = boxEdgeDist(vWorldPos.xz, vec2(0.0, 0.0), vec2(64.0, 65.0));
      float dEast = boxEdgeDist(vWorldPos.xz, vec2(148.0, 0.0), vec2(64.0, 65.0));
      float dWest = boxEdgeDist(vWorldPos.xz, vec2(-148.0, 0.0), vec2(64.0, 65.0));
      float dMarket = boxEdgeDist(vWorldPos.xz, vec2(265.0, -1.0), vec2(43.0, 58.0));
      float dCanyon = boxEdgeDist(vWorldPos.xz, vec2(-265.0, -3.0), vec2(43.0, 59.0));
      float dNorth = boxEdgeDist(vWorldPos.xz, vec2(0.0, -144.0), vec2(296.0, 68.0));
      float dAtoll = boxEdgeDist(vWorldPos.xz, vec2(0.0, 178.0), vec2(36.0, 32.0));
      distIsland = min(min(min(dBay, dEast), min(dWest, dMarket)), min(min(dCanyon, dNorth), dAtoll));
    }
    float shallow = 1.0 - smoothstep(0.0, 26.0, max(distIsland, 0.0));
    float shoreFoam = (1.0 - smoothstep(0.0, 3.2, abs(distIsland))) * (0.45 + 0.35 * sin(uTime * 3.0 + vWorldPos.x * 0.25));
    baseWater = mix(vec3(0.006, 0.032, 0.11), vec3(0.014, 0.36, 0.49), shallow);
    baseWater += vec3(0.65, 0.85, 0.95) * clamp(shoreFoam, 0.0, 0.45);
  }

  vec3 H = normalize(L + V);
  float sparkle = pow(max(dot(N, H), 0.0001), 180.0) * (2.6 - uWeatherStorm * 1.1);
  vec3 colorLin = mix(baseWater, skyReflect, clamp(fresnel * 0.90 + 0.12, 0.0, 0.95));
  colorLin += sunLin * sparkle;
  colorLin += vec3(0.62, 0.86, 1.0) * clamp(rip * 0.55, 0.0, 0.65);

  float distCam = length(uCamPos - vWorldPos);
  vec3 fogColorLin = mix(skyHLin * 0.94, skyZLin * 0.82, 0.20);
  if (uCloseFogActive > 0.5) {
    float distP = length(vWorldPos.xz - uPlayerPos.xz);
    float fogNear = smoothstep(42.0, 50.0, distP) * 0.14;
    float fogFar = smoothstep(50.0, 64.0, distP) * 0.86;
    colorLin = mix(colorLin, fogColorLin, clamp(fogNear + fogFar, 0.0, 1.0));
  } else {
    float fogD = distCam * 0.00125;
    float fog = 1.0 - exp(-(fogD * fogD));
    colorLin = mix(colorLin, fogColorLin, clamp(fog, 0.0, 0.82));
  }

  vec3 mapped = acesFilmicToneMap(colorLin * 0.84);
  gl_FragColor = vec4(toSrgb(mapped), uIsOcean > 0.5 ? 0.93 : 0.84);
}
"""

  fun worldVertex(useLogDepth: Boolean): String =
    if (!useLogDepth) {
      WORLD_VERTEX
    } else {
      WORLD_VERTEX
        .replace(
          "varying vec4 vShadowCoord;",
          "varying vec4 vShadowCoord;\nvarying float vFragDepth;",
        )
        .replace(
          "  gl_Position = uViewProj * wp;\n}",
          "  gl_Position = uViewProj * wp;\n  vFragDepth = 1.0 + gl_Position.w;\n}",
        )
    }

  fun worldFragment(useLogDepth: Boolean): String =
    if (!useLogDepth) {
      WORLD_FRAGMENT
    } else {
      "#extension GL_EXT_frag_depth : enable\n#define USE_LOG_DEPTH\n" +
        WORLD_FRAGMENT
          .replace(
            "varying vec4 vShadowCoord;",
            "varying vec4 vShadowCoord;\nvarying float vFragDepth;\nuniform float uLogDepthBufFC;",
          )
          .replace(
            "  gl_FragColor = vec4(toSrgb(mapped), fragAlpha);\n}",
            "  gl_FragColor = vec4(toSrgb(mapped), fragAlpha);\n  if (uLogDepthBufFC > 0.0) {\n    gl_FragDepthEXT = log2(max(1e-6, vFragDepth)) * uLogDepthBufFC * 0.5;\n  }\n}",
          )
    }

  fun waterVertex(useLogDepth: Boolean): String =
    if (!useLogDepth) {
      WATER_VERTEX
    } else {
      WATER_VERTEX
        .replace(
          "varying vec2 vUv;",
          "varying vec2 vUv;\nvarying float vFragDepth;",
        )
        .replace(
          "  gl_Position = uViewProj * wp;\n}",
          "  gl_Position = uViewProj * wp;\n  vFragDepth = 1.0 + gl_Position.w;\n}",
        )
    }

  fun waterFragment(useLogDepth: Boolean): String =
    if (!useLogDepth) {
      WATER_FRAGMENT
    } else {
      "#extension GL_EXT_frag_depth : enable\n#define USE_LOG_DEPTH\n" +
        WATER_FRAGMENT
          .replace(
            "varying vec2 vUv;",
            "varying vec2 vUv;\nvarying float vFragDepth;\nuniform float uLogDepthBufFC;",
          )
          .replace(
            "  gl_FragColor = vec4(toSrgb(mapped), uIsOcean > 0.5 ? 0.93 : 0.84);\n}",
            "  gl_FragColor = vec4(toSrgb(mapped), uIsOcean > 0.5 ? 0.93 : 0.84);\n  if (uLogDepthBufFC > 0.0) {\n    gl_FragDepthEXT = log2(max(1e-6, vFragDepth)) * uLogDepthBufFC * 0.5;\n  }\n}",
          )
    }

  const val SKY_FRAGMENT_FALLBACK =
    """precision mediump float;
varying vec3 vDir;
uniform vec3 uSunDir;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform vec3 uSunColor;
uniform float uNightFactor;

void main() {
  vec3 dir = normalize(vDir);
  float h = clamp(dir.y, 0.0, 1.0);
  vec3 sky = mix(uSkyHorizon, uSkyZenith, sqrt(h));
  float sunDot = max(dot(dir, normalize(uSunDir)), 0.0);
  sky += uSunColor * pow(sunDot, 16.0) * 0.55 * (1.0 - uNightFactor * 0.6);
  if (dir.y < 0.0) {
    sky = mix(uSkyHorizon * 0.78, vec3(0.08, 0.16, 0.24), clamp(-dir.y * 3.0, 0.0, 1.0));
  }
  gl_FragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
}
"""

  const val WORLD_VERTEX_FALLBACK =
    """attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;

varying vec3 vWorldPos;
varying vec3 vWorldNormal;
varying vec2 vUv;

void main() {
  vec4 wp = uModel * vec4(aPos, 1.0);
  vWorldPos = wp.xyz;
  vec3 worldN = uModel[0].xyz * aNormal.x + uModel[1].xyz * aNormal.y + uModel[2].xyz * aNormal.z;
  vWorldNormal = normalize(worldN);
  vUv = aUv;
  gl_Position = uViewProj * wp;
}
"""

  const val WORLD_FRAGMENT_FALLBACK =
    """precision mediump float;

varying vec3 vWorldPos;
varying vec3 vWorldNormal;
varying vec2 vUv;

uniform vec3 uBaseColor;
uniform int uMaterialType;
uniform float uEmissive;
uniform float uAlpha;
uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform float uNightFactor;
uniform sampler2D uBaseTex;
uniform float uUseBaseTex;
uniform float uMapId;
uniform vec3 uPlayerPos;
uniform float uCloseFogActive;

void main() {
  vec3 N = normalize(vWorldNormal);
  vec3 L = normalize(uSunDir);
  vec3 albedo = uBaseColor;

  if (uMaterialType == 14) {
    vec3 sand = vec3(0.74, 0.67, 0.49);
    vec3 grass = (uMapId >= 0.5 && vWorldPos.z < -162.0 && vWorldPos.y > 7.5)
      ? vec3(0.88, 0.92, 0.96)
      : vec3(0.39, 0.45, 0.20);
    albedo = mix(sand, grass, clamp((vWorldPos.y - 0.15) * 1.4, 0.0, 1.0));
  }

  float fragAlpha = uAlpha;
  if (uUseBaseTex > 0.5) {
    if (uMaterialType == 14) {
      vec3 texA = texture2D(uBaseTex, vWorldPos.xz * 0.145).rgb;
      vec3 texB = texture2D(uBaseTex, vec2(vWorldPos.x * 0.036 - vWorldPos.z * 0.021, vWorldPos.x * 0.021 + vWorldPos.z * 0.036)).rgb;
      vec3 realPhoto = clamp(mix(texA, texB, 0.36) * 1.48, vec3(0.06), vec3(0.98));
      albedo = mix(realPhoto * vec3(1.04, 0.91, 0.72), realPhoto * vec3(0.76, 0.90, 0.52), clamp((vWorldPos.y - 0.10) * 1.2, 0.0, 1.0));
    } else {
      vec4 texel = texture2D(uBaseTex, vUv);
      albedo = (uUseBaseTex > 1.5) ? mix(texel.rgb * uBaseColor, uBaseColor, 0.55) : (texel.rgb * uBaseColor);
      fragAlpha *= texel.a;
      float alphaCutoff = (uMaterialType == 15) ? 0.50 : ((uMaterialType == 7) ? 0.34 : 0.08);
      if (fragAlpha < alphaCutoff) discard;
      if (uMaterialType == 7 || uMaterialType == 15) {
        if (!gl_FrontFacing) N = -N;
        N = normalize(mix(N, vec3(0.0, 1.0, 0.0), 0.38));
      }
    }
  }

  float ndotl = max(dot(N, L), 0.0);
  float hemi = N.y * 0.5 + 0.5;
  vec3 ambient = mix(vec3(0.18, 0.18, 0.16), mix(uSkyHorizon, uSkyZenith, 0.35), hemi) * mix(0.75, 0.35, uNightFactor);
  vec3 lit = albedo * (ambient + uSunColor * ndotl * mix(0.95, 0.48, uNightFactor));
  if (uEmissive > 0.01) {
    lit += albedo * (0.45 + uEmissive * 0.85);
  }
  float distCam = length(uCamPos - vWorldPos);
  if (uCloseFogActive > 0.5) {
    float distP = length(vWorldPos.xz - uPlayerPos.xz);
    float fogNear = smoothstep(42.0, 50.0, distP) * 0.14;
    float fogFar = smoothstep(50.0, 64.0, distP) * 0.86;
    lit = mix(lit, uSkyHorizon * 0.94, clamp(fogNear + fogFar, 0.0, 1.0));
  } else {
    float fog = clamp(distCam * 0.0009, 0.0, 0.68);
    lit = mix(lit, uSkyHorizon * 0.92, fog);
  }
  gl_FragColor = vec4(clamp(lit, 0.0, 1.0), fragAlpha);
}
"""

  const val WATER_VERTEX_FALLBACK =
    """attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec2 aUv;

uniform mat4 uModel;
uniform mat4 uViewProj;

varying vec3 vWorldPos;

void main() {
  vec4 wp = uModel * vec4(aPos, 1.0);
  vWorldPos = wp.xyz;
  gl_Position = uViewProj * wp;
}
"""

  const val WATER_FRAGMENT_FALLBACK =
    """precision mediump float;

varying vec3 vWorldPos;

uniform vec3 uCamPos;
uniform vec3 uSkyHorizon;
uniform vec3 uWaterTint;
uniform float uIsOcean;
uniform vec3 uPlayerPos;
uniform float uCloseFogActive;

void main() {
  vec3 col = mix(uWaterTint, uSkyHorizon * 0.85, 0.28);
  float distCam = length(uCamPos - vWorldPos);
  if (uCloseFogActive > 0.5) {
    float distP = length(vWorldPos.xz - uPlayerPos.xz);
    float fogNear = smoothstep(42.0, 50.0, distP) * 0.14;
    float fogFar = smoothstep(50.0, 64.0, distP) * 0.86;
    col = mix(col, uSkyHorizon * 0.90, clamp(fogNear + fogFar, 0.0, 1.0));
  } else {
    float fog = clamp(distCam * 0.0009, 0.0, 0.72);
    col = mix(col, uSkyHorizon * 0.88, fog);
  }
  gl_FragColor = vec4(clamp(col, 0.0, 1.0), uIsOcean > 0.5 ? 0.90 : 0.82);
}
"""

  fun treeInstancedVertex(useLogDepth: Boolean): String =
    """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in vec4 aInstCol0;
layout(location = 4) in vec4 aInstCol1;
layout(location = 5) in vec4 aInstCol2;
layout(location = 6) in vec4 aInstCol3;

uniform mat4 uViewProj;

out vec3 vWorldPos;
out vec3 vWorldNormal;
out vec2 vUv;
${if (useLogDepth) "out float vFragDepth;" else ""}

void main() {
  mat4 instModel = mat4(aInstCol0, aInstCol1, aInstCol2, aInstCol3);
  vec4 wp = instModel * vec4(aPos, 1.0);
  vWorldPos = wp.xyz;
  vec3 worldN = instModel[0].xyz * aNormal.x + instModel[1].xyz * aNormal.y + instModel[2].xyz * aNormal.z;
  vWorldNormal = normalize(worldN);
  vUv = aUv;
  gl_Position = uViewProj * wp;
${if (useLogDepth) "  vFragDepth = 1.0 + gl_Position.w;" else ""}
}
"""

  fun treeInstancedFragment(useLogDepth: Boolean): String =
    """#version 300 es
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

in vec3 vWorldPos;
in vec3 vWorldNormal;
in vec2 vUv;
${if (useLogDepth) "in float vFragDepth;\nuniform float uLogDepthBufFC;" else ""}

uniform vec3 uBaseColor;
uniform float uRoughness;
uniform float uMetallic;
uniform float uAlphaTest;
uniform float uIsLeaf;
uniform sampler2D uBaseTex;
uniform float uUseBaseTex;
uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform float uNightFactor;
uniform float uToneMappingExposure;
uniform vec3 uPlayerPos;
uniform float uCloseFogActive;

out vec4 outColor;

vec3 toLinear(vec3 c) {
  return pow(max(c, vec3(0.0001)), vec3(2.2));
}

vec3 toSrgb(vec3 c) {
  return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2));
}

vec3 acesFilmicToneMap(vec3 x) {
  float a = 2.51;
  float b = 0.03;
  float c = 2.43;
  float d = 0.59;
  float e = 0.14;
  return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
  vec3 albedoSrgb = uBaseColor;
  if (uUseBaseTex > 0.5) {
    vec4 texel = texture(uBaseTex, vUv);
    if (uAlphaTest > 0.01 && texel.a < uAlphaTest) {
      discard;
    }
    albedoSrgb = texel.rgb * uBaseColor;
  }

  vec3 N = normalize(vWorldNormal);
  if (!gl_FrontFacing) N = -N;
  if (uIsLeaf > 0.5) {
    N = normalize(mix(N, vec3(0.0, 1.0, 0.0), 0.36));
  }

  vec3 V = normalize(uCamPos - vWorldPos);
  vec3 L = normalize(uSunDir);

  vec3 albedoLin = toLinear(albedoSrgb);
  vec3 sunLin = toLinear(uSunColor);
  vec3 skyZLin = toLinear(uSkyZenith);
  vec3 skyHLin = toLinear(uSkyHorizon);

  float NdotL = max(dot(N, L), 0.0);
  float hemi = N.y * 0.5 + 0.5;
  vec3 sunRadiance = sunLin * mix(2.75, 1.55, uNightFactor);

  vec3 directLight = (albedoLin / 3.14159265) * sunRadiance * NdotL;
  if (uIsLeaf > 0.5) {
    float backLight = pow(clamp(dot(V, -L), 0.0, 1.0), 3.0) * 0.44 + max(dot(-N, L), 0.0) * 0.20;
    directLight += albedoLin * sunRadiance * backLight;
  }

  vec3 groundBounceLin = mix(skyHLin * 0.34, vec3(0.14, 0.13, 0.10), 0.48);
  vec3 envIrradiance = mix(groundBounceLin, mix(skyHLin, skyZLin, 0.38), hemi) * mix(1.06, 0.42, uNightFactor);
  envIrradiance += vec3(0.025, 0.030, 0.052) * uNightFactor;
  float cavityAO = 0.84 + 0.16 * hemi;
  vec3 ambientDiffuse = albedoLin * envIrradiance * cavityAO * (1.0 - clamp(uMetallic, 0.0, 1.0) * 0.5);

  vec3 colorLin = ambientDiffuse + directLight;

  float distCam = length(uCamPos - vWorldPos);
  float viewSunCos = max(dot(-V, L), 0.0);
  vec3 fogColorLin = mix(skyHLin * 0.96, skyZLin * 0.84, 0.16) + sunLin * pow(viewSunCos, 6.0) * 0.12 * (1.0 - uNightFactor * 0.6);
  if (uCloseFogActive > 0.5) {
    float distP = length(vWorldPos.xz - uPlayerPos.xz);
    float fogNear = smoothstep(42.0, 50.0, distP) * 0.14;
    float fogFar = smoothstep(50.0, 64.0, distP) * 0.86;
    float fogBubble = clamp(fogNear + fogFar, 0.0, 1.0);
    float preLuma = dot(colorLin, vec3(0.2126, 0.7152, 0.0722));
    colorLin = mix(colorLin, vec3(preLuma), fogBubble * 0.42);
    colorLin = mix(colorLin, fogColorLin, fogBubble);
  } else {
    float fogD = distCam * 0.00115;
    float fog = 1.0 - exp(-(fogD * fogD));
    colorLin = mix(colorLin, fogColorLin, clamp(fog, 0.0, 0.78));
  }

  float exposure = (uToneMappingExposure > 0.01) ? uToneMappingExposure : 1.0;
  vec3 mapped = acesFilmicToneMap(colorLin * exposure);
  float luma = dot(mapped, vec3(0.2126, 0.7152, 0.0722));
  mapped = clamp(mix(vec3(luma), mapped, 1.08), 0.0, 1.0);
  outColor = vec4(toSrgb(mapped), 1.0);
${if (useLogDepth) "  if (uLogDepthBufFC > 0.0) {\n    gl_FragDepth = log2(max(1e-6, vFragDepth)) * uLogDepthBufFC * 0.5;\n  }" else ""}
}
"""
}
