#version 300 es
// Native ES3 port of iOS starryStar/Line/MeteorVertex. World-space instance data.
precision highp float;
layout(location=0) in vec4 data0;
layout(location=1) in vec4 data1;
layout(location=2) in vec4 data2;
layout(location=3) in float rippleReceiver;
layout(location=4) in float dailyLimitReceiver;
uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec2 projectionScale, viewport;
uniform float lensBlend;
uniform float animationTime, pixelScale;
uniform float focusSizeScale;
uniform bool glassStars;
uniform int starPass; // 0: reflection/all, 1: scene without glass, 2: landed glass after bloom extraction
uniform float constellationOpacity, starFaceOpacity, skyIsolationOpacity;
uniform vec3 opacityExemption;
uniform float constellationLineOpacity;
uniform float scatterPreviewOpacity;
uniform vec4 demoReveal; // revealed rank, initially visible count, fade span, enabled
uniform vec4 demoRevisit; // start yaw, camera offset, reveal front, revisit limit (-1 off)
uniform bool lightAppearance;
uniform vec4 meteorTiming; // cycle, effective period, speed, brightness
uniform int rewardBirthCount, rewardRippleCount;
uniform vec4 rewardBirths[64]; // signed identity, birth, landing age, swing
uniform vec4 rewardRipples[64];
uniform vec2 rewardRippleOptions[64];
uniform vec4 dailyLimitSource, dailyLimitTiming;
uniform vec4 rewardOptions; // target kind, target reward index, iOS birth progress
uniform vec4 withheldTargets;
uniform vec4 showcaseStar; // rewardIndex, bodyOpacity, haloOpacity, unused
uniform vec4 showcaseFlight; // centerNdcX, centerNdcY, radiusScale, active
// Matches iOS focusAnimation(.x = drawnConstellationIndex, .y = constellationLineElapsed,
// .z = constellationLineFade * constellationOpacity, .w = constellationAnimationTime).
// iOS uses .y in starryLineVertex to scale the line's grown end; .w feeds the flicker.
uniform vec4 lineAnimation;
uniform float lineFlicker;
uniform float chartOpacity;
uniform vec4 worldRotation;
uniform bool fixedAmbientStars;
uniform vec2 poseTarget;
uniform vec4 poseDirectionScale;
uniform vec3 poseAppearance; // opacity, rotation radians, continuous landing pulse
uniform vec4 solarDisc;
uniform vec4 solarSkySun;
uniform vec4 solarAir;
uniform vec4 solarMoonDisc;
uniform vec4 solarMoonLight;
uniform vec4 solarLunarLimb;
uniform vec4 solarSkyBlend;
uniform vec4 solarSea;
uniform vec4 m45Light;
uniform float pleiadesOpacity;
out vec2 local, ndc;
out vec4 shape;
flat out vec4 appearance; // kind, style, brightness, opacity
flat out float pulse;
flat out float rippleGain;
flat out float solarVisibility;
flat out float faceVariant;
uniform highp int glassPaletteOverride;
flat out float sourceGlass;
flat out float showcaseBody;
flat out float showcaseHalo;
flat out float vStarTipDp;
uniform highp sampler2D diamondBody;
const float twoPi = 6.28318530718;
vec3 rotateSky(vec3 value) {
    return value+2.0*cross(worldRotation.xyz,cross(worldRotation.xyz,value)+worldRotation.w*value);
}
vec2 project(vec3 p) {
    float depth = dot(p, cameraForward);
    float minDepth = 0.001 * (1.0 - lensBlend) - 0.35 * lensBlend;
    float lengthV = length(p);
    float denom = depth + lensBlend * lengthV;
    if (depth <= minDepth || denom <= 0.001 * (1.0 + lensBlend)) return vec2(20000.0);
    vec2 plane = vec2(dot(p, cameraRight), dot(p, cameraUp)) * ((1.0 + lensBlend) / denom);
    return plane / projectionScale;
}
float hash11(float value) {
    value=fract(value*.1031); value*=value+33.33; value*=value+value; return fract(value);
}
vec3 hash31(float value) {
    vec3 p=fract(vec3(value)*vec3(.1031,.1030,.0973)); p+=dot(p,p.yxz+33.33);
    return fract((p.xxy+p.yzz)*p.zyx);
}
float demoOpacity(float rank) {
    if (demoReveal.w < .5 || rank < 0.0 || rank < demoReveal.y) return 1.0;
    return smoothstep(0.0, 1.0, clamp((demoReveal.x-rank)/max(demoReveal.z,.001),0.0,1.0));
}
float revisitYaw(vec3 direction, bool litFromStart) {
    if (demoRevisit.w < 0.0) return -1.0;
    float yaw = mod(atan(direction.x, -direction.z) - demoRevisit.x, twoPi);
    float relight = litFromStart && yaw > 3.14159265359 ? yaw : yaw + twoPi;
    return relight < demoRevisit.w + twoPi ? relight : -1.0;
}
bool cleared(float yaw) { return yaw >= 0.0 && demoRevisit.y >= yaw - 3.14159265359; }
float relit(float yaw, float delay) { return clamp((demoRevisit.z - yaw - delay) / .17, 0.0, 1.0); }
// Bounds and padding are shared by all four vertices. Retain edge-crossing primitives.
bool invisibleBounds(vec2 lo, vec2 hi, float paddingPx) {
    vec2 pad = (2.0 * (paddingPx + 1.0)) / viewport;
    vec2 limit = vec2(1.0) + pad;
    if (any(greaterThan(lo, limit)) || any(lessThan(hi, -limit))) return true;
    // All four fragment variants are transparent below ray.y = -.002. Bound the
    // ray length over the visible viewport and include the entire reflected halo.
    float y = cameraUp.y >= 0.0 ? hi.y + pad.y : lo.y - pad.y;
    return cameraForward.y + cameraUp.y * projectionScale.y * y <
           -.00201 * (1.0 + projectionScale.x + projectionScale.y);
}

