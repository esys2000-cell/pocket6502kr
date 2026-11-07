// The KEGS globals the app's glue uses, in one list.
//
// KEGS (KEGS/src, vendored and kept unmodified) declares few of its
// globals in headers. Each glue file used to declare its own, copying
// types and sizes out of KEGS's .c files; a wrong copy compiles and goes
// wrong at run time. Here each is declared once, from KEGS_GLOBALS, and
// kegs_globals_test checks every one's size against KEGS's definition in
// the symbol table. A type or size KEGS changes fails that test.
//
// X(type, name, dims): declared as `extern type name dims;`.
#ifndef KEGS_GLOBALS_H
#define KEGS_GLOBALS_H

#include "defc.h"
#include "sound.h"
#include "scc.h"

// Sizes KEGS keeps in its .c files (checked with their arrays).
#define KEGS_SLINKY_RAM_SIZE 0x100000       // moremem.c SLINKY_RAM_SIZE
#define KEGS_DOC_RAM_SIZE (0x10000 + 16)    // doc.c doc_ram
#define KEGS_MOUSE_FIFO 8                   // adb.c ADB_MOUSE_FIFO
#define KEGS_MAX_EVENTS 64                  // sim65816.c MAX_EVENTS

// adb.c's Mouse_fifo, private to adb.c.
typedef struct {
    dword64 dfcyc;
    int x, y, buttons;
} KegsMouseFifo;

