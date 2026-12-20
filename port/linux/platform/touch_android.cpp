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

// Base slot layout:
// 0: MOVE floating stick (drawn at dynamic anchor when touched)
// 1: JUMP / DIVE
// 2: FIRE / PUNCH / weapon icon
// 3: RUN / SWIM
// 4: ENTER / EXIT
// 5: R1 (Lock-on / Handbrake)
// 6: L1 (Swap weapon / Horn)
// 7: R2 (Gas - vehicle only)
// 8: L2 (Brake - vehicle only)
// 9: MENU
// 10: VIEW
const Control controls[] = {
    {KIND_STICK, false, 0.30f, 0.32f, 0.18f, -1, -1, "MOVE"},
    {KIND_BUTTON, true, 0.50f, 0.28f, 0.075f, SDL_CONTROLLER_BUTTON_X, -1, "JUMP"},
    {KIND_BUTTON, true, 0.22f, 0.30f, 0.075f, SDL_CONTROLLER_BUTTON_B, -1, "FIRE"},
    {KIND_BUTTON, true, 0.36f, 0.16f, 0.075f, SDL_CONTROLLER_BUTTON_A, -1, "RUN"},
    {KIND_BUTTON, true, 0.36f, 0.44f, 0.075f, SDL_CONTROLLER_BUTTON_Y, -1, "ENTER"},
    {KIND_BUTTON, true, 0.12f, 0.62f, 0.068f, SDL_CONTROLLER_BUTTON_RIGHTSHOULDER, -1, "R1"},
    {KIND_BUTTON, true, 0.12f, 0.78f, 0.068f, SDL_CONTROLLER_BUTTON_LEFTSHOULDER, -1, "L1"},
    {KIND_BUTTON, true, 0.20f, 0.22f, 0.088f, SDL_CONTROLLER_BUTTON_A, -1, "R2"},
    {KIND_BUTTON, true, 0.44f, 0.22f, 0.082f, SDL_CONTROLLER_BUTTON_X, -1, "L2"},
    {KIND_BUTTON, false, 0.10f, 0.90f, 0.052f, SDL_CONTROLLER_BUTTON_START, -1, "MENU"},
    {KIND_BUTTON, false, 0.24f, 0.90f, 0.052f, SDL_CONTROLLER_BUTTON_BACK, -1, "VIEW"},
};
const int NUM_CONTROLS = sizeof(controls) / sizeof(controls[0]);

// Tuning grounded in decompiled libGTASA (WidgetRegionMove.cpp / WidgetRegionLook.cpp)
const float LEFT_STICK_ZONE = 0.35f;
const float LEFT_STICK_TOP = 0.35f;     // touches starting left of this fraction activate floating stick
const float BUTTON_REACH = 1.25f;
const float STICK_DEADZONE = 0.06f;      // crisp response without jitter
const float DOUBLE_TAP_WINDOW = 0.33f;   // WidgetRegionMove::IsDoubleTapped()
const float LOOK_BACK_HOLD = 0.50f;      // WidgetRegionLook::Update() hold duration
const float LOOK_BACK_MOVE_TOL = 0.035f; // max drift (in window heights) while holding for look-back
const float CAM_DELTA_SCALE = 4.2f;      // raw pixel delta mapped cleanly into DirectInput mouse
const float CAM_DELTA_CLAMP = 128.0f;    // matches WidgetRegionLook +/- 128 clamp

const int MAX_FINGERS = 10;
const int CAMERA = -2;
const int IGNORED = -3;

struct Finger {
    bool used;
    SDL_FingerID id;
    int control;
    float x, y;
    float startX, startY;
    float dx, dy;
    double downTime;
    bool disableLookBack;
    bool lookBackActive;
};

SDL_Joystick *pad;
bool gameplay;
bool cutsceneActive;
bool skipCutscenePending;
bool mapOpen;
bool mapBackPending;
bool mapTapTracking;
SDL_FingerID mapTapFingerId;
float mapTapStartX, mapTapStartY;
bool mapTapMoved;
int mapTapCount;
int mapRightClickFrames;
bool scrollListOpen;
int contextFlags = 0;
int activeWeaponType = 0;

Finger fingers[MAX_FINGERS];
int windowW = 1, windowH = 1;
int lastAxis[SDL_CONTROLLER_AXIS_MAX];
int lastButton[SDL_CONTROLLER_BUTTON_DPAD_RIGHT + 1];

// Floating analog stick state (mirrors m_vecTouchAnchorInternal)
float floatStickX = 0.30f; // normalized in window heights from left edge
float floatStickY = 0.32f; // normalized in window heights from bottom edge
double lastStickTapTime = -10.0;
bool crouchToggle = false;
double crouchPulseUntil = 0.0;

// Camera delta accumulator (drained by DInput8_GetMouseState in osw_linux.cpp)
float pendingCamDx = 0.0f;
float pendingCamDy = 0.0f;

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
    case 2:  // FIRE / PUNCH / weapon icon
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
    float hw = 0.16f * h;
    float hh = 0.085f * h;
    return px >= cx - hw && px <= cx + hw && py >= cy - hh && py <= cy + hh;
}

