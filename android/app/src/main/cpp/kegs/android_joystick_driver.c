// Replaces KEGS's joystick_driver.c on Android: the joystick is whatever
// Pocket6502 sets (touch stick, gamepad) through kegs_machine_set_paddle_*.
// KEGS reads it as "native joystick 1" (kegs_machine_started sets that).

#include "defc.h"
#include "kegs_machine.h"

extern int g_paddle_buttons;
extern int g_paddle_val[];
extern int g_joystick_native_type1;
extern int g_joystick_native_type2;

void joystick_init(void) {
    g_joystick_native_type1 = 1;
    g_joystick_native_type2 = -1;
}

// Called by paddle_trigger() on $C070: set the paddle values and their
// timers from now.
void joystick_update(dword64 dfcyc) {
    int x, y, buttons;
    kegs_machine_joystick(&x, &y, &buttons);
    g_paddle_val[0] = x;
    g_paddle_val[1] = y;
    g_paddle_val[2] = 32767;
    g_paddle_val[3] = 32767;
    g_paddle_buttons = 0xc | buttons;
    paddle_update_trigger_dcycs(dfcyc);
}

void joystick_update_buttons(void) {
    int x, y, buttons;
    kegs_machine_joystick(&x, &y, &buttons);
    g_paddle_buttons = 0xc | buttons;
}

void joystick_callback_init(int native_type) {
    (void)native_type;
}

void joystick_callback_update(word32 buttons, int paddle_x, int paddle_y) {
    (void)buttons; (void)paddle_x; (void)paddle_y;
}
