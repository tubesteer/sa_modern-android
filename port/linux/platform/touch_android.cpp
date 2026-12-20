// On-screen touch controls for the Android port: see touch_android.h.
//
// C++98, as the port's other platform units (-std=gnu++98): no auto, nullptr or range-for.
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
    float x, y, r;  // in window heights
    int button;     // an SDL_CONTROLLER_BUTTON_*, or -1
    int axis;       // a trigger's SDL_CONTROLLER_AXIS_*, or -1
    const char *label;
};

// The layout. Face buttons are SDL's A/B/X/Y, which pads_sdl2.cpp maps to the PS2 pad's cross/circle/square/triangle
// that PC's default pad controls are written for; what each does is the game's own binding (the Controls menu's
// joypad page), these are the places and the names a player expects. Change the order here and the overlay follows.
const Control controls[] = {
    // the stick, left
    {KIND_STICK, false, 0.36f, 0.34f, 0.20f, -1, -1, "MOVE"},
    // the face buttons, a diamond on the right
    {KIND_BUTTON, true, 0.50f, 0.30f, 0.075f, SDL_CONTROLLER_BUTTON_X, -1, "JUMP"},
    {KIND_BUTTON, true, 0.22f, 0.30f, 0.075f, SDL_CONTROLLER_BUTTON_B, -1, "FIRE"},
    {KIND_BUTTON, true, 0.36f, 0.16f, 0.075f, SDL_CONTROLLER_BUTTON_A, -1, "RUN"},
    {KIND_BUTTON, true, 0.36f, 0.44f, 0.075f, SDL_CONTROLLER_BUTTON_Y, -1, "ENTER"},
    // the shoulders and triggers, up the right edge and along the top
    {KIND_BUTTON, true, 0.12f, 0.66f, 0.065f, SDL_CONTROLLER_BUTTON_RIGHTSHOULDER, -1, "R1"},
    {KIND_BUTTON, true, 0.12f, 0.80f, 0.065f, SDL_CONTROLLER_BUTTON_LEFTSHOULDER, -1, "L1"},
    {KIND_BUTTON, true, 0.26f, 0.88f, 0.060f, -1, SDL_CONTROLLER_AXIS_TRIGGERRIGHT, "R2"},
    {KIND_BUTTON, true, 0.40f, 0.88f, 0.060f, -1, SDL_CONTROLLER_AXIS_TRIGGERLEFT, "L2"},
    // pause and the camera view, top left
    {KIND_BUTTON, false, 0.10f, 0.90f, 0.050f, SDL_CONTROLLER_BUTTON_START, -1, "MENU"},
    {KIND_BUTTON, false, 0.24f, 0.90f, 0.050f, SDL_CONTROLLER_BUTTON_BACK, -1, "VIEW"},
};
const int NUM_CONTROLS = sizeof(controls) / sizeof(controls[0]);

const float STICK_REACH = 1.6f;    // a finger starting this many radii from the stick's centre takes it
const float BUTTON_REACH = 1.3f;   // and this many from a button's
const float DEADZONE = 0.10f;      // of the stick's travel
const float CAMERA_FROM = 0.30f;      // a finger starting right of this fraction of the width, on no control, is the camera
const float CAMERA_FULL = 0.036f;      // the camera stick's full deflection in window heights per 60 Hz frame
const float CAMERA_DEADZONE = 0.0012f; // anti-jitter threshold in window heights
const float CAMERA_CURVE = 1.35f;      // non-linear feel: fine slow aim, fast swipe turn
const float CAMERA_SMOOTH_ON = 26.0f;  // responsive tracking while dragging
const float CAMERA_SMOOTH_OFF = 18.0f; // smooth decay between touch samples / lift
const float STICK_SMOOTH = 30.0f;      // light thumb-jitter filter on left stick
const float CAMERA_SIGN_X = 1.0f;      // -1 to turn the other way
const float CAMERA_SIGN_Y = 1.0f;

const int MAX_FINGERS = 10;
const int CAMERA = -2;
const int IGNORED = -3;

