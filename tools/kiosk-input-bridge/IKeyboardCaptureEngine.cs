namespace TectonKioskBridge;

public sealed record ScanEventArgs(string Value, string DeviceId);

public interface IKeyboardCaptureEngine : IDisposable
{
    CaptureMode Mode { get; }
    bool IsRunning { get; }

    event Action<ScanEventArgs>? ScanReceived;
    event Action<string>? DevicePaired;

    void Start(string? pairedDeviceName);
    void Stop();
    void SetCaptureEnabled(bool enabled);
    void EnterPairingMode();
}
