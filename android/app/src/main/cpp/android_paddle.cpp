#include "android_paddle.h"

#include <algorithm>
#include <cmath>

double AndroidPaddle::getAxis(int axis) const {
    const std::atomic<int32_t> *value = nullptr;
    if (axis == 0) {
        value = &mAxisX;
    } else if (axis == 1) {
        value = &mAxisY;
    } else {
        return 0.0;
    }

    return static_cast<double>(value->load(std::memory_order_relaxed)) / kAxisScale;
}

void AndroidPaddle::setAxes(double x, double y) {
    if (!std::isfinite(x) || !std::isfinite(y)) {
        return;
    }

    const auto toFixedPoint = [](double value) {
        const double clamped = std::clamp(value, -1.0, 1.0);
        return static_cast<int32_t>(std::lround(clamped * kAxisScale));
    };

    mAxisX.store(toFixedPoint(x), std::memory_order_relaxed);
    mAxisY.store(toFixedPoint(y), std::memory_order_relaxed);
}

void AndroidPaddle::neutralize() {
    mAxisX.store(0, std::memory_order_relaxed);
    mAxisY.store(0, std::memory_order_relaxed);
}
