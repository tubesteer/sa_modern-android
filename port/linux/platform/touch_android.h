// On-screen touch controls for the Android port.
#ifndef GTASA_PORT_TOUCH_ANDROID_H
#define GTASA_PORT_TOUCH_ANDROID_H

#include <SDL.h>

enum {
    TOUCH_CTX_VEHICLE = 1 << 0,
    TOUCH_CTX_WATER = 1 << 1,
    TOUCH_CTX_WEAPON = 1 << 2,
    TOUCH_CTX_HAS_ANY_WEAPON = 1 << 3,
};

struct PortTouchControl {
    int kind;          // 0: the stick, 1: a button
    bool anchorRight;  // x is from the right edge, else from the left
    float x, y, r;     // the centre (x from its edge, y from the bottom) and the radius, in window heights
    const char *label;
    bool pressed;
    float knobX, knobY;  // the stick's knob, -1..1 from its centre (y down), else 0
};

bool PortTouchStart();
void PortTouchStop();

bool PortTouchHandleEvent(const SDL_Event *event, int width, int height);
bool PortTouchHandleOverlayEvent(const SDL_Event *event, int width, int height);
void PortTouchEndOfEvents();
void PortTouchReleaseAll();

void PortTouchSetGameplay(bool playing);
bool PortTouchIsGameplay();

void PortTouchSetContext(int flags, int weaponType);
bool PortTouchTakeCameraDelta(float *dx, float *dy);
bool PortTouchCameraActive();

void PortTouchSetCutscene(bool active);
bool PortTouchIsCutscene();
bool PortTouchTakeSkipCutscene();

void PortTouchSetMapOpen(bool open);
bool PortTouchIsMapOpen();
bool PortTouchTakeMapBack();
bool PortTouchTakeMapRightClick();

void PortTouchSetScrollList(bool open);
bool PortTouchIsScrollList();

int PortTouchGetControls(PortTouchControl *out, int max);

#endif
