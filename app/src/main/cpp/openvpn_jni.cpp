// HPTunnel OpenVPN 3 Core JNI bridge.
// Copyright (C) HPTunnel contributors.
// SPDX-License-Identifier: MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception
#include <jni.h>
#include <cstdint>
#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <thread>
#include <unordered_map>
#include "ovpncli.hpp"

namespace {
JavaVM* g_vm = nullptr;
std::mutex g_sessions_mutex;
struct Session;
std::unordered_map<jlong, std::shared_ptr<Session>> g_session_map;

class HptunnelOpenVPNClient final : public openvpn::ClientAPI::OpenVPNClient {
public:
    explicit HptunnelOpenVPNClient(Session& session) : session_(session) {}
    bool pause_on_connection_timeout() override { return true; }
    void event(const openvpn::ClientAPI::Event& event) override;
    void acc_event(const openvpn::ClientAPI::AppCustomControlMessageEvent&) override {}
    void log(const openvpn::ClientAPI::LogInfo& info) override;
    void external_pki_cert_request(openvpn::ClientAPI::ExternalPKICertRequest& request) override;
    void external_pki_sign_request(openvpn::ClientAPI::ExternalPKISignRequest& request) override;
    bool socket_protect(openvpn_io::detail::socket_type socket, std::string, bool) override;
    bool tun_builder_new() override;
    bool tun_builder_set_remote_address(const std::string&, bool) override { return true; }
    bool tun_builder_add_address(const std::string&, int, const std::string&, bool, bool) override;
    bool tun_builder_set_route_metric_default(int) override { return true; }
    bool tun_builder_reroute_gw(bool, bool, unsigned int) override;
    bool tun_builder_add_route(const std::string&, int, int, bool) override;
    bool tun_builder_exclude_route(const std::string&, int, int, bool) override;
    bool tun_builder_set_dns_options(const openvpn::DnsOptions&) override;
    bool tun_builder_set_mtu(int) override;
    bool tun_builder_set_session_name(const std::string&) override;
    bool tun_builder_set_allow_family(int, bool) override;
    int tun_builder_establish() override;
    void tun_builder_teardown(bool) override;
private:
    Session& session_;
};

struct Session {
    JavaVM* vm = nullptr;
    jobject service = nullptr;
    std::unique_ptr<HptunnelOpenVPNClient> client;
    std::atomic<bool> terminal_event{false};

