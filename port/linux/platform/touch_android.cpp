#include "touch_android.h"

#include <math.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

namespace {

enum { KIND_STICK = 0, KIND_BUTTON = 1 };

struct Control {
    int kind;
    bool anchorRight;
    float x, y, r;
    int button;
    int axis;
    const char *label;
};

// Base slot layout (order matches index in fingers[] and controls[])
// 0: MOVE stick
// 1: JUMP / DIVE
// 2: FIRE / PUNCH
// 3: RUN / SWIM
// 4: ENTER
// 5: R1 (Lock-on / Handbrake)
// 6: L1 (Swap weapon / Horn)
// 7: R2 (Gas - vehicle only)
// 8: L2 (Brake - vehicle only)
// 9: MENU
// 10: VIEW
const Control controls[] = {
    {KIND_STICK, false, 0.34f, 0.34f, 0.20f, -1, -1, "MOVE"},
    {KIND_BUTTON, true, 0.50f, 0.28f, 0.075f, SDL_CONTROLLER_BUTTON_X, -1, "JUMP"},
    {KIND_BUTTON, true, 0.22f, 0.30f, 0.075f, SDL_CONTROLLER_BUTTON_B, -1, "FIRE"},
    {KIND_BUTTON, true, 0.36f, 0.16f, 0.075f, SDL_CONTROLLER_BUTTON_A, -1, "RUN"},
    {KIND_BUTTON, true, 0.36f, 0.44f, 0.075f, SDL_CONTROLLER_BUTTON_Y, -1, "ENTER"},
    {KIND_BUTTON, true, 0.12f, 0.62f, 0.068f, SDL_CONTROLLER_BUTTON_RIGHTSHOULDER, -1, "R1"},
    {KIND_BUTTON, true, 0.12f, 0.78f, 0.068f, SDL_CONTROLLER_BUTTON_LEFTSHOULDER, -1, "L1"},
    {KIND_BUTTON, true, 0.20f, 0.22f, 0.088f, -1, SDL_CONTROLLER_AXIS_TRIGGERRIGHT, "R2"},
    {KIND_BUTTON, true, 0.44f, 0.22f, 0.082f, -1, SDL_CONTROLLER_AXIS_TRIGGERLEFT, "L2"},
    {KIND_BUTTON, false, 0.10f, 0.90f, 0.052f, SDL_CONTROLLER_BUTTON_START, -1, "MENU"},
    {KIND_BUTTON, false, 0.24f, 0.90f, 0.052f, SDL_CONTROLLER_BUTTON_BACK, -1, "VIEW"},
};
const int NUM_CONTROLS = sizeof(controls) / sizeof(controls[0]);

const float STICK_REACH = 1.55f;
const float BUTTON_REACH = 1.22f;
const float DEADZONE = 0.10f;
const float CAMERA_FROM = 0.0f;
const float CAMERA_MOUSE_SCALE = 0.85f;  // pixel-to-DInput mouse sensitivity
const float STICK_SMOOTH = 30.0f;

const int MAX_FINGERS = 10;
const int CAMERA = -2;
const int IGNORED = -3;

struct Finger {
    bool used;
    SDL_FingerID id;
    int control;
    float x, y;
    float dx, dy;
};

SDL_Joystick *pad;
bool gameplay;
bool cutsceneActive;
bool skipCutscenePending;
bool mapOpen;
bool mapBackPending;
bool scrollListOpen;
int contextFlags = 0;
int activeWeaponType = 0;
Finger fingers[MAX_FINGERS];
int windowW = 1, windowH = 1;
int lastAxis[SDL_CONTROLLER_AXIS_MAX];
int lastButton[SDL_CONTROLLER_BUTTON_DPAD_RIGHT + 1];
float smoothLeftX = 0.0f, smoothLeftY = 0.0f;
float pendingCamDx = 0.0f, pendingCamDy = 0.0f;
double lastApplyTime = 0.0;

double NowSeconds()
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

float Clamp(float value, float low, float high)
{
    return value < low ? low : (value > high ? high : value);
}

int ToAxis(float value)
{
    return (int)(Clamp(value, -1.0f, 1.0f) * 32767.0f);
}

const char *WeaponIconLabel(int w)
{
    switch (w) {
    case 0: return "PUNCH";
    case 1: return "W_BRASSKNUCKLE";
    case 2: return "W_GOLFCLUB";
    case 3: return "W_NIGHTSTICK";
    case 4: return "W_KNIFE";
    case 5: return "W_BAT";
    case 6: return "W_SHOVEL";
    case 7: return "W_POOLCUE";
    case 8: return "W_KATANA";
    case 9: return "W_CHAINSAW";
    case 10: case 12: return "W_DILDO1";
    case 11: case 13: return "W_DILDO2";
    case 14: return "W_FLOWERS";
    case 15: return "W_CANE";
    case 16: case 18: return "W_THROW";
    case 17: return "W_TEARGAS";
    case 19: case 20: case 35: case 36: return "W_ROCKETS";
    case 37: return "W_FLAMETHROWER";
    case 39: return "W_BOMB";
    case 40: return "W_DETONATOR";
    case 41: return "W_SPRAYCAN";
    case 42: return "W_EXTINGUISHER";
    case 43: return "W_CAMERA";
    case 44: case 45: return "W_GOGGLES";
    case 46: return "W_PARACHUTE";
    default: return "FIRE";
    }
}

bool GetControlState(int i, const char **outLabel)
{
    const bool inVehicle = (contextFlags & TOUCH_CTX_VEHICLE) != 0;
    const bool inWater = (contextFlags & TOUCH_CTX_WATER) != 0;
    const bool hasWeapon = (contextFlags & TOUCH_CTX_WEAPON) != 0;
    const bool hasAnyWeapon = (contextFlags & TOUCH_CTX_HAS_ANY_WEAPON) != 0;

    if (outLabel)
        *outLabel = controls[i].label;

    switch (i) {
    case 0:  // MOVE stick
    case 9:  // MENU
    case 10: // VIEW
        return true;
    case 1:  // JUMP / DIVE
        if (inVehicle)
            return false;
        if (outLabel)
            *outLabel = inWater ? "DIVE" : "JUMP";
        return true;
    case 2:  // FIRE / PUNCH
        if (inWater)
            return false;
        if (inVehicle) {
            if (!hasWeapon)
                return false;
            if (outLabel)
                *outLabel = "FIRE";
            return true;
        }
        if (outLabel)
            *outLabel = hasWeapon ? WeaponIconLabel(activeWeaponType) : "PUNCH";
        return true;
    case 3:  // RUN / SWIM
        if (inVehicle)
            return false;
        if (outLabel)
            *outLabel = inWater ? "SWIM" : "RUN";
        return true;
    case 4:  // ENTER / EXIT
        if (inWater)
            return false;
        return true;
    case 5:  // R1 (Lock-on / Handbrake)
        if (inVehicle) {
            if (outLabel)
                *outLabel = "HANDBRAKE";
            return true;
        }
        if (inWater)
            return false;
        return hasWeapon;
    case 6:  // L1 (Horn / Swap weapon)
        if (inVehicle) {
            if (outLabel)
                *outLabel = "L1";
            return true;
        }
        if (inWater)
            return false;
        if (hasAnyWeapon) {
            if (outLabel)
                *outLabel = "SWAP";
            return true;
        }
        return false;
    case 7:  // R2 (Gas pedal)
    case 8:  // L2 (Brake pedal)
        return inVehicle;
    default:
        return false;
    }
}

bool HitCutsceneSkip(float px, float py, int w, int h)
{
    float cx = w - 0.16f * h;
    float cy = h - 0.12f * h;
    float hw = 0.12f * h;
    float hh = 0.065f * h;
    return px >= cx - hw && px <= cx + hw && py >= cy - hh && py <= cy + hh;
}

bool HitMapBack(float px, float py, int w, int h)
{
    (void)w;
    float cx = 0.15f * h;
    float cy = 0.095f * h;
    float hw = 0.125f * h;
    float hh = 0.060f * h;
    return px >= cx - hw && px <= cx + hw && py >= cy - hh && py <= cy + hh;
}

void CenterOf(const Control &c, float *px, float *py)
{
    *px = c.anchorRight ? windowW - c.x * windowH : c.x * windowH;
    *py = windowH - c.y * windowH;
}

Finger *FindFinger(SDL_FingerID id)
{
    for (int i = 0; i < MAX_FINGERS; i++) {
        if (fingers[i].used && fingers[i].id == id)
            return &fingers[i];
    }
    return NULL;
}

Finger *FreeFinger()
{
    for (int i = 0; i < MAX_FINGERS; i++) {
        if (!fingers[i].used)
            return &fingers[i];
    }
    return NULL;
}

int HitControl(float px, float py)
{
    int best = -1;
    float bestDistance = 1e9f;
    for (int i = 0; i < NUM_CONTROLS; i++) {
        if (!GetControlState(i, NULL))
            continue;
        float cx, cy;
        CenterOf(controls[i], &cx, &cy);
        float distance = sqrtf((px - cx) * (px - cx) + (py - cy) * (py - cy));
        float reach = controls[i].r * windowH * (controls[i].kind == KIND_STICK ? STICK_REACH : BUTTON_REACH);
        if (distance <= reach && distance < bestDistance) {
            best = i;
            bestDistance = distance;
        }
    }
    return best;
}

bool StickTaken()
{
    for (int i = 0; i < MAX_FINGERS; i++) {
        if (fingers[i].used && fingers[i].control >= 0 && controls[fingers[i].control].kind == KIND_STICK)
            return true;
    }
    return false;
}

void StickOffset(const Finger &finger, float *ox, float *oy)
{
    float cx, cy;
    CenterOf(controls[finger.control], &cx, &cy);
    float radius = controls[finger.control].r * windowH;
    float dx = (finger.x - cx) / radius;
    float dy = (finger.y - cy) / radius;
    float length = sqrtf(dx * dx + dy * dy);
    if (length > 1.0f) {
        dx /= length;
        dy /= length;
        length = 1.0f;
    }
    if (length < DEADZONE) {
        *ox = 0;
        *oy = 0;
        return;
    }
    float scale = (length - DEADZONE) / (1.0f - DEADZONE) / length;
    *ox = dx * scale;
    *oy = dy * scale;
}

void SetAxis(int axis, int value)
{
    if (lastAxis[axis] == value)
        return;
    lastAxis[axis] = value;
    SDL_JoystickSetVirtualAxis(pad, axis, (Sint16)value);
}

void SetButton(int button, int down)
{
    if (lastButton[button] == down)
        return;
    lastButton[button] = down;
    SDL_JoystickSetVirtualButton(pad, button, (Uint8)down);
}

void Apply()
{
    if (!pad)
        return;
    bool down[NUM_CONTROLS];
    memset(down, 0, sizeof(down));
    float leftX = 0, leftY = 0;
    for (int i = 0; i < MAX_FINGERS; i++) {
        Finger &finger = fingers[i];
        if (!finger.used)
            continue;
        if (finger.control == CAMERA) {
            pendingCamDx += finger.dx * CAMERA_MOUSE_SCALE;
            pendingCamDy += finger.dy * CAMERA_MOUSE_SCALE;
            finger.dx = 0;
            finger.dy = 0;
        } else if (finger.control >= 0 && GetControlState(finger.control, NULL)) {
            if (controls[finger.control].kind == KIND_STICK)
                StickOffset(finger, &leftX, &leftY);
            else
                down[finger.control] = true;
        }
    }

    double now = NowSeconds();
    float dt = (lastApplyTime > 0.0) ? (float)(now - lastApplyTime) : (1.0f / 60.0f);
    lastApplyTime = now;
    dt = Clamp(dt, 0.001f, 0.050f);

    float stickAlpha = 1.0f - expf(-STICK_SMOOTH * dt);
    smoothLeftX += (leftX - smoothLeftX) * stickAlpha;
    smoothLeftY += (leftY - smoothLeftY) * stickAlpha;
    if (leftX == 0.0f && fabsf(smoothLeftX) < 0.01f)
        smoothLeftX = 0.0f;
    if (leftY == 0.0f && fabsf(smoothLeftY) < 0.01f)
        smoothLeftY = 0.0f;

    SetAxis(SDL_CONTROLLER_AXIS_LEFTX, ToAxis(smoothLeftX));
    SetAxis(SDL_CONTROLLER_AXIS_LEFTY, ToAxis(smoothLeftY));
    SetAxis(SDL_CONTROLLER_AXIS_RIGHTX, 0);
    SetAxis(SDL_CONTROLLER_AXIS_RIGHTY, 0);

    int buttons[SDL_CONTROLLER_BUTTON_DPAD_RIGHT + 1];
    memset(buttons, 0, sizeof(buttons));
    int triggerLeft = 0, triggerRight = 0;
    for (int i = 0; i < NUM_CONTROLS; i++) {
        if (!down[i])
            continue;
        if (controls[i].button >= 0)
            buttons[controls[i].button] = 1;
        if (controls[i].axis == SDL_CONTROLLER_AXIS_TRIGGERLEFT)
            triggerLeft = 32767;
        if (controls[i].axis == SDL_CONTROLLER_AXIS_TRIGGERRIGHT)
            triggerRight = 32767;
    }
    SetAxis(SDL_CONTROLLER_AXIS_TRIGGERLEFT, triggerLeft);
    SetAxis(SDL_CONTROLLER_AXIS_TRIGGERRIGHT, triggerRight);
    for (int b = 0; b <= SDL_CONTROLLER_BUTTON_DPAD_RIGHT; b++)
        SetButton(b, buttons[b]);
}

int DeviceIndexOf(SDL_JoystickID id)
{
    for (int i = 0; i < SDL_NumJoysticks(); i++) {
        if (SDL_JoystickGetDeviceInstanceID(i) == id)
            return i;
    }
    return -1;
}

}  // namespace

