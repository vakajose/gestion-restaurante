using System.Runtime.InteropServices;
using System.Text;

namespace TectonKioskBridge;

/// <summary>
/// Modo 2 opcional (Driver Kernel Interception): aísla dispositivos HID USB a nivel de kernel
/// cuando interception.dll / driver Interception están instalados en el equipo Windows.
/// </summary>
public sealed class InterceptionCaptureEngine : IKeyboardCaptureEngine
{
    private IntPtr _context = IntPtr.Zero;
    private CancellationTokenSource? _cts;
    private Task? _loopTask;
    private string? _pairedDeviceName;
    private volatile bool _captureEnabled = true;
    private volatile bool _pairingRequested;
    private volatile bool _shiftPressed;
    private volatile bool _ctrlPressed;
    private volatile bool _altPressed;

    public CaptureMode Mode => CaptureMode.Interception;
    public bool IsRunning { get; private set; }

    public event Action<ScanEventArgs>? ScanReceived;
    public event Action<KeyActivityEventArgs>? KeyActivity;
    public event Action<string>? DevicePaired;

    public static bool IsDriverAvailable()
    {
        var handle = LoadLibrary("interception.dll");
        if (handle == IntPtr.Zero)
        {
            return false;
        }
        try
        {
            var ctx = interception_create_context();
            if (ctx == IntPtr.Zero)
            {
                return false;
            }
            interception_destroy_context(ctx);
            return true;
        }
        catch
        {
            return false;
        }
        finally
        {
            FreeLibrary(handle);
        }
    }

    public void Start(string? pairedDeviceName)
    {
        _pairedDeviceName = pairedDeviceName;
        if (IsRunning)
        {
            return;
        }

        if (!IsDriverAvailable())
        {
            throw new InvalidOperationException("El driver kernel Interception no está instalado en este equipo.");
        }

        _context = interception_create_context();
        if (_context == IntPtr.Zero)
        {
            throw new InvalidOperationException("No se pudo inicializar el contexto del driver Interception.");
        }

        interception_set_filter(_context, IsKeyboardPredicate, 0xFFFF /* KEY_ALL */);

        _cts = new CancellationTokenSource();
        IsRunning = true;
        _loopTask = Task.Run(() => RunDriverLoop(_cts.Token), _cts.Token);
    }

    public void Stop()
    {
        if (!IsRunning)
        {
            return;
        }

        _cts?.Cancel();
        if (_context != IntPtr.Zero)
        {
            try
            {
                interception_destroy_context(_context);
            }
            catch
            {
                // Ignorar en cierre
            }
            _context = IntPtr.Zero;
        }
        try
        {
            _loopTask?.Wait(TimeSpan.FromSeconds(1));
        }
        catch
        {
            // Ignorar cancelación
        }
        IsRunning = false;
    }

    public void SetCaptureEnabled(bool enabled) => _captureEnabled = enabled;

    public void EnterPairingMode() => _pairingRequested = true;

    public void SelectKeyboard(string deviceId)
    {
        _pairedDeviceName = deviceId;
        DevicePaired?.Invoke(deviceId);
    }

    public IReadOnlyList<HidKeyboardInfo> ListKeyboards()
    {
        var list = new List<HidKeyboardInfo>();
        for (var i = 1; i <= 10; i++)
        {
            var id = $"INTERCEPTION-{i}";
            list.Add(new HidKeyboardInfo(id, $"Puerto Kernel Teclado #{i} (Interception)"));
        }
        return list;
    }

    private void RunDriverLoop(CancellationToken token)
    {
        var buffer = new StringBuilder();
        while (!token.IsCancellationRequested && _context != IntPtr.Zero)
        {
            var device = interception_wait_with_timeout(_context, 250);
            if (device <= 0)
            {
                continue;
            }

            if (interception_receive(_context, device, out var stroke, 1) <= 0)
            {
                continue;
            }

            var isKeyUp = (stroke.state & 0x01) != 0;
            UpdateModifiers(stroke.code, isKeyUp);

            var devId = $"INTERCEPTION-{device}";
            if (_pairingRequested && !isKeyUp)
            {
                _pairingRequested = false;
                _pairedDeviceName = devId;
                DevicePaired?.Invoke(devId);
                interception_send(_context, device, ref stroke, 1);
                continue;
            }

            var isPaired = _captureEnabled && string.Equals(_pairedDeviceName, devId, StringComparison.OrdinalIgnoreCase);
            if (!isPaired || _ctrlPressed || _altPressed || IsControlScanCode(stroke.code))
            {
                interception_send(_context, device, ref stroke, 1);
                if (!isKeyUp && !isPaired)
                {
                    KeyActivity?.Invoke(new KeyActivityEventArgs($"SC_{stroke.code:X2}", buffer.ToString(), devId, false, false));
                }
                continue;
            }

            if (isKeyUp)
            {
                continue;
            }

            if (stroke.code == 0x1C)
            {
                var scanned = buffer.ToString().Trim();
                buffer.Clear();
                KeyActivity?.Invoke(new KeyActivityEventArgs("ENTER", "", devId, true, true));
                if (!string.IsNullOrWhiteSpace(scanned))
                {
                    ScanReceived?.Invoke(new ScanEventArgs(scanned, devId));
                }
            }
            else if (stroke.code == 0x0E)
            {
                if (buffer.Length > 0)
                {
                    buffer.Length -= 1;
                }
                KeyActivity?.Invoke(new KeyActivityEventArgs("BACKSPACE", buffer.ToString(), devId, true, true));
            }
            else
            {
                var ch = ScanCodeToChar(stroke.code, _shiftPressed);
                if (ch.HasValue && buffer.Length < 128)
                {
                    buffer.Append(ch.Value);
                    KeyActivity?.Invoke(new KeyActivityEventArgs(ch.Value.ToString(), buffer.ToString(), devId, true, true));
                }
            }
        }
    }

