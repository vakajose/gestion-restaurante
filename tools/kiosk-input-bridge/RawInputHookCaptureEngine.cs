using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text;
using System.Windows.Forms;
using Microsoft.Win32;

namespace TectonKioskBridge;

/// <summary>
/// Modo 1 (Sin driver): usa un hilo dedicado para Raw Input HID (WM_INPUT) y correlaciona
/// cada tecla con WH_KEYBOARD_LL para suprimir el hardware emparejado antes de que llegue al POS
/// u otras ventanas activas (sin bloquear teclas de control).
/// </summary>
public sealed class RawInputHookCaptureEngine : IKeyboardCaptureEngine
{
    private const int WM_INPUT = 0x00FF;
    private const int WM_KEYDOWN = 0x0100;
    private const int WM_SYSKEYDOWN = 0x0104;
    private const int RID_INPUT = 0x10000003;
    private const int RIM_TYPEKEYBOARD = 1;
    private const int RIDEV_INPUTSINK = 0x00000100;
    private const int RIDI_DEVICENAME = 0x20000007;
    private const int WH_KEYBOARD_LL = 13;
    private const int RI_KEY_BREAK = 0x01;

    private readonly StringBuilder _scanBuffer = new();
    private readonly object _syncLock = new();
    private readonly ManualResetEventSlim _rawEventReady = new(false);

    private string? _pairedDeviceName;
    private volatile bool _captureEnabled = true;
    private volatile bool _pairingRequested;
    private volatile bool _shiftPressed;
    private volatile bool _ctrlPressed;
    private volatile bool _altPressed;

    private long _lastEventTicks;
    private int _lastEventVKey;
    private volatile bool _lastEventIsPaired;

    private IntPtr _hookHandle = IntPtr.Zero;
    private LowLevelKeyboardProc? _hookDelegate;

    private Thread? _rawThread;
    private int _rawThreadId;
    private RawInputSinkWindow? _sinkWindow;

    public CaptureMode Mode => CaptureMode.RawInputHook;
    public bool IsRunning { get; private set; }

    public event Action<ScanEventArgs>? ScanReceived;
    public event Action<KeyActivityEventArgs>? KeyActivity;
    public event Action<string>? DevicePaired;

    public void Start(string? pairedDeviceName)
    {
        _pairedDeviceName = pairedDeviceName;
        if (IsRunning)
        {
            return;
        }

        using var startedSignal = new ManualResetEventSlim(false);
        Exception? startupError = null;

        _rawThread = new Thread(() =>
        {
            try
            {
                _rawThreadId = GetCurrentThreadId();
                _sinkWindow = new RawInputSinkWindow(this);
                var devices = new RAWINPUTDEVICE[]
                {
                    new()
                    {
                        usUsagePage = 0x01,
                        usUsage = 0x06,
                        dwFlags = RIDEV_INPUTSINK,
                        hwndTarget = _sinkWindow.Handle
                    }
                };
                if (!RegisterRawInputDevices(devices, (uint)devices.Length, (uint)Marshal.SizeOf<RAWINPUTDEVICE>()))
                {
                    throw new InvalidOperationException("No se pudo registrar Raw Input HID en Windows.");
                }

                startedSignal.Set();
                Application.Run();
            }
            catch (Exception ex)
            {
                startupError = ex;
                startedSignal.Set();
            }
            finally
            {
                _sinkWindow?.DestroyHandle();
                _sinkWindow = null;
            }
        })
        {
            IsBackground = true,
            Name = "TectonRawInputThread",
            Priority = ThreadPriority.Highest
        };
        _rawThread.SetApartmentState(ApartmentState.STA);
        _rawThread.Start();

        startedSignal.Wait();
        if (startupError != null)
        {
            throw startupError;
        }

        _hookDelegate = HookCallback;
        using var curProcess = Process.GetCurrentProcess();
        using var curModule = curProcess.MainModule;
        var moduleHandle = curModule != null ? GetModuleHandle(curModule.ModuleName) : IntPtr.Zero;
        _hookHandle = SetWindowsHookEx(WH_KEYBOARD_LL, _hookDelegate, moduleHandle, 0);
        IsRunning = true;
    }

