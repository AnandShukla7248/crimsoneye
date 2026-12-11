#version 300 es
precision highp float;

in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform vec2 uGaze;              // Normalized yaw/pitch in radians (-0.52..0.52, -0.40..0.40)
uniform float uBlink;            // 0.0 = fully open, 1.0 = fully closed
uniform float uPupilDilation;    // 0.0..1.0 normalized dilation
uniform float uEyeGlow;          // 0.0..2.0 restrained iris subsurface glow
uniform float uGlitchIntensity;  // 0.0..1.5 user glitch multiplier
uniform float uMicroGlitch;      // 0.0..1.0 transient organic glitch burst
uniform float uLongPressCharge;  // 0.0..1.0 2-second hold charge
uniform float uZoom;             // 1.0..1.92 camera zoom (jump-scare climax)
uniform float uRedFlash;         // 0.0..1.0 signature crimson double-tap illumination
uniform float uHorrorPulse;      // 0.0..1.0 optional idle horror tension
uniform float uBatterySaving;    // 0.0 = full quality, 1.0 = battery-saving
uniform float uLightMode;        // 0.0 = Dark Mode (obsidian), 1.0 = Light Mode (cool porcelain)
uniform float uIrisFrom;         // 0..4 source iris palette index
uniform float uIrisTo;           // 0..4 target iris palette index
uniform float uIrisBlend;        // 0..1 smooth transition progress
uniform float uProximity;        // 0..1 close-range proximity wide-eyed alertness

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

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