struct Finger {
    bool used;
    SDL_FingerID id;
    int control;  // an index in controls, CAMERA or IGNORED
    float x, y;   // in pixels
    float dx, dy; // the camera's drag since the last frame, in pixels
};

SDL_Joystick *pad;
bool gameplay;
bool cutsceneActive;
bool skipCutscenePending;
bool mapOpen;
bool mapBackPending;
bool scrollList;
Finger fingers[MAX_FINGERS];
int windowW = 1, windowH = 1;
int lastAxis[SDL_CONTROLLER_AXIS_MAX];
int lastButton[SDL_CONTROLLER_BUTTON_DPAD_RIGHT + 1];
float smoothCamX = 0.0f, smoothCamY = 0.0f;
float smoothLeftX = 0.0f, smoothLeftY = 0.0f;
double lastApplyTime = 0.0;
double cameraHoldUntil = 0.0;
const double CAMERA_HOLD_SECONDS = 1.2;  // the swing stays off this long after the last swipe

double NowSeconds()
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (double)ts.tv_sec + (double)ts.tv_nsec * 1e-9;
}

float ApplyCurve(float raw)
{
    float mag = fabsf(raw);
    if (mag < 0.0001f)
        return 0.0f;
    if (mag > 1.0f) mag = 1.0f;
    float curved = powf(mag, CAMERA_CURVE);
    return raw < 0.0f ? -curved : curved;
}

// Overlay pill geometry in window-height units (mirrored in TouchOverlayView.java)
// Cutscene SKIP pill (bottom-right)
bool HitCutsceneSkip(float px, float py, int w, int h)
{
    float cx = w - 0.16f * h;
    float cy = h - 0.12f * h;
    float hw = 0.12f * h;
    float hh = 0.065f * h;
    return px >= cx - hw && px <= cx + hw && py >= cy - hh && py <= cy + hh;
}

// Map BACK pill (top-left)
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

float Clamp(float value, float low, float high)
{
    return value < low ? low : (value > high ? high : value);
}