#define KEGS_GLOBALS(X) \
    /* sim65816.c */ \
    X(Engine_reg, engine, ) \
    X(dword64, g_cur_dfcyc, ) \
    X(word32, g_vbl_count, ) \
    X(dword64, g_last_vbl_dfcyc, ) \
    X(dword64, g_dfcyc_scan_int, ) \
    X(int, g_scan_int_events, ) \
    X(int, g_25sec_cntr, ) \
    X(int, g_1sec_cntr, ) \
    X(Event, g_event_start, ) \
    X(Event, g_event_free, ) \
    X(int, g_wait_pending, ) \
    X(int, g_stp_pending, ) \
    X(int, g_engine_doc_int, ) \
    X(int, g_config_iwm_vbl_count, ) \
    X(int, g_halt_sim, ) \
    X(int, g_a2_fatal_err, ) \
    X(int, g_limit_speed, ) \
    X(int, g_zip_speed_mhz, ) \
    X(int, g_rom_version, ) \
    X(byte *, g_memory_ptr, ) \
    X(byte *, g_slow_memory_ptr, ) \
    X(byte *, g_rom_fc_ff_ptr, ) \
    X(word32, g_mem_size_total, ) \
    /* moremem.c */ \
    X(word32, g_c023_val, ) X(word32, g_c029_val_some, ) X(word32, g_c02b_val, ) \
    X(word32, g_c02d_int_crom, ) X(word32, g_c033_data, ) X(word32, g_c034_val, ) \
    X(word32, g_c035_shadow_reg, ) X(word32, g_c036_val_speed, ) X(word32, g_c041_val, ) \
    X(word32, g_c046_val, ) X(word32, g_c05x_annuncs, ) X(word32, g_c068_statereg, ) \
    X(word32, g_c06c_latched_cyc, ) X(word32, g_c06d_val, ) X(word32, g_c06f_val, ) \
    X(word32, g_zipgs_unlock, ) X(word32, g_zipgs_reg_c059, ) X(word32, g_zipgs_reg_c05a, ) \
    X(word32, g_zipgs_reg_c05b, ) X(word32, g_zipgs_reg_c05c, ) X(int, g_em_emubyte_cnt, ) \
    X(word32, g_c03ef_doc_ptr, ) \
    X(int, g_irq_pending, ) X(int, g_paddle_buttons, ) \
    X(word32, g_slinky_addr, ) \
    X(byte, g_slinky_ram, [KEGS_SLINKY_RAM_SIZE]) \
    /* video.c */ \
    X(Kimage, g_mainwin_kimage, ) \
    X(int, g_cur_a2_stat, ) \
    X(int, g_flash_count, ) \
    X(int, g_vbl_border_color, ) \
    X(word32, g_full_refresh_needed, ) \
    X(word32, g_slow_mem_changed, [SLOW_MEM_CH_SIZE]) \
    X(word32, g_a2_filt_stat, [200]) \
    X(word32, g_saved_line_palettes, [2][200][8]) \
    X(word32, g_superhires_scan_save, [2][256]) \
    X(byte, g_cur_border_colors, [270]) \
    X(int, g_status_enable, ) \
    X(int, g_num_lines_prev_superhires, ) \
    X(int, g_num_lines_prev_superhires640, ) \
    /* adb.c */ \
    X(word32, g_adb_repeat_delay, ) X(word32, g_adb_repeat_rate, ) \
    X(word32, g_adb_repeat_info, ) X(word32, g_adb_char_set, ) X(word32, g_adb_layout_lang, ) \
    X(word32, g_adb_interrupt_byte, ) X(word32, g_adb_cmd, ) X(word32, g_adb_cmd_data, [16]) \
    X(word32, g_adb_data, [16]) X(word32, g_c027_val, ) X(word32, g_adb_mode, ) \
    X(word32, g_adb_repeat_vbl, ) X(int, g_adb_state, ) X(int, g_adb_cmd_len, ) \
    X(int, g_adb_cmd_so_far, ) X(int, g_adb_data_pending, ) X(byte, adb_memory, [256]) \
    X(int, g_mouse_a2_x, ) X(int, g_mouse_a2_y, ) X(int, g_mouse_a2_button, ) \
    X(int, g_mouse_fifo_pos, ) X(int, g_mouse_raw_x, ) X(int, g_mouse_raw_y, ) \
    X(int, g_adb_mouse_valid_data, ) X(int, g_adb_mouse_coord, ) \
    X(KegsMouseFifo, g_mouse_fifo, [KEGS_MOUSE_FIFO]) \
    X(int, g_kbd_read_no_update, ) X(int, g_kbd_chars_buffered, ) X(int, g_kbd_buf, [8]) \
    X(int, g_kbd_dev_addr, ) X(int, g_mouse_dev_addr, ) X(int, g_kbd_ctl_addr, ) \
    X(int, g_mouse_ctl_addr, ) X(int, g_kbd_reg0_pos, ) X(int, g_kbd_reg0_data, [16]) \
    X(int, g_kbd_reg3_16bit, ) X(int, g_kbd_paste_rd_pos, ) X(int, g_kbd_paste_wr_pos, ) \
    X(int, g_adb_swap_command_option, ) X(word32, g_virtual_key_up, [4]) \
    /* clock.c */ \
    X(int, g_clk_mode, ) X(int, g_clk_read, ) X(int, g_clk_reg1, ) \
    X(byte *, g_bram_ptr, ) \
    /* iwm.c */ \
    X(Iwm, g_iwm, ) \
    X(int, g_iwm_motor_on, ) X(int, g_fast_disk_emul, ) X(int, g_slow_525_emul_wr, ) \
    X(int, g_cnt_enable2_handshake, ) X(dword64, g_dfcyc_end_emul_wr, ) \
    X(dword64, g_iwm_last_phase_dfcyc, ) X(word32, g_iwm_dynapro_last_vbl_count, ) \
    /* doc.c */ \
    X(byte, doc_ram, [KEGS_DOC_RAM_SIZE]) \
    X(word32, g_doc_sound_ctl, ) X(word32, g_doc_saved_val, ) X(word32, doc_reg_e0, ) \
    X(int, g_doc_num_osc_en, ) X(int, g_doc_vol, ) X(int, g_doc_saved_ctl, ) \
    X(int, g_num_osc_interrupting, ) X(double, g_drecip_osc_en_plus_2, ) \
    X(Doc_reg, g_doc_regs, [32]) \
    /* sound.c */ \
    X(Mockingboard, g_mockingboard, ) X(word32, g_last_mock_vbl_count, ) \
    X(double, g_last_sound_play_dsamp, ) X(double, g_doc_dsamps_extra, ) \
    X(int, g_c030_state, ) X(int, g_c030_val, ) X(dword64, g_c030_dsamp_last_toggle, ) \
    X(int, g_queued_samps, ) X(int, g_queued_nonsamps, ) X(int, g_sound_shm_pos, ) \
    X(word32 *, g_sound_shm_addr, ) X(int, g_audio_enable, ) \
    X(double, g_ay8913_ampl_factor, [16]) \
    /* mockingboard.c */ \
    X(dword64, g_mockingboard_last_int_dusec, ) X(dword64, g_mockingboard_event_int_dusec, ) \
    /* scc.c */ \
    X(Scc, g_scc, [2]) \
    /* paddles.c */ \
    X(dword64, g_paddle_trig_dfcyc, ) X(dword64, g_paddle_dfcyc, [4]) \
    X(int, g_paddle_val, [4]) X(int, g_joystick_type, ) \
    X(int, g_joystick_native_type1, ) X(int, g_joystick_native_type2, ) \
    /* config.c */ \
    X(int, g_config_control_panel, ) X(int, g_config_kegs_update_needed, ) \
    X(char *, g_cfg_rom_path, )

#define KEGS_DECLARE(type, name, dims) extern type name dims;
KEGS_GLOBALS(KEGS_DECLARE)
#undef KEGS_DECLARE

// Tables whose size the glue never takes (declared as KEGS defines them).
extern const char g_kegs_version_str[];
extern const int g_a2_key_to_ascii[][4];
extern const int g_screen_index[];

#endif
