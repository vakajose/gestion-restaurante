using System.Drawing;
using System.Windows.Forms;
using Microsoft.Win32;

namespace TectonKioskBridge;

public sealed class TrayApplicationContext : ApplicationContext
{
    private const string RunRegistryKey = @"Software\Microsoft\Windows\CurrentVersion\Run";
    private const string RunAppName = "TectonKioskBridge";

    private readonly BridgeConfig _config;
    private readonly LocalWebSocketServer _wsServer;
    private readonly NotifyIcon _notifyIcon;
    private readonly ToolStripMenuItem _connectionStatusItem;
    private readonly ToolStripMenuItem _captureToggleItem;
    private readonly ToolStripMenuItem _modeRawInputItem;
    private readonly ToolStripMenuItem _modeInterceptionItem;
    private readonly ToolStripMenuItem _startWithWindowsItem;
    private readonly bool _interceptionAvailable;

    private IKeyboardCaptureEngine? _engine;

    public TrayApplicationContext()
    {
        _config = BridgeConfig.Load();
        _interceptionAvailable = InterceptionCaptureEngine.IsDriverAvailable();
        if (_config.CaptureMode == CaptureMode.Interception && !_interceptionAvailable)
        {
            _config.CaptureMode = CaptureMode.RawInputHook;
            _config.Save();
        }

        _wsServer = new LocalWebSocketServer(_config.Port);
        _wsServer.ClientCountChanged += _ => RefreshUiFromAnyThread();

        _connectionStatusItem = new ToolStripMenuItem("Estado: En espera") { Enabled = false };
        _captureToggleItem = new ToolStripMenuItem("Habilitar captura", null, (_, _) => ToggleCapture())
        {
            Checked = _config.CaptureEnabled
        };

        _modeRawInputItem = new ToolStripMenuItem(
            "Modo 1: Sin driver (Raw Input + Hook)",
            null,
            (_, _) => SwitchCaptureMode(CaptureMode.RawInputHook));

        _modeInterceptionItem = new ToolStripMenuItem(
            _interceptionAvailable
                ? "Modo 2: Driver Kernel (Interception)"
                : "Modo 2: Driver Kernel (Interception — no instalado)",
            null,
            (_, _) => SwitchCaptureMode(CaptureMode.Interception))
        {
            Enabled = _interceptionAvailable
        };

        var modeMenu = new ToolStripMenuItem("Selector de Modo");
        modeMenu.DropDownItems.Add(_modeRawInputItem);
        modeMenu.DropDownItems.Add(_modeInterceptionItem);

        var repairItem = new ToolStripMenuItem("Re-emparejar teclado USB", null, (_, _) => StartUsbPairing());

        _startWithWindowsItem = new ToolStripMenuItem("Iniciar con Windows", null, (_, _) => ToggleStartWithWindows())
        {
            Checked = _config.StartWithWindows
        };

        var exitItem = new ToolStripMenuItem("Salir", null, (_, _) => ExitBridge());

        var contextMenu = new ContextMenuStrip();
        contextMenu.Items.Add(_connectionStatusItem);
        contextMenu.Items.Add(new ToolStripSeparator());
        contextMenu.Items.Add(_captureToggleItem);
        contextMenu.Items.Add(modeMenu);
        contextMenu.Items.Add(repairItem);
        contextMenu.Items.Add(new ToolStripSeparator());
        contextMenu.Items.Add(_startWithWindowsItem);
        contextMenu.Items.Add(exitItem);

        _notifyIcon = new NotifyIcon
        {
            Icon = SystemIcons.Application,
            Text = "Tecton Kiosk Bridge",
            Visible = true,
            ContextMenuStrip = contextMenu
        };

        _wsServer.Start();
        StartEngine(_config.CaptureMode);
        UpdateMenuState();
    }

    private void StartEngine(CaptureMode mode)
    {
        if (_engine != null)
        {
            _engine.ScanReceived -= OnScanReceived;
            _engine.DevicePaired -= OnDevicePaired;
            _engine.Dispose();
            _engine = null;
        }

        _engine = mode == CaptureMode.Interception && _interceptionAvailable
            ? new InterceptionCaptureEngine()
            : new RawInputHookCaptureEngine();

        _engine.ScanReceived += OnScanReceived;
        _engine.DevicePaired += OnDevicePaired;
        _engine.SetCaptureEnabled(_config.CaptureEnabled);
        _engine.Start(_config.PairedDeviceName);
    }