void main() {
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
    float explicitSlot = data2.x >= 16.0 ? floor(data2.x / 16.0) - 1.0 : -1.0;
    sourceGlass = (glassStars || mod(data2.x, 16.0) >= 8.0 || explicitSlot >= 0.0) ? 1.0 : 0.0;
    rippleGain=1.0;
    solarVisibility=1.0;
    showcaseBody=1.0;
    showcaseHalo=1.0;
    vStarTipDp=999.0;
    faceVariant = explicitSlot >= 0.0
        ? explicitSlot
        : (glassPaletteOverride >= 0 ? float(glassPaletteOverride) : (data2.z >= 1.0 ? mod(data2.z - 1.0, 5.0) : 4.0));
    vec2 corner=vec2((gl_VertexID==1||gl_VertexID==3)?1.0:-1.0,gl_VertexID>=2?1.0:-1.0);
    local=corner; ndc=vec2(2); shape=vec4(0); appearance=vec4(0); pulse=1.0;
#ifdef METEOR
    // iOS meteors belong to the environment dome, not the selection/focus-spin quaternion.
    float seed=data0.x, rateScale=data0.z;
    float cycle=meteorTiming.x/rateScale+data0.y;
    float cycleIndex=mod(floor(cycle),4096.0);
    float period=max(meteorTiming.y*rateScale,.05);
    float lifetime=min(1.05/max(meteorTiming.z,.001),period*.9);
    vec3 rhythm=hash31(seed*1.7+cycleIndex*91.0+5.0);
    float life=(fract(cycle)*period-rhythm.z*(period-lifetime))/lifetime;
    if (life <= 0.0 || life >= 1.0 || meteorTiming.w <= 0.0) return;
    vec3 placement=hash31(seed+cycleIndex*37.0);
    float theta=placement.x*twoPi, height=mix(.30,.97,placement.y);
    float radius=sqrt(max(1.0-height*height,0.0));
    vec3 start=vec3(radius*cos(theta),height,radius*sin(theta));
    float angle=56.0*twoPi/360.0;
    vec3 radiant=cameraRight*sin(angle)-cameraUp*cos(angle);
    vec3 tangentProjection=radiant-start*dot(radiant,start);
    vec3 tangent=length(tangentProjection)>.001?normalize(tangentProjection):normalize(cross(start,vec3(0,1,0)));
    float headAngle=.42*mix(.70,1.35,rhythm.x)*life;
    float tailAngle=headAngle-.115*mix(.70,1.30,rhythm.y)*smoothstep(0.0,.22,life);
    vec3 headDirection=start*cos(headAngle)+tangent*sin(headAngle);
    vec3 tailDirection=start*cos(tailAngle)+tangent*sin(tailAngle);
    float headDepth=dot(headDirection,cameraForward);
    if(headDepth<=.001||dot(tailDirection,cameraForward)<=.001) { return; }
    vec2 head=project(headDirection),tail=project(tailDirection);
    float width=max(1.2*.5*mix(.75,1.30,hash11(seed+cycleIndex*13.0))*viewport.y/(960.0*headDepth*projectionScale.y),.0001);
    // The head extends three widths along the trail and three across it.
    if (invisibleBounds(min(head, tail), max(head, tail), 4.25 * width)) return;
    vec2 axisPixels=(tail-head)*viewport*.5;
    float axisLength=length(axisPixels);
    vec2 axis=axisLength>.0001?axisPixels/axisLength:vec2(0,1),side=vec2(-axis.y,axis.x);
    float along=(corner.x*.5+.5)*(axisLength+3.0*width)-3.0*width;
    ndc=head+(axis*along+side*corner.y*3.0*width)*2.0/viewport;
    float fade=smoothstep(0.0,.10,life)*(1.0-smoothstep(.68,1.0,life));
    shape=vec4(along/width,corner.y*3.0,axisLength/width,fade*mix(.55,1.0,hash11(seed*2.3+cycleIndex*7.0)));
#elif defined(LINE)
    // lineAnimation.x: -1 draws all figures (tour/preview), -2 draws none, >=0 draws only that figure.
    if(lineAnimation.x < -1.5 || (lineAnimation.x >= 0.0 && abs(data2.x - lineAnimation.x) > 0.25)) {
        return;
    }
    float lineOpacity = opacityExemption.z >= 0.0 && abs(data2.x-opacityExemption.z)<.25 ? constellationLineOpacity : lineAnimation.z;
    if (data0.w <= 0.0 || lineOpacity <= 0.0) return;
    vec3 start=rotateSky(normalize(data0.xyz)),end=rotateSky(normalize(data1.xyz));
    float revealOpacity=data0.w*demoOpacity(data1.w);
    if(revealOpacity<=0.0) { return; }
    // iOS focusAnimation.y is constellationLineElapsed and per-constellation revealStart
    // has not been ticked since the last collected-star change. lineElapsed is the
    // delta between the host clock and that anchor; -inf means "no reveal animation"
    // and short-circuits the line to its full extent.
    float drawElapsed = lineAnimation.y;
    float segmentDuration = data2.w > 0.0 ? data2.w : 0.5;
    float lineProgress = drawElapsed <= -1e8 ? 1.0
        : clamp((drawElapsed - data2.z) / segmentDuration, 0.0, 1.0);
    if (demoReveal.w > .5 && data1.w >= demoReveal.y) lineProgress = demoOpacity(data1.w);
    if (lineProgress <= 0.0) return;
    vec3 grownEnd = normalize(mix(start, end, lineProgress));
    float lineMinDepth = 0.020 * (1.0 - lensBlend) - 0.35 * lensBlend;
    if(dot(start,cameraForward)<=lineMinDepth||dot(grownEnd,cameraForward)<=lineMinDepth) { return; }
    vec2 a=project(start),b=project(grownEnd);
    if (invisibleBounds(min(a,b), max(a,b), pixelScale + .5)) return;
    vec2 direction=normalize((b-a)*viewport+vec2(.0001,0));
    shape.xy = vec2(corner.y * (pixelScale + .5), pixelScale);
    ndc=mix(a,b,corner.x*.5+.5)+vec2(-direction.y,direction.x)*shape.x*2.0/viewport;
    float appear=smoothstep(0.0,0.4,lineProgress);
    float phase=data2.y*1.7+data2.x*5.3;
    float time=lineAnimation.w*2.5*(lightAppearance?1.0:1.6);
    float wave=clamp(.5+.5*sin(time*.55+phase)+.08*sin(time*1.31+phase*2.1),0.0,1.0);
    appearance.w=revealOpacity*appear*lineOpacity*(1.0-lineFlicker*wave)*chartOpacity;
#elif defined(LINE_GROWTH_EFFECT)
    if (lineAnimation.x < -1.5 || (lineAnimation.x >= 0.0 && abs(data2.x - lineAnimation.x) > 0.25)) {
        return;
    }
    float duration = data2.w > 0.0 ? data2.w : 0.5;
    float grown = lineAnimation.y - data2.z;
    float progress = clamp(grown / duration, 0.0, 1.0);
    float tip = (grown > 0.0 && grown < duration)
        ? smoothstep(0.0, 0.15, progress) * (1.0 - smoothstep(0.88, 1.0, progress))
        : 0.0;
    float ringAge = (grown - duration) / 0.8;
    bool showsRing = ringAge >= 0.0 && ringAge < 1.0;
    if ((tip <= 0.001 && !showsRing) || lineAnimation.z <= 0.0) {
        return;
    }
    vec3 direction = rotateSky(normalize(mix(normalize(data0.xyz), normalize(data1.xyz), progress)));
    float lineMinDepth = 0.020 * (1.0 - lensBlend) - 0.35 * lensBlend;
    if (dot(direction, cameraForward) <= lineMinDepth) {
        return;
    }
    vec2 center = project(direction);
    float radiusPixels = viewport.y * (showsRing ? 0.034 : 0.022);
    if (invisibleBounds(center, center, radiusPixels)) return;
    ndc = center + corner * radiusPixels * 2.0 / viewport;
    shape = vec4(tip, showsRing ? ringAge : -1.0, lineAnimation.z * chartOpacity, 0.0);
#else
    // data0: direction/kind; data1: source size, brightness, seed, order; data2: style, opacity, reward index.
    bool landedGlass = data0.w > .5 && data0.w < 1.5 && sourceGlass > .5;
    if ((starPass == 1 && landedGlass) || (starPass == 2 && !landedGlass)) {
        return;
    }
    float kind=data0.w,phase=data1.w*2.39996,seed=data1.z;
    bool isCluster = kind > 3.5;
    if (isCluster && pleiadesOpacity <= 0.0) { return; }
    bool posed=!isCluster&&abs(kind-poseTarget.x)<.25&&abs(data2.z-poseTarget.y)<.25;
    bool exempt = opacityExemption.x >= 0.0 && data2.z >= opacityExemption.x && data2.z <= opacityExemption.y;
    float isolationScale = (exempt || isCluster) ? 1.0 : skyIsolationOpacity;
    float opacityScale = (posed ? poseAppearance.x : 1.0) * ((kind>.5 && kind<1.5 && !exempt) ? constellationOpacity : 1.0) * isolationScale;
    if (data2.y <= 0.0 || opacityScale <= 0.0 || chartOpacity <= 0.0) return;
    if (landedGlass && starFaceOpacity == 0.0 &&
        (rippleReceiver <= .5 || rewardRippleCount == 0) &&
        (dailyLimitReceiver <= .5 || dailyLimitTiming.x < 0.0)) return;
    float revealOpacity=demoOpacity(data2.w);
    if (data2.w >= 0.0 && demoRevisit.w >= 0.0) {
        float yaw = revisitYaw(rotateSky(normalize(data0.xyz)), data2.w < demoReveal.y);
        if (cleared(yaw)) revealOpacity = smoothstep(0.0,1.0,relit(yaw,0.0));
    }
    vec3 direction=normalize(posed?poseDirectionScale.xyz:data0.xyz);
    // Paywall ambient and scatter stars are authored in the environment's frame. Polaris fixes the spin axis.
    bool isPolaris = kind > 2.5 && kind < 3.5;
    if (!isPolaris && (!fixedAmbientStars || (kind != 0.0 && kind != 2.0))) direction=rotateSky(direction);
    if (kind == 2.0) {
        if (demoReveal.w > .5) {
            float offset = mod(atan(direction.x, -direction.z) - demoRevisit.x, twoPi);
            float relight = revisitYaw(direction, false);
            revealOpacity = cleared(relight) ? smoothstep(0.0, 1.0, relit(relight, 0.0))
                : smoothstep(0.0, .17, demoRevisit.z - offset);
        } else {
            revealOpacity = scatterPreviewOpacity;
        }
    }
    if (revealOpacity <= 0.0) { return; }
    bool rewardTarget=abs(kind-rewardOptions.x)<.25&&abs(data2.z-rewardOptions.y)<.25;
    float birth=rewardOptions.z,landingAge=-1.0,landingSwing=0.0;
    float identity=kind<1.5?data2.z:-(data2.z+1.0);
    if(kind>.5&&kind<2.5) for(int i=0;i<rewardBirthCount;i++) {
        if(abs(identity-rewardBirths[i].x)<.25) {
            rewardTarget=true;birth=rewardBirths[i].y;landingAge=rewardBirths[i].z;landingSwing=rewardBirths[i].w;break;
        }
    }
    bool withheld=(abs(kind-withheldTargets.x)<.25&&abs(data2.z-withheldTargets.y)<.25)
        ||(abs(kind-withheldTargets.z)<.25&&abs(data2.z-withheldTargets.w)<.25);
    if(withheld&&!rewardTarget) { return; }
    if (rewardTarget && (birth <= .18 || (birth >= 2.0 && birth - 2.0 <= .18))) return;
    bool isShowcaseStar=kind>.5&&kind<1.5&&showcaseStar.x>=.5&&abs(data2.z-showcaseStar.x)<.25;
    if(isShowcaseStar) {
        showcaseBody=clamp(showcaseStar.y,0.0,1.0);
        showcaseHalo=clamp(showcaseStar.z,0.0,1.0);
        if(showcaseBody<.001&&showcaseHalo<.001) { return; }
    }
    bool isShowcaseFlying=isShowcaseStar&&showcaseFlight.w>.5;
    float starMinDepth = 0.001 * (1.0 - lensBlend) - 0.35 * lensBlend;
    if(!isShowcaseFlying&&dot(direction,cameraForward)<=starMinDepth) { return; }
    float shell=kind<.5?500.0:(kind<1.5?470.0:(kind<2.5?466.0:470.0));
    // Instance sizes use StarryForegroundParameters.constellationSize (scaled from 65 to 95).
    // Keep the iOS 40/65 glass-to-classic ratio so both classic and glass stars scale uniformly.
    float presentationScale=kind>.5&&kind<1.5&&sourceGlass>.5?focusSizeScale:1.0;
    float sourceSize=data1.x*presentationScale;
    if(kind>.5&&kind<1.5&&sourceGlass>.5) sourceSize*=40.0/65.0;
    float extent=kind>.5&&kind<1.5?1.65:(kind>4.5?max(1.0,m45Light.z):1.0);
    float glassRadiusScale = landedGlass ? .84 : 1.0;
    float specialMargin = (landedGlass && faceVariant >= 4.5 && abs(faceVariant - 6.0) > 0.25) ? 2.1 : 1.0;
    float specialQuadScale = (landedGlass && faceVariant >= 4.5) ? (0.834 / 0.52) : 1.0;
    float quadScale = extent * (landedGlass ? 1.4 : 1.0) * specialQuadScale * specialMargin;
    local = corner * (kind > 4.5 ? extent : specialMargin);
    float baseRadius = sourceSize * viewport.y / (4.0 * shell * projectionScale.y);
    float minimumRadius = ((kind<.5 || kind>2.5) ? .45 : .75) * pixelScale;
    float starCameraZ = dot(direction, cameraForward);
    float nebulaScale = (kind > 3.5 && kind < 4.5) ? (1.0 / max(0.14, starCameraZ * starCameraZ)) : 1.0;
    vec2 centerNdc=isShowcaseFlying?showcaseFlight.xy:project(direction);
    float centerRayY = cameraForward.y + cameraUp.y * projectionScale.y * centerNdc.y;
    if (centerRayY < 0.0 || any(greaterThan(abs(centerNdc), vec2(1.0)))) {
        // Twinkle peaks at 1.224x; the landing pulse can add another 1.45x.
        float bound = max(2.0 * abs(baseRadius), minimumRadius) * glassRadiusScale * nebulaScale;
        if (isShowcaseFlying) bound *= abs(showcaseFlight.z);
        bool daily = dailyLimitReceiver > .5 && dailyLimitTiming.x >= 0.0;
        if (daily) bound = max(bound, viewport.y * .0055 / extent * presentationScale);
        if (posed) bound *= abs(poseDirectionScale.w);
        if (daily || (rippleReceiver > .5 && rewardRippleCount > 0)) bound *= 4.0;
        // A rotated square stays within its circumcircle, including its halo.
        if (invisibleBounds(centerNdc, centerNdc, 1.415 * bound * quadScale)) return;
    }
    float sizePulse=1.0,time=animationTime*2.5;
    if(kind>.5&&kind<1.5) {
        // iOS: glass keeps the 2D size breath at full constellation speed (0.37), while
        // brightness pulse alone uses the slower 1.75 period. Classic gems share both.
        float sizeTime=time;
        if(sourceGlass>.5) time /= 1.75;
        else sizeTime=time;
        float sizeAmp=sourceGlass>.5?.37:.16;
        sizePulse+=sizeAmp*.35*(sin(sizeTime*.62+phase)*.75+sin(sizeTime*1.13+phase*2.3)*.25);
        pulse+=.5*(sin(time*1.07+phase*1.7)*.7+sin(time*2.13+phase*3.1)*.3);
    } else if(kind>1.5&&kind<2.5) {
        time*=.8+seed*.4;
        sizePulse+=1.4*.16*(sin(time*.58+phase)*.75+sin(time*1.09+phase*2.3)*.25);
        pulse+=1.4*.42*(sin(time*1.03+phase*1.7)*.7+sin(time*2.07+phase*3.1)*.3);
    } else if(kind>2.5 && kind<3.5) {
        float breath = sin(animationTime * 1.35) * 0.78 + sin(animationTime * 2.55 + 0.9) * 0.22;
        sizePulse += 0.14 * breath; pulse += 0.10 * sin(animationTime * 0.73);
    } else if(kind>3.5 && kind<4.5) {
        pulse += 0.04 * sin(animationTime * 0.42 + seed * twoPi);
    } else if(kind>4.5) {
        sizePulse += 0.05 * sin(animationTime * 1.1 + seed * twoPi);
        pulse += 0.14 * sin(animationTime * 1.18 + seed * twoPi);
    } else pulse+=(lightAppearance?.8:.9)*sin(animationTime*(lightAppearance?2.2:2.5)+seed*twoPi);
    float rewardBrightness=1.0,landingHighlight=0.0;
    if(rewardTarget&&(birth<1.0||(birth>=2.0&&birth<3.5))) {
        bool reducesMotion=birth>=2.0;
        float progress=reducesMotion?birth-2.0:birth;
        rewardBrightness=smoothstep(.18,.64,progress);
        float twinkleBlend=smoothstep(.64,1.0,progress);
        sizePulse=mix(1.0,sizePulse,twinkleBlend);
        pulse=mix(1.0,pulse,twinkleBlend);
        landingHighlight=smoothstep(.18,.44,progress)*(1.0-smoothstep(.44,1.0,progress))*(reducesMotion?.15:.6);
    }
    if(posed&&kind>.5&&kind<1.5&&poseAppearance.z>=0.0&&poseAppearance.z<1.0) {
        float progress=poseAppearance.z;
        pulse+=.6*smoothstep(.18,.44,progress)*(1.0-smoothstep(.44,1.0,progress));
    }
    if(rewardTarget&&landingAge>=0.0) {
        // Landing age replaces the short birth highlight; adding both blows out the tips.
        bool growthArrival = birth >= 3.5;
        float strength = growthArrival ? 0.95 : (birth >= 2.0 ? .15 : .6);
        landingHighlight=smoothstep(.10,.28,landingAge)*(1.0-smoothstep(.90,1.80,landingAge))*strength;
        if (growthArrival) {
            sizePulse *= 1.0 + 0.45 * smoothstep(0.0, 0.07, landingAge) * (1.0 - smoothstep(0.12, 0.6, landingAge));
        }
    }
    pulse+=landingHighlight;
    if(rippleReceiver>.5) for(int i=0;i<rewardRippleCount;i++) {
        vec4 ripple=rewardRipples[i];vec2 options=rewardRippleOptions[i];
        float distance=acos(clamp(dot(normalize(data0.xyz),normalize(ripple.xyz)),-1.0,1.0));
        float localTime=ripple.w-distance/.30;
        if(distance<=options.x) rippleGain+=options.y*smoothstep(0.0,.12,localTime)*exp(-max(localTime,0.0)/.45)*(localTime<1.8?1.0:0.0)*(rewardTarget?.25:1.0);
    }
    float dailyLit=0.0;
    if(dailyLimitReceiver>.5 && dailyLimitTiming.x>=0.0) {
        float angle=acos(clamp(dot(direction,dailyLimitSource.xyz),-1.0,1.0));
        float age=dailyLimitTiming.x-angle/max(dailyLimitTiming.z,.001);
        dailyLit=smoothstep(0.0,.35,age)*(1.0-smoothstep(0.0,.45,age-dailyLimitTiming.y));
        float flash=smoothstep(0.0,.12,age)*exp(-max(age,0.0)/.45);
        rippleGain=max(rippleGain,1.0+.62*dailyLit+.18*flash*dailyLit);
    }
    float radius = max(baseRadius * sizePulse, minimumRadius) * glassRadiusScale * nebulaScale;
    if(isShowcaseFlying) radius*=showcaseFlight.z;
    radius=mix(radius,max(radius,viewport.y*.0055/extent*presentationScale),dailyLit);
    vec2 orientedCorner=corner;
    if(posed) {
        radius*=poseDirectionScale.w;
        // The host mirrors the angle for the water pass; both passes use the same material.
        float angle=poseAppearance.y;
        orientedCorner=mat2(cos(angle),sin(angle),-sin(angle),cos(angle))*corner;
    }
    if(rewardTarget&&landingAge>=0.0&&landingAge<1.8) {
        float swing=landingSwing;
        orientedCorner=mat2(cos(swing),sin(swing),-sin(swing),cos(swing))*corner;
    }
    if(rippleGain>1.0) { local = corner * specialMargin * 4.0; orientedCorner*=4.0; }
    ndc=centerNdc+orientedCorner*radius*quadScale*2.0/viewport;
    vStarTipDp = radius * 1.65 * 1.4 * 0.5 * 0.834 / max(pixelScale, 0.5);
    if (solarDisc.w > 0.0 && !rewardTarget && !isShowcaseStar) {
        vec2 pEnv = centerNdc * projectionScale;
        vec3 envRay = normalize(cameraForward + cameraRight * pEnv.x + cameraUp * pEnv.y);
        float sunSep = length(envRay - solarDisc.xyz);
        float sunRadius = solarDisc.w;
        float shade = mix(1.0, smoothstep(sunRadius, sunRadius * 3.8, sunSep), solarSkySun.w);
        float moonDist = length(envRay - solarMoonDisc.xyz);
        if (solarMoonDisc.w > 0.0 && moonDist < solarMoonDisc.w * 1.18 && solarMoonLight.w > 0.0 && solarLunarLimb.w > 0.0) {
            vec3 mAxis = solarMoonDisc.xyz;
            vec3 mTan = cross(mAxis, vec3(0.0, 1.0, 0.0));
            vec3 mRight = dot(mTan, mTan) > 1e-12 ? normalize(mTan) : vec3(1.0, 0.0, 0.0);
            vec3 mUp = cross(mRight, mAxis);
            vec2 mUv = vec2(dot(envRay, mRight), dot(envRay, mUp)) / solarMoonDisc.w;
            float mDepth = sqrt(clamp(1.0 - dot(mUv, mUv), 0.0, 1.0));
            float mAngle = twoPi * solarMoonLight.x;
            float mInc = solarLunarLimb.z > 0.5
                ? dot(mUv, solarLunarLimb.xy) * (2.0 * sqrt(clamp(solarMoonLight.w * (1.0 - solarMoonLight.w), 0.0, 1.0))) + mDepth * (2.0 * solarMoonLight.w - 1.0)
                : mUv.x * sin(mAngle) - mDepth * cos(mAngle);
            float mLit = solarMoonLight.w >= 1.0 ? 1.0 : smoothstep(-0.012, 0.012, mInc);
            shade *= mix(1.0, smoothstep(solarMoonDisc.w, solarMoonDisc.w * 1.18, moonDist), mLit * solarLunarLimb.w);
        }
        float dim = solarSea.z;
        if (solarSkyBlend.z != solarSea.z) {
            float horiz = dot(envRay.xz, envRay.xz);
            float cosAz = dot(envRay.xz, solarSkySun.xz) * inversesqrt(max(horiz * dot(solarSkySun.xz, solarSkySun.xz), 1e-10));
            float sector = smoothstep(0.5, 0.965925826, cosAz) * smoothstep(0.0, 0.94, horiz);
            dim = mix(solarSea.z, solarSkyBlend.z, 1.0 - sector);
        }
        solarVisibility = shade * mix(1.0, solarAir.z, clamp(dim, 0.0, 1.0));
    }
    float opacity=rewardBrightness*revealOpacity*data2.y*opacityScale*chartOpacity*(isCluster?pleiadesOpacity:1.0);
    appearance=vec4(kind,mod(data2.x,8.0),data1.y*rewardBrightness,opacity);
#endif
    gl_Position=vec4(ndc,0,1);
}
