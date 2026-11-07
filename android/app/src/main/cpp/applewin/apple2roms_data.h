#pragma once

#include <cstdint>
#include <map>
#include <utility>

namespace apple2roms {
extern const std::map<
    uint32_t,
    std::pair<const unsigned char *, unsigned int>
> data;
}