    public void Stop()
    {
        if (!IsRunning)
        {
            return;
        }

        if (_hookHandle != IntPtr.Zero)
        {
            UnhookWindowsHookEx(_hookHandle);
            _hookHandle = IntPtr.Zero;
        }

        if (_rawThreadId != 0)
        {
            PostThreadMessage(_rawThreadId, 0x0012 /* WM_QUIT */, IntPtr.Zero, IntPtr.Zero);
            _rawThread?.Join(TimeSpan.FromSeconds(1));
            _rawThreadId = 0;
        }

        IsRunning = false;
    }

    public void SetCaptureEnabled(bool enabled)
    {
        _captureEnabled = enabled;
        lock (_syncLock)
        {
            _scanBuffer.Clear();
        }
    }

    public void EnterPairingMode()
    {
        _pairingRequested = true;
        lock (_syncLock)
        {
            _scanBuffer.Clear();
        }
    }

    public void SelectKeyboard(string deviceId)
    {
        _pairedDeviceName = deviceId;
        lock (_syncLock)
        {
            _scanBuffer.Clear();
        }
        DevicePaired?.Invoke(deviceId);
    }

    public IReadOnlyList<HidKeyboardInfo> ListKeyboards()
    {
        uint deviceCount = 0;
        var structSize = (uint)Marshal.SizeOf<RAWINPUTDEVICELIST>();
        GetRawInputDeviceList(IntPtr.Zero, ref deviceCount, structSize);
        if (deviceCount == 0)
        {
            return [];
        }

        var buffer = Marshal.AllocHGlobal((int)(deviceCount * structSize));
        try
        {
            var retrieved = GetRawInputDeviceList(buffer, ref deviceCount, structSize);
            if (retrieved == uint.MaxValue)
            {
                return [];
            }

            var list = new List<HidKeyboardInfo>();
            var seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

            for (var i = 0; i < retrieved; i++)
            {
                var itemPtr = IntPtr.Add(buffer, i * (int)structSize);
                var entry = Marshal.PtrToStructure<RAWINPUTDEVICELIST>(itemPtr);
                if (entry.dwType != RIM_TYPEKEYBOARD)
                {
                    continue;
                }

                var devName = ResolveDeviceName(entry.hDevice);
                if (string.IsNullOrWhiteSpace(devName) || !seen.Add(devName))
                {
                    continue;
                }

                list.Add(new HidKeyboardInfo(devName, ResolveFriendlyName(devName)));
            }

            return list;
        }
        finally
        {
            Marshal.FreeHGlobal(buffer);
        }
    }

    private void ProcessRawInput(IntPtr rawInputHandle)
    {
        uint size = 0;
        var headerSize = (uint)Marshal.SizeOf<RAWINPUTHEADER>();
        GetRawInputData(rawInputHandle, RID_INPUT, IntPtr.Zero, ref size, headerSize);
        if (size == 0)
        {
            return;
        }

        var buffer = Marshal.AllocHGlobal((int)size);
        try
        {
            if (GetRawInputData(rawInputHandle, RID_INPUT, buffer, ref size, headerSize) != size)
            {
                return;
            }

            var raw = Marshal.PtrToStructure<RAWINPUT>(buffer);
            if (raw.header.dwType != RIM_TYPEKEYBOARD)
            {
                return;
            }

            var vKey = raw.keyboard.VKey;
            var isKeyUp = (raw.keyboard.Flags & RI_KEY_BREAK) != 0;
            UpdateModifierFlags(vKey, isKeyUp);
            if (isKeyUp)
            {
                return;
            }

            var deviceName = ResolveDeviceName(raw.header.hDevice);
            var isPaired = !string.IsNullOrWhiteSpace(_pairedDeviceName) &&
                string.Equals(deviceName, _pairedDeviceName, StringComparison.OrdinalIgnoreCase);

            Volatile.Write(ref _lastEventVKey, vKey);
            _lastEventIsPaired = isPaired;
            Volatile.Write(ref _lastEventTicks, Environment.TickCount64);
            _rawEventReady.Set();

            if (_pairingRequested && !string.IsNullOrWhiteSpace(deviceName) && !IsModifierKey(vKey))
            {
                _pairingRequested = false;
                _pairedDeviceName = deviceName;
                DevicePaired?.Invoke(deviceName);
                return;
            }

            if (IsControlOrNavigationKey(vKey) || _ctrlPressed || _altPressed)
            {
                return;
            }

            var suppressed = _captureEnabled && isPaired;
            if (!isPaired)
            {
                KeyActivity?.Invoke(new KeyActivityEventArgs(
                    DescribeKeyToken(vKey),
                    GetCurrentBufferSnapshot(),
                    deviceName,
                    false,
                    false
                ));
                return;
            }

            if (!_captureEnabled)
            {
                return;
            }

            HandlePairedVirtualKey(vKey, deviceName, suppressed);
        }
        finally
        {
            Marshal.FreeHGlobal(buffer);
        }
    }