    private void OnScanReceived(ScanEventArgs scan)
    {
        _ = _wsServer.BroadcastScanAsync(scan.Value, scan.DeviceId);
    }

    private void OnDevicePaired(string deviceName)
    {
        _config.PairedDeviceName = deviceName;
        _config.Save();
        _ = _wsServer.BroadcastStatusAsync(_config.CaptureEnabled, _config.CaptureMode, _config.PairedDeviceName);
        _notifyIcon.ShowBalloonTip(
            3000,
            "Teclado USB emparejado",
            $"Lecturas aisladas para el dispositivo: {deviceName}",
            ToolTipIcon.Info);
    }

    private void ToggleCapture()
    {
        _config.CaptureEnabled = !_config.CaptureEnabled;
        _config.Save();
        _engine?.SetCaptureEnabled(_config.CaptureEnabled);
        _ = _wsServer.BroadcastStatusAsync(_config.CaptureEnabled, _config.CaptureMode, _config.PairedDeviceName);
        UpdateMenuState();
    }

    private void SwitchCaptureMode(CaptureMode nextMode)
    {
        if (nextMode == CaptureMode.Interception && !_interceptionAvailable)
        {
            _notifyIcon.ShowBalloonTip(
                3500,
                "Driver Interception no detectado",
                "Instale el driver Interception para activar el Modo 2 en este equipo.",
                ToolTipIcon.Warning);
            return;
        }

        _config.CaptureMode = nextMode;
        _config.Save();
        StartEngine(nextMode);
        _ = _wsServer.BroadcastStatusAsync(_config.CaptureEnabled, _config.CaptureMode, _config.PairedDeviceName);
        UpdateMenuState();
    }

    private void StartUsbPairing()
    {
        _engine?.EnterPairingMode();
        _notifyIcon.ShowBalloonTip(
            4000,
            "Emparejamiento USB activo",
            "Presione Enter o escanee un código con el lector/teclado dedicado al Kiosco.",
            ToolTipIcon.Info);
    }

    private void ToggleStartWithWindows()
    {
        var next = !_config.StartWithWindows;
        try
        {
            using var key = Registry.CurrentUser.OpenSubKey(RunRegistryKey, writable: true);
            if (key != null)
            {
                if (next)
                {
                    var exePath = Application.ExecutablePath;
                    key.SetValue(RunAppName, $"\"{exePath}\"");
                }
                else
                {
                    key.DeleteValue(RunAppName, throwOnMissingValue: false);
                }
            }
            _config.StartWithWindows = next;
            _config.Save();
        }
        catch
        {
            _notifyIcon.ShowBalloonTip(
                3000,
                "Inicio con Windows",
                "No se pudo modificar el registro de inicio automático del usuario actual.",
                ToolTipIcon.Warning);
        }
        UpdateMenuState();
    }

    private void RefreshUiFromAnyThread()
    {
        if (_notifyIcon.ContextMenuStrip?.InvokeRequired == true)
        {
            _notifyIcon.ContextMenuStrip.BeginInvoke(UpdateMenuState);
            return;
        }
        UpdateMenuState();
    }

    private void UpdateMenuState()
    {
        var connected = _wsServer.ConnectedClientsCount > 0;
        _connectionStatusItem.Text = connected
            ? $"Conectado a Kiosco ({_wsServer.ConnectedClientsCount})"
            : "En espera";

        _captureToggleItem.Checked = _config.CaptureEnabled;
        _captureToggleItem.Text = _config.CaptureEnabled
            ? "Captura activa (clic para pausar)"
            : "Captura pausada (clic para habilitar)";

        _modeRawInputItem.Checked = _config.CaptureMode == CaptureMode.RawInputHook;
        _modeInterceptionItem.Checked = _config.CaptureMode == CaptureMode.Interception;
        _startWithWindowsItem.Checked = _config.StartWithWindows;

        var modeShort = _config.CaptureMode == CaptureMode.RawInputHook ? "Modo 1" : "Modo 2";
        var captureLabel = _config.CaptureEnabled ? "Activa" : "Pausada";
        _notifyIcon.Text = $"Tecton Kiosk Bridge · {modeShort} · Captura {captureLabel}";
    }

    private void ExitBridge()
    {
        _notifyIcon.Visible = false;
        _notifyIcon.Dispose();
        _engine?.Dispose();
        _wsServer.Dispose();
        Application.Exit();
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            _notifyIcon.Dispose();
            _engine?.Dispose();
            _wsServer.Dispose();
        }
        base.Dispose(disposing);
    }
}
