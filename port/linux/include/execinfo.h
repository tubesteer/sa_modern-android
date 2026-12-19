#pragma once

#if defined(__ANDROID__) && (!defined(__ANDROID_API__) || __ANDROID_API__ < 33)

#include <dlfcn.h>
#include <stdio.h>
#include <unistd.h>
#include <unwind.h>

#ifdef __cplusplus
extern "C" {
#endif

struct gtasa_unwind_state {
    void **current;
    void **end;
};

static inline _Unwind_Reason_Code gtasa_unwind_callback(struct _Unwind_Context *context, void *arg)
{
    struct gtasa_unwind_state *state = (struct gtasa_unwind_state *)arg;
    uintptr_t pc = _Unwind_GetIP(context);
    if (pc != 0) {
        if (state->current == state->end)
            return _URC_END_OF_STACK;
        *state->current++ = (void *)pc;
    }
    return _URC_NO_REASON;
}

static inline int backtrace(void **buffer, int size)
{
    if (!buffer || size <= 0)
        return 0;
    struct gtasa_unwind_state state;
    state.current = buffer;
    state.end = buffer + size;
    _Unwind_Backtrace(gtasa_unwind_callback, &state);
    return (int)(state.current - buffer);
}

static inline void backtrace_symbols_fd(void *const *buffer, int size, int fd)
{
    if (!buffer || size <= 0 || fd < 0)
        return;
    for (int i = 0; i < size; ++i) {
        char line[512];
        Dl_info info;
        int len = 0;
        if (dladdr(buffer[i], &info) && info.dli_sname) {
            uintptr_t offset = (uintptr_t)buffer[i] - (uintptr_t)info.dli_saddr;
            len = snprintf(line, sizeof(line), "#%02d %s(%s+0x%lx) [%p]\n",
                           i, info.dli_fname ? info.dli_fname : "?",
                           info.dli_sname, (unsigned long)offset, buffer[i]);
        } else if (dladdr(buffer[i], &info) && info.dli_fname) {
            uintptr_t offset = (uintptr_t)buffer[i] - (uintptr_t)info.dli_fbase;
            len = snprintf(line, sizeof(line), "#%02d %s(+0x%lx) [%p]\n",
                           i, info.dli_fname, (unsigned long)offset, buffer[i]);
        } else {
            len = snprintf(line, sizeof(line), "#%02d [%p]\n", i, buffer[i]);
        }
        if (len > 0) {
            if (len >= (int)sizeof(line))
                len = (int)sizeof(line) - 1;
            ssize_t ignored = write(fd, line, (size_t)len);
            (void)ignored;
        }
    }
}

static inline char **backtrace_symbols(void *const *buffer, int size)
{
    (void)buffer;
    (void)size;
    return NULL;
}

#ifdef __cplusplus
}
#endif

#else
#include_next <execinfo.h>
#endif