void CenterOf(int index, float *px, float *py)
{
    const Control &c = controls[index];
    if (c.kind == KIND_STICK) {
        *px = floatStickX * windowH;
        *py = windowH - floatStickY * windowH;
        return;
    }
    *px = c.anchorRight ? windowW - c.x * windowH : c.x * windowH;
    *py = windowH - c.y * windowH;
}

// Mirrors WidgetRegionMove::ClampInternalTouchAnchor()
void SetFloatingStickAnchor(float px, float py)
{
    float r = controls[0].r;
    float minX = r;
    float maxX = ((float)windowW / (float)windowH) * 0.55f;
    float minY = r;
    float maxY = 0.78f;
    floatStickX = Clamp(px / (float)windowH, minX, maxX);
    floatStickY = Clamp(((float)windowH - py) / (float)windowH, minY, maxY);
}

// Mirrors WidgetRegionLook::OnInitialTouch(): disable look-back if touch starts near an enabled button
bool NearAnyEnabledButton(float px, float py)
{
    for (int i = 1; i < NUM_CONTROLS; i++) {
        if (!GetControlState(i, NULL))
            continue;
        float cx, cy;
        CenterOf(i, &cx, &cy);
        float dx = px - cx;
        float dy = py - cy;
        float width = controls[i].r * windowH * 2.0f;
        if (sqrtf(dx * dx + dy * dy) < width)
            return true;
    }
    return false;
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

int HitButton(float px, float py)
{
    int best = -1;
    float bestDistance = 1e9f;
    for (int i = 1; i < NUM_CONTROLS; i++) {
        if (!GetControlState(i, NULL))
            continue;
        float cx, cy;
        CenterOf(i, &cx, &cy);
        float distance = sqrtf((px - cx) * (px - cx) + (py - cy) * (py - cy));
        float reach = controls[i].r * windowH * BUTTON_REACH;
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
        if (fingers[i].used && fingers[i].control == 0)
            return true;
    }
    return false;
}

// Mirrors WidgetRegionMove::IsTouched(): direct linear -1..1 mapping without sluggish lag
void StickOffset(const Finger &finger, float *ox, float *oy)
{
    float cx, cy;
    CenterOf(0, &cx, &cy);
    float radius = controls[0].r * windowH;
    float dx = (finger.x - cx) / radius;
    float dy = (finger.y - cy) / radius;
    float length = sqrtf(dx * dx + dy * dy);
    if (length > 1.0f) {
        dx /= length;
        dy /= length;
        length = 1.0f;
    }
    if (length < STICK_DEADZONE) {
        *ox = 0.0f;
        *oy = 0.0f;
        return;
    }
    float scale = (length - STICK_DEADZONE) / (1.0f - STICK_DEADZONE) / length;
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

    const double now = NowSeconds();
    const bool inVehicle = (contextFlags & TOUCH_CTX_VEHICLE) != 0;
    const bool inWater = (contextFlags & TOUCH_CTX_WATER) != 0;

    bool down[NUM_CONTROLS];
    memset(down, 0, sizeof(down));
    float leftX = 0.0f, leftY = 0.0f;
    bool lookBack = false;

    for (int i = 0; i < MAX_FINGERS; i++) {
        Finger &finger = fingers[i];
        if (!finger.used)
            continue;
        if (finger.control == CAMERA) {
            // Direct 1:1 delta accumulation clamped to +/-128 (WidgetRegionLook.cpp)
            pendingCamDx = Clamp(pendingCamDx + finger.dx * CAM_DELTA_SCALE, -CAM_DELTA_CLAMP, CAM_DELTA_CLAMP);
            pendingCamDy = Clamp(pendingCamDy - finger.dy * CAM_DELTA_SCALE, -CAM_DELTA_CLAMP, CAM_DELTA_CLAMP);
            finger.dx = 0.0f;
            finger.dy = 0.0f;

            // Hold-to-look-back after 0.50s without dragging
            float driftX = finger.x - finger.startX;
            float driftY = finger.y - finger.startY;
            float drift = sqrtf(driftX * driftX + driftY * driftY);
            if (!finger.disableLookBack && !inWater && drift < LOOK_BACK_MOVE_TOL * windowH) {
                if ((now - finger.downTime) >= LOOK_BACK_HOLD) {
                    finger.lookBackActive = true;
                }
            } else {
                finger.lookBackActive = false;
            }
            if (finger.lookBackActive)
                lookBack = true;
        } else if (finger.control == 0) {
            StickOffset(finger, &leftX, &leftY);
        } else if (finger.control > 0 && GetControlState(finger.control, NULL)) {
            down[finger.control] = true;
        }
    }

    SetAxis(SDL_CONTROLLER_AXIS_LEFTX, ToAxis(leftX));
    SetAxis(SDL_CONTROLLER_AXIS_LEFTY, ToAxis(leftY));
    SetAxis(SDL_CONTROLLER_AXIS_RIGHTX, 0);
    SetAxis(SDL_CONTROLLER_AXIS_RIGHTY, 0);

    int buttons[SDL_CONTROLLER_BUTTON_DPAD_RIGHT + 1];
    memset(buttons, 0, sizeof(buttons));
    int triggerLeft = 0, triggerRight = 0;
    for (int i = 1; i < NUM_CONTROLS; i++) {
        if (!down[i])
            continue;
        if (controls[i].button >= 0)
            buttons[controls[i].button] = 1;
        if (controls[i].axis == SDL_CONTROLLER_AXIS_TRIGGERLEFT)
            triggerLeft = 32767;
        if (controls[i].axis == SDL_CONTROLLER_AXIS_TRIGGERRIGHT)
            triggerRight = 32767;
    }

    // Double-tap left stick pulses crouch button (L3) when on foot
    if (!inVehicle && !inWater && now < crouchPulseUntil) {
        buttons[SDL_CONTROLLER_BUTTON_LEFTSTICK] = 1;
    }
    // Hold camera region triggers look-back (R3)
    if (lookBack) {
        buttons[SDL_CONTROLLER_BUTTON_RIGHTSTICK] = 1;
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
    scrollListOpen = false;
    contextFlags = 0;
    activeWeaponType = 0;
    floatStickX = controls[0].x;
    floatStickY = controls[0].y;
    pendingCamDx = 0.0f;
    pendingCamDy = 0.0f;
    fprintf(stderr, "touch: virtual pad attached (GTASA Android feel)\n");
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

        const double now = NowSeconds();
        int btn = HitButton(px, py);
        int control = IGNORED;
        bool disableLB = false;

        if (btn >= 0) {
            // Locked to this button until finger lifts
            control = btn;
        } else if (!StickTaken() && px < LEFT_STICK_ZONE * width && py > LEFT_STICK_TOP * height) {
            // Floating analog stick snaps right under the thumb
            control = 0;
            SetFloatingStickAnchor(px, py);
            if ((now - lastStickTapTime) <= DOUBLE_TAP_WINDOW) {
                crouchToggle = !crouchToggle;
                crouchPulseUntil = now + 0.14;
                lastStickTapTime = -10.0;
            } else {
                lastStickTapTime = now;
            }
        } else {
            // Camera look region everywhere else
            control = CAMERA;
            disableLB = NearAnyEnabledButton(px, py);
        }

        finger->id = event->tfinger.fingerId;
        finger->control = control;
        finger->x = px;
        finger->y = py;
        finger->startX = px;
        finger->startY = py;
        finger->dx = 0.0f;
        finger->dy = 0.0f;
        finger->downTime = now;
        finger->disableLookBack = disableLB;
        finger->lookBackActive = false;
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
                pendingCamDx = Clamp(pendingCamDx + finger->dx * CAM_DELTA_SCALE, -CAM_DELTA_CLAMP, CAM_DELTA_CLAMP);
                pendingCamDy = Clamp(pendingCamDy - finger->dy * CAM_DELTA_SCALE, -CAM_DELTA_CLAMP, CAM_DELTA_CLAMP);
            }
            finger->used = false;
            finger->lookBackActive = false;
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
    pendingCamDx = 0.0f;
    pendingCamDy = 0.0f;
    crouchPulseUntil = 0.0;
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
        if (event->type == SDL_FINGERDOWN) {
            if (HitMapBack(px, py, width, height)) {
                mapBackPending = true;
                mapTapTracking = false;
                return true;
            }
            mapTapCount++;
            if (mapTapCount == 1) {
                mapTapTracking = true;
                mapTapFingerId = event->tfinger.fingerId;
                mapTapStartX = px;
                mapTapStartY = py;
                mapTapMoved = false;
            } else {
                // Multi-touch (pinch zoom): cancel single-tap waypoint
                mapTapTracking = false;
            }
            return false;
        }
        if (event->type == SDL_FINGERMOTION && mapTapTracking && event->tfinger.fingerId == mapTapFingerId) {
            float dx = px - mapTapStartX;
            float dy = py - mapTapStartY;
            if (dx * dx + dy * dy > 18.0f * 18.0f)
                mapTapMoved = true;
            return false;
        }
        if (event->type == SDL_FINGERUP) {
            if (mapTapCount > 0)
                mapTapCount--;
            if (mapTapTracking && event->tfinger.fingerId == mapTapFingerId) {
                if (!mapTapMoved) {
                    // Single tap on map -> toggle waypoint (right mouse click in PC GTA SA)
                    mapRightClickFrames = 2;
                }
                mapTapTracking = false;
            }
            return false;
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
    if (!open) {
        mapBackPending = false;
        mapTapTracking = false;
        mapTapCount = 0;
        mapRightClickFrames = 0;
    }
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

bool PortTouchTakeMapRightClick()
{
    if (mapRightClickFrames <= 0)
        return false;
    mapRightClickFrames--;
    return true;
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
        dst.x = (i == 0) ? floatStickX : controls[i].x;
        dst.y = (i == 0) ? floatStickY : controls[i].y;
        dst.r = controls[i].r;
        dst.label = label;
        dst.pressed = false;
        dst.knobX = 0.0f;
        dst.knobY = 0.0f;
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
