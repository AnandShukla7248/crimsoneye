precision highp float;

varying vec2 vUv;

uniform vec2 uResolution;
uniform float uTime;
uniform vec2 uGaze;
uniform float uBlink;
uniform float uPupilDilation;
uniform float uEyeGlow;
uniform float uGlitchIntensity;
uniform float uMicroGlitch;
uniform float uLongPressCharge;
uniform float uZoom;
uniform float uRedFlash;
uniform float uHorrorPulse;
uniform float uBatterySaving;
uniform float uLightMode;
uniform float uIrisFrom;
uniform float uIrisTo;
uniform float uIrisBlend;
uniform float uProximity;

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float noise2D(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbmLow(vec2 p) {
    float value = 0.0;
    float amp = 0.5;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 3; i++) {
        value += amp * noise2D(p);
        p = rot * p * 2.02 + vec2(9.4, 13.2);
        amp *= 0.5;
    }
    return value;
}

void getIrisPaletteEs2(
    float fIdx,
    out vec3 cryptCol,
    out vec3 baseCol,
    out vec3 collaretteCol,
    out vec3 glowCol
) {
    if (fIdx > 3.5) {
        cryptCol = vec3(0.072, 0.082, 0.098);
        baseCol = vec3(0.52, 0.57, 0.63);
        collaretteCol = vec3(0.80, 0.86, 0.92);
        glowCol = vec3(0.55, 0.64, 0.75);
    } else if (fIdx > 2.5) {
        cryptCol = vec3(0.016, 0.074, 0.036);
        baseCol = vec3(0.16, 0.56, 0.27);
        collaretteCol = vec3(0.59, 0.66, 0.19);
        glowCol = vec3(0.16, 0.60, 0.27);
    } else if (fIdx > 1.5) {
        cryptCol = vec3(0.065, 0.016, 0.115);
        baseCol = vec3(0.54, 0.23, 0.80);
        collaretteCol = vec3(0.81, 0.59, 0.97);
        glowCol = vec3(0.54, 0.22, 0.84);
    } else if (fIdx > 0.5) {
        cryptCol = vec3(0.016, 0.062, 0.148);
        baseCol = vec3(0.32, 0.75, 0.96);
        collaretteCol = vec3(0.72, 0.95, 1.00);
        glowCol = vec3(0.24, 0.72, 0.98);
    } else {
        cryptCol = vec3(0.065, 0.009, 0.012);
        baseCol = vec3(0.62, 0.062, 0.048);
        collaretteCol = vec3(0.80, 0.21, 0.082);
        glowCol = vec3(0.68, 0.075, 0.055);
    }
}

float fineCapillaries(vec2 p, float t) {
    vec2 warp = vec2(
        fbmLow(p * 1.6 + vec2(t * 0.018, -t * 0.014)),
        fbmLow(p * 1.6 + vec2(-t * 0.015, t * 0.020) + 4.8)
    );
    vec2 q = p + (warp - 0.5) * 0.90;
    float r1 = 1.0 - abs(noise2D(q * 3.8) * 2.0 - 1.0);
    float v1 = pow(clamp(r1, 0.0, 1.0), 18.0);
    float r2 = 1.0 - abs(noise2D(q * 7.2 + vec2(5.1, 2.4)) * 2.0 - 1.0);
    float v2 = pow(clamp(r2, 0.0, 1.0), 22.0) * 0.72;
    return clamp(v1 + v2, 0.0, 1.0);
}

vec3 rotateEye(vec3 v, vec2 gaze) {
    float cy = cos(-gaze.x);
    float sy = sin(-gaze.x);
    vec3 r1 = vec3(cy * v.x + sy * v.z, v.y, -sy * v.x + cy * v.z);
    float cx = cos(gaze.y);
    float sx = sin(gaze.y);
    return vec3(r1.x, cx * r1.y - sx * r1.z, sx * r1.y + cx * r1.z);
}

