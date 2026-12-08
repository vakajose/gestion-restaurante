using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text;
using System.Windows.Forms;

namespace TectonKioskBridge;

/// <summary>
/// Modo 1 (por defecto, sin driver kernel): combina RegisterRawInputDevices (RIDEV_INPUTSINK)
/// para identificar el dispositivo USB HID emparejado y WH_KEYBOARD_LL para suprimir sus pulsaciones
/// en otras ventanas sin interferir con el teclado principal del cajero.
/// </summary>
public sealed class RawInputHookCaptureEngine : NativeWindow, IKeyboardCaptureEngine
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
    private string? _pairedDeviceName;
    private bool _captureEnabled = true;
    private bool _pairingRequested;
    private long _lastPairedActivityTicks;
    private IntPtr _hookHandle = IntPtr.Zero;
    private LowLevelKeyboardProc? _hookDelegate;

    public CaptureMode Mode => CaptureMode.RawInputHook;
    public bool IsRunning { get; private set; }

    public event Action<ScanEventArgs>? ScanReceived;
    public event Action<string>? DevicePaired;

    public RawInputHookCaptureEngine()
    {
        CreateHandle(new CreateParams());
    }

    public void Start(string? pairedDeviceName)
    {
        _pairedDeviceName = pairedDeviceName;
        if (IsRunning)
        {
            return;
        }

        var devices = new RAWINPUTDEVICE[]
        {
            new()
            {
                usUsagePage = 0x01,
                usUsage = 0x06,
                dwFlags = RIDEV_INPUTSINK,
                hwndTarget = Handle
            }
        };

        if (!RegisterRawInputDevices(devices, (uint)devices.Length, (uint)Marshal.SizeOf<RAWINPUTDEVICE>()))
        {
            throw new InvalidOperationException("No se pudo registrar Raw Input HID en Windows.");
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

    protected override void WndProc(ref Message m)
    {
        if (m.Msg == WM_INPUT)
        {
            ProcessRawInput(m.LParam);
        }

        base.WndProc(ref m);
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

            if ((raw.keyboard.Flags & RI_KEY_BREAK) != 0)
            {
                return;
            }

            var deviceName = ResolveDeviceName(raw.header.hDevice);
            if (_pairingRequested && !string.IsNullOrWhiteSpace(deviceName))
            {
                _pairingRequested = false;
                _pairedDeviceName = deviceName;
                DevicePaired?.Invoke(deviceName);
                return;
            }

            if (!_captureEnabled || string.IsNullOrWhiteSpace(_pairedDeviceName))
            {
                return;
            }

            if (!string.Equals(deviceName, _pairedDeviceName, StringComparison.OrdinalIgnoreCase))
            {
                return;
            }

            Volatile.Write(ref _lastPairedActivityTicks, Environment.TickCount64);
            HandleVirtualKey(raw.keyboard.VKey, deviceName);
        }
        finally
        {
            Marshal.FreeHGlobal(buffer);
        }
    }

    private void HandleVirtualKey(ushort vKey, string deviceName)
    {
        if (vKey == (ushort)Keys.Return)
        {
            string completed;
            lock (_syncLock)
            {
                completed = _scanBuffer.ToString().Trim();
                _scanBuffer.Clear();
            }

            if (!string.IsNullOrWhiteSpace(completed))
            {
                ScanReceived?.Invoke(new ScanEventArgs(completed, deviceName));
            }
            return;
        }

        var ch = VirtualKeyToAscii(vKey);
        if (ch.HasValue)
        {
            lock (_syncLock)
            {
                if (_scanBuffer.Length < 128)
                {
                    _scanBuffer.Append(ch.Value);
                }
            }
        }
    }

    private IntPtr HookCallback(int nCode, IntPtr wParam, IntPtr lParam)
    {
        if (nCode >= 0 && _captureEnabled && !string.IsNullOrWhiteSpace(_pairedDeviceName))
        {
            var msg = wParam.ToInt32();
            if (msg == WM_KEYDOWN || msg == WM_SYSKEYDOWN)
            {
                var recentMs = Environment.TickCount64 - Volatile.Read(ref _lastPairedActivityTicks);
                if (recentMs >= 0 && recentMs <= 35)
                {
                    // Suprime la tecla inyectada por el dispositivo emparejado para no robar foco al POS.
                    return (IntPtr)1;
                }
            }
        }

        return CallNextHookEx(_hookHandle, nCode, wParam, lParam);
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

    private static char? VirtualKeyToAscii(ushort vKey)
    {
        if (vKey is >= 0x30 and <= 0x39)
        {
            return (char)vKey;
        }
        if (vKey is >= 0x41 and <= 0x5A)
        {
            return (char)vKey;
        }
        if (vKey is >= 0x60 and <= 0x69)
        {
            return (char)('0' + (vKey - 0x60));
        }
        return vKey switch
        {
            0xBD or 0x6D => '-',
            0xBB => '+',
            0xBE => '.',
            0x20 => ' ',
            _ => null
        };
    }

    public void Dispose()
    {
        Stop();
        DestroyHandle();
    }

    private delegate IntPtr LowLevelKeyboardProc(int nCode, IntPtr wParam, IntPtr lParam);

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
    private static extern bool RegisterRawInputDevices(RAWINPUTDEVICE[] pRawInputDevices, uint uiNumDevices, uint cbSize);

    [DllImport("user32.dll")]
    private static extern uint GetRawInputData(IntPtr hRawInput, uint uiCommand, IntPtr pData, ref uint pcbSize, uint cbSizeHeader);

    [DllImport("user32.dll", CharSet = CharSet.Unicode)]
    private static extern uint GetRawInputDeviceInfo(IntPtr hDevice, uint uiCommand, IntPtr pData, ref uint pcbSize);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern IntPtr SetWindowsHookEx(int idHook, LowLevelKeyboardProc lpfn, IntPtr hMod, uint dwThreadId);

    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool UnhookWindowsHookEx(IntPtr hhk);

    [DllImport("user32.dll")]
    private static extern IntPtr CallNextHookEx(IntPtr hhk, int nCode, IntPtr wParam, IntPtr lParam);

    [DllImport("kernel32.dll", CharSet = CharSet.Unicode)]
    private static extern IntPtr GetModuleHandle(string? lpModuleName);
}
