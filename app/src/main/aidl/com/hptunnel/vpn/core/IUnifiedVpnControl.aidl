package com.hptunnel.vpn.core;

import android.os.Bundle;
import android.os.ParcelFileDescriptor;

/**
 * Cross-process control surface for the single HPTunnel VPN/TUN owner.
 * The returned descriptor is a duplicated FD; the caller owns and must close it.
 */
interface IUnifiedVpnControl {
    ParcelFileDescriptor establish(in Bundle options);
    ParcelFileDescriptor duplicateTun();
    boolean protectSocket(int socketFd);
    boolean isTunEstablished();
    void closeTun();
}
