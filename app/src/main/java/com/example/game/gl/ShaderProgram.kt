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
uniform float uSunsetFactor;

vec3 toLinear(vec3 c) {
  return pow(max(c, vec3(0.0001)), vec3(2.2));
}

vec3 toSrgb(vec3 c) {
  return pow(max(c, vec3(0.0001)), vec3(1.0 / 2.2));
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
  float sum = noise2(p) * 0.56;
  sum += noise2(p * 2.13 + vec2(7.3, 4.1)) * 0.29;
  sum += noise2(p * 4.27 - vec2(2.6, 5.4)) * 0.15;
  return sum;
}

void main() {
  vec3 dir = normalize(vDir);
  vec3 sunDirN = normalize(uSunDir);
  vec3 skyZLin = toLinear(uSkyZenith);
  vec3 skyHLin = toLinear(uSkyHorizon);
  vec3 sunLin = toLinear(uSunColor);
  float sunsetF = clamp(uSunsetFactor, 0.0, 1.0);

  float h = clamp(dir.y, 0.0001, 1.0);
  // Base coastal sky gradient
  vec3 skyDay = mix(skyHLin, skyZLin, pow(max(h, 0.0001), 0.54));
  float horizonBand = exp(-abs(dir.y) * 8.2);
  skyDay += skyHLin * horizonBand * 0.28;

  // Dynamic 4-stop golden-hour sunset gradient: molten gold horizon -> coral/rose -> plum/magenta -> deep indigo zenith
  float sunAzDot = max(dot(normalize(vec2(dir.x, dir.z) + vec2(1e-5)), normalize(vec2(sunDirN.x, sunDirN.z) + vec2(1e-5))), 0.0);
  vec3 sunsetGold = vec3(1.55, 0.52, 0.10);
  vec3 sunsetCoral = vec3(0.96, 0.24, 0.16);
  vec3 sunsetRose = vec3(0.54, 0.14, 0.28);
  vec3 sunsetIndigo = vec3(0.032, 0.038, 0.155);
  vec3 horizonTint = mix(sunsetCoral, sunsetGold, pow(sunAzDot, 2.2) * 0.88);
  vec3 lowToMid = mix(horizonTint, sunsetRose, smoothstep(0.02, 0.28, h));
  vec3 skySunset = mix(lowToMid, sunsetIndigo, smoothstep(0.18, 0.82, h));
  // Glowing atmospheric Rayleigh scattering band hugging the sunset horizon
  float warmRim = exp(-abs(dir.y) * 6.8) * (0.35 + 0.85 * pow(sunAzDot, 2.6));
  skySunset += vec3(1.35, 0.44, 0.09) * warmRim * 0.58;
  // Subtle anti-solar Belt of Venus violet-pink band opposite the sun
  float antiSunDot = max(dot(normalize(vec2(dir.x, dir.z) + vec2(1e-5)), -normalize(vec2(sunDirN.x, sunDirN.z) + vec2(1e-5))), 0.0);
  skySunset += vec3(0.32, 0.12, 0.34) * exp(-abs(dir.y - 0.08) * 9.0) * pow(antiSunDot, 2.0) * 0.45;

  vec3 sky = mix(skyDay, skySunset, sunsetF);

  // Mie forward solar halo + HDR blooming solar disc
  float sunDot = max(dot(dir, sunDirN), 0.0001);
  float mieDay = pow(sunDot, 6.0) * 0.44 + pow(sunDot, 38.0) * 1.05;
  float mieSunset = pow(sunDot, 4.5) * 0.72 + pow(sunDot, 22.0) * 1.35 + pow(sunDot, 110.0) * 2.1;
  sky += sunLin * mix(mieDay, mieSunset, sunsetF) * (1.0 - uNightFactor * 0.55);
  float discRadius = mix(0.9972, 0.9958, sunsetF);
  float discSoft = mix(0.9991, 0.9986, sunsetF);
  float sunDisc = smoothstep(discRadius, discSoft, sunDot);
  vec3 coreTint = mix(sunLin * 4.2 + vec3(1.1), vec3(4.8, 2.9, 1.25), sunsetF);
  sky = mix(sky, coreTint, sunDisc * (1.0 - uNightFactor * 0.72));

  // Below horizon ocean/mist bounce matching horizon seamlessly
  if (dir.y < 0.0) {
    vec3 lowerDay = mix(skyHLin * 0.72, vec3(0.06, 0.14, 0.22), clamp(-dir.y * 2.4, 0.0, 1.0));
    vec3 lowerSunset = mix(horizonTint * 0.62, vec3(0.08, 0.04, 0.11), clamp(-dir.y * 2.2, 0.0, 1.0));
    vec3 lowerBounce = mix(lowerDay, lowerSunset, sunsetF);
    sky = mix(sky, lowerBounce, clamp(-dir.y * 3.8, 0.0, 1.0));
  }

  // Drifting volumetric-style clouds with dramatic golden-orange rims & violet underbellies at sunset
  if (dir.y > 0.015) {
    float drift = uTime * 0.0105;
    vec2 cloudUv = dir.xz / (dir.y + 0.18) * 1.22 + vec2(drift, drift * 0.42);
    vec2 cloudUvSun = cloudUv + normalize(sunDirN.xz + vec2(1e-5)) * 0.08;
    float density = fbmClouds(cloudUv);
    float densityToSun = fbmClouds(cloudUvSun);
    float selfShade = clamp(0.55 + (density - densityToSun) * 2.6, 0.0, 1.0);
    float cloudMask = smoothstep(0.47, 0.78, density) * smoothstep(0.015, 0.17, dir.y);
    float sunSilver = pow(sunDot, 3.0) * 0.76 + 0.24;

    vec3 dayShadow = mix(skyHLin * 0.95, vec3(0.78, 0.86, 0.94), 0.58);
    vec3 dayLit = sunLin * (1.42 * sunSilver) + skyHLin * 0.48 + vec3(0.32);
    vec3 dayCloud = mix(dayShadow, dayLit, smoothstep(0.46, 0.78, density) * 0.76 + sunSilver * 0.24);

    vec3 sunsetShadow = mix(vec3(0.16, 0.075, 0.22), vec3(0.38, 0.12, 0.20), pow(sunAzDot, 1.5));
    vec3 sunsetLit = mix(vec3(1.15, 0.36, 0.16), vec3(2.35, 1.15, 0.34), pow(sunDot, 1.8) * 0.85 + 0.15);
    float rimLight = smoothstep(0.35, 0.85, selfShade) * (0.45 + 0.55 * sunSilver);
    vec3 sunsetCloud = mix(sunsetShadow, sunsetLit, clamp(rimLight, 0.0, 1.0));
    sunsetCloud += vec3(1.6, 0.72, 0.20) * (1.0 - smoothstep(0.47, 0.66, density)) * pow(sunDot, 5.0) * 0.95;

    vec3 nightCloud = mix(skyZLin * 0.95, skyHLin * 0.75, 0.45);
    vec3 litCloud = mix(dayCloud, sunsetCloud, sunsetF);
    vec3 cloudCol = mix(litCloud, nightCloud, clamp(uNightFactor * 1.1, 0.0, 1.0));
    sky = mix(sky, cloudCol, cloudMask * mix(0.78, 0.52, uNightFactor));
  }

  // Twinkling stars (full night sky + faint high-zenith stars emerging at sunset)
  float starVisibility = max(uNightFactor, sunsetF * 0.42 * smoothstep(0.34, 0.76, dir.y));
  if (starVisibility > 0.10 && dir.y > 0.06) {
    vec2 starGrid = floor(dir.xz / (dir.y + 0.24) * 110.0);
    float s = hash21(starGrid);
    if (s > 0.991) {
      float twinkle = 0.60 + 0.40 * sin(uTime * 3.1 + s * 62.0);
      sky += vec3(0.88, 0.92, 1.0) * (1.45 * starVisibility * twinkle * smoothstep(0.06, 0.35, dir.y));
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
uniform float uSunsetFactor;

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
  return pow(max(c, vec3(0.0001)), vec3(1.0 / 2.2));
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
  float bias = max(0.0022 * (1.0 - ndotl), 0.00055);
  float compareZ = proj.z - bias;
  float texel = (uShadowTexelSize > 0.00005) ? uShadowTexelSize : (1.0 / 1024.0);
  float radius = texel * 1.15;

  // Rock-solid fixed symmetric PCF kernel (zero random sin/cos sparkling, smooth & fast on all GPUs)
  float sum = 0.0;
  if (uGraphicsQuality >= 2.5) {
    sum += sampleShadowTap(proj.xy + vec2(-1.0, -1.0) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2( 0.0, -1.0) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2( 1.0, -1.0) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2(-1.0,  0.0) * radius, compareZ);
    sum += sampleShadowTap(proj.xy, compareZ) * 2.0;
    sum += sampleShadowTap(proj.xy + vec2( 1.0,  0.0) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2(-1.0,  1.0) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2( 0.0,  1.0) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2( 1.0,  1.0) * radius, compareZ);
    sum /= 10.0;
  } else {
    sum += sampleShadowTap(proj.xy + vec2(-0.55, -0.55) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2( 0.55, -0.55) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2(-0.55,  0.55) * radius, compareZ);
    sum += sampleShadowTap(proj.xy + vec2( 0.55,  0.55) * radius, compareZ);
    sum *= 0.25;
  }
  float edgeFadeX = smoothstep(0.0, 0.06, proj.x) * (1.0 - smoothstep(0.94, 1.0, proj.x));
  float edgeFadeY = smoothstep(0.0, 0.06, proj.y) * (1.0 - smoothstep(0.94, 1.0, proj.y));
  return mix(1.0, mix(0.46, 1.0, sum), edgeFadeX * edgeFadeY);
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

vec3 sampleEnvRadiance(vec3 R, float roughness, vec3 sunDirN, vec3 sunLin, vec3 skyZLin, vec3 skyHLin, float nightF, float sunsetF) {
  float h = clamp(R.y, -1.0, 1.0);
  vec3 skyDay = mix(skyHLin, skyZLin, pow(clamp(h, 0.0001, 1.0), 0.55));
  float azDot = max(dot(normalize(vec2(R.x, R.z) + vec2(1e-5)), normalize(vec2(sunDirN.x, sunDirN.z) + vec2(1e-5))), 0.0001);
  vec3 sHor = mix(vec3(0.95, 0.25, 0.16), vec3(1.50, 0.52, 0.12), pow(azDot, 2.2) * 0.85);
  vec3 sMid = vec3(0.50, 0.14, 0.28);
  vec3 sZen = vec3(0.04, 0.04, 0.16);
  vec3 skySunset = mix(mix(sHor, sMid, smoothstep(0.02, 0.30, clamp(h, 0.0, 1.0))), sZen, smoothstep(0.20, 0.82, clamp(h, 0.0, 1.0)));
  vec3 skyCol = mix(skyDay, skySunset, sunsetF);
  vec3 groundCol = mix(skyHLin * 0.36, vec3(0.07, 0.065, 0.055), clamp(-h * 2.0, 0.0, 1.0));
  vec3 env = (h >= 0.0) ? skyCol : mix(skyHLin * 0.72, groundCol, clamp(-h * 3.0, 0.0, 1.0));

  // Roughness-broadened sun reflection lobe from skybox
  float sunCos = max(dot(normalize(R), sunDirN), 0.0);
  float lobeExp = mix(110.0, 4.0, clamp(roughness * roughness, 0.0, 1.0));
  float lobeEnergy = mix(1.45, 0.14, roughness) * (1.0 + sunsetF * 0.55);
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
    float n1 = 0.5 + 0.5 * sin(worldXZ.x * 1.15 + worldXZ.y * 0.72);
    float n2 = 0.5 + 0.5 * cos(worldXZ.x * 3.80 - worldXZ.y * 4.10);
    outAlbedo = base * (0.86 + n1 * 0.20 + n2 * 0.08);
    outRough = clamp(mix(baseRough, 0.88 - n2 * 0.10, 0.65), 0.55, 0.96);
    outMetal = 0.0;
    outNormal = normalize(wn + vec3((n2 - 0.5) * 0.10, 0.0, (n1 - 0.5) * 0.10));
  } else if (matType == 1) {
    float grain = fract(sin(dot(floor(worldXZ * 16.0), vec2(12.9898, 78.233))) * 43758.5453);
    float patchN = 0.5 + 0.5 * sin(worldXZ.x * 0.55 + worldXZ.y * 0.42);
    outAlbedo = base * (0.88 + grain * 0.13 + patchN * 0.07);
    outRough = clamp(mix(0.56, 0.80, patchN * 0.65 + grain * 0.35), 0.42, 0.90);
    outMetal = max(baseMetal, 0.04);
    outNormal = normalize(wn + vec3((grain - 0.5) * 0.07, 0.0, (patchN - 0.5) * 0.05));
  } else if (matType == 2) {
    float ripple = sin(worldXZ.y * 4.5 + sin(worldXZ.x * 1.2) * 1.4) * 0.04;
    float grain = fract(sin(dot(floor(worldXZ * 14.0), vec2(12.9898, 78.233))) * 43758.5453) * 0.055;
    outAlbedo = base + vec3(ripple + grain);
    outRough = clamp(0.84 + grain * 0.12, 0.70, 0.96);
    outMetal = 0.0;
  } else if (matType == 3) {
    // Building Stucco & Masonry Walls (fast crisp relief without 4-tap noise2 overhead)
    vec2 wallUv = abs(wn.y) > 0.6 ? wp.xz : (abs(wn.x) > 0.6 ? wp.zy : wp.xy);
    float micro = 0.5 + 0.5 * sin(wallUv.x * 9.5 + wallUv.y * 7.3) * cos(wallUv.x * 4.1 - wallUv.y * 11.2);
    float course = smoothstep(0.90, 0.98, abs(fract(wallUv.y * 0.72) - 0.5) * 2.0);
    outAlbedo = base * (0.93 + micro * 0.10) * (1.0 - course * 0.08);
    outRough = clamp(mix(baseRough, 0.84 + micro * 0.10, 0.55), 0.45, 0.96);
    outMetal = clamp(baseMetal, 0.0, 0.25);
    outNormal = normalize(wn + vec3((micro - 0.5) * 0.06, course * 0.04, (micro - 0.5) * 0.06));
  } else if (matType == 4) {
    // Timber / Gabled Wood Planks
    vec2 pUv = abs(wn.y) > 0.6 ? wp.xz : wp.xy;
    float plank = sin(pUv.x * 11.0 + sin(pUv.y * 2.6) * 0.9);
    float seam = smoothstep(0.92, 1.0, abs(fract(pUv.x * 2.5) - 0.5) * 2.0);
    outAlbedo = base * (0.88 + plank * 0.08) * (1.0 - seam * 0.28);
    outRough = clamp(mix(baseRough, 0.64 + seam * 0.24 - plank * 0.05, 0.65), 0.40, 0.92);
    outMetal = 0.02;
    outNormal = normalize(wn + vec3(seam * 0.08, 0.0, plank * 0.035));
  } else if (matType == 5) {
    // Architectural Floor & Plaza Tiles (polished stone tiles + matte grout)
    vec2 g = abs(fract(worldXZ * 0.85) - 0.5);
    float grout = smoothstep(0.45, 0.50, max(g.x, g.y));
    float speckle = 0.5 + 0.5 * sin(worldXZ.x * 7.8) * cos(worldXZ.y * 6.4);
    outAlbedo = mix(base * (0.94 + speckle * 0.10), base * 0.70, grout * 0.68);
    outRough = clamp(mix(min(baseRough, 0.34), 0.86, grout), 0.18, 0.92);
    outMetal = mix(max(baseMetal, 0.06), 0.0, grout);
  } else if (matType == 7) {
    float leaf = 0.5 + 0.5 * sin(wp.x * 4.3 + wp.y * 2.8) * cos(wp.z * 4.1 - wp.y * 1.9);
    float bladeTip = clamp(vUv.y, 0.0, 1.0);
    outAlbedo = base * (0.86 + leaf * 0.22 + bladeTip * 0.14);
    outRough = clamp(0.68 + leaf * 0.12, 0.50, 0.90);
    outMetal = 0.0;
  } else if (matType == 11) {
    // Architectural Slate / Brushed Metal Panels / Structural Steel
    vec2 panelUv = abs(wn.y) > 0.6 ? wp.xz : (abs(wn.x) > 0.6 ? wp.zy : wp.xy);
    float brush = 0.5 + 0.5 * sin(panelUv.y * 24.0 + panelUv.x * 3.1);
    float seam = smoothstep(0.94, 1.0, abs(fract(panelUv.x * 0.5) - 0.5) * 2.0);
    outAlbedo = base * (0.94 + brush * 0.08) * (1.0 - seam * 0.14);
    outRough = clamp(baseRough + (brush - 0.5) * 0.08 + seam * 0.18, 0.12, 0.94);
    outMetal = clamp(baseMetal * (1.0 - seam * 0.35), 0.0, 1.0);
  } else if (matType == 13) {
    float weave = sin(vUv.x * 90.0) * sin(vUv.y * 90.0) * 0.022;
    outAlbedo = base * (1.0 + weave);
  } else if (matType == 14) {
    // Free Fire Bermuda-style Olive Grass + Warm Mitti Soil + Hillside Streaks on BOTH Maps
    float macro = noise2(worldXZ * 0.055);
    float mid = noise2(worldXZ * 0.24);
    float micro = noise2(worldXZ * 0.72);
    float detail = (uGraphicsQuality >= 0.5) ? noise2(worldXZ * 2.1) : micro;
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

    float grassBlend = smoothstep(-0.85, 0.12, alt);
    vec3 col = mix(sandCol, grassCol, grassBlend);
    float terrainRough = mix(0.86, grassRough, grassBlend);

    // Coastal cliff/beach rising boldly above the -2.4m ocean waterline
    float dryFactor = smoothstep(-2.45, -1.65, alt);
    col = mix(vec3(0.32, 0.36, 0.31), col, dryFactor);
    terrainRough = mix(0.36, terrainRough, dryFactor);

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

  if (uHdTexture > 0.5 && uGraphicsQuality >= 1.5) {
    float camD = length(uCamPos - wp);
    float hdFade = 1.0 - smoothstep(14.0, 48.0, camD);
    if (hdFade > 0.02) {
      float hdA = noise2(worldXZ * 6.5 + vec2(wp.y * 2.5, -wp.y * 2.0));
      float hdB = noise2(worldXZ * 11.0 - vec2(wp.y * 1.5, wp.y * 3.0));
      float grain = (hdA * 0.65 + hdB * 0.35) - 0.5;
      outAlbedo = clamp(outAlbedo * (1.0 + grain * 0.10 * hdFade), vec3(0.02), vec3(1.0));
      outRough = clamp(outRough - grain * 0.07 * hdFade, 0.06, 0.96);
      outNormal = normalize(outNormal + vec3((hdA - 0.5) * 0.09 * hdFade, 0.0, (hdB - 0.5) * 0.09 * hdFade));
    }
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

    float rockMask = clamp(smoothstep(0.82, 0.48, slope) + smoothstep(10.5, 22.0, alt) * 0.55, 0.0, 1.0);
    surfaceCol = mix(surfaceCol, realPhoto * vec3(0.95, 0.92, 0.85), rockMask * 0.72);
    // Warm beach lip (-2.4m .. -0.3m) and damp shoreline edge below -2.0m
    float beachBand = (1.0 - smoothstep(-0.65, 0.15, alt)) * smoothstep(-2.65, -1.85, alt);
    surfaceCol = mix(surfaceCol, vec3(0.74, 0.67, 0.50), beachBand * 0.65);
    float dryFactor = smoothstep(-2.45, -1.65, alt);
    surfaceCol = mix(realPhoto * vec3(0.56, 0.60, 0.56), surfaceCol, dryFactor);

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
  float sunsetF = clamp(uSunsetFactor, 0.0, 1.0);
  vec3 envRad = sampleEnvRadiance(R, roughness, L, sunLin, skyZLin, skyHLin, uNightFactor, sunsetF);
  float envSpecWeight = (uMaterialType == 10) ? (1.18 + sunsetF * 0.38) : mix(0.76, 0.16, roughness * roughness) * (1.0 + sunsetF * 0.25);
  vec3 ambientSpec = F_env * envRad * envSpecWeight * mix(0.50, 1.0, shadow * 0.4 + 0.6);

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

  // Crystal-clear panoramic coastal horizon with minimal haze so entire map stays sharp HD
  float distCam = length(uCamPos - vWorldPos);
  float fogD = distCam * 0.00042;
  float fog = 1.0 - exp(-(fogD * fogD));
  float viewSunCos = max(dot(-V, L), 0.0);
  vec3 fogColorLin = mix(skyHLin * 0.96, skyZLin * 0.84, 0.18) + sunLin * pow(viewSunCos, 6.0) * 0.10 * (1.0 - uNightFactor * 0.6);
  colorLin = mix(colorLin, fogColorLin, clamp(fog, 0.0, 0.32));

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
  float amp = uWaveAmp * (1.0 + uWeatherStorm * 0.65) * 0.45;
  float w1 = sin(wp.x * 0.09 + uTime * 1.4) * cos(wp.z * 0.08 + uTime * 1.1);
  float w2 = sin((wp.x + wp.z) * 0.18 - uTime * 1.8);
  wp.y += (w1 * 0.14 + w2 * 0.06) * amp;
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
uniform float uSunsetFactor;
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
  return pow(max(c, vec3(0.0001)), vec3(1.0 / 2.2));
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
  float distCam = length(uCamPos - vWorldPos);
  // Smoothly fade high-frequency ripple normals at aerial altitude to eliminate moire stripes/grids
  float waveDetail = (1.0 - smoothstep(65.0, 260.0, distCam)) * (1.0 + uWeatherStorm * 0.55);
  float broadWave = (1.0 - smoothstep(180.0, 720.0, distCam));
  float nx = (cos(vWorldPos.x * 0.16 + uTime * 1.3) * 0.055 * broadWave) +
    (sin((vWorldPos.x - vWorldPos.z) * 0.75 + uTime * 2.2) * 0.065 * waveDetail);
  float nz = (sin(vWorldPos.z * 0.14 + uTime * 1.1) * 0.055 * broadWave) +
    (cos((vWorldPos.x + vWorldPos.z) * 0.72 - uTime * 1.9) * 0.065 * waveDetail);

  float rip = rippleRing(vWorldPos.xz, uRipple0) + rippleRing(vWorldPos.xz, uRipple1) + rippleRing(vWorldPos.xz, uRipple2);
  nx += rip * 0.18 * sin(vWorldPos.x * 1.8 + uTime * 5.0);
  nz += rip * 0.18 * cos(vWorldPos.z * 1.8 + uTime * 5.0);

  vec3 N = normalize(vec3(nx, 1.0, nz));
  vec3 V = normalize(uCamPos - vWorldPos);
  vec3 L = normalize(uSunDir);
  vec3 R = reflect(-V, N);

  vec3 skyZLin = toLinear(uSkyZenith);
  vec3 skyHLin = toLinear(uSkyHorizon);
  vec3 sunLin = toLinear(uSunColor);

  float NdotV = max(dot(N, V), 0.001);
  float sunsetF = clamp(uSunsetFactor, 0.0, 1.0);
  float fresnel = 0.03 + 0.92 * pow(max(1.0 - NdotV, 0.0001), mix(4.2, 3.6, sunsetF));
  vec3 skyReflectDay = mix(skyHLin, skyZLin, pow(clamp(R.y, 0.0001, 1.0), 0.60));
  float refAzDot = max(dot(normalize(vec2(R.x, R.z) + vec2(1e-5)), normalize(vec2(L.x, L.z) + vec2(1e-5))), 0.0001);
  vec3 refHor = mix(vec3(0.96, 0.26, 0.17), vec3(1.55, 0.56, 0.12), pow(refAzDot, 2.2) * 0.88);
  vec3 refMid = vec3(0.52, 0.15, 0.29);
  vec3 refZen = vec3(0.035, 0.04, 0.155);
  vec3 skyReflectSunset = mix(mix(refHor, refMid, smoothstep(0.02, 0.28, clamp(R.y, 0.0, 1.0))), refZen, smoothstep(0.18, 0.80, clamp(R.y, 0.0, 1.0)));
  skyReflectSunset += vec3(1.35, 0.52, 0.12) * exp(-abs(R.y) * 5.2) * pow(refAzDot, 3.2) * 0.65;
  vec3 skyReflect = mix(skyReflectDay, skyReflectSunset, sunsetF) + vec3(uLightning * 0.65);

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
      // Smooth organic radial coastal distance for Nextera (zero rectangular box lagoons inside the island!)
      float ang = atan(vWorldPos.z, vWorldPos.x);
      float coastR = 548.0 + sin(ang * 3.0 + 0.6) * 24.0 + cos(ang * 4.0 - 0.9) * 18.0;
      distIsland = length(vWorldPos.xz) - coastR;
    }
    float shallow = 1.0 - smoothstep(-10.0, 115.0, distIsland);
    float shoreFoam = (1.0 - smoothstep(0.0, 5.5, abs(distIsland))) * (0.35 + 0.25 * sin(uTime * 2.1 + vWorldPos.x * 0.08));
    // Rich deep-sea blue transitioning smoothly into calm coastal turquoise near the island cliffs
    baseWater = mix(vec3(0.012, 0.075, 0.165), vec3(0.028, 0.30, 0.42), shallow);
    vec3 foamTint = mix(vec3(0.55, 0.78, 0.88), vec3(1.05, 0.72, 0.48), sunsetF * 0.72);
    baseWater += foamTint * clamp(shoreFoam * 0.55, 0.0, 0.30);
  }

  vec3 H = normalize(L + V);
  float NdotH = max(dot(N, H), 0.0001);
  float sparkleTight = pow(NdotH, 210.0) * (1.45 - uWeatherStorm * 0.65) * (0.30 + 0.70 * waveDetail);
  float glitterPath = pow(NdotH, 28.0) * (0.32 + 0.85 * sunsetF) * (1.0 - uWeatherStorm * 0.70);
  float sparkle = sparkleTight + glitterPath;
  vec3 colorLin = mix(baseWater, skyReflect, clamp(fresnel * mix(0.68, 0.82, sunsetF) + 0.08, 0.0, 0.88));
  colorLin += mix(sunLin, vec3(1.9, 0.88, 0.28), sunsetF * 0.65) * sparkle;
  colorLin += vec3(0.62, 0.86, 1.0) * clamp(rip * 0.45, 0.0, 0.55);

  // Seamless atmospheric horizon mist starting well outside the island edge
  float fogD = distCam * 0.00078;
  float fog = smoothstep(380.0, 1480.0, distCam) * 0.72 + (1.0 - exp(-(fogD * fogD))) * 0.28;
  vec3 fogColorLin = mix(skyHLin * 0.92, skyZLin * 0.82, 0.22);
  colorLin = mix(colorLin, fogColorLin, clamp(fog, 0.0, 0.86));

  vec3 mapped = acesFilmicToneMap(colorLin * 0.88);
  gl_FragColor = vec4(toSrgb(mapped), uIsOcean > 0.5 ? 0.98 : 0.84);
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
            "  gl_FragColor = vec4(toSrgb(mapped), uIsOcean > 0.5 ? 0.98 : 0.84);\n}",
            "  gl_FragColor = vec4(toSrgb(mapped), uIsOcean > 0.5 ? 0.98 : 0.84);\n  if (uLogDepthBufFC > 0.0) {\n    gl_FragDepthEXT = log2(max(1e-6, vFragDepth)) * uLogDepthBufFC * 0.5;\n  }\n}",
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
    albedo = mix(sand, grass, clamp((vWorldPos.y + 0.90) * 1.15, 0.0, 1.0));
  }

  float fragAlpha = uAlpha;
  if (uUseBaseTex > 0.5) {
    if (uMaterialType == 14) {
      vec3 texA = texture2D(uBaseTex, vWorldPos.xz * 0.145).rgb;
      vec3 texB = texture2D(uBaseTex, vec2(vWorldPos.x * 0.036 - vWorldPos.z * 0.021, vWorldPos.x * 0.021 + vWorldPos.z * 0.036)).rgb;
      vec3 realPhoto = clamp(mix(texA, texB, 0.36) * 1.48, vec3(0.06), vec3(0.98));
      albedo = mix(realPhoto * vec3(1.04, 0.91, 0.72), realPhoto * vec3(0.76, 0.90, 0.52), clamp((vWorldPos.y + 0.85) * 1.05, 0.0, 1.0));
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
  float fog = clamp(distCam * 0.00065, 0.0, 0.55);
  lit = mix(lit, uSkyHorizon * 0.92, fog);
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
  float fog = clamp(distCam * 0.00065, 0.0, 0.58);
  col = mix(col, uSkyHorizon * 0.88, fog);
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
  return pow(max(c, vec3(0.0001)), vec3(1.0 / 2.2));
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
  float fogD = distCam * 0.00072;
  float fog = 1.0 - exp(-(fogD * fogD));
  float viewSunCos = max(dot(-V, L), 0.0);
  vec3 fogColorLin = mix(skyHLin * 0.95, skyZLin * 0.80, 0.18) + sunLin * pow(viewSunCos, 6.0) * 0.12 * (1.0 - uNightFactor * 0.6);
  colorLin = mix(colorLin, fogColorLin, clamp(fog, 0.0, 0.58));

  float exposure = (uToneMappingExposure > 0.01) ? uToneMappingExposure : 1.0;
  vec3 mapped = acesFilmicToneMap(colorLin * exposure);
  float luma = dot(mapped, vec3(0.2126, 0.7152, 0.0722));
  mapped = clamp(mix(vec3(luma), mapped, 1.08), 0.0, 1.0);
  outColor = vec4(toSrgb(mapped), 1.0);
${if (useLogDepth) "  if (uLogDepthBufFC > 0.0) {\n    gl_FragDepth = log2(max(1e-6, vFragDepth)) * uLogDepthBufFC * 0.5;\n  }" else ""}
}
"""

  const val SUN_FLARE_VERTEX =
    """attribute vec3 aPos;
attribute vec2 aUv;
varying vec2 vUv;
void main() {
  vUv = aUv;
  gl_Position = vec4(aPos.xy, 0.0, 1.0);
}
"""

  const val SUN_FLARE_FRAGMENT =
    """#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform vec2 uSunScreenPos;
uniform float uAspect;
uniform float uIntensity;
uniform float uSunsetFactor;
uniform vec3 uSunColor;

float hexBokeh(vec2 p, float r) {
  p = abs(p);
  float d = max(dot(p, vec2(0.866025, 0.5)), p.y);
  return 1.0 - smoothstep(r * 0.72, r, d);
}

float softGhost(vec2 uv, vec2 pos, float aspect, float radius, float soft) {
  vec2 d = uv - pos;
  d.x *= aspect;
  float len = length(d);
  return smoothstep(radius + soft, radius * 0.15, len);
}

float softRing(vec2 uv, vec2 pos, float aspect, float radius, float width) {
  vec2 d = uv - pos;
  d.x *= aspect;
  float band = abs(length(d) - radius);
  return exp(-(band * band) / max(width * width, 0.00001));
}

void main() {
  if (uIntensity <= 0.002) {
    gl_FragColor = vec4(0.0);
    return;
  }
  vec2 toSun = vUv - uSunScreenPos;
  vec2 toSunA = vec2(toSun.x * uAspect, toSun.y);
  float dist = length(toSunA);

  vec3 warmGold = mix(uSunColor, vec3(1.0, 0.56, 0.22), uSunsetFactor * 0.75);
  vec3 coreGlow = mix(vec3(1.0, 0.96, 0.88), vec3(1.0, 0.82, 0.52), uSunsetFactor * 0.55);

  // 1. Real-time multi-falloff HDR solar bloom (crisp center, dreamy golden outer veil)
  float bloomTight = exp(-dist * dist * 46.0) * 0.62;
  float bloomMid = exp(-dist * 5.2) * 0.34;
  float bloomWide = exp(-dist * 2.1) * mix(0.08, 0.20, uSunsetFactor);
  vec3 col = coreGlow * bloomTight + warmGold * (bloomMid + bloomWide);

  // 2. Subtle cinema horizontal anamorphic lens streak
  float streakY = exp(-abs(toSun.y) * mix(52.0, 38.0, uSunsetFactor));
  float streakX = exp(-abs(toSun.x) * mix(3.8, 2.2, uSunsetFactor));
  float anamorphic = streakY * streakX * mix(0.20, 0.44, uSunsetFactor);
  col += mix(vec3(0.72, 0.86, 1.0), vec3(1.0, 0.58, 0.26), uSunsetFactor * 0.75) * anamorphic;

  // 3. Diagonal optical sun star spikes (very soft, cinematic)
  float ang = atan(toSunA.y, toSunA.x);
  float spike = pow(abs(cos(ang * 3.0)), 22.0) * exp(-dist * 6.5) * 0.16;
  col += warmGold * spike;

  // 4. Multi-ghost optical lens flare mirrored through screen center (0.5, 0.5)
  vec2 center = vec2(0.5, 0.5);
  vec2 axis = center - uSunScreenPos;
  float edgeFade = clamp(1.0 - length(axis) * 0.65, 0.15, 1.0);
  float ghostScale = mix(0.45, 1.0, uSunsetFactor) * edgeFade;

  // Ghost 1: Warm amber disc
  vec2 g1Pos = uSunScreenPos + axis * 0.68;
  col += vec3(1.0, 0.62, 0.26) * softGhost(vUv, g1Pos, uAspect, 0.045, 0.032) * 0.13 * ghostScale;

  // Ghost 2: Rose-gold hexagonal bokeh
  vec2 g2Pos = uSunScreenPos + axis * 1.12;
  vec2 g2d = vUv - g2Pos;
  g2d.x *= uAspect;
  col += vec3(1.0, 0.44, 0.34) * hexBokeh(g2d, 0.072) * 0.085 * ghostScale;

  // Ghost 3: Crisp optical ring halo
  vec2 g3Pos = uSunScreenPos + axis * 1.56;
  col += vec3(0.45, 0.85, 1.0) * softRing(vUv, g3Pos, uAspect, 0.088, 0.011) * 0.095 * ghostScale;
  col += vec3(1.0, 0.64, 0.32) * softRing(vUv, g3Pos, uAspect, 0.096, 0.008) * 0.065 * ghostScale;

  // Ghost 4: Soft cyan-gold counter dot
  vec2 g4Pos = uSunScreenPos + axis * 1.94;
  col += vec3(0.52, 0.90, 0.88) * softGhost(vUv, g4Pos, uAspect, 0.028, 0.020) * 0.11 * ghostScale;

  // Ghost 5: Large dreamy warm halo near far edge
  vec2 g5Pos = uSunScreenPos + axis * 2.32;
  col += vec3(1.0, 0.50, 0.24) * softRing(vUv, g5Pos, uAspect, 0.145, 0.024) * 0.065 * ghostScale;

  // Softly fade near very edges of viewport to prevent hard frame cutoffs
  vec3 outCol = clamp(col * uIntensity, 0.0, 1.0);
  gl_FragColor = vec4(outCol, 1.0);
}
"""
}
