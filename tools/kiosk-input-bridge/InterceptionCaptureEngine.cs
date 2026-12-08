using System.Runtime.InteropServices;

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
    private bool _captureEnabled = true;
    private bool _pairingRequested;

    public CaptureMode Mode => CaptureMode.Interception;
    public bool IsRunning { get; private set; }

    public event Action<ScanEventArgs>? ScanReceived;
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

    private void RunDriverLoop(CancellationToken token)
    {
        var buffer = new System.Text.StringBuilder();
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

            var devId = $"INTERCEPTION-{device}";
            if (_pairingRequested)
            {
                _pairingRequested = false;
                _pairedDeviceName = devId;
                DevicePaired?.Invoke(devId);
                continue;
            }

            var isPaired = _captureEnabled && string.Equals(_pairedDeviceName, devId, StringComparison.OrdinalIgnoreCase);
            if (!isPaired)
            {
                interception_send(_context, device, ref stroke, 1);
                continue;
            }

            if (stroke.state == 0 && stroke.code == 0x1C)
            {
                var scanned = buffer.ToString().Trim();
                buffer.Clear();
                if (!string.IsNullOrWhiteSpace(scanned))
                {
                    ScanReceived?.Invoke(new ScanEventArgs(scanned, devId));
                }
            }
            else if (stroke.state == 0)
            {
                var digit = ScanCodeToChar(stroke.code);
                if (digit.HasValue && buffer.Length < 128)
                {
                    buffer.Append(digit.Value);
                }
            }
        }
    }

    private static char? ScanCodeToChar(ushort code) => code switch
    {
        0x02 => '1',
        0x03 => '2',
        0x04 => '3',
        0x05 => '4',
        0x06 => '5',
        0x07 => '6',
        0x08 => '7',
        0x09 => '8',
        0x0A => '9',
        0x0B => '0',
        0x0C => '-',
        _ => null
    };

    public void Dispose()
    {
        Stop();
        _cts?.Dispose();
    }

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
    private static extern int interception_wait_with_timeout(IntPtr context, uint milliseconds);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern int interception_receive(IntPtr context, int device, out InterceptionKeyStroke stroke, uint nstroke);

    [DllImport("interception.dll", CallingConvention = CallingConvention.Cdecl)]
    private static extern int interception_send(IntPtr context, int device, ref InterceptionKeyStroke stroke, uint nstroke);
}
