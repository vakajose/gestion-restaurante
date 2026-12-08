using System.Text.Json;
using System.Text.Json.Serialization;

namespace TectonKioskBridge;

[JsonConverter(typeof(JsonStringEnumConverter))]
public enum CaptureMode
{
    RawInputHook,
    Interception
}

public sealed class BridgeConfig
{
    public bool CaptureEnabled { get; set; } = true;
    public CaptureMode CaptureMode { get; set; } = CaptureMode.RawInputHook;
    public string? PairedDeviceName { get; set; }
    public int Port { get; set; } = 18765;
    public bool StartWithWindows { get; set; }

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        WriteIndented = true
    };

    public static string GetConfigPath()
    {
        var appData = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
        var dir = Path.Combine(appData, "TectonKioskBridge");
        Directory.CreateDirectory(dir);
        return Path.Combine(dir, "config.json");
    }

    public static BridgeConfig Load() => Load(out _);

    public static BridgeConfig Load(out bool isFirstRun)
    {
        var path = GetConfigPath();
        if (!File.Exists(path))
        {
            isFirstRun = true;
            var initial = new BridgeConfig();
            initial.Save();
            return initial;
        }

        isFirstRun = false;
        try
        {
            var raw = File.ReadAllText(path);
            return JsonSerializer.Deserialize<BridgeConfig>(raw, JsonOptions) ?? new BridgeConfig();
        }
        catch
        {
            return new BridgeConfig();
        }
    }

    public void Save()
    {
        var path = GetConfigPath();
        var json = JsonSerializer.Serialize(this, JsonOptions);
        File.WriteAllText(path, json);
    }
}
