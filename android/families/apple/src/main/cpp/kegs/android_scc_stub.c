// Android replacement for KEGS src/scc_unixdriver.c (left out in CMake).
//
// That file drives a real serial port through termios, and Bionic's
// struct termios has no c_ispeed. A phone has no serial port to open, so
// these do nothing; KEGS's socket serial (scc_socket_driver.c) still builds.

#include "defc.h"
#include "scc.h"

void scc_serial_unix_open(int port) { (void)port; }
void scc_serial_unix_close(int port) { (void)port; }
void scc_serial_unix_change_params(int port) { (void)port; }

void scc_serial_unix_fill_readbuf(dword64 dfcyc, int port, int space_left) {
    (void)dfcyc; (void)port; (void)space_left;
}

void scc_serial_unix_empty_writebuf(int port) { (void)port; }
