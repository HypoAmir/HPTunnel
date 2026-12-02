// HPTunnel OpenVPN 3 JNI client bridge.
// SPDX-License-Identifier: MPL-2.0 OR AGPL-3.0-only WITH openvpn3-openssl-exception
#include <jni.h>
#include <mutex>
#include <memory>
#include <thread>
#include <unordered_map>
#include "ovpncli.hpp"

static JavaVM* vm=nullptr;
static std::mutex mutex_;
struct Session;
class Client final : public openvpn::ClientAPI::OpenVPNClient {
 public:
  explicit Client(Session& s):s_(s){}
  bool pause_on_connection_timeout() override{return true;}
  void event(const openvpn::ClientAPI::Event&) override;
  void acc_event(const openvpn::ClientAPI::AppCustomControlMessageEvent&) override{}
  void log(const openvpn::ClientAPI::LogInfo&) override;
  void external_pki_cert_request(openvpn::ClientAPI::ExternalPKICertRequest& r) override {r.error=true;r.errorText="External PKI is not configured.";}
  void external_pki_sign_request(openvpn::ClientAPI::ExternalPKISignRequest& r) override {r.error=true;r.errorText="External PKI is not configured.";}
  bool socket_protect(openvpn_io::detail::socket_type fd,std::string,bool) override;
  bool tun_builder_new() override;
  bool tun_builder_set_remote_address(const std::string&,bool) override{return true;}
  bool tun_builder_add_address(const std::string&,int,const std::string&,bool,bool) override;
  bool tun_builder_reroute_gw(bool,bool,unsigned int) override;
  bool tun_builder_add_route(const std::string&,int,int,bool) override;
  bool tun_builder_exclude_route(const std::string&,int,int,bool) override;
  bool tun_builder_set_dns_options(const openvpn::DnsOptions&) override;
  bool tun_builder_set_mtu(int) override;
  bool tun_builder_set_session_name(const std::string&) override;
  int tun_builder_establish() override;
  void tun_builder_teardown(bool) override;
 private: Session& s_;
};
struct Session {
 JavaVM* jvm=nullptr; jobject service=nullptr; std::unique_ptr<Client> client;
 ~Session(){JNIEnv* e=nullptr;bool attached=false;if(jvm&&service){if(jvm->GetEnv((void**)&e,JNI_VERSION_1_6)==JNI_EDETACHED){jvm->AttachCurrentThread(&e,nullptr);attached=true;}if(e)e->DeleteGlobalRef(service);if(attached)jvm->DetachCurrentThread();}}
 JNIEnv* env(bool& attached){JNIEnv* e=nullptr;attached=false;if(jvm->GetEnv((void**)&e,JNI_VERSION_1_6)==JNI_EDETACHED){if(jvm->AttachCurrentThread(&e,nullptr)==JNI_OK)attached=true;}return e;}
 bool callBool(const char* name,const char* sig,jvalue* args=nullptr,int n=0){bool a=false;JNIEnv* e=env(a);if(!e)return false;jclass c=e->GetObjectClass(service);jmethodID m=e->GetMethodID(c,name,sig);jboolean v=m?e->CallBooleanMethodA(service,m,args):JNI_FALSE;bool ex=e->ExceptionCheck();if(ex)e->ExceptionClear();e->DeleteLocalRef(c);if(a)jvm->DetachCurrentThread();return !ex&&v==JNI_TRUE;}
 jint callInt(const char* name,const char* sig){bool a=false;JNIEnv* e=env(a);if(!e)return -1;jclass c=e->GetObjectClass(service);jmethodID m=e->GetMethodID(c,name,sig);jint v=m?e->CallIntMethod(service,m): -1;bool ex=e->ExceptionCheck();if(ex)e->ExceptionClear();e->DeleteLocalRef(c);if(a)jvm->DetachCurrentThread();return ex?-1:v;}
 void stringCall(const char* name,const std::string& value){bool a=false;JNIEnv* e=env(a);if(!e)return;jclass c=e->GetObjectClass(service);jmethodID m=e->GetMethodID(c,name,"(Ljava/lang/String;)V");if(m){jstring v=e->NewStringUTF(value.c_str());e->CallVoidMethod(service,m,v);e->DeleteLocalRef(v);}if(e->ExceptionCheck())e->ExceptionClear();e->DeleteLocalRef(c);if(a)jvm->DetachCurrentThread();}
 void eventCall(const openvpn::ClientAPI::Event& ev){bool a=false;JNIEnv* e=env(a);if(!e)return;jclass c=e->GetObjectClass(service);jmethodID m=e->GetMethodID(c,"onNativeEvent","(Ljava/lang/String;Ljava/lang/String;ZZ)V");if(m){jstring n=e->NewStringUTF(ev.name.c_str()),i=e->NewStringUTF(ev.info.c_str());e->CallVoidMethod(service,m,n,i,ev.error?JNI_TRUE:JNI_FALSE,ev.fatal?JNI_TRUE:JNI_FALSE);e->DeleteLocalRef(n);e->DeleteLocalRef(i);}if(e->ExceptionCheck())e->ExceptionClear();e->DeleteLocalRef(c);if(a)jvm->DetachCurrentThread();}
 bool boolString(const char* method,const std::string& v){bool a=false;JNIEnv* e=env(a);if(!e)return false;jclass c=e->GetObjectClass(service);jmethodID m=e->GetMethodID(c,method,"(Ljava/lang/String;)Z");jstring x=e->NewStringUTF(v.c_str());jboolean ok=m?e->CallBooleanMethod(service,m,x):JNI_FALSE;bool ex=e->ExceptionCheck();if(ex)e->ExceptionClear();e->DeleteLocalRef(x);e->DeleteLocalRef(c);if(a)jvm->DetachCurrentThread();return !ex&&ok;}
 bool boolAddress(const char* method,const std::string& ip,int prefix,int metric,bool v6){bool a=false;JNIEnv* e=env(a);if(!e)return false;jclass c=e->GetObjectClass(service);jmethodID m=e->GetMethodID(c,method,"(Ljava/lang/String;IIZ)Z");jstring x=e->NewStringUTF(ip.c_str());jboolean ok=m?e->CallBooleanMethod(service,m,x,prefix,metric,v6?JNI_TRUE:JNI_FALSE):JNI_FALSE;bool ex=e->ExceptionCheck();if(ex)e->ExceptionClear();e->DeleteLocalRef(x);e->DeleteLocalRef(c);if(a)jvm->DetachCurrentThread();return !ex&&ok;}
};
static std::unordered_map<jlong,std::shared_ptr<Session>> sessions;
void Client::event(const openvpn::ClientAPI::Event& e){s_.eventCall(e);}
void Client::log(const openvpn::ClientAPI::LogInfo& i){s_.stringCall("onNativeLog",i.text);}
bool Client::socket_protect(openvpn_io::detail::socket_type fd,std::string,bool){jvalue a[1];a[0].i=(jint)fd;return s_.callBool("nativeProtectSocket","(I)Z",a,1);}
bool Client::tun_builder_new(){return s_.callBool("nativeTunBuilderNew","()Z");}
bool Client::tun_builder_add_address(const std::string& ip,int p,const std::string&,bool v6,bool){bool a=false;JNIEnv* e=s_.env(a);if(!e)return false;jclass c=e->GetObjectClass(s_.service);jmethodID m=e->GetMethodID(c,"nativeTunAddAddress","(Ljava/lang/String;IZ)Z");jstring x=e->NewStringUTF(ip.c_str());jboolean ok=m?e->CallBooleanMethod(s_.service,m,x,p,v6?JNI_TRUE:JNI_FALSE):JNI_FALSE;bool ex=e->ExceptionCheck();if(ex)e->ExceptionClear();e->DeleteLocalRef(x);e->DeleteLocalRef(c);if(a)s_.jvm->DetachCurrentThread();return !ex&&ok;}
bool Client::tun_builder_reroute_gw(bool v4,bool v6,unsigned int){jvalue a[2];a[0].z=v4;a[1].z=v6;return s_.callBool("nativeTunRerouteGateway","(ZZ)Z",a,2);}
bool Client::tun_builder_add_route(const std::string& ip,int p,int m,bool v6){return s_.boolAddress("nativeTunAddRoute",ip,p,m,v6);}
bool Client::tun_builder_exclude_route(const std::string& ip,int p,int m,bool v6){return s_.boolAddress("nativeTunExcludeRoute",ip,p,m,v6);}
bool Client::tun_builder_set_dns_options(const openvpn::DnsOptions& dns){for(const auto& item:dns.servers)for(const auto& addr:item.second.addresses)if(!s_.boolString("nativeTunAddDns",addr.address))return false;return true;}
bool Client::tun_builder_set_mtu(int mtu){jvalue a[1];a[0].i=mtu;return s_.callBool("nativeTunSetMtu","(I)Z",a,1);}
bool Client::tun_builder_set_session_name(const std::string& n){return s_.boolString("nativeTunSetSessionName",n);}
int Client::tun_builder_establish(){return s_.callInt("nativeTunEstablish","()I");}
void Client::tun_builder_teardown(bool){bool a=false;JNIEnv* e=s_.env(a);if(!e)return;jclass c=e->GetObjectClass(s_.service);jmethodID m=e->GetMethodID(c,"nativeTunTeardown","()V");if(m)e->CallVoidMethod(s_.service,m);if(e->ExceptionCheck())e->ExceptionClear();e->DeleteLocalRef(c);if(a)s_.jvm->DetachCurrentThread();}

