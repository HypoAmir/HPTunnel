package com.hptunnel.vpn.core;

import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.os.IBinder;

/**
 * Cross-process control surface for the single HPTunnel VPN/TUN owner.
 * Every operation is scoped to the opaque token returned by beginTun().
 */
interface IUnifiedVpnControl {
    String beginTun(in Bundle options, @nullable IBinder ownerToken);
    boolean addTunAddress(String sessionToken, String address, int prefix);
    boolean addTunRoute(String sessionToken, String address, int prefix);
    boolean addTunDnsServer(String sessionToken, String address);
    boolean addTunSearchDomain(String sessionToken, String domain);
    boolean addTunExcludeRoute(String sessionToken, String address, int prefix);
    boolean allowTunFamily(String sessionToken, int family);
    boolean setTunMtu(String sessionToken, int mtu);
    boolean setTunSessionName(String sessionToken, String name);
    boolean setTunBlocking(String sessionToken, boolean blocking);
    ParcelFileDescriptor establishTun(String sessionToken);
    ParcelFileDescriptor duplicateTun(String sessionToken);
    boolean protectSocket(String sessionToken, in ParcelFileDescriptor socketFd);
    boolean isTunEstablished(String sessionToken);
    void closeTun(String sessionToken);
}
