#include "android_rom_store.h"

#include <filesystem>
#include <fstream>
#include <stdexcept>

#include "resource.h"

const std::map<uint32_t, AndroidRomStore::Spec> AndroidRomStore::specs = {
    {IDR_APPLE2_ROM, {"Apple2.rom", 12288}},
    {IDR_APPLE2_PLUS_ROM, {"Apple2_Plus.rom", 12288}},
    {IDR_APPLE2E_ROM, {"Apple2e.rom", 16384}},
    {IDR_APPLE2E_ENHANCED_ROM, {"Apple2e_Enhanced.rom", 16384}},
    {IDR_APPLE2_VIDEO_ROM, {"Apple2_Video.rom", 2048}},
    {IDR_APPLE2E_ENHANCED_VIDEO_ROM, {"Apple2e_Enhanced_Video.rom", 4096}},
    {IDR_DISK2_16SECTOR_FW, {"DISK2.rom", 256}},
    {IDR_DISK2_13SECTOR_FW, {"DISK2-13sector.rom", 256}},
    {IDR_HDC_SMARTPORT_FW, {"HDC-SmartPort.bin", 256}},
};

AndroidRomStore::AndroidRomStore(std::string directory)
    : directory(std::move(directory)) {}

std::optional<std::pair<const unsigned char *, unsigned int>>
AndroidRomStore::get(uint32_t id) {
    const auto existing = loaded.find(id);
    if (existing != loaded.end()) {
        return std::make_pair(
            existing->second.data(),
            static_cast<unsigned int>(existing->second.size()));
    }

    const auto specIt = specs.find(id);
    if (specIt == specs.end() || directory.empty()) {
        return std::nullopt;
    }

    const std::filesystem::path path =
        std::filesystem::path(directory) / specIt->second.name;
    if (!std::filesystem::is_regular_file(path)) {
        return std::nullopt;
    }

    const auto fileSize = std::filesystem::file_size(path);
    if (fileSize != specIt->second.size) {
        throw std::runtime_error(
            "Invalid ROM size for " + std::string(specIt->second.name) +
            ": " + std::to_string(fileSize) + " != " +
            std::to_string(specIt->second.size));
    }

    std::ifstream stream(path, std::ios::binary);
    if (!stream) {
        throw std::runtime_error(
            "Cannot open user-supplied ROM: " + path.string());
    }

    std::vector<unsigned char> bytes(specIt->second.size);
    stream.read(
        reinterpret_cast<char *>(bytes.data()),
        static_cast<std::streamsize>(bytes.size()));
    if (!stream) {
        throw std::runtime_error(
            "Cannot read user-supplied ROM: " + path.string());
    }

    const auto inserted = loaded.emplace(id, std::move(bytes)).first;
    return std::make_pair(
        inserted->second.data(),
        static_cast<unsigned int>(inserted->second.size()));
}

std::string AndroidRomStore::expectedName(uint32_t id) const {
    const auto it = specs.find(id);
    return it == specs.end() ? std::string() : std::string(it->second.name);
}
