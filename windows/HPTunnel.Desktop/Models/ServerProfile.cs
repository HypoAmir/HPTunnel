namespace HPTunnel.Desktop.Models;
public sealed class ServerProfile
{
    public string Id { get; set; } = Guid.NewGuid().ToString("N");
    public string Name { get; set; } = "New profile";
    public string Protocol { get; set; } = "Unknown";
    public string Address { get; set; } = "";
    public int? Port { get; set; }
    public string Source { get; set; } = "";
    public string RawConfiguration { get; set; } = "";
    public DateTime ImportedAt { get; set; } = DateTime.UtcNow;
}
