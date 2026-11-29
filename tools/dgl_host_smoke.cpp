#include "stable-diffusion.h"

#include <cmath>
#include <cstdint>
#include <cstdio>

static bool check(bool value, const char* message) {
    if (!value) std::fprintf(stderr, "DGL smoke failure: %s (%s)\n", message, sd_dgl_error());
    return value;
}

int main() {
    const char* valid = "fn main(pixels) { return { output = tensor::add(pixels, 2.0) } }";
    const char* invalid = "fn main(pixels) { return { output = tensor::add(pixels, ) } }";
    if (!check(sd_dgl_check(valid, true) == SD_STATUS_OK, "valid graph rejected")) return 1;
    if (!check(sd_dgl_check(invalid, true) != SD_STATUS_OK, "invalid graph accepted")) return 1;

    const int64_t shape[] = {1, 2, 2};
    const float input[] = {1.f, 2.f, 3.f, 4.f};
    sd_tensor_t* tensor = sd_tensor_create(SD_TENSOR_F32, 3, shape, input, sizeof(input));
    if (!check(tensor != nullptr, "input tensor creation failed")) return 1;
    sd_dgl_tensor_input_t named{"pixels", tensor};
    sd_dgl_ctx_t* ctx = sd_dgl_ctx_create();
    if (!check(ctx != nullptr, "context creation failed")) { sd_tensor_free(tensor); return 1; }

    for (int pass = 0; pass < 2; ++pass) {
        sd_dgl_result_t* result = nullptr;
        if (!check(sd_dgl_run(ctx, valid, &named, 1, &result) == SD_STATUS_OK && result != nullptr, "run failed")) {
            sd_dgl_ctx_free(ctx); sd_tensor_free(tensor); return 1;
        }
        const sd_tensor_t* output = sd_dgl_result_tensor(result, "output");
        bool ok = output != nullptr && sd_tensor_type(output) == SD_TENSOR_F32 && sd_tensor_byte_size(output) == sizeof(input);
        if (ok) {
            const float* values = static_cast<const float*>(sd_tensor_data(output));
            for (int i = 0; i < 4; ++i) ok = ok && std::fabs(values[i] - (input[i] + 2.f)) < 0.0001f;
        }
        sd_dgl_result_free(result);
        if (!check(ok, "unexpected tensor output")) { sd_dgl_ctx_free(ctx); sd_tensor_free(tensor); return 1; }
    }
    sd_dgl_ctx_cancel(ctx); // Idle cancellation must be safe and non-queuing.
    sd_dgl_ctx_free(ctx);
    sd_tensor_free(tensor);
    std::puts("DGL host tensor smoke PASS");
    return 0;
}