float fbm(vec2 p) {
    float value = 0.0;
    float amp = 0.5;
    mat2 rot = mat2(0.80, 0.60, -0.60, 0.80);
    for (int i = 0; i < 4; i++) {
        value += amp * noise2D(p);
        p = rot * p * 2.03 + vec2(17.1, 31.7);
        amp *= 0.5;
    }
    return value;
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

// Five realistic biological iris stroma palettes:
// 0 = Crimson Red, 1 = Icy Blue, 2 = Purple, 3 = Emerald Green, 4 = Silver Grey
void getIrisPalette(
    int idx,
    out vec3 cryptCol,
    out vec3 baseCol,
    out vec3 brightCol,
    out vec3 collaretteCol,
    out vec3 limbalCol,
    out vec3 glowCol
) {
    if (idx == 1) {
        // Icy Blue (Gojo-inspired brilliant crystal blue with deep azure fibres & cyan highlights)
        cryptCol      = vec3(0.016, 0.062, 0.148);
        baseCol       = vec3(0.065, 0.305, 0.610);
        brightCol     = vec3(0.340, 0.770, 0.975);
        collaretteCol = vec3(0.720, 0.955, 1.000);
        limbalCol     = vec3(0.014, 0.055, 0.130);
        glowCol       = vec3(0.240, 0.720, 0.980);
    } else if (idx == 2) {
        // Purple (Rich violet stroma with dark purple fibres & lavender highlights)
        cryptCol      = vec3(0.065, 0.016, 0.115);
        baseCol       = vec3(0.285, 0.082, 0.465);
        brightCol     = vec3(0.565, 0.240, 0.815);
        collaretteCol = vec3(0.815, 0.595, 0.975);
        limbalCol     = vec3(0.048, 0.014, 0.088);
        glowCol       = vec3(0.540, 0.220, 0.840);
    } else if (idx == 3) {
        // Emerald Green (Doctor Doom-inspired natural emerald with dark green fibres & golden-green details)
        cryptCol      = vec3(0.016, 0.074, 0.036);
        baseCol       = vec3(0.058, 0.295, 0.145);
        brightCol     = vec3(0.165, 0.575, 0.275);
        collaretteCol = vec3(0.595, 0.665, 0.195);
        limbalCol     = vec3(0.014, 0.058, 0.030);
        glowCol       = vec3(0.155, 0.610, 0.275);
    } else if (idx == 4) {
        // Silver Grey (Silver-grey stroma with charcoal fibres & subtle icy highlights)
        cryptCol      = vec3(0.072, 0.082, 0.098);
        baseCol       = vec3(0.245, 0.272, 0.312);
        brightCol     = vec3(0.555, 0.605, 0.665);
        collaretteCol = vec3(0.805, 0.865, 0.925);
        limbalCol     = vec3(0.050, 0.058, 0.072);
        glowCol       = vec3(0.550, 0.640, 0.750);
    } else {
        // Crimson Red (Original Crimson Eye identity: obsidian-crimson crypts & blood-amber collarette)
        cryptCol      = vec3(0.065, 0.009, 0.012);
        baseCol       = vec3(0.340, 0.028, 0.032);
        brightCol     = vec3(0.620, 0.062, 0.048);
        collaretteCol = vec3(0.800, 0.210, 0.082);
        limbalCol     = vec3(0.042, 0.012, 0.016);
        glowCol       = vec3(0.680, 0.075, 0.055);
    }
}

void getBlendedIrisPalette(
    out vec3 cryptCol,
    out vec3 baseCol,
    out vec3 brightCol,
    out vec3 collaretteCol,
    out vec3 limbalCol,
    out vec3 glowCol
) {
    int idxA = int(floor(uIrisFrom + 0.5));
    int idxB = int(floor(uIrisTo + 0.5));

    vec3 cA, bA, brA, coA, lA, gA;
    getIrisPalette(idxA, cA, bA, brA, coA, lA, gA);

    float t = clamp(uIrisBlend, 0.0, 1.0);
    if (idxA == idxB || t <= 0.0001) {
        cryptCol = cA; baseCol = bA; brightCol = brA;
        collaretteCol = coA; limbalCol = lA; glowCol = gA;
        return;
    }

    vec3 cB, bB, brB, coB, lB, gB;
    getIrisPalette(idxB, cB, bB, brB, coB, lB, gB);

    float e = t * t * (3.0 - 2.0 * t);
    cryptCol      = mix(cA, cB, e);
    baseCol       = mix(bA, bB, e);
    brightCol     = mix(brA, brB, e);
    collaretteCol = mix(coA, coB, e);
    limbalCol     = mix(lA, lB, e);
    glowCol       = mix(gA, gB, e);
}

// Fine, tapering biological sclera capillaries (two scales: venules + hairline micro-vessels)
vec2 capillaryNetwork(vec2 p, float t) {
    vec2 warp = vec2(
        fbmLow(p * 1.65 + vec2(t * 0.018, -t * 0.014)),
        fbmLow(p * 1.65 + vec2(-t * 0.015, t * 0.020) + 4.8)
    );
    vec2 q = p + (warp - 0.5) * 0.92;

    float ridge1 = 1.0 - abs(noise2D(q * 3.85) * 2.0 - 1.0);
    float thickVar1 = 0.72 + 0.28 * noise2D(p * 5.2 + 2.1);
    float mainVeins = pow(clamp(ridge1, 0.0, 1.0), 19.0) * thickVar1;

    vec2 q2 = p * 1.35 + (warp - 0.5) * 1.25;
    float ridge2 = 1.0 - abs(noise2D(q2 * 7.6 + vec2(5.3, 2.7)) * 2.0 - 1.0);
    float fineVeins = pow(clamp(ridge2, 0.0, 1.0), 25.0) * 0.78;

    return vec2(mainVeins, fineVeins);
}

vec3 rotateEye(vec3 v, vec2 gaze) {
    float cy = cos(-gaze.x);
    float sy = sin(-gaze.x);
    vec3 r1 = vec3(cy * v.x + sy * v.z, v.y, -sy * v.x + cy * v.z);

    float cx = cos(gaze.y);
    float sx = sin(gaze.y);
    return vec3(r1.x, cx * r1.y - sx * r1.z, sx * r1.y + cx * r1.z);
}

// Soft curved studio window + environment reflection on wet cornea/sclera
vec3 sampleCornealEnv(vec3 R, vec3 irisGlowCol, float glowAmt) {
    vec2 winUv = R.xy - vec2(-0.34, 0.42);
    vec2 winBox = abs(winUv) - vec2(0.11, 0.14);
    float winDist = length(max(winBox, 0.0)) + min(max(winBox.x, winBox.y), 0.0);
    float windowRefl = smoothstep(0.055, -0.025, winDist) * smoothstep(0.1, 0.65, R.z);

    float fillSpot = smoothstep(0.32, 0.02, length(R.xy - vec2(0.38, -0.26))) * smoothstep(0.0, 0.55, R.z);
    float horizon = smoothstep(-0.35, 0.55, R.y);

    vec3 env = vec3(0.05, 0.045, 0.055) * horizon * 0.09;
    env += vec3(0.95, 0.91, 0.88) * windowRefl * 0.82;
    env += irisGlowCol * 0.72 * fillSpot * (0.20 + 0.18 * glowAmt);
    return env;
}

vec3 renderCrimsonEye(vec2 sp, float glitchAmt) {
    float tension = clamp(uLongPressCharge + uHorrorPulse * 0.85, 0.0, 1.0);
    float lm = clamp(uLightMode, 0.0, 1.0);

    vec3 irisCryptCol, irisBaseCol, irisBrightCol, irisCollaretteCol, irisLimbalCol, irisGlowCol;
    getBlendedIrisPalette(
        irisCryptCol,
        irisBaseCol,
        irisBrightCol,
        irisCollaretteCol,
        irisLimbalCol,
        irisGlowCol
    );

    // Subtle organic tremor during sustained 2s long press or horror climax
    if (tension > 0.25) {
        float shakePower = (tension - 0.25) * 0.020 * (0.4 + 0.6 * uZoom);
        sp += vec2(
            sin(uTime * 67.0) * cos(uTime * 29.0),
            cos(uTime * 59.0) * sin(uTime * 37.0)
        ) * shakePower;
    }

    float effectiveZoom = max(1.0, uZoom);
    vec2 zp = sp / effectiveZoom;

    // 3D Camera & Eyeball Sphere Ray-Intersection (isotropic on all aspect ratios)
    vec3 ro = vec3(0.0, 0.0, 2.34);
    vec3 rd = normalize(vec3(zp, -1.80));
    float sphereRadius = 0.74;

    float b = dot(ro, rd);
    float c = dot(ro, ro) - sphereRadius * sphereRadius;
    float disc = b * b - c;

    // ------------------------------------------------------------------------
    // SCULPTED ASYMMETRIC HUMAN EYELID ANATOMY
    // ------------------------------------------------------------------------
    float lidHalfW = 0.84;
    float xNorm = clamp(zp.x / lidHalfW, -1.35, 1.35);

    float canthalTilt = 0.032 * clamp(xNorm, -1.0, 1.0);
    float upperX = clamp((xNorm + 0.08) / 1.06, -1.2, 1.2);
    float upperArch = pow(max(0.0, 1.0 - upperX * upperX * 0.90), 0.64);
    float medialScoop = exp(-pow((xNorm + 0.78) * 3.8, 2.0)) * 0.045;

    float lowerX = clamp((xNorm - 0.10) / 1.06, -1.2, 1.2);
    float lowerArch = pow(max(0.0, 1.0 - lowerX * lowerX * 0.90), 0.72);
    float cornerSpan = pow(max(0.0, 1.0 - xNorm * xNorm * 0.94), 0.52);

    float gazeLidFollow = clamp(uGaze.y * 0.15, -0.065, 0.065);
    float prox = clamp(uProximity, 0.0, 1.0);
    float widenAggro = clamp(tension + prox * 0.90, 0.0, 1.18) * 0.085;
    float openAmount = clamp(1.0 - uBlink, 0.0, 1.0);
    float openEase = openAmount * openAmount * (3.0 - 2.0 * openAmount);

    float upperOpenY = (0.41 + widenAggro) * upperArch * (0.45 + 0.55 * cornerSpan) + canthalTilt + gazeLidFollow;
    float lowerOpenY = -(0.35 + widenAggro * 0.62) * lowerArch * (0.45 + 0.55 * cornerSpan) + canthalTilt - medialScoop + gazeLidFollow * 0.42;
    float closedSeamY = (-0.19 * cornerSpan) + canthalTilt + gazeLidFollow * 0.35;

    float upperLidY = mix(closedSeamY, upperOpenY, openEase);
    float lowerLidY = mix(closedSeamY, lowerOpenY, openEase);

    float distUpper = upperLidY - zp.y;
    float distLower = zp.y - lowerLidY;
    float eyeOpenSdf = min(distUpper, distLower);
    float eyeMask = smoothstep(-0.010, 0.012, eyeOpenSdf) * step(0.002, openEase);

    // ------------------------------------------------------------------------
    // SURROUNDING BACKDROP & ORBITAL SKIN (DARK OBSIDIAN <-> COOL PORCELAIN LIGHT)
    // ------------------------------------------------------------------------
    float radialDist = length(zp);
    vec3 bgDark = vec3(0.014, 0.011, 0.016);
    // ACES-calibrated linear cool porcelain backdrop for Light Mode
    vec3 bgLight = vec3(1.58, 1.65, 1.74) - vec3(0.28, 0.26, 0.24) * smoothstep(0.35, 1.55, radialDist);
    vec3 bgCol = mix(bgDark, bgLight, lm);

    float socketOval = length(vec2(zp.x * 0.80, (zp.y - 0.02) * 1.12));
    float skinVis = smoothstep(1.38, 0.40, socketOval);
    float finePores = uBatterySaving > 0.5 ? noise2D(zp * 42.0) : (fbmLow(zp * 26.0) * 0.65 + noise2D(zp * 68.0) * 0.35);

    float creaseY = upperLidY + (0.125 + 0.04 * uBlink) * upperArch + 0.015;
    float upperCrease = exp(-pow((zp.y - creaseY) * 14.5, 2.0)) * smoothstep(1.02, 0.18, abs(xNorm));
    float pretarsalFull = exp(-pow((zp.y - (upperLidY + 0.055 * upperArch)) * 18.0, 2.0)) * smoothstep(0.98, 0.22, abs(xNorm));

    float lowerFoldY = lowerLidY - 0.115 * lowerArch - 0.015;
    float lowerFold = exp(-pow((zp.y - lowerFoldY) * 12.0, 2.0)) * smoothstep(1.02, 0.15, abs(xNorm));

    float browLight = clamp(dot(normalize(vec3(-zp.x * 0.6, zp.y + 0.35, 0.8)), normalize(vec3(-0.44, 0.62, 0.72))), 0.0, 1.0);
    float lowerMarginBand = exp(-pow((distLower + 0.018) * 46.0, 2.0)) * smoothstep(0.96, 0.12, abs(xNorm)) * openEase;
    float upperMarginBand = exp(-pow((distUpper + 0.014) * 42.0, 2.0)) * smoothstep(0.96, 0.15, abs(xNorm));
    float glowBounce = (0.24 + 0.48 * uEyeGlow) * openEase;

    float lashNoise = sin(zp.x * 112.0 + noise2D(zp * 22.0) * 3.8) * 0.5 + 0.5;
    float upperLashRoot = exp(-pow((distUpper + 0.004) * 58.0, 2.0)) * smoothstep(0.94, 0.14, abs(xNorm));
    float lowerLashRoot = exp(-pow((distLower + 0.026) * 56.0, 2.0)) * smoothstep(0.88, 0.25, abs(xNorm)) * 0.45;
    float closedSeamShadow = exp(-pow((zp.y - closedSeamY) * 48.0, 2.0)) * smoothstep(0.96, 0.15, abs(xNorm)) * (1.0 - openEase);

    // Exact prior dark orbital skin shading (localized lower tarsal waterline, deep creases)
    vec3 skinDarkCol = (vec3(0.056, 0.041, 0.044) + vec3(0.019, 0.012, 0.013) * finePores) * (0.65 + 0.65 * browLight);
    skinDarkCol *= 1.0 - upperCrease * 0.62;
    skinDarkCol *= 1.0 - lowerFold * 0.42;
    skinDarkCol += vec3(0.032, 0.020, 0.022) * pretarsalFull * (0.6 + 0.4 * browLight);
    skinDarkCol += vec3(0.11, 0.048, 0.052) * lowerMarginBand * (0.85 + 0.35 * browLight);
    skinDarkCol += irisGlowCol * 0.16 * upperMarginBand * (0.45 + 0.55 * glowBounce);
    skinDarkCol += vec3(0.38, 0.042, 0.055) * uRedFlash * skinVis * (0.35 + 0.85 * (lowerMarginBand + upperMarginBand + pretarsalFull));
    skinDarkCol *= 1.0 - upperLashRoot * (0.62 + 0.26 * lashNoise);
    skinDarkCol *= 1.0 - lowerLashRoot * (0.35 + 0.22 * lashNoise);
    skinDarkCol *= 1.0 - closedSeamShadow * 0.72;

    // Light Mode sculpted daylight orbital skin (preserves deep socket contour & crease shadow)
    vec3 skinLightCol = (vec3(0.76, 0.70, 0.705) + vec3(0.055, 0.044, 0.044) * finePores) * (0.76 + 0.34 * browLight);
    skinLightCol *= 1.0 - smoothstep(1.16, 0.42, socketOval) * 0.24;
    skinLightCol *= 1.0 - upperCrease * 0.50;
    skinLightCol *= 1.0 - lowerFold * 0.32;
    skinLightCol += vec3(0.085, 0.070, 0.070) * pretarsalFull * (0.6 + 0.4 * browLight);
    skinLightCol = mix(skinLightCol, vec3(0.54, 0.28, 0.29), lowerMarginBand * 0.72);
    skinLightCol += irisGlowCol * 0.08 * upperMarginBand * (0.45 + 0.55 * glowBounce);
    skinLightCol += vec3(0.42, 0.045, 0.058) * uRedFlash * skinVis * (0.35 + 0.85 * (lowerMarginBand + upperMarginBand + pretarsalFull));
    skinLightCol *= 1.0 - upperLashRoot * (0.74 + 0.24 * lashNoise);
    skinLightCol *= 1.0 - lowerLashRoot * (0.44 + 0.22 * lashNoise);
    skinLightCol *= 1.0 - closedSeamShadow * 0.68;

    vec3 skinCol = mix(skinDarkCol, skinLightCol, lm);
    vec3 finalCol = mix(bgCol, skinCol, skinVis);

    // ------------------------------------------------------------------------
    // 3D ANATOMICAL EYEBALL + INNER CARUNCLE + DYNAMIC 5-COLOUR IRIS + CORNEA
    // ------------------------------------------------------------------------
    if (disc > 0.0 && eyeMask > 0.001) {
        float tHit = -b - sqrt(disc);
        vec3 hitPos = ro + rd * tHit;
        vec3 N = normalize(hitPos);
        vec3 V = normalize(ro - hitPos);

        vec3 eyeN = rotateEye(N, uGaze);
        vec3 viewLocal = rotateEye(V, uGaze);

        float irisRadius = 0.425;
        float radialPre = length(eyeN.xy);
        float corneaMask = smoothstep(irisRadius + 0.075, irisRadius - 0.035, radialPre);
        float bowlDepth = 0.064 * corneaMask * (0.65 + 0.35 * (1.0 - clamp(radialPre / irisRadius, 0.0, 1.0)));
        vec2 irisCoord = eyeN.xy - viewLocal.xy * bowlDepth;

        float r = length(irisCoord);
        float theta = atan(irisCoord.y, irisCoord.x);

        float hippus = sin(uTime * 1.95) * 0.0045 + sin(uTime * 3.4 + 1.1) * 0.003;
        float pupilR = mix(0.112, 0.258, clamp(uPupilDilation, 0.0, 1.0)) + hippus;
        pupilR = clamp(pupilR, 0.092, 0.285);

        // 1. REALISTIC OFF-WHITE BIOLOGICAL SCLERA + FINE TAPERING CAPILLARIES (EXACT PRIOR SHADING)
        float scleraMicro = noise2D(eyeN.xy * 34.0) * 0.025;
        vec3 scleraCenter = vec3(0.835, 0.798, 0.772) - scleraMicro;
        vec3 scleraPeriphery = vec3(0.655, 0.515, 0.502);
        float scleraEdge = smoothstep(irisRadius + 0.02, 0.96, r);
        vec3 scleraBase = mix(scleraCenter, scleraPeriphery, scleraEdge * 0.76);

        float cornerRedness = smoothstep(0.42, 0.96, abs(xNorm));
        scleraBase = mix(scleraBase, vec3(0.66, 0.41, 0.40), cornerRedness * 0.36);

        float heartbeat = 0.88 + 0.12 * pow(0.5 + 0.5 * sin(uTime * (2.2 + tension * 3.2)), 3.0);
        vec2 cap = capillaryNetwork(eyeN.xy * 2.45, uTime * (0.85 + tension * 1.1));
        float capReachMain = smoothstep(irisRadius + 0.04, irisRadius + 0.36, r);
        float capReachFine = smoothstep(irisRadius + 0.005, irisRadius + 0.24, r);

        float mainAmt = cap.x * capReachMain * (0.58 + 0.38 * tension + 0.18 * prox + 0.26 * uRedFlash) * heartbeat;
        float fineAmt = cap.y * capReachFine * (0.48 + 0.34 * tension + 0.14 * prox + 0.22 * uRedFlash) * heartbeat;

        float blushNoise = fbmLow(eyeN.xy * 7.5 + vec2(uTime * 0.02, -uTime * 0.015));
        scleraBase = mix(scleraBase, vec3(0.75, 0.45, 0.44), blushNoise * scleraEdge * (0.20 + 0.18 * tension));

        vec3 finePinkVein = vec3(0.66, 0.24, 0.25);
        vec3 deepCrimsonVein = mix(vec3(0.46, 0.055, 0.072), vec3(0.68, 0.075, 0.085), clamp(tension + uRedFlash, 0.0, 1.0));
        vec3 scleraCol = mix(scleraBase, finePinkVein, clamp(fineAmt, 0.0, 0.65));
        scleraCol = mix(scleraCol, deepCrimsonVein, clamp(mainAmt, 0.0, 0.78));

        // 2. PROCEDURAL BIOLOGICAL IRIS STROMA (5 DYNAMIC BLENDED PALETTES)
        float irisNormR = clamp((r - pupilR) / max(0.001, (irisRadius - pupilR)), 0.0, 1.0);

        vec2 polarWarp = vec2(cos(theta), sin(theta));
        float angleWarp = fbmLow(polarWarp * 3.2 + irisNormR * 2.4 + vec2(0.0, uTime * 0.025)) * 0.55;
        float warpedTheta = theta + (angleWarp - 0.275) * 0.48;

        float bundleField = uBatterySaving > 0.5
            ? noise2D(vec2(warpedTheta * 15.0, irisNormR * 3.2))
            : fbm(vec2(warpedTheta * 15.5, irisNormR * 3.0));
        float fineFibers = fbmLow(vec2(warpedTheta * 38.0 + bundleField * 2.6, irisNormR * 6.5));
        float microStrands = noise2D(vec2(warpedTheta * 76.0 - bundleField * 3.5, irisNormR * 9.0));

        float stromaFiber = clamp(bundleField * 0.48 + fineFibers * 0.36 + microStrands * 0.16, 0.0, 1.0);

        // Organic Fuchs' crypts
        float cryptNoise = noise2D(vec2(warpedTheta * 11.0, irisNormR * 7.5) + bundleField * 1.4);
        float crypts = smoothstep(0.32, 0.14, cryptNoise) * smoothstep(0.08, 0.26, irisNormR) * smoothstep(0.86, 0.55, irisNormR);

        // Irregular jagged collarette ring
        float collaretteWave = 0.33 + 0.065 * (fbmLow(polarWarp * 4.5 + 1.7) - 0.5);
        float collarette = exp(-pow((irisNormR - collaretteWave) * 10.5, 2.0));
        float innerZone = smoothstep(collaretteWave + 0.08, collaretteWave - 0.10, irisNormR);

        // Concentric outer iris contraction furrows
        float furrowField = sin(irisNormR * 26.0 + bundleField * 4.2);
        float furrows = smoothstep(0.68, 0.96, furrowField) * smoothstep(0.48, 0.86, irisNormR) * smoothstep(0.95, 0.78, irisNormR);

        vec3 irisCol = mix(irisCryptCol, irisBaseCol, smoothstep(0.16, 0.74, stromaFiber));
        irisCol = mix(irisCol, irisBrightCol, smoothstep(0.44, 0.88, stromaFiber) * (0.68 + 0.32 * (1.0 - innerZone)));
        irisCol = mix(irisCol, irisCollaretteCol, clamp(collarette * (0.44 + 0.56 * fineFibers) + innerZone * pow(stromaFiber, 2.1) * 0.42, 0.0, 0.80));

        irisCol = mix(irisCol, irisCryptCol, crypts * 0.72);
        irisCol *= 1.0 - furrows * 0.26;

        // Soft feathered dark limbal ring
        float limbalRing = smoothstep(0.74, 0.98, irisNormR);
        irisCol = mix(irisCol, irisLimbalCol, limbalRing * 0.86);

        // Active-colour iris subsurface luminescence (full prior contrast preserved in all modes)
        float irisPulse = 0.92 + 0.08 * sin(uTime * 2.1 + irisNormR * 4.2);
        vec3 irisSubsurface = irisGlowCol
            * (0.18 + 0.82 * stromaFiber)
            * (1.0 - limbalRing * 0.78)
            * (1.0 - crypts * 0.65)
            * uEyeGlow * (0.26 + 0.44 * tension) * irisPulse;
        // Double-tap flash adds signature crimson pulse into iris
        irisSubsurface += vec3(0.68, 0.075, 0.055) * uRedFlash * 0.40 * (1.0 - limbalRing * 0.65);

        // 3. VELVET-BLACK PUPIL WITH NATURAL SCALLOPED MARGIN
        float pupilIrreg = (noise2D(polarWarp * 9.0) - 0.5) * 0.0055;
        float pupilDist = r - (pupilR + pupilIrreg);
        float pupilEdge = smoothstep(0.014, -0.008, pupilDist);
        float pupillaryRuff = exp(-pow(pupilDist * 75.0, 2.0)) * 0.45;
        irisCol *= 1.0 - pupillaryRuff;

        vec3 pupilCol = vec3(0.008, 0.005, 0.007);
        float tapetum = smoothstep(pupilR, 0.0, r) * (0.04 * uEyeGlow + 0.16 * tension);
        pupilCol += irisGlowCol * 0.28 * tapetum;
        pupilCol += vec3(0.32, 0.018, 0.022) * smoothstep(pupilR, 0.0, r) * 0.28 * uRedFlash;

        float irisMask = smoothstep(irisRadius + 0.022, irisRadius - 0.016, r);
        vec3 eyeAlbedo = mix(scleraCol, irisCol, irisMask);
        eyeAlbedo = mix(eyeAlbedo, pupilCol, pupilEdge);

        // 4. INNER CARUNCLE (MEDIAL TEAR DUCT) & PLICA SEMILUNARIS
        vec2 carunclePos = vec2((xNorm + 0.86) * 3.1, (zp.y - canthalTilt + 0.015) * 4.6);
        float caruncleMask = smoothstep(1.05, 0.25, length(carunclePos)) * smoothstep(-0.56, -0.78, xNorm);
        float caruncleBump = noise2D(zp * 45.0);
        vec3 caruncleCol = mix(vec3(0.26, 0.072, 0.082), vec3(0.42, 0.145, 0.155), caruncleBump);
        float plicaShadow = exp(-pow((xNorm + 0.68) * 16.0, 2.0)) * smoothstep(0.22, 0.0, abs(zp.y - canthalTilt));
        eyeAlbedo *= 1.0 - plicaShadow * 0.24;

        // 5. LIGHTING, IRIS RELIEF & DEEP ANATOMICAL AMBIENT OCCLUSION (EXACT PRIOR SHADING)
        vec3 keyLightDir = normalize(vec3(-0.44, 0.62, 0.72));
        vec3 fillLightDir = normalize(vec3(0.62, -0.32, 0.56));

        vec3 irisReliefN = normalize(N - vec3(irisCoord * (0.42 * irisMask), 0.0) + vec3(cos(warpedTheta), sin(warpedTheta), 0.0) * ((stromaFiber - 0.5) * 0.16 * irisMask * (1.0 - pupilEdge)));
        vec3 surfaceN = mix(N, irisReliefN, irisMask);

        float wrapSclera = clamp((dot(N, keyLightDir) + 0.42) / 1.42, 0.0, 1.0);
        float irisDiff = clamp((dot(irisReliefN, keyLightDir) + 0.28) / 1.28, 0.0, 1.0);
        float diff = mix(wrapSclera, irisDiff, irisMask);
        float fillWrap = clamp((dot(surfaceN, fillLightDir) + 0.35) / 1.35, 0.0, 1.0);

        vec3 litEye = eyeAlbedo * (0.16 + 0.86 * diff);
        litEye += eyeAlbedo * (irisGlowCol * 0.50) * fillWrap * (0.13 + 0.12 * uEyeGlow);
        litEye += eyeAlbedo * vec3(0.62, 0.08, 0.09) * fillWrap * 0.44 * uRedFlash;
        litEye += irisSubsurface * irisMask * (1.0 - pupilEdge);

        vec3 litCaruncle = caruncleCol * (0.35 + 0.58 * wrapSclera) + vec3(0.18, 0.03, 0.04) * uRedFlash;
        litEye = mix(litEye, litCaruncle, caruncleMask * 0.92);

        // Deep anatomical ambient occlusion & progressive upper eyelid cast shadow
        float upperShadowWidth = 0.185 + 0.08 * uBlink;
        float upperShadow = smoothstep(0.0, upperShadowWidth, distUpper);
        float lashShadow = 1.0 - exp(-distUpper * 22.0) * 0.22 * smoothstep(0.95, 0.15, abs(xNorm));
        float lowerShadow = smoothstep(0.0, 0.085, distLower);
        float lateralAO = smoothstep(1.04, 0.52, abs(xNorm));
        float sphereEdgeAO = smoothstep(0.08, 0.58, N.z);
        float socketAO = mix(0.22, 1.0, upperShadow)
            * lashShadow
            * mix(0.56, 1.0, lowerShadow)
            * mix(0.36, 1.0, lateralAO)
            * mix(0.45, 1.0, sphereEdgeAO);
        litEye *= socketAO;

        // 6. TRANSPARENT GLOSSY CORNEA LAYER, SOFT REFLECTIONS & WET MENISCUS
        vec3 corneaN = normalize(N + eyeN * (0.22 * corneaMask));
        vec3 R = reflect(-V, corneaN);
        vec3 envRefl = sampleCornealEnv(R, irisGlowCol, uEyeGlow);

        vec3 H1 = normalize(keyLightDir + V);
        vec3 H2 = normalize(normalize(vec3(0.54, -0.36, 0.76)) + V);

        float specSharp = pow(max(dot(corneaN, H1), 0.0), 210.0) * 0.92;
        float specBroad = pow(max(dot(corneaN, H1), 0.0), 42.0) * 0.11;
        float specSecondary = pow(max(dot(corneaN, H2), 0.0), 110.0) * 0.16;
        float fresnel = pow(1.0 - max(dot(corneaN, V), 0.0), 4.6);

        float wetMask = smoothstep(0.008, 0.085, distUpper) * (1.0 - caruncleMask * 0.55);
        float corneaBoost = mix(0.52, 1.0, corneaMask);

        litEye += envRefl * (0.14 + 0.34 * fresnel) * corneaBoost * wetMask;
        litEye += vec3(0.98, 0.95, 0.93) * (specSharp + specBroad) * corneaBoost * wetMask;
        litEye += irisGlowCol * specSecondary * corneaBoost * (0.45 + 0.35 * uEyeGlow) * wetMask;

        float caruncleSpec = pow(max(dot(N, H1), 0.0), 72.0) * caruncleMask * 0.35;
        litEye += vec3(0.95, 0.80, 0.80) * caruncleSpec;

        float meniscusBand = exp(-pow((distLower - 0.011) * 95.0, 2.0)) * smoothstep(0.92, 0.12, abs(xNorm)) * openEase;
        float meniscusGlint = (0.42 + 0.58 * sin(zp.x * 16.0 - 0.8) * 0.5 + 0.25) * meniscusBand;
        litEye += vec3(0.88, 0.76, 0.76) * meniscusGlint * 0.28 * (0.6 + 0.4 * socketAO);

        finalCol = mix(finalCol, litEye, eyeMask);
    }

    // ------------------------------------------------------------------------
    // ACTIVE-COLOUR ATMOSPHERE HALO + SIGNATURE CRIMSON DOUBLE-TAP FLASH
    // ------------------------------------------------------------------------
    vec2 gazeShift = vec2(uGaze.x * 0.28, -uGaze.y * 0.24);
    float irisHalo = exp(-length(zp - gazeShift) * (uBatterySaving > 0.5 ? 2.4 : 2.0) * 1.9) * openEase;
    float atmosphereStrength = uEyeGlow * (uBatterySaving > 0.5 ? 0.09 : 0.15) * (1.0 + tension * 0.65) * (1.0 - lm * 0.78);
    finalCol += irisGlowCol * irisHalo * atmosphereStrength;

    // Signature crimson double-tap flash wash (preserved across all 5 iris colours)
    finalCol += vec3(0.34, 0.018, 0.028) * uRedFlash * exp(-radialDist * 1.18);

    if (glitchAmt > 0.02) {
        float scan = sin(gl_FragCoord.y * 1.8 + uTime * 42.0) * 0.5 + 0.5;
        finalCol *= 1.0 - glitchAmt * 0.16 * scan;
    }

    // Vignette: exact deep obsidian framing in Dark Mode, soft studio edge falloff in Light Mode
    float vig = smoothstep(1.62, 0.46, radialDist);
    finalCol *= mix(mix(0.24, 0.78, lm), 1.0, vig);

    return finalCol;
}

void main() {
    float minDim = max(1.0, min(uResolution.x, uResolution.y));
    vec2 sp = (gl_FragCoord.xy - 0.5 * uResolution) / minDim * 2.0;

    float activeGlitch = clamp(
        (uMicroGlitch + pow(uLongPressCharge, 1.8) * 0.90 + uHorrorPulse * 0.52) * uGlitchIntensity,
        0.0,
        1.5
    );

    vec2 sampleP = sp;
    if (activeGlitch > 0.015) {
        float tStep = floor(uTime * 22.0);
        float bandId = floor(sp.y * 14.0 + hash11(tStep) * 5.0);
        float bandTrigger = step(0.74 - activeGlitch * 0.22, hash21(vec2(bandId, tStep)));
        float shift = (hash21(vec2(bandId + 19.3, tStep)) - 0.5) * 0.21 * activeGlitch * bandTrigger;
        sampleP.x += shift;
    }

    vec3 col;
    if (activeGlitch > 0.03 && uBatterySaving < 0.5) {
        float chroma = 0.011 * activeGlitch;
        float rCh = renderCrimsonEye(sampleP + vec2(chroma, 0.0), activeGlitch).r;
        vec3 base = renderCrimsonEye(sampleP, activeGlitch);
        float bCh = renderCrimsonEye(sampleP - vec2(chroma, 0.0), activeGlitch).b;
        col = vec3(rCh, base.g, bCh);
    } else {
        col = renderCrimsonEye(sampleP, activeGlitch);
    }

    // Consistent ACES filmic tone mapping across both Dark & Light Modes (preserves exact eye contrast)
    col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
    col = pow(clamp(col, 0.0, 1.0), vec3(0.95));

    fragColor = vec4(col, 1.0);
}
