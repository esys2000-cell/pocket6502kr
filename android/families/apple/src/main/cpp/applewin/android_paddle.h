#pragma once

#include <atomic>
#include <cstdint>

#include "linux/paddle.h"

class AndroidPaddle final : public Paddle {
public:
    double getAxis(int axis) const override;
    void setAxes(double x, double y);
    void neutralize();

private:
    static constexpr int32_t kAxisScale = 32767;

    std::atomic<int32_t> mAxisX{0};
    std::atomic<int32_t> mAxisY{0};
};
