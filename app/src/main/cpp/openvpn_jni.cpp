#include <jni.h>
#include <string>

#include "ovpncli.hpp"

extern "C" JNIEXPORT jstring JNICALL
Java_com_hptunnel_vpn_openvpn_OpenVpnNative_nativeCorePlatform(JNIEnv *env, jobject) {
    const std::string platform = openvpn::ClientAPI::OpenVPNClientHelper::platform();
    return env->NewStringUTF(platform.c_str());
}
