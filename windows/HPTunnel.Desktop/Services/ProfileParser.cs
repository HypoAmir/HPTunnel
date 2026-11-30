using System.Text;
using System.Text.Json;
using HPTunnel.Desktop.Models;
namespace HPTunnel.Desktop.Services;
public static class ProfileParser
{
    public static IReadOnlyList<ServerProfile> ParseText(string input, string source = "Pasted")
    {
        var result = new List<ServerProfile>();
        foreach (var raw in input.Replace("\r", "").Split('\n', StringSplitOptions.RemoveEmptyEntries | StringSplitOptions.TrimEntries))
        {
            var line = raw.Trim();
            if (line.StartsWith('#') || line.StartsWith("//")) continue;
            try
            {
                if (line.StartsWith("vless://", StringComparison.OrdinalIgnoreCase) || line.StartsWith("vmess://", StringComparison.OrdinalIgnoreCase) ||
                    line.StartsWith("trojan://", StringComparison.OrdinalIgnoreCase) || line.StartsWith("ss://", StringComparison.OrdinalIgnoreCase))
                    result.Add(ParseUri(line, source));
            }
            catch { }
        }
        if (result.Count == 0 && input.Contains("[Interface]", StringComparison.OrdinalIgnoreCase) && input.Contains("[Peer]", StringComparison.OrdinalIgnoreCase))
        {
            var endpointLine = input.Split('\n').FirstOrDefault(x => x.TrimStart().StartsWith("Endpoint", StringComparison.OrdinalIgnoreCase));
            var endpoint = endpointLine?.Split('=', 2).LastOrDefault()?.Trim() ?? "";
            var parts = endpoint.Split(':');
            result.Add(new ServerProfile { Name = "WireGuard profile", Protocol = "WireGuard",
                Address = parts.Length > 1 ? string.Join(":", parts[..^1]) : endpoint,
                Port = int.TryParse(parts.LastOrDefault(), out var port) ? port : null, Source = source, RawConfiguration = input.Trim() });
        }
        return result;
    }

    private static ServerProfile ParseUri(string value, string source)
    {
        var schemeEnd = value.IndexOf("://", StringComparison.Ordinal);
        var protocol = value[..schemeEnd].ToUpperInvariant();
        var hash = value.IndexOf('#');
        var name = hash >= 0 ? Uri.UnescapeDataString(value[(hash + 1)..]) : protocol + " server";
        if (string.IsNullOrWhiteSpace(name)) name = protocol + " server";
        string address = "";
        int? port = null;
        if (protocol == "VMESS")
        {
            var payload = value[(schemeEnd + 3)..].Split('#')[0];
            var json = Encoding.UTF8.GetString(Convert.FromBase64String(PadBase64(payload)));
            using var doc = JsonDocument.Parse(json);
            var root = doc.RootElement;
            address = Get(root, "add");
            if (int.TryParse(Get(root, "port"), out var p)) port = p;
            if (name == "VMESS server" && !string.IsNullOrWhiteSpace(Get(root, "ps"))) name = Get(root, "ps");
        }
        else
        {
            var uri = new Uri(value);
            address = uri.Host;
            if (!uri.IsDefaultPort) port = uri.Port;
        }
        return new ServerProfile { Name = name, Protocol = protocol, Address = address, Port = port, Source = source, RawConfiguration = value.Trim() };
    }

    private static string Get(JsonElement element, string key) => element.TryGetProperty(key, out var value) ? value.ToString() : "";
    private static string PadBase64(string value)
    {
        value = value.Replace('-', '+').Replace('_', '/');
        return value.PadRight(value.Length + ((4 - value.Length % 4) % 4), '=');
    }
}
