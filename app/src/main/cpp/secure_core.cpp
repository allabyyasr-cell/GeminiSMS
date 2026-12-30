#include <jni.h>
#include <string>
#include <fstream>
#include <unistd.h>
#include <cstdlib>
#include <cstdint>

namespace {
    constexpr uint8_t XOR_KEY = 0x5A;
    // PLACEHOLDER_HASH_START
    const uint8_t EXPECTED_HASH_ENC[] = { 0x00 };
    constexpr size_t EXPECTED_HASH_LEN = 0;
    // PLACEHOLDER_HASH_END

    std::string xorDecode(const uint8_t* data, size_t len, uint8_t key) {
        std::string out;
        out.reserve(len);
        for (size_t i = 0; i < len; ++i) {
            out.push_back(static_cast<char>(data[i] ^ key));
        }
        return out;
    }

    bool isDebuggerAttached() {
        std::ifstream status("/proc/self/status");
        std::string line;
        while (std::getline(status, line)) {
            if (line.rfind("TracerPid:", 0) == 0) {
                int pid = std::atoi(line.substr(10).c_str());
                return pid != 0;
            }
        }
        return false;
    }

    bool isHookFrameworkPresent() {
        std::ifstream maps("/proc/self/maps");
        std::string line;
        const uint8_t kFrida[]     = { 'f'^0x33, 'r'^0x33, 'i'^0x33, 'd'^0x33, 'a'^0x33 };
        const uint8_t kXposed[]    = { 'x'^0x33, 'p'^0x33, 'o'^0x33, 's'^0x33, 'e'^0x33, 'd'^0x33 };
        const uint8_t kSubstrate[] = { 's'^0x33, 'u'^0x33, 'b'^0x33, 's'^0x33, 't'^0x33, 'r'^0x33, 'a'^0x33, 't'^0x33, 'e'^0x33 };

        std::string s1 = xorDecode(kFrida, sizeof(kFrida), 0x33);
        std::string s2 = xorDecode(kXposed, sizeof(kXposed), 0x33);
        std::string s3 = xorDecode(kSubstrate, sizeof(kSubstrate), 0x33);

        while (std::getline(maps, line)) {
            if (line.find(s1) != std::string::npos ||
                line.find(s2) != std::string::npos ||
                line.find(s3) != std::string::npos) {
                return true;
            }
        }
        return false;
    }
}

extern "C"
JNIEXPORT jboolean JNICALL
Java_com_saeed_simplesms_security_NativeGuard_verifyIntegrity(
        JNIEnv* env,
        jobject,
        jstring runtimeSha256) {

    if (isDebuggerAttached() || isHookFrameworkPresent()) {
        _exit(0);
    }

    if (EXPECTED_HASH_LEN == 0) {
        return JNI_TRUE;
    }

    const char* sigChars = env->GetStringUTFChars(runtimeSha256, nullptr);
    if (!sigChars) {
        _exit(0);
    }

    std::string actual(sigChars);
    env->ReleaseStringUTFChars(runtimeSha256, sigChars);

    std::string expected = xorDecode(EXPECTED_HASH_ENC, EXPECTED_HASH_LEN, XOR_KEY);
    if (actual != expected) {
        _exit(0);
    }
    return JNI_TRUE;
}