    ~Session() {
        if (!vm || !service) return;
        JNIEnv* env = nullptr;
        bool attached = false;
        if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) == JNI_EDETACHED) {
            if (vm->AttachCurrentThread(&env, nullptr) != JNI_OK) return;
            attached = true;
        }
        if (env) env->DeleteGlobalRef(service);
        if (attached) vm->DetachCurrentThread();
    }

    JNIEnv* get_env(bool& attached) const {
        JNIEnv* env = nullptr;
        attached = false;
        if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) == JNI_EDETACHED) {
            if (vm->AttachCurrentThread(&env, nullptr) != JNI_OK) return nullptr;
            attached = true;
        }
        return env;
    }

    bool call_bool(const char* method, const char* signature, jvalue* args = nullptr) {
        bool attached = false;
        JNIEnv* env = get_env(attached);
        if (!env) return false;
        jclass cls = env->GetObjectClass(service);
        jmethodID id = env->GetMethodID(cls, method, signature);
        jboolean result = id ? env->CallBooleanMethodA(service, id, args) : JNI_FALSE;
        const bool exception = env->ExceptionCheck();
        if (exception) env->ExceptionClear();
        env->DeleteLocalRef(cls);
        if (attached) vm->DetachCurrentThread();
        return !exception && result == JNI_TRUE;
    }

    bool call_bool_string(const char* method, const std::string& value) {
        bool attached = false;
        JNIEnv* env = get_env(attached);
        if (!env) return false;
        jclass cls = env->GetObjectClass(service);
        jmethodID id = env->GetMethodID(cls, method, "(Ljava/lang/String;)Z");
        jstring text = env->NewStringUTF(value.c_str());
        jboolean result = id ? env->CallBooleanMethod(service, id, text) : JNI_FALSE;
        const bool exception = env->ExceptionCheck();
        if (exception) env->ExceptionClear();
        env->DeleteLocalRef(text);
        env->DeleteLocalRef(cls);
        if (attached) vm->DetachCurrentThread();
        return !exception && result == JNI_TRUE;
    }

    bool call_address(const char* method, const std::string& address, int prefix, int metric, bool ipv6) {
        bool attached = false;
        JNIEnv* env = get_env(attached);
        if (!env) return false;
        jclass cls = env->GetObjectClass(service);
        jmethodID id = env->GetMethodID(cls, method, "(Ljava/lang/String;IIZ)Z");
        jstring text = env->NewStringUTF(address.c_str());
        jboolean result = id ? env->CallBooleanMethod(service, id, text, prefix, metric, ipv6 ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
        const bool exception = env->ExceptionCheck();
        if (exception) env->ExceptionClear();
        env->DeleteLocalRef(text);
        env->DeleteLocalRef(cls);
        if (attached) vm->DetachCurrentThread();
        return !exception && result == JNI_TRUE;
    }

    bool call_int(const char* method, int value) {
        jvalue args[1]; args[0].i = value;
        return call_bool(method, "(I)Z", args);
    }

    bool call_two_bool(const char* method, bool first, bool second) {
        jvalue args[2];
        args[0].z = first ? JNI_TRUE : JNI_FALSE;
        args[1].z = second ? JNI_TRUE : JNI_FALSE;
        return call_bool(method, "(ZZ)Z", args);
    }

    int call_int_result(const char* method) {
        bool attached = false;
        JNIEnv* env = get_env(attached);
        if (!env) return -1;
        jclass cls = env->GetObjectClass(service);
        jmethodID id = env->GetMethodID(cls, method, "()I");
        jint result = id ? env->CallIntMethod(service, id) : -1;
        const bool exception = env->ExceptionCheck();
        if (exception) env->ExceptionClear();
        env->DeleteLocalRef(cls);
        if (attached) vm->DetachCurrentThread();
        return exception ? -1 : result;
    }

    void call_void(const char* method) {
        bool attached = false;
        JNIEnv* env = get_env(attached);
        if (!env) return;
        jclass cls = env->GetObjectClass(service);
        jmethodID id = env->GetMethodID(cls, method, "()V");
        if (id) env->CallVoidMethod(service, id);
        if (env->ExceptionCheck()) env->ExceptionClear();
        env->DeleteLocalRef(cls);
        if (attached) vm->DetachCurrentThread();
    }

    void call_string(const char* method, const std::string& value) {
        bool attached = false;
        JNIEnv* env = get_env(attached);
        if (!env) return;
        jclass cls = env->GetObjectClass(service);
        jmethodID id = env->GetMethodID(cls, method, "(Ljava/lang/String;)V");
        if (id) {
            jstring text = env->NewStringUTF(value.c_str());
            env->CallVoidMethod(service, id, text);
            env->DeleteLocalRef(text);
        }
        if (env->ExceptionCheck()) env->ExceptionClear();
        env->DeleteLocalRef(cls);
        if (attached) vm->DetachCurrentThread();
    }

    void call_event(const openvpn::ClientAPI::Event& event) {
        if (event.name == "DISCONNECTED" || event.name == "EXITING" || event.name == "FATAL")
            terminal_event.store(true, std::memory_order_release);
        bool attached = false;
        JNIEnv* env = get_env(attached);
        if (!env) return;
        jclass cls = env->GetObjectClass(service);
        jmethodID id = env->GetMethodID(cls, "onNativeEvent", "(Ljava/lang/String;Ljava/lang/String;ZZ)V");
        if (id) {
            jstring name = env->NewStringUTF(event.name.c_str());
            jstring info = env->NewStringUTF(event.info.c_str());
            env->CallVoidMethod(service, id, name, info, event.error ? JNI_TRUE : JNI_FALSE, event.fatal ? JNI_TRUE : JNI_FALSE);
            env->DeleteLocalRef(name);
            env->DeleteLocalRef(info);
        }
        if (env->ExceptionCheck()) env->ExceptionClear();
        env->DeleteLocalRef(cls);
        if (attached) vm->DetachCurrentThread();
    }
};

