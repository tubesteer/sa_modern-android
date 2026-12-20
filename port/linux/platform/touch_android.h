// On-screen touch controls for the Android port (stage E): the pad the game reads when there is no hardware pad.
//
// The touch layer is not a new input path: it is an SDL virtual game controller (SDL_JoystickAttachVirtualEx, as
// window_sdl2.cpp's test pad is), whose axes and buttons the fingers move. pads_sdl2.cpp sees it as one more pad, so
// PortPadGetState, dinput_pads.cpp and CPad are untouched, and a Bluetooth pad plugged in beside it still works.
//
// Touch is only a pad while the game is played and no cutscene/menu is open (PortTouchSetGameplay). In the menus and
// map, window_sdl2.cpp maps finger events directly to game-scaled cursor moves, left-click taps, and 2-finger pinch
// zoom (no synthetic SDL touch-mouse events).
//
// The layout is in units of the window's HEIGHT, from the left or the right edge and from the bottom, so the circles
// stay round and in reach on any aspect ratio. PortTouchGetControls gives it, with the state, for the overlay that
// draws it.
#ifndef GTASA_PORT_TOUCH_ANDROID_H
#define GTASA_PORT_TOUCH_ANDROID_H

#include <SDL.h>

struct PortTouchControl {
    int kind;          // 0: the stick, 1: a button
    bool anchorRight;  // x is from the right edge, else from the left
    float x, y, r;     // the centre (x from its edge, y from the bottom) and the radius, in window heights
    const char *label;
    bool pressed;
    float knobX, knobY;  // the stick's knob, -1..1 from its centre (y down), else 0
};

// Attaches the virtual pad. False if it can't (or $GTASA_PORT_TOUCH is 0, for a run with a hardware pad only).
bool PortTouchStart();
void PortTouchStop();

// A finger event (SDL_FINGERDOWN/MOTION/UP) with the window's size. True if the touch layer took it.
bool PortTouchHandleEvent(const SDL_Event *event, int width, int height);

// Handles overlay buttons that appear outside normal gameplay (cutscene SKIP pill, map BACK pill).
// Returns true if the finger event was consumed by one of those buttons.
bool PortTouchHandleOverlayEvent(const SDL_Event *event, int width, int height);

// Once each time the event queue is empty (window_sdl2.cpp's PortWindowPollEvent): the fingers' state goes to the pad.
void PortTouchEndOfEvents();

// Lets every finger go (the window lost focus, the app went to the background, the game's state changed).
void PortTouchReleaseAll();

// True while the game is played and no menu/cutscene is open: fingers drive the virtual pad.
void PortTouchSetGameplay(bool playing);
bool PortTouchIsGameplay();

// Cutscene state and one-shot skip request.
void PortTouchSetCutscene(bool active);
bool PortTouchIsCutscene();
bool PortTouchTakeSkipCutscene();

// Pause map state and one-shot back request.
void PortTouchSetMapOpen(bool open);
bool PortTouchIsMapOpen();
bool PortTouchTakeMapBack();

// True while a finger is dragging the camera, and for a moment after: the follow camera's swing back behind the walking
// player (CCam::Process_FollowPed_SA) is held off meanwhile, so the swipe turns the camera while CJ walks.
bool PortTouchCameraActive();

// True on the menu screens that scroll with a finger drag (the save/load/delete lists, the controls list): a vertical
// drag there is the mouse wheel, and a tap on a row is made when the finger lifts.
void PortTouchSetScrollList(bool scrolls);
bool PortTouchIsScrollList();

// The controls, for the overlay. Returns how many were written (at most max).
int PortTouchGetControls(PortTouchControl *out, int max);

#endif
