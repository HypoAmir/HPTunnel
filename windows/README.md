# HPTunnel for Windows

A native Windows desktop companion for HPTunnel, built with C# and WinUI 3.

## Current foundation
- Dark frosted-glass visual language based on the Android app palette.
- Desktop navigation: Home, Servers, Import and Settings.
- Persian / English interface toggle with RTL support.
- Local profile library.
- Initial import parsing for VLESS, VMess, Trojan, Shadowsocks and WireGuard .conf files.
- Framework-dependent and self-contained x64 publish profiles.

> The Windows tunnel engine is not wired up yet. The interface deliberately does not pretend a VPN connection is active. Native tunnel integration and live traffic statistics are a separate implementation milestone.

## Build
Install the .NET 10 SDK and Visual Studio 2022 with the .NET desktop development and Windows application development workloads.

From this directory:
~~~powershell
dotnet restore .\HPTunnel.Desktop\HPTunnel.Desktop.csproj
dotnet build .\HPTunnel.Desktop\HPTunnel.Desktop.csproj -c Release -p:Platform=x64
~~~

For both publish types, run build-windows.ps1 from the windows directory.
