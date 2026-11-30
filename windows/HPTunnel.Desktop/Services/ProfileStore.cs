using System.Text.Json;
using HPTunnel.Desktop.Models;
namespace HPTunnel.Desktop.Services;
public sealed class ProfileStore
{
    private readonly string _file = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "HPTunnel", "profiles.json");
    public async Task<List<ServerProfile>> LoadAsync()
    {
        try { if (!File.Exists(_file)) return []; await using var stream = File.OpenRead(_file); return await JsonSerializer.DeserializeAsync<List<ServerProfile>>(stream) ?? []; }
        catch { return []; }
    }
    public async Task SaveAsync(IEnumerable<ServerProfile> profiles)
    {
        Directory.CreateDirectory(Path.GetDirectoryName(_file)!);
        await using var stream = File.Create(_file);
        await JsonSerializer.SerializeAsync(stream, profiles, new JsonSerializerOptions { WriteIndented = true });
    }
}