void main() {
    float minDim = max(1.0, min(uResolution.x, uResolution.y));
    vec2 sp = (gl_FragCoord.xy - 0.5 * uResolution) / minDim * 2.0;
    float lm = clamp(uLightMode, 0.0, 1.0);

    vec3 cA, bA, coA, gA;
    vec3 cB, bB, coB, gB;
    getIrisPaletteEs2(uIrisFrom, cA, bA, coA, gA);
    getIrisPaletteEs2(uIrisTo, cB, bB, coB, gB);
    float bt = clamp(uIrisBlend, 0.0, 1.0);
    float be = bt * bt * (3.0 - 2.0 * bt);
    vec3 irisCryptCol = mix(cA, cB, be);
    vec3 irisBaseCol = mix(bA, bB, be);
    vec3 irisCollaretteCol = mix(coA, coB, be);
    vec3 irisGlowCol = mix(gA, gB, be);

    float tension = clamp(uLongPressCharge + uHorrorPulse * 0.85, 0.0, 1.0);
    float activeGlitch = clamp((uMicroGlitch + pow(uLongPressCharge, 1.8) * 0.88 + uHorrorPulse * 0.5) * uGlitchIntensity, 0.0, 1.4);

    if (activeGlitch > 0.02) {
        float tStep = floor(uTime * 20.0);
        float bandId = floor(sp.y * 14.0);
        float trig = step(0.75 - activeGlitch * 0.2, hash21(vec2(bandId, tStep)));
        sp.x += (hash21(vec2(bandId + 11.1, tStep)) - 0.5) * 0.19 * activeGlitch * trig;
    }

    vec2 zp = sp / max(1.0, uZoom);
    vec3 ro = vec3(0.0, 0.0, 2.34);
    vec3 rd = normalize(vec3(zp, -1.80));
    float b = dot(ro, rd);
    float c = dot(ro, ro) - 0.74 * 0.74;
    float disc = b * b - c;

    float lidHalfW = 0.84;
    float xNorm = clamp(zp.x / lidHalfW, -1.35, 1.35);
    float canthalTilt = 0.032 * clamp(xNorm, -1.0, 1.0);
    float upperX = clamp((xNorm + 0.08) / 1.06, -1.2, 1.2);
    float lowerX = clamp((xNorm - 0.10) / 1.06, -1.2, 1.2);
    float upperArch = pow(max(0.0, 1.0 - upperX * upperX * 0.90), 0.64);
    float lowerArch = pow(max(0.0, 1.0 - lowerX * lowerX * 0.90), 0.72);
    float cornerSpan = pow(max(0.0, 1.0 - xNorm * xNorm * 0.94), 0.52);

    float gazeLidFollow = clamp(uGaze.y * 0.15, -0.065, 0.065);
    float openAmount = clamp(1.0 - uBlink, 0.0, 1.0);
    float openEase = openAmount * openAmount * (3.0 - 2.0 * openAmount);

    float closedSeamY = (-0.19 * cornerSpan) + canthalTilt + gazeLidFollow * 0.35;
    float widenEs2 = clamp(tension + clamp(uProximity, 0.0, 1.0) * 0.90, 0.0, 1.15);
    float upperLidY = mix(closedSeamY, (0.41 + widenEs2 * 0.082) * upperArch * (0.45 + 0.55 * cornerSpan) + canthalTilt + gazeLidFollow, openEase);
    float lowerLidY = mix(closedSeamY, -(0.35 + widenEs2 * 0.052) * lowerArch * (0.45 + 0.55 * cornerSpan) + canthalTilt + gazeLidFollow * 0.42, openEase);

    float distUpper = upperLidY - zp.y;
    float distLower = zp.y - lowerLidY;
    float eyeMask = smoothstep(-0.012, 0.012, min(distUpper, distLower)) * step(0.002, openEase);

    vec3 bgCol = mix(vec3(0.015, 0.012, 0.017), vec3(0.84, 0.87, 0.90), lm);
    float socketOval = length(vec2(zp.x * 0.80, (zp.y - 0.02) * 1.12));
    float skinVis = smoothstep(1.36, 0.42, socketOval);
    float upperCrease = exp(-pow((zp.y - (upperLidY + 0.13 * upperArch)) * 14.0, 2.0)) * smoothstep(1.0, 0.18, abs(xNorm));
    vec3 skinBase = mix(vec3(0.056, 0.040, 0.044), vec3(0.66, 0.61, 0.62), lm);
    vec3 skinCol = skinBase * (1.0 - upperCrease * mix(0.55, 0.44, lm)) + vec3(0.32, 0.038, 0.05) * uRedFlash * skinVis;
    vec3 finalCol = mix(bgCol, skinCol, skinVis);

    if (disc > 0.0 && eyeMask > 0.001) {
        vec3 hitPos = ro + rd * (-b - sqrt(disc));
        vec3 N = normalize(hitPos);
        vec3 V = normalize(ro - hitPos);
        vec3 eyeN = rotateEye(N, uGaze);
        vec3 viewLocal = rotateEye(V, uGaze);

        float irisRadius = 0.425;
        float corneaMask = smoothstep(irisRadius + 0.07, irisRadius - 0.03, length(eyeN.xy));
        vec2 irisCoord = eyeN.xy - viewLocal.xy * (0.055 * corneaMask);
        float r = length(irisCoord);
        float theta = atan(irisCoord.y, irisCoord.x);
        float pupilR = clamp(mix(0.112, 0.258, uPupilDilation), 0.092, 0.285);

        vec3 scleraCol = mix(vec3(0.83, 0.79, 0.77), vec3(0.65, 0.51, 0.50), smoothstep(irisRadius, 0.95, r) * 0.74);
        float veins = fineCapillaries(eyeN.xy * 2.45, uTime) * smoothstep(irisRadius + 0.02, irisRadius + 0.34, r);
        scleraCol = mix(scleraCol, vec3(0.54, 0.10, 0.11), clamp(veins * (0.58 + 0.42 * tension), 0.0, 0.76));

        float irisNormR = clamp((r - pupilR) / max(0.001, irisRadius - pupilR), 0.0, 1.0);
        float fibers = fbmLow(vec2(theta * 14.0, irisNormR * 3.0)) * 0.65 + noise2D(vec2(theta * 36.0, irisNormR * 6.0)) * 0.35;
        float collarette = exp(-pow((irisNormR - 0.33) * 10.0, 2.0));
        vec3 irisCol = mix(irisCryptCol, irisBaseCol, smoothstep(0.18, 0.85, fibers));
        irisCol = mix(irisCol, irisCollaretteCol, collarette * fibers * 0.62);
        irisCol = mix(irisCol, irisCryptCol * 0.75, smoothstep(0.75, 0.98, irisNormR) * 0.85);

        float irisMask = smoothstep(irisRadius + 0.020, irisRadius - 0.016, r);
        float pupilEdge = smoothstep(pupilR + 0.012, pupilR - 0.008, r);

        vec3 albedo = mix(scleraCol, irisCol, irisMask);
        albedo = mix(albedo, vec3(0.009, 0.006, 0.008), pupilEdge);

        vec2 carunclePos = vec2((xNorm + 0.86) * 3.1, (zp.y - canthalTilt + 0.015) * 4.6);
        float caruncleMask = smoothstep(1.05, 0.25, length(carunclePos)) * smoothstep(-0.56, -0.78, xNorm);
        albedo = mix(albedo, vec3(0.34, 0.11, 0.12), caruncleMask * 0.90);

        vec3 keyDir = normalize(vec3(-0.44, 0.62, 0.72));
        float diff = clamp((dot(N, keyDir) + 0.40) / 1.40, 0.0, 1.0);
        vec3 litEye = albedo * (0.18 + 0.84 * diff);
        litEye += irisGlowCol * irisMask * (1.0 - pupilEdge) * uEyeGlow * 0.22;
        litEye *= mix(0.24, 1.0, smoothstep(0.0, 0.18, distUpper)) * mix(0.55, 1.0, smoothstep(0.0, 0.08, distLower));

        vec3 corneaN = normalize(N + eyeN * (0.20 * corneaMask));
        vec3 H1 = normalize(keyDir + V);
        float spec = pow(max(dot(corneaN, H1), 0.0), 180.0) * 0.88;
        litEye += vec3(0.98, 0.95, 0.93) * spec * smoothstep(0.01, 0.08, distUpper);

        float meniscus = exp(-pow((distLower - 0.011) * 90.0, 2.0)) * smoothstep(0.92, 0.12, abs(xNorm)) * openEase;
        litEye += vec3(0.86, 0.78, 0.78) * meniscus * 0.22;

        finalCol = mix(finalCol, litEye, eyeMask);
    }

    float irisHalo = exp(-length(zp) * 3.4) * openEase * (1.0 - lm * 0.75);
    finalCol += irisGlowCol * irisHalo * uEyeGlow * 0.14;
    finalCol += vec3(0.30, 0.018, 0.028) * uRedFlash * exp(-length(zp) * 1.2);
    finalCol = clamp(finalCol, 0.0, 1.0);

    gl_FragColor = vec4(finalCol, 1.0);
}