bool PortTouchStart()
{
    if (pad)
        return true;
    const char *off = getenv("GTASA_PORT_TOUCH");
    if (off && !strcmp(off, "0")) {
        fprintf(stderr, "touch: off ($GTASA_PORT_TOUCH=0)\n");
        return false;
    }
    SDL_SetHint(SDL_HINT_ACCELEROMETER_AS_JOYSTICK, "0");
    SDL_SetHint(SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");
    SDL_SetHint(SDL_HINT_TOUCH_MOUSE_EVENTS, "0");
    SDL_VirtualJoystickDesc desc;
    memset(&desc, 0, sizeof(desc));
    desc.version = SDL_VIRTUAL_JOYSTICK_DESC_VERSION;
    desc.type = SDL_JOYSTICK_TYPE_GAMECONTROLLER;
    desc.naxes = SDL_CONTROLLER_AXIS_MAX;
    desc.nbuttons = SDL_CONTROLLER_BUTTON_DPAD_RIGHT + 1;
    desc.name = "Touch Controls";
    int device = SDL_JoystickAttachVirtualEx(&desc);
    if (device < 0) {
        fprintf(stderr, "touch: SDL_JoystickAttachVirtualEx: %s\n", SDL_GetError());
        return false;
    }
    pad = SDL_JoystickOpen(device);
    if (!pad) {
        fprintf(stderr, "touch: SDL_JoystickOpen: %s\n", SDL_GetError());
        SDL_JoystickDetachVirtual(device);
        return false;
    }
    memset(fingers, 0, sizeof(fingers));
    memset(lastAxis, 0, sizeof(lastAxis));
    memset(lastButton, 0, sizeof(lastButton));
    gameplay = false;
    cutsceneActive = false;
    skipCutscenePending = false;
    mapOpen = false;
    mapBackPending = false;
    contextFlags = 0;
    pendingCamDx = 0.0f;
    pendingCamDy = 0.0f;
    fprintf(stderr, "touch: virtual pad attached\n");
    return true;
}

void PortTouchStop()
{
    if (!pad)
        return;
    SDL_JoystickID id = SDL_JoystickInstanceID(pad);
    SDL_JoystickClose(pad);
    pad = NULL;
    int device = DeviceIndexOf(id);
    if (device >= 0)
        SDL_JoystickDetachVirtual(device);
}

bool PortTouchHandleEvent(const SDL_Event *event, int width, int height)
{
    if (!pad || !gameplay || width <= 0 || height <= 0)
        return false;
    if (event->tfinger.touchId == SDL_MOUSE_TOUCHID)
        return false;
    windowW = width;
    windowH = height;
    float px = event->tfinger.x * width;
    float py = event->tfinger.y * height;
    switch (event->type) {
    case SDL_FINGERDOWN: {
        Finger *finger = FindFinger(event->tfinger.fingerId);
        if (!finger)
            finger = FreeFinger();
        if (!finger)
            return true;
        int hit = HitControl(px, py);
        int control;
        if (hit >= 0 && controls[hit].kind == KIND_STICK && StickTaken())
            control = CAMERA;
        else if (hit >= 0)
            control = hit;
        else if (px >= CAMERA_FROM * width)
            control = CAMERA;
        else
            control = IGNORED;
        finger->id = event->tfinger.fingerId;
        finger->control = control;
        finger->x = px;
        finger->y = py;
        finger->dx = 0;
        finger->dy = 0;
        finger->used = true;
        return true;
    }
    case SDL_FINGERMOTION: {
        Finger *finger = FindFinger(event->tfinger.fingerId);
        if (!finger)
            return true;
        finger->dx += px - finger->x;
        finger->dy += py - finger->y;
        finger->x = px;
        finger->y = py;
        return true;
    }
    case SDL_FINGERUP: {
        Finger *finger = FindFinger(event->tfinger.fingerId);
        if (finger) {
            if (finger->control == CAMERA) {
                pendingCamDx += finger->dx * CAMERA_MOUSE_SCALE;
                pendingCamDy += finger->dy * CAMERA_MOUSE_SCALE;
            }
            finger->used = false;
        }
        return true;
    }
    default:
        return false;
    }
}

void PortTouchEndOfEvents()
{
    Apply();
}

void PortTouchReleaseAll()
{
    memset(fingers, 0, sizeof(fingers));
    smoothLeftX = 0.0f;
    smoothLeftY = 0.0f;
    pendingCamDx = 0.0f;
    pendingCamDy = 0.0f;
    Apply();
}

void PortTouchSetContext(int flags, int weaponType)
{
    contextFlags = flags;
    activeWeaponType = weaponType;
}

bool PortTouchCameraActive()
{
    for (int i = 0; i < MAX_FINGERS; i++) {
        if (fingers[i].used && fingers[i].control == CAMERA)
            return true;
    }
    return false;
}

bool PortTouchTakeCameraDelta(float *dx, float *dy)
{
    if (pendingCamDx == 0.0f && pendingCamDy == 0.0f)
        return false;
    if (dx)
        *dx = pendingCamDx;
    if (dy)
        *dy = pendingCamDy;
    pendingCamDx = 0.0f;
    pendingCamDy = 0.0f;
    return true;
}

bool PortTouchHandleOverlayEvent(const SDL_Event *event, int width, int height)
{
    if (width <= 0 || height <= 0 || event->tfinger.touchId == SDL_MOUSE_TOUCHID)
        return false;
    float px = event->tfinger.x * width;
    float py = event->tfinger.y * height;

    if (cutsceneActive) {
        if (event->type == SDL_FINGERDOWN && HitCutsceneSkip(px, py, width, height)) {
            skipCutscenePending = true;
            return true;
        }
        return false;
    }

    if (mapOpen) {
        if (event->type == SDL_FINGERDOWN && HitMapBack(px, py, width, height)) {
            mapBackPending = true;
            return true;
        }
        return false;
    }

    return false;
}

void PortTouchSetGameplay(bool playing)
{
    if (!pad || playing == gameplay)
        return;
    gameplay = playing;
    PortTouchReleaseAll();
}

void PortTouchSetCutscene(bool active)
{
    if (cutsceneActive == active)
        return;
    cutsceneActive = active;
    if (!active)
        skipCutscenePending = false;
}

bool PortTouchIsCutscene()
{
    return cutsceneActive;
}

bool PortTouchTakeSkipCutscene()
{
    if (!skipCutscenePending)
        return false;
    skipCutscenePending = false;
    return true;
}

void PortTouchSetMapOpen(bool open)
{
    if (mapOpen == open)
        return;
    mapOpen = open;
    if (!open)
        mapBackPending = false;
}

bool PortTouchIsMapOpen()
{
    return mapOpen;
}

void PortTouchSetScrollList(bool open)
{
    scrollListOpen = open;
}

bool PortTouchIsScrollList()
{
    return scrollListOpen;
}

bool PortTouchTakeMapBack()
{
    if (!mapBackPending)
        return false;
    mapBackPending = false;
    return true;
}

int PortTouchGetControls(PortTouchControl *out, int max)
{
    int written = 0;
    for (int i = 0; i < NUM_CONTROLS && written < max; i++) {
        const char *label = NULL;
        if (!GetControlState(i, &label))
            continue;
        PortTouchControl &dst = out[written++];
        dst.kind = controls[i].kind;
        dst.anchorRight = controls[i].anchorRight;
        dst.x = controls[i].x;
        dst.y = controls[i].y;
        dst.r = controls[i].r;
        dst.label = label;
        dst.pressed = false;
        dst.knobX = 0;
        dst.knobY = 0;
        for (int f = 0; f < MAX_FINGERS; f++) {
            if (!fingers[f].used || fingers[f].control != i)
                continue;
            dst.pressed = true;
            if (controls[i].kind == KIND_STICK)
                StickOffset(fingers[f], &dst.knobX, &dst.knobY);
        }
    }
    return written;
}

bool PortTouchIsGameplay()
{
    return pad != NULL && gameplay;
}

#if defined(__ANDROID__)
#include <jni.h>

extern "C" __attribute__((visibility("default")))
jboolean JNICALL Java_com_samodern_android_TouchOverlayView_nativeIsGameplay(JNIEnv *, jclass)
{
    return (PortTouchIsGameplay() && !PortTouchIsCutscene()) ? JNI_TRUE : JNI_FALSE;
}

extern "C" __attribute__((visibility("default")))
jboolean JNICALL Java_com_samodern_android_TouchOverlayView_nativeIsCutscene(JNIEnv *, jclass)
{
    return PortTouchIsCutscene() ? JNI_TRUE : JNI_FALSE;
}

extern "C" __attribute__((visibility("default")))
jboolean JNICALL Java_com_samodern_android_TouchOverlayView_nativeIsMapOpen(JNIEnv *, jclass)
{
    return PortTouchIsMapOpen() ? JNI_TRUE : JNI_FALSE;
}

extern "C" __attribute__((visibility("default")))
jint JNICALL Java_com_samodern_android_TouchOverlayView_nativeGetControls(
    JNIEnv *env, jclass, jfloatArray outFloats, jobjectArray outLabels)
{
    const int MAX_OUT = 16;
    const int STRIDE = 8;
    PortTouchControl list[MAX_OUT];
    int maxLabels = outLabels ? env->GetArrayLength(outLabels) : 0;
    int maxFloats = outFloats ? env->GetArrayLength(outFloats) / STRIDE : 0;
    int cap = MAX_OUT;
    if (maxLabels > 0 && maxLabels < cap) cap = maxLabels;
    if (maxFloats > 0 && maxFloats < cap) cap = maxFloats;
    if (cap <= 0 || !outFloats)
        return 0;

    int count = PortTouchGetControls(list, cap);
    jfloat buf[MAX_OUT * STRIDE];
    for (int i = 0; i < count; i++) {
        int baseIdx = i * STRIDE;
        buf[baseIdx + 0] = (jfloat)list[i].kind;
        buf[baseIdx + 1] = list[i].anchorRight ? 1.0f : 0.0f;
        buf[baseIdx + 2] = list[i].x;
        buf[baseIdx + 3] = list[i].y;
        buf[baseIdx + 4] = list[i].r;
        buf[baseIdx + 5] = list[i].pressed ? 1.0f : 0.0f;
        buf[baseIdx + 6] = list[i].knobX;
        buf[baseIdx + 7] = list[i].knobY;
        if (outLabels && i < maxLabels) {
            jstring s = env->NewStringUTF(list[i].label ? list[i].label : "");
            env->SetObjectArrayElement(outLabels, i, s);
            env->DeleteLocalRef(s);
        }
    }
    env->SetFloatArrayRegion(outFloats, 0, count * STRIDE, buf);
    return count;
}
#endif