int ToAxis(float value)
{
    return (int)(Clamp(value, -1.0f, 1.0f) * 32767.0f);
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

// the control under a point: the nearest one that reaches it
int HitControl(float px, float py)
{
    int best = -1;
    float bestDistance = 1e9f;
    for (int i = 0; i < NUM_CONTROLS; i++) {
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

// a stick finger's offset from the stick's centre, -1..1 on each axis, the circle's edge being 1 (y down)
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
    float scale = (length - DEADZONE) / (1.0f - DEADZONE) / length;  // the dead zone cut, the rest spread to 1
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

// the fingers' state to the pad
void Apply()
{
    if (!pad)
        return;
    bool down[NUM_CONTROLS];
    memset(down, 0, sizeof(down));
    float leftX = 0, leftY = 0, cameraX = 0, cameraY = 0;
    for (int i = 0; i < MAX_FINGERS; i++) {
        Finger &finger = fingers[i];
        if (!finger.used)
            continue;
        if (finger.control == CAMERA) {
            cameraX += finger.dx;
            cameraY += finger.dy;
            finger.dx = 0;
            finger.dy = 0;
        } else if (finger.control >= 0) {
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

    float deadPx = CAMERA_DEADZONE * windowH;
    float camLen = sqrtf(cameraX * cameraX + cameraY * cameraY);
    bool camMoving = false;
    float targetCamX = 0.0f, targetCamY = 0.0f;
    if (camLen > deadPx) {
        camMoving = true;
        float scale = (camLen - deadPx) / camLen;
        float full = CAMERA_FULL * windowH * (dt * 60.0f);
        if (full < 1.0f)
            full = 1.0f;
        targetCamX = ApplyCurve(CAMERA_SIGN_X * (cameraX * scale) / full);
        targetCamY = ApplyCurve(CAMERA_SIGN_Y * (cameraY * scale) / full);
    }

    if (camMoving)
        cameraHoldUntil = now + CAMERA_HOLD_SECONDS;

    float camAlpha = 1.0f - expf(-(camMoving ? CAMERA_SMOOTH_ON : CAMERA_SMOOTH_OFF) * dt);
    smoothCamX += (targetCamX - smoothCamX) * camAlpha;
    smoothCamY += (targetCamY - smoothCamY) * camAlpha;
    if (!camMoving && fabsf(smoothCamX) < 0.008f)
        smoothCamX = 0.0f;
    if (!camMoving && fabsf(smoothCamY) < 0.008f)
        smoothCamY = 0.0f;

    float stickAlpha = 1.0f - expf(-STICK_SMOOTH * dt);
    smoothLeftX += (leftX - smoothLeftX) * stickAlpha;
    smoothLeftY += (leftY - smoothLeftY) * stickAlpha;
    if (leftX == 0.0f && fabsf(smoothLeftX) < 0.01f)
        smoothLeftX = 0.0f;
    if (leftY == 0.0f && fabsf(smoothLeftY) < 0.01f)
        smoothLeftY = 0.0f;

    SetAxis(SDL_CONTROLLER_AXIS_LEFTX, ToAxis(smoothLeftX));
    SetAxis(SDL_CONTROLLER_AXIS_LEFTY, ToAxis(smoothLeftY));
    SetAxis(SDL_CONTROLLER_AXIS_RIGHTX, ToAxis(smoothCamX));
    SetAxis(SDL_CONTROLLER_AXIS_RIGHTY, ToAxis(smoothCamY));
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
    // the fingers' presses are injected, and SDL drops a pad's while no window has keyboard focus, which an Android
    // window may not have yet when the game starts
    SDL_SetHint(SDL_HINT_ACCELEROMETER_AS_JOYSTICK, "0");
    SDL_SetHint(SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");
    // window_sdl2.cpp converts menu/map fingers directly to game coordinates, taps, and pinch-to-zoom;
    // never let SDL inject conflicting synthetic mouse events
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
    // a finger SDL made from the mouse (a hardware mouse on a phone) isn't a touch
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
            return true;  // ten fingers are in use
        // what the finger is, decided before it counts as in use: a free slot's control is 0, the stick's index
        int hit = HitControl(px, py);
        int control;
        if (hit >= 0 && controls[hit].kind == KIND_STICK && StickTaken())
            control = IGNORED;  // the stick has a finger already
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
        if (finger)
            finger->used = false;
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
    smoothCamX = 0.0f;
    smoothCamY = 0.0f;
    smoothLeftX = 0.0f;
    smoothLeftY = 0.0f;
    Apply();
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

bool PortTouchCameraActive()
{
    if (!pad || !gameplay)
        return false;
    for (int i = 0; i < MAX_FINGERS; i++) {
        if (fingers[i].used && fingers[i].control == CAMERA)
            return true;
    }
    return NowSeconds() < cameraHoldUntil;
}

void PortTouchSetScrollList(bool scrolls)
{
    scrollList = scrolls;
}

bool PortTouchIsScrollList()
{
    return scrollList;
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
    int count = NUM_CONTROLS < max ? NUM_CONTROLS : max;
    for (int i = 0; i < count; i++) {
        out[i].kind = controls[i].kind;
        out[i].anchorRight = controls[i].anchorRight;
        out[i].x = controls[i].x;
        out[i].y = controls[i].y;
        out[i].r = controls[i].r;
        out[i].label = controls[i].label;
        out[i].pressed = false;
        out[i].knobX = 0;
        out[i].knobY = 0;
        for (int f = 0; f < MAX_FINGERS; f++) {
            if (!fingers[f].used || fingers[f].control != i)
                continue;
            out[i].pressed = true;
            if (controls[i].kind == KIND_STICK)
                StickOffset(fingers[f], &out[i].knobX, &out[i].knobY);
        }
    }
    return count;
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
    const int STRIDE = 8;  // kind, anchorRight, x, y, r, pressed, knobX, knobY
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