    private void HandlePairedVirtualKey(ushort vKey, string deviceName, bool suppressed)
    {
        if (vKey == (ushort)Keys.Return)
        {
            string completed;
            lock (_syncLock)
            {
                completed = _scanBuffer.ToString().Trim();
                _scanBuffer.Clear();
            }

            KeyActivity?.Invoke(new KeyActivityEventArgs("ENTER", "", deviceName, true, suppressed));
            if (!string.IsNullOrWhiteSpace(completed))
            {
                ScanReceived?.Invoke(new ScanEventArgs(completed, deviceName));
            }
            return;
        }

        if (vKey == (ushort)Keys.Back)
        {
            string snapshot;
            lock (_syncLock)
            {
                if (_scanBuffer.Length > 0)
                {
                    _scanBuffer.Length -= 1;
                }
                snapshot = _scanBuffer.ToString();
            }

            KeyActivity?.Invoke(new KeyActivityEventArgs("BACKSPACE", snapshot, deviceName, true, suppressed));
            return;
        }

        var ch = VirtualKeyToChar(vKey, _shiftPressed);
        if (ch.HasValue)
        {
            string snapshot;
            lock (_syncLock)
            {
                if (_scanBuffer.Length < 128)
                {
                    _scanBuffer.Append(ch.Value);
                }
                snapshot = _scanBuffer.ToString();
            }

            KeyActivity?.Invoke(new KeyActivityEventArgs(ch.Value.ToString(), snapshot, deviceName, true, suppressed));
        }
    }

    private IntPtr HookCallback(int nCode, IntPtr wParam, IntPtr lParam)
    {
        if (nCode >= 0 && _captureEnabled && !string.IsNullOrWhiteSpace(_pairedDeviceName))
        {
            var msg = wParam.ToInt32();
            if (msg == WM_KEYDOWN || msg == WM_SYSKEYDOWN)
            {
                var vkCode = Marshal.ReadInt32(lParam);
                var vKey = (ushort)(vkCode & 0xFFFF);

                if (!IsControlOrNavigationKey(vKey) && !_ctrlPressed && !_altPressed)
                {
                    if (!MatchesRecentPairedRawEvent(vKey))
                    {
                        _rawEventReady.Reset();
                        _rawEventReady.Wait(6);
                    }

                    if (MatchesRecentPairedRawEvent(vKey))
                    {
                        return (IntPtr)1;
                    }
                }
            }
        }

        return CallNextHookEx(_hookHandle, nCode, wParam, lParam);
    }

    private bool MatchesRecentPairedRawEvent(ushort vKey)
    {
        if (!_lastEventIsPaired)
        {
            return false;
        }
        var lastVk = Volatile.Read(ref _lastEventVKey);
        var age = Environment.TickCount64 - Volatile.Read(ref _lastEventTicks);
        return lastVk == vKey && age >= 0 && age <= 25;
    }

    private string GetCurrentBufferSnapshot()
    {
        lock (_syncLock)
        {
            return _scanBuffer.ToString();
        }
    }

