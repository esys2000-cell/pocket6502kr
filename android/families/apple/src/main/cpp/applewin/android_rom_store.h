#pragma once

#include <cstdint>
#include <map>
#include <optional>
#include <string>
#include <utility>
#include <vector>

class AndroidRomStore {
public:
    explicit AndroidRomStore(std::string directory);

    std::optional<std::pair<const unsigned char *, unsigned int>> get(uint32_t id);
    std::string expectedName(uint32_t id) const;

private:
    struct Spec {
        const char *name;
        unsigned int size;
    };

    static const std::map<uint32_t, Spec> specs;
    std::string directory;
    std::map<uint32_t, std::vector<unsigned char>> loaded;
};