extern "C" JNIEXPORT jstring JNICALL Java_com_hptunnel_vpn_openvpn_OpenVpnNative_nativeCorePlatform(JNIEnv* e,jobject){return e->NewStringUTF(openvpn::ClientAPI::OpenVPNClientHelper::platform().c_str());}
extern "C" JNIEXPORT jlong JNICALL Java_com_hptunnel_vpn_openvpn_OpenVpnVpnService_nativeStart(JNIEnv* e,jobject svc,jstring profile,jstring user,jstring pass){
 const char* p=e->GetStringUTFChars(profile,nullptr);std::string config=p?p:"";if(p)e->ReleaseStringUTFChars(profile,p);if(config.empty())return 0;
 auto s=std::make_shared<Session>();s->jvm=vm;s->service=e->NewGlobalRef(svc);s->client=std::make_unique<Client>(*s);
 openvpn::ClientAPI::Config cfg;cfg.content=config;cfg.guiVersion="HPTunnel 0.2.1";auto eval=s->client->eval_config(cfg);
 if(eval.error){s->stringCall("onNativeLog",eval.message);openvpn::ClientAPI::Event ev;ev.name="FATAL";ev.info=eval.message;ev.error=true;ev.fatal=true;s->eventCall(ev);return 0;}
 const char* u=user?e->GetStringUTFChars(user,nullptr):nullptr;const char* pw=pass?e->GetStringUTFChars(pass,nullptr):nullptr;
 if((u&&*u)||(pw&&*pw)){openvpn::ClientAPI::ProvideCreds creds;creds.username=u?u:"";creds.password=pw?pw:"";auto st=s->client->provide_creds(creds);if(st.error){s->stringCall("onNativeLog",st.message);if(u)e->ReleaseStringUTFChars(user,u);if(pw)e->ReleaseStringUTFChars(pass,pw);return 0;}}
 if(u)e->ReleaseStringUTFChars(user,u);if(pw)e->ReleaseStringUTFChars(pass,pw);
 jlong id=(jlong)s.get();{std::lock_guard<std::mutex> l(mutex_);sessions[id]=s;}
 std::thread([s,id]{auto st=s->client->connect();if(st.error){s->stringCall("onNativeLog",st.message);openvpn::ClientAPI::Event ev;ev.name="DISCONNECTED";ev.info=st.message;ev.error=true;ev.fatal=true;s->eventCall(ev);}std::lock_guard<std::mutex> l(mutex_);sessions.erase(id);}).detach();return id;
}
extern "C" JNIEXPORT void JNICALL Java_com_hptunnel_vpn_openvpn_OpenVpnVpnService_nativeStop(JNIEnv*,jobject,jlong id){std::shared_ptr<Session>s;{std::lock_guard<std::mutex>l(mutex_);auto i=sessions.find(id);if(i!=sessions.end())s=i->second;}if(s&&s->client)s->client->stop();}
jint JNI_OnLoad(JavaVM* v,void*){vm=v;return JNI_VERSION_1_6;}