    private void UpdateModifiers(ushort code, bool isKeyUp)
    {
        var down = !isKeyUp;
        switch (code)
        {
            case 0x2A or 0x36:
                _shiftPressed = down;
                break;
            case 0x1D:
                _ctrlPressed = down;
                break;
            case 0x38:
                _altPressed = down;
                break;
        }
    }

    private static bool IsControlScanCode(ushort code) =>
        code is 0x01 or 0x0F or 0x1D or 0x2A or 0x36 or 0x38 or 0x3A or >= 0x3B and <= 0x44 or 0x57 or 0x58;

    private static char? ScanCodeToChar(ushort code, bool shift) => code switch
    {
        0x02 => '1', 0x03 => '2', 0x04 => '3', 0x05 => '4', 0x06 => '5',
        0x07 => '6', 0x08 => '7', 0x09 => '8', 0x0A => '9', 0x0B => '0',
        0x0C => shift ? '_' : '-',
        0x0D => '+',
        0x10 => shift ? 'Q' : 'q', 0x11 => shift ? 'W' : 'w', 0x12 => shift ? 'E' : 'e',
        0x13 => shift ? 'R' : 'r', 0x14 => shift ? 'T' : 't', 0x15 => shift ? 'Y' : 'y',
        0x16 => shift ? 'U' : 'u', 0x17 => shift ? 'I' : 'i', 0x18 => shift ? 'O' : 'o',
        0x19 => shift ? 'P' : 'p',
        0x1E => shift ? 'A' : 'a', 0x1F => shift ? 'S' : 's', 0x20 => shift ? 'D' : 'd',
        0x21 => shift ? 'F' : 'f', 0x22 => shift ? 'G' : 'g', 0x23 => shift ? 'H' : 'h',
        0x24 => shift ? 'J' : 'j', 0x25 => shift ? 'K' : 'k', 0x26 => shift ? 'L' : 'l',
        0x2C => shift ? 'Z' : 'z', 0x2D => shift ? 'X' : 'x', 0x2E => shift ? 'C' : 'c',
        0x2F => shift ? 'V' : 'v', 0x30 => shift ? 'B' : 'b', 0x31 => shift ? 'N' : 'n',
        0x32 => shift ? 'M' : 'm',
        0x34 => '.',
        0x39 => ' ',
        0x47 => '7', 0x48 => '8', 0x49 => '9', 0x4A => '-',
        0x4B => '4', 0x4C => '5', 0x4D => '6', 0x4E => '+',
        0x4F => '1', 0x50 => '2', 0x51 => '3', 0x52 => '0', 0x53 => '.',
        _ => null
    };

    public void Dispose()
    {
        Stop();
        _cts?.Dispose();
    }

    [UnmanagedFunctionPointer(CallingConvention.Cdecl)]
    private delegate int PredicateDelegate(int device);

    private static readonly PredicateDelegate IsKeyboardPredicate = device => interception_is_keyboard(device);

    [StructLayout(LayoutKind.Sequential)]
    private struct InterceptionKeyStroke
    {
        public ushort code;
        public ushort state;
        public uint information;
    }

    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern IntPtr LoadLibrary(string lpLibFileName);

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool FreeLibrary(IntPtr hModule);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern IntPtr interception_create_context();

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern void interception_destroy_context(IntPtr context);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern void interception_set_filter(IntPtr context, PredicateDelegate predicate, ushort filter);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern int interception_wait_with_timeout(IntPtr context, uint milliseconds);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern int interception_receive(IntPtr context, int device, out InterceptionKeyStroke stroke, uint nstroke);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern int interception_send(IntPtr context, int device, ref InterceptionKeyStroke stroke, uint nstroke);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern int interception_is_keyboard(int device);
}