    private void UpdateModifierFlags(ushort vKey, bool isKeyUp)
    {
        var down = !isKeyUp;
        switch (vKey)
        {
            case 0x10 or 0xA0 or 0xA1: // Shift
                _shiftPressed = down;
                break;
            case 0x11 or 0xA2 or 0xA3: // Ctrl
                _ctrlPressed = down;
                break;
            case 0x12 or 0xA4 or 0xA5: // Alt
                _altPressed = down;
                break;
        }
    }

    private static bool IsModifierKey(ushort vKey) =>
        vKey is 0x10 or 0xA0 or 0xA1 or 0x11 or 0xA2 or 0xA3 or 0x12 or 0xA4 or 0xA5 or 0x5B or 0x5C;

    private static bool IsControlOrNavigationKey(ushort vKey)
    {
        if (IsModifierKey(vKey))
        {
            return true;
        }
        return vKey switch
        {
            0x09 or 0x1B or 0x14 or 0x90 or 0x91 => true, // Tab, Esc, Caps, NumLock, Scroll
            >= 0x70 and <= 0x87 => true,                   // F1..F24
            >= 0x21 and <= 0x28 => true,                   // PgUp..DownArrow
            0x2C or 0x2D or 0x2E => true,                  // PrtSc, Ins, Del
            _ => false
        };
    }

    private static string DescribeKeyToken(ushort vKey)
    {
        if (vKey == (ushort)Keys.Return) return "ENTER";
        if (vKey == (ushort)Keys.Back) return "BACKSPACE";
        var ch = VirtualKeyToChar(vKey, false);
        return ch.HasValue ? ch.Value.ToString() : $"VK_{vKey:X2}";
    }

    private static char? VirtualKeyToChar(ushort vKey, bool shift)
    {
        if (vKey is >= 0x30 and <= 0x39 && !shift)
        {
            return (char)vKey;
        }
        if (vKey is >= 0x60 and <= 0x69)
        {
            return (char)('0' + (vKey - 0x60));
        }
        if (vKey is >= 0x41 and <= 0x5A)
        {
            var caps = ConsoleCapsLock();
            var upper = shift ^ caps;
            return upper ? (char)vKey : char.ToLowerInvariant((char)vKey);
        }

        return vKey switch
        {
            0xBD or 0x6D => shift ? '_' : '-',
            0xBB or 0x6B => '+',
            0xBE or 0x6E => '.',
            0xBF or 0x6F => '/',
            0x20 => ' ',
            _ => null
        };
    }

    private static bool ConsoleCapsLock()
    {
        try
        {
            return (GetKeyState(0x14) & 0x0001) != 0;
        }
        catch
        {
            return false;
        }
    }

    private static string ResolveDeviceName(IntPtr hDevice)
    {
        uint size = 0;
        GetRawInputDeviceInfo(hDevice, RIDI_DEVICENAME, IntPtr.Zero, ref size);
        if (size == 0)
        {
            return string.Empty;
        }

        var ptr = Marshal.AllocHGlobal((int)(size * 2));
        try
        {
            if (GetRawInputDeviceInfo(hDevice, RIDI_DEVICENAME, ptr, ref size) > 0)
            {
                return Marshal.PtrToStringUni(ptr) ?? string.Empty;
            }
            return string.Empty;
        }
        finally
        {
            Marshal.FreeHGlobal(ptr);
        }
    }

    internal static string ResolveFriendlyName(string rawDeviceName)
    {
        if (string.IsNullOrWhiteSpace(rawDeviceName))
        {
            return "Teclado desconocido";
        }

        try
        {
            var trimmed = rawDeviceName.TrimStart('\\', '?');
            var parts = trimmed.Split('#');
            if (parts.Length >= 3)
            {
                var regPath = $@"SYSTEM\CurrentControlSet\Enum\{parts[0]}\{parts[1]}\{parts[2]}";
                using var key = Registry.LocalMachine.OpenSubKey(regPath);
                if (key != null)
                {
                    var rawDesc = (key.GetValue("FriendlyName") as string)
                        ?? (key.GetValue("DeviceDesc") as string);
                    if (!string.IsNullOrWhiteSpace(rawDesc))
                    {
                        var cleanDesc = rawDesc.Contains(';')
                            ? rawDesc[(rawDesc.LastIndexOf(';') + 1)..].Trim()
                            : rawDesc.Trim();
                        var vidPid = ExtractVidPid(parts[1]);
                        return string.IsNullOrEmpty(vidPid)
                            ? cleanDesc
                            : $"{cleanDesc} ({vidPid})";
                    }
                }

                var fallbackId = ExtractVidPid(parts[1]);
                if (!string.IsNullOrEmpty(fallbackId))
                {
                    return $"Teclado USB HID ({fallbackId})";
                }
            }
        }
        catch
        {
            // Continuar con fallback legible
        }

        return rawDeviceName.Length > 48 ? rawDeviceName[..48] + "..." : rawDeviceName;
    }