void HptunnelOpenVPNClient::event(const openvpn::ClientAPI::Event& event) { session_.call_event(event); }
void HptunnelOpenVPNClient::log(const openvpn::ClientAPI::LogInfo& info) { session_.call_string("onNativeLog", info.text); }
void HptunnelOpenVPNClient::external_pki_cert_request(openvpn::ClientAPI::ExternalPKICertRequest& request) {
    request.error = true;
    request.errorText = "This profile requires an external PKI provider, which is not configured in HPTunnel.";
}
void HptunnelOpenVPNClient::external_pki_sign_request(openvpn::ClientAPI::ExternalPKISignRequest& request) {
    request.error = true;
    request.errorText = "This profile requires an external PKI signing provider, which is not configured in HPTunnel.";
}
bool HptunnelOpenVPNClient::socket_protect(openvpn_io::detail::socket_type socket, std::string, bool) {
    jvalue args[1]; args[0].i = static_cast<jint>(socket);
    return session_.call_bool("nativeProtectSocket", "(I)Z", args);
}
bool HptunnelOpenVPNClient::tun_builder_new() { return session_.call_bool("nativeTunBuilderNew", "()Z"); }
bool HptunnelOpenVPNClient::tun_builder_add_address(const std::string& address, int prefix, const std::string&, bool ipv6, bool) {
    bool attached = false;
    JNIEnv* env = session_.get_env(attached);
    if (!env) return false;
    jclass cls = env->GetObjectClass(session_.service);
    jmethodID id = env->GetMethodID(cls, "nativeTunAddAddress", "(Ljava/lang/String;IZ)Z");
    jstring text = env->NewStringUTF(address.c_str());
    jboolean result = id ? env->CallBooleanMethod(session_.service, id, text, prefix, ipv6 ? JNI_TRUE : JNI_FALSE) : JNI_FALSE;
    const bool exception = env->ExceptionCheck();
    if (exception) env->ExceptionClear();
    env->DeleteLocalRef(text);
    env->DeleteLocalRef(cls);
    if (attached) session_.vm->DetachCurrentThread();
    return !exception && result == JNI_TRUE;
}
bool HptunnelOpenVPNClient::tun_builder_reroute_gw(bool ipv4, bool ipv6, unsigned int) {
    return session_.call_two_bool("nativeTunRerouteGateway", ipv4, ipv6);
}
bool HptunnelOpenVPNClient::tun_builder_add_route(const std::string& address, int prefix, int metric, bool ipv6) {
    return session_.call_address("nativeTunAddRoute", address, prefix, metric, ipv6);
}
bool HptunnelOpenVPNClient::tun_builder_exclude_route(const std::string& address, int prefix, int metric, bool ipv6) {
    return session_.call_address("nativeTunExcludeRoute", address, prefix, metric, ipv6);
}
bool HptunnelOpenVPNClient::tun_builder_set_dns_options(const openvpn::DnsOptions& dns) {
    for (const auto& entry : dns.servers) {
        for (const auto& address : entry.second.addresses) {
            if (!session_.call_bool_string("nativeTunAddDns", address.address)) return false;
        }
    }
    for (const auto& domain : dns.search_domains) {
        if (!session_.call_bool_string("nativeTunAddSearchDomain", domain.domain)) return false;
    }
    return true;
}
bool HptunnelOpenVPNClient::tun_builder_set_mtu(int mtu) { return session_.call_int("nativeTunSetMtu", mtu); }
bool HptunnelOpenVPNClient::tun_builder_set_session_name(const std::string& name) {
    return session_.call_bool_string("nativeTunSetSessionName", name);
}
bool HptunnelOpenVPNClient::tun_builder_set_allow_family(int family, bool allow) {
    return !allow || session_.call_int("nativeTunAllowFamily", family);
}
int HptunnelOpenVPNClient::tun_builder_establish() { return session_.call_int_result("nativeTunEstablish"); }
void HptunnelOpenVPNClient::tun_builder_teardown(bool) { session_.call_void("nativeTunTeardown"); }
} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_hptunnel_vpn_openvpn_OpenVpnNative_nativeCorePlatform(JNIEnv* env, jobject) {
    const std::string platform = openvpn::ClientAPI::OpenVPNClientHelper::platform();
    return env->NewStringUTF(platform.c_str());
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_hptunnel_vpn_openvpn_OpenVpnVpnService_nativeStart(JNIEnv* env, jobject service, jstring profile, jstring username, jstring password) {
    if (!profile) return 0;
    const char* raw_profile = env->GetStringUTFChars(profile, nullptr);
    const std::string profile_text = raw_profile ? raw_profile : "";
    if (raw_profile) env->ReleaseStringUTFChars(profile, raw_profile);
    if (profile_text.empty()) return 0;

    auto session = std::make_shared<Session>();
    session->vm = g_vm;
    session->service = env->NewGlobalRef(service);
    session->client = std::make_unique<HptunnelOpenVPNClient>(*session);

    openvpn::ClientAPI::Config config;
    config.content = profile_text;
    config.guiVersion = "HPTunnel 0.2.1";
    const auto evaluated = session->client->eval_config(config);
    if (evaluated.error) {
        session->call_string("onNativeLog", evaluated.message);
        openvpn::ClientAPI::Event event;
        event.name = "FATAL"; event.info = evaluated.message; event.error = true; event.fatal = true;
        session->call_event(event);
        return 0;
    }

    if (!evaluated.autologin) {
        openvpn::ClientAPI::ProvideCreds credentials;
        if (username) {
            const char* value = env->GetStringUTFChars(username, nullptr);
            if (value) { credentials.username = value; env->ReleaseStringUTFChars(username, value); }
        }
        if (password) {
            const char* value = env->GetStringUTFChars(password, nullptr);
            if (value) { credentials.password = value; env->ReleaseStringUTFChars(password, value); }
        }
        const auto status = session->client->provide_creds(credentials);
        if (status.error) {
            session->call_string("onNativeLog", status.message);
            openvpn::ClientAPI::Event event;
            event.name = "FATAL"; event.info = status.message; event.error = true; event.fatal = true;
            session->call_event(event);
            return 0;
        }
    }

    const jlong handle = static_cast<jlong>(reinterpret_cast<intptr_t>(session.get()));
    {
        std::lock_guard<std::mutex> lock(g_sessions_mutex);
        g_session_map.emplace(handle, session);
    }
    std::thread([session, handle]() {
        const auto status = session->client->connect();
        if (status.error) session->call_string("onNativeLog", status.message);
        if (!session->terminal_event.exchange(true, std::memory_order_acq_rel)) {
            openvpn::ClientAPI::Event event;
            event.name = "DISCONNECTED";
            event.info = status.message;
            event.error = status.error;
            event.fatal = status.error;
            session->call_event(event);
        }
        std::lock_guard<std::mutex> lock(g_sessions_mutex);
        g_session_map.erase(handle);
    }).detach();
    return handle;
}

extern "C" JNIEXPORT void JNICALL
Java_com_hptunnel_vpn_openvpn_OpenVpnVpnService_nativeStop(JNIEnv*, jobject, jlong handle) {
    std::shared_ptr<Session> session;
    {
        std::lock_guard<std::mutex> lock(g_sessions_mutex);
        const auto found = g_session_map.find(handle);
        if (found != g_session_map.end()) session = found->second;
    }
    if (session && session->client) session->client->stop();
}

jint JNI_OnLoad(JavaVM* vm, void*) {
    g_vm = vm;
    return JNI_VERSION_1_6;
}
