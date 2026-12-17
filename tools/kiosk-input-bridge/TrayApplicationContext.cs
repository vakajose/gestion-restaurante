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
    private readonly BridgeControlForm _controlForm;
    private readonly bool _interceptionAvailable;

    private IKeyboardCaptureEngine? _engine;
    private Icon? _currentTrayIcon;

    public TrayApplicationContext()
    {
        _config = BridgeConfig.Load(out var isFirstRun);
        _interceptionAvailable = InterceptionCaptureEngine.IsDriverAvailable();
        if (_config.CaptureMode == CaptureMode.Interception && !_interceptionAvailable)
        {
            _config.CaptureMode = CaptureMode.RawInputHook;
            _config.Save();
        }

        _wsServer = new LocalWebSocketServer(_config.Port);
        _wsServer.ClientCountChanged += _ => RefreshUiFromAnyThread();

        _controlForm = new BridgeControlForm();
        _controlForm.KeyboardSelected += id => _engine?.SelectKeyboard(id);
        _controlForm.DetectByKeyRequested += StartUsbPairing;
        _controlForm.RefreshKeyboardsRequested += () => RefreshUiFromAnyThread();
        _controlForm.ModeSelected += SwitchCaptureMode;
        _controlForm.CaptureToggled += enabled => SetCaptureEnabled(enabled);
        _controlForm.StartWithWindowsToggled += SetStartWithWindows;

        var openPanelItem = new ToolStripMenuItem("Abrir panel y teclados...", null, (_, _) => ShowControlForm());
        openPanelItem.Font = new Font(openPanelItem.Font, FontStyle.Bold);

        _connectionStatusItem = new ToolStripMenuItem("Estado: En espera") { Enabled = false };
        _captureToggleItem = new ToolStripMenuItem("Habilitar captura", null, (_, _) => SetCaptureEnabled(!_config.CaptureEnabled))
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

        _startWithWindowsItem = new ToolStripMenuItem("Iniciar con Windows", null, (_, _) => SetStartWithWindows(!_config.StartWithWindows))
        {
            Checked = _config.StartWithWindows
        };

        var exitItem = new ToolStripMenuItem("Salir", null, (_, _) => ExitBridge());

        var contextMenu = new ContextMenuStrip();
        contextMenu.Items.Add(openPanelItem);
        contextMenu.Items.Add(_connectionStatusItem);
        contextMenu.Items.Add(new ToolStripSeparator());
        contextMenu.Items.Add(_captureToggleItem);
        contextMenu.Items.Add(modeMenu);
        contextMenu.Items.Add(repairItem);
        contextMenu.Items.Add(new ToolStripSeparator());
        contextMenu.Items.Add(_startWithWindowsItem);
        contextMenu.Items.Add(exitItem);

        _currentTrayIcon = BridgeIconFactory.CreateTectonTrayIcon(_config.CaptureEnabled, false);
        _notifyIcon = new NotifyIcon
        {
            Icon = _currentTrayIcon,
            Text = "Tecton Kiosk Bridge",
            Visible = true,
            ContextMenuStrip = contextMenu
        };
        _notifyIcon.DoubleClick += (_, _) => ShowControlForm();

        _wsServer.Start();
        StartEngine(_config.CaptureMode);
        UpdateMenuState();

        if (isFirstRun)
        {
            ShowControlForm();
            _controlForm.AppendSystemMessage("Instalación confirmada: selecciona el teclado para el Kiosco.");
        }
    }

    private void ShowControlForm()
    {
        if (!_controlForm.Visible)
        {
            _controlForm.Show();
        }
        _controlForm.WindowState = FormWindowState.Normal;
        _controlForm.BringToFront();
        _controlForm.Activate();
        UpdateMenuState();
    }

    private void StartEngine(CaptureMode mode)
    {
        if (_engine != null)
        {
            _engine.ScanReceived -= OnScanReceived;
            _engine.KeyActivity -= OnKeyActivity;
            _engine.DevicePaired -= OnDevicePaired;
            _engine.Dispose();
            _engine = null;
        }

        _engine = mode == CaptureMode.Interception && _interceptionAvailable
            ? new InterceptionCaptureEngine()
            : new RawInputHookCaptureEngine();

        _engine.ScanReceived += OnScanReceived;
        _engine.KeyActivity += OnKeyActivity;
        _engine.DevicePaired += OnDevicePaired;
        _engine.SetCaptureEnabled(_config.CaptureEnabled);
        _engine.Start(_config.PairedDeviceName);
    }

    private void OnScanReceived(ScanEventArgs scan)
    {
        _ = _wsServer.BroadcastScanAsync(scan.Value, scan.DeviceId);
        _controlForm.AppendSystemMessage($"Envío a Kiosco [ENTER]: \"{scan.Value}\"");
    }

    private void OnKeyActivity(KeyActivityEventArgs activity)
    {
        if (activity.IsPairedDevice && activity.Suppressed)
        {
            if (activity.KeyToken == "BACKSPACE" ||
                activity.KeyToken == "ENTER" ||
                (activity.KeyToken.Length == 1 && char.IsDigit(activity.KeyToken[0])))
            {
                _ = _wsServer.BroadcastKeyAsync(activity.KeyToken, activity.DeviceId);
            }
        }

        if (_controlForm.Visible)
        {
            var friendly = RawInputHookCaptureEngine.ResolveFriendlyName(activity.DeviceId);
            _controlForm.AppendActivity(activity, friendly);
        }
    }

    private void OnDevicePaired(string deviceName)
    {
        _config.PairedDeviceName = deviceName;
        _config.Save();
        _ = _wsServer.BroadcastStatusAsync(_config.CaptureEnabled, _config.CaptureMode, _config.PairedDeviceName);
        var friendly = RawInputHookCaptureEngine.ResolveFriendlyName(deviceName);
        _controlForm.AppendSystemMessage($"Hardware emparejado: {friendly}");
        RefreshUiFromAnyThread();
        _notifyIcon.ShowBalloonTip(
            3000,
            "Teclado USB emparejado",
            $"Lecturas aisladas para: {friendly}",
            ToolTipIcon.Info);
    }

    private void SetCaptureEnabled(bool enabled)
    {
        if (_config.CaptureEnabled == enabled)
        {
            return;
        }
        _config.CaptureEnabled = enabled;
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
            UpdateMenuState();
            return;
        }

        if (_config.CaptureMode == nextMode && _engine?.IsRunning == true)
        {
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
        _controlForm.AppendSystemMessage("Modo detección activo: presiona cualquier tecla en el teclado del Kiosco...");
        _notifyIcon.ShowBalloonTip(
            4000,
            "Emparejamiento USB activo",
            "Presione cualquier tecla o escanee con el dispositivo dedicado al Kiosco.",
            ToolTipIcon.Info);
    }

    private void SetStartWithWindows(bool next)
    {
        if (_config.StartWithWindows == next)
        {
            return;
        }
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
        var connected = _wsServer.ConnectedClientsCount;
        _connectionStatusItem.Text = connected > 0
            ? $"Conectado a Kiosco ({connected})"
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

        var nextIcon = BridgeIconFactory.CreateTectonTrayIcon(_config.CaptureEnabled, connected > 0);
        var previousIcon = _currentTrayIcon;
        _currentTrayIcon = nextIcon;
        _notifyIcon.Icon = nextIcon;
        previousIcon?.Dispose();

        var keyboards = _engine?.ListKeyboards() ?? [];
        _controlForm.UpdateState(_config, connected, _interceptionAvailable, keyboards);
    }

    private void ExitBridge()
    {
        _controlForm.AllowRealClose = true;
        _controlForm.Close();
        _notifyIcon.Visible = false;
        _notifyIcon.Dispose();
        _currentTrayIcon?.Dispose();
        _engine?.Dispose();
        _wsServer.Dispose();
        Application.Exit();
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            _controlForm.AllowRealClose = true;
            _controlForm.Dispose();
            _notifyIcon.Dispose();
            _currentTrayIcon?.Dispose();
            _engine?.Dispose();
            _wsServer.Dispose();
        }
        base.Dispose(disposing);
    }
}