    private static string ExtractVidPid(string segment)
    {
        var tokens = segment.Split('&', StringSplitOptions.RemoveEmptyEntries);
        var idTokens = tokens
            .Where(t => t.StartsWith("VID_", StringComparison.OrdinalIgnoreCase)
                     || t.StartsWith("PID_", StringComparison.OrdinalIgnoreCase))
            .ToArray();
        return idTokens.Length > 0 ? string.Join("&", idTokens) : string.Empty;
    }

    public void Dispose()
    {
        Stop();
        _rawEventReady.Dispose();
    }

    private sealed class RawInputSinkWindow : NativeWindow
    {
        private readonly RawInputHookCaptureEngine _owner;

        public RawInputSinkWindow(RawInputHookCaptureEngine owner)
        {
            _owner = owner;
            CreateHandle(new CreateParams());
        }

        protected override void WndProc(ref Message m)
        {
            if (m.Msg == WM_INPUT)
            {
                _owner.ProcessRawInput(m.LParam);
            }
            base.WndProc(ref m);
        }
    }

    private delegate IntPtr LowLevelKeyboardProc(int nCode, IntPtr wParam, IntPtr lParam);

    [StructLayout(LayoutKind.Sequential)]
    private struct RAWINPUTDEVICELIST
    {
        public IntPtr hDevice;
        public uint dwType;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct RAWINPUTDEVICE
    {
        public ushort usUsagePage;
        public ushort usUsage;
        public uint dwFlags;
        public IntPtr hwndTarget;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct RAWINPUTHEADER
    {
        public uint dwType;
        public uint dwSize;
        public IntPtr hDevice;
        public IntPtr wParam;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct RAWKEYBOARD
    {
        public ushort MakeCode;
        public ushort Flags;
        public ushort Reserved;
        public ushort VKey;
        public uint Message;
        public uint ExtraInformation;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct RAWINPUT
    {
        public RAWINPUTHEADER header;
        public RAWKEYBOARD keyboard;
    }

    [DllImport("user32.dll", SetLastError = true)]
    private static extern uint GetRawInputDeviceList(IntPtr pRawInputDeviceList, ref uint puiNumDevices, uint cbSize);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool RegisterRawInputDevices(RAWINPUTDEVICE[] pRawInputDevices, uint uiNumDevices, uint cbSize);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern uint GetRawInputData(IntPtr hRawInput, uint uiCommand, IntPtr pData, ref uint pcbSize, uint cbSizeHeader);

    [DllImport("user32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern uint GetRawInputDeviceInfo(IntPtr hDevice, uint uiCommand, IntPtr pData, ref uint pcbSize);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern IntPtr SetWindowsHookEx(int idHook, LowLevelKeyboardProc lpfn, IntPtr hMod, uint dwThreadId);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool UnhookWindowsHookEx(IntPtr hhk);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern IntPtr CallNextHookEx(IntPtr hhk, int nCode, IntPtr wParam, IntPtr lParam);

    [DllImport("user32.dll")]
    private static extern short GetKeyState(int nVirtKey);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool PostThreadMessage(int idThread, uint msg, IntPtr wParam, IntPtr lParam);

    [DllImport("kernel32.dll")]
    private static extern int GetCurrentThreadId();

    [DllImport("kernel32.dll", CharSet = CharSet.Unicode)]
    private static extern IntPtr GetModuleHandle(string? lpModuleName);
}
