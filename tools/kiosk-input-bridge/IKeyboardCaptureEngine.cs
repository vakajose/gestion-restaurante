namespace TectonKioskBridge;

public sealed record ScanEventArgs(string Value, string DeviceId);

public sealed record KeyActivityEventArgs(
    string KeyToken,
    string CurrentBuffer,
    string DeviceId,
    bool IsPairedDevice,
    bool Suppressed
);

public sealed record HidKeyboardInfo(string DeviceId, string DisplayName);

public interface IKeyboardCaptureEngine : IDisposable
{
    CaptureMode Mode { get; }
    bool IsRunning { get; }

    event Action<ScanEventArgs>? ScanReceived;
    event Action<KeyActivityEventArgs>? KeyActivity;
    event Action<string>? DevicePaired;

    void Start(string? pairedDeviceName);
    void Stop();
    void SetCaptureEnabled(bool enabled);
    void EnterPairingMode();
    void SelectKeyboard(string deviceId);
    IReadOnlyList<HidKeyboardInfo> ListKeyboards();
}
