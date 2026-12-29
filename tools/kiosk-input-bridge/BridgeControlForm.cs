using System.Drawing;
using System.Windows.Forms;

namespace TectonKioskBridge;

/// <summary>
/// Mini pantalla Windows de confirmación de instalación, selección visual de teclados HID
/// y visor en vivo de teclas capturadas/aisladas.
/// </summary>
public sealed class BridgeControlForm : Form
{
    private readonly Label _bannerTitleLabel;
    private readonly Label _bannerSubLabel;
    private readonly Label _wsStatusLabel;
    private readonly Label _pairedValueLabel;
    private readonly ComboBox _keyboardsCombo;
    private readonly Button _refreshKeyboardsBtn;
    private readonly Button _useSelectedBtn;
    private readonly Button _detectByKeyBtn;
    private readonly RadioButton _mode1Radio;
    private readonly RadioButton _mode2Radio;
    private readonly Label _driverStatusLabel;
    private readonly CheckBox _captureCheck;
    private readonly CheckBox _startupCheck;
    private readonly Label _bufferLabel;
    private readonly TextBox _liveLogBox;
    private readonly Button _minimizeBtn;

    private readonly List<HidKeyboardInfo> _keyboards = [];
    private bool _suppressUiEvents;

    public bool AllowRealClose { get; set; }

    public event Action<string>? KeyboardSelected;
    public event Action? DetectByKeyRequested;
    public event Action? RefreshKeyboardsRequested;
    public event Action<CaptureMode>? ModeSelected;
    public event Action<bool>? CaptureToggled;
    public event Action<bool>? StartWithWindowsToggled;

    public BridgeControlForm()
    {
        Text = "Tecton Kiosk Bridge — Control de Hardware";
        StartPosition = FormStartPosition.CenterScreen;
        FormBorderStyle = FormBorderStyle.FixedDialog;
        MaximizeBox = false;
        ClientSize = new Size(580, 505);
        Font = new Font("Segoe UI", 9f);
        BackColor = Color.FromArgb(248, 250, 252);
        Icon = BridgeIconFactory.CreateTectonTrayIcon(true, false);

        var bannerPanel = new Panel
        {
            Location = new Point(12, 12),
            Size = new Size(556, 74),
            BackColor = Color.FromArgb(30, 59, 47),
            Padding = new Padding(12)
        };

        _bannerTitleLabel = new Label
        {
            Location = new Point(14, 10),
            Size = new Size(370, 22),
            Font = new Font("Segoe UI", 10.5f, FontStyle.Bold),
            ForeColor = Color.FromArgb(255, 248, 234),
            Text = "Tecton Kiosk Bridge instalado y activo"
        };

        _wsStatusLabel = new Label
        {
            Location = new Point(390, 12),
            Size = new Size(154, 20),
            TextAlign = ContentAlignment.MiddleRight,
            Font = new Font("Segoe UI", 8.5f, FontStyle.Bold),
            ForeColor = Color.FromArgb(147, 197, 253),
            Text = "En espera de Kiosco"
        };

        _bannerSubLabel = new Label
        {
            Location = new Point(14, 34),
            Size = new Size(530, 34),
            Font = new Font("Segoe UI", 8.25f),
            ForeColor = Color.FromArgb(234, 224, 202),
            Text = "Escuchando en ws://127.0.0.1:18765/ws. Al cerrar esta ventana el servicio continúa activo en la bandeja (ícono T)."
        };

        bannerPanel.Controls.Add(_bannerTitleLabel);
        bannerPanel.Controls.Add(_wsStatusLabel);
        bannerPanel.Controls.Add(_bannerSubLabel);
        Controls.Add(bannerPanel);

        var hwGroup = new GroupBox
        {
            Text = "Teclado o Lector USB Asignado al Kiosco",
            Location = new Point(12, 96),
            Size = new Size(556, 126)
        };

        var pairedCaption = new Label
        {
            Location = new Point(12, 24),
            Size = new Size(115, 20),
            Font = new Font("Segoe UI", 8.5f, FontStyle.Bold),
            Text = "Hardware actual:"
        };

        _pairedValueLabel = new Label
        {
            Location = new Point(128, 24),
            Size = new Size(416, 20),
            ForeColor = Color.FromArgb(30, 59, 47),
            Font = new Font("Segoe UI", 8.5f, FontStyle.Bold),
            Text = "Ninguno emparejado"
        };

        _keyboardsCombo = new ComboBox
        {
            Location = new Point(12, 50),
            Size = new Size(430, 24),
            DropDownStyle = ComboBoxStyle.DropDownList
        };

        _refreshKeyboardsBtn = new Button
        {
            Location = new Point(450, 49),
            Size = new Size(94, 25),
            Text = "Refrescar"
        };
        _refreshKeyboardsBtn.Click += (_, _) => RefreshKeyboardsRequested?.Invoke();

        _useSelectedBtn = new Button
        {
            Location = new Point(12, 84),
            Size = new Size(210, 28),
            Text = "Usar teclado seleccionado"
        };
        _useSelectedBtn.Click += (_, _) =>
        {
            if (_keyboardsCombo.SelectedIndex >= 0 && _keyboardsCombo.SelectedIndex < _keyboards.Count)
            {
                KeyboardSelected?.Invoke(_keyboards[_keyboardsCombo.SelectedIndex].DeviceId);
            }
        };

        _detectByKeyBtn = new Button
        {
            Location = new Point(232, 84),
            Size = new Size(210, 28),
            Text = "Detectar presionando 1 tecla"
        };
        _detectByKeyBtn.Click += (_, _) => DetectByKeyRequested?.Invoke();

        hwGroup.Controls.AddRange([pairedCaption, _pairedValueLabel, _keyboardsCombo, _refreshKeyboardsBtn, _useSelectedBtn, _detectByKeyBtn]);
        Controls.Add(hwGroup);

        var modeGroup = new GroupBox
        {
            Text = "Modo de Aislamiento y Comportamiento",
            Location = new Point(12, 230),
            Size = new Size(556, 102)
        };

        _mode1Radio = new RadioButton
        {
            Location = new Point(14, 22),
            Size = new Size(255, 22),
            Text = "Modo 1: Sin driver (Raw Input + Hook)"
        };
        _mode1Radio.CheckedChanged += (_, _) =>
        {
            if (!_suppressUiEvents && _mode1Radio.Checked)
            {
                ModeSelected?.Invoke(CaptureMode.RawInputHook);
            }
        };

        _mode2Radio = new RadioButton
        {
            Location = new Point(280, 22),
            Size = new Size(265, 22),
            Text = "Modo 2: Driver Kernel (Interception)"
        };
        _mode2Radio.CheckedChanged += (_, _) =>
        {
            if (!_suppressUiEvents && _mode2Radio.Checked)
            {
                ModeSelected?.Invoke(CaptureMode.Interception);
            }
        };

        _driverStatusLabel = new Label
        {
            Location = new Point(14, 47),
            Size = new Size(528, 18),
            Font = new Font("Segoe UI", 8f),
            ForeColor = Color.FromArgb(71, 85, 105),
            Text = ""
        };

        _captureCheck = new CheckBox
        {
            Location = new Point(14, 70),
            Size = new Size(255, 22),
            Text = "Aislamiento activo (bloquear fuera de Kiosco)"
        };
        _captureCheck.CheckedChanged += (_, _) =>
        {
            if (!_suppressUiEvents)
            {
                CaptureToggled?.Invoke(_captureCheck.Checked);
            }
        };

        _startupCheck = new CheckBox
        {
            Location = new Point(280, 70),
            Size = new Size(240, 22),
            Text = "Iniciar automáticamente con Windows"
        };
        _startupCheck.CheckedChanged += (_, _) =>
        {
            if (!_suppressUiEvents)
            {
                StartWithWindowsToggled?.Invoke(_startupCheck.Checked);
            }
        };

        modeGroup.Controls.AddRange([_mode1Radio, _mode2Radio, _driverStatusLabel, _captureCheck, _startupCheck]);
        Controls.Add(modeGroup);

        var monitorGroup = new GroupBox
        {
            Text = "Monitor de Captura en Vivo (Diagnóstico)",
            Location = new Point(12, 340),
            Size = new Size(556, 120)
        };

        _bufferLabel = new Label
        {
            Location = new Point(12, 20),
            Size = new Size(530, 18),
            Font = new Font("Consolas", 8.5f, FontStyle.Bold),
            ForeColor = Color.FromArgb(30, 41, 59),
            Text = "Buffer actual: (vacío)"
        };

        _liveLogBox = new TextBox
        {
            Location = new Point(12, 42),
            Size = new Size(530, 68),
            Multiline = true,
            ReadOnly = true,
            ScrollBars = ScrollBars.Vertical,
            Font = new Font("Consolas", 8f),
            BackColor = Color.White
        };

        monitorGroup.Controls.AddRange([_bufferLabel, _liveLogBox]);
        Controls.Add(monitorGroup);

        _minimizeBtn = new Button
        {
            Location = new Point(388, 467),
            Size = new Size(180, 28),
            Text = "Minimizar a la bandeja (T)"
        };
        _minimizeBtn.Click += (_, _) => Hide();
        Controls.Add(_minimizeBtn);

        FormClosing += (_, e) =>
        {
            if (!AllowRealClose)
            {
                e.Cancel = true;
                Hide();
            }
        };
    }

    public void UpdateState(
        BridgeConfig config,
        int connectedClients,
        bool interceptionAvailable,
        IReadOnlyList<HidKeyboardInfo> keyboards
    )
    {
        if (InvokeRequired)
        {
            BeginInvoke(() => UpdateState(config, connectedClients, interceptionAvailable, keyboards));
            return;
        }

        _suppressUiEvents = true;
        try
        {
            _wsStatusLabel.Text = connectedClients > 0
                ? $"Kiosco conectado ({connectedClients})"
                : "En espera de Kiosco";
            _wsStatusLabel.ForeColor = connectedClients > 0
                ? Color.FromArgb(134, 239, 172)
                : Color.FromArgb(147, 197, 253);

            var matched = keyboards.FirstOrDefault(k =>
                string.Equals(k.DeviceId, config.PairedDeviceName, StringComparison.OrdinalIgnoreCase));
            _pairedValueLabel.Text = string.IsNullOrWhiteSpace(config.PairedDeviceName)
                ? "Ninguno emparejado — elige uno o usa 'Detectar presionando 1 tecla'"
                : matched != null
                    ? matched.DisplayName
                    : config.PairedDeviceName;

            _keyboards.Clear();
            _keyboards.AddRange(keyboards);
            _keyboardsCombo.Items.Clear();
            var selectedIdx = -1;
            for (var i = 0; i < _keyboards.Count; i++)
            {
                _keyboardsCombo.Items.Add(_keyboards[i].DisplayName);
                if (string.Equals(_keyboards[i].DeviceId, config.PairedDeviceName, StringComparison.OrdinalIgnoreCase))
                {
                    selectedIdx = i;
                }
            }
            if (selectedIdx >= 0)
            {
                _keyboardsCombo.SelectedIndex = selectedIdx;
            }
            else if (_keyboards.Count > 0)
            {
                _keyboardsCombo.SelectedIndex = 0;
            }

            _mode1Radio.Checked = config.CaptureMode == CaptureMode.RawInputHook;
            _mode2Radio.Checked = config.CaptureMode == CaptureMode.Interception;
            _mode2Radio.Enabled = interceptionAvailable;
            _driverStatusLabel.Text = interceptionAvailable
                ? "Driver Interception detectado y listo (aislamiento kernel determinístico disponible)."
                : "Driver Interception no instalado (usando Modo 1). Consulta la Wiki del ERP para instalarlo.";

            _captureCheck.Checked = config.CaptureEnabled;
            _startupCheck.Checked = config.StartWithWindows;
        }
        finally
        {
            _suppressUiEvents = false;
        }
    }

    public void AppendActivity(KeyActivityEventArgs activity, string friendlyDevice)
    {
        if (InvokeRequired)
        {
            BeginInvoke(() => AppendActivity(activity, friendlyDevice));
            return;
        }

        _bufferLabel.Text = string.IsNullOrEmpty(activity.CurrentBuffer)
            ? "Buffer actual: (vacío)"
            : $"Buffer actual: {activity.CurrentBuffer}";

        var isolationTag = activity.IsPairedDevice
            ? (activity.Suppressed ? "AISLADA→Kiosco" : "PAUSADA→Libre")
            : "Otro teclado (Libre)";
        var line = $"[{DateTime.Now:HH:mm:ss}] {friendlyDevice} | {activity.KeyToken} | {isolationTag}";

        var lines = _liveLogBox.Lines.ToList();
        lines.Add(line);
        if (lines.Count > 60)
        {
            lines.RemoveRange(0, lines.Count - 60);
        }
        _liveLogBox.Lines = lines.ToArray();
        _liveLogBox.SelectionStart = _liveLogBox.TextLength;
        _liveLogBox.ScrollToCaret();
    }

    public void AppendSystemMessage(string text)
    {
        if (InvokeRequired)
        {
            BeginInvoke(() => AppendSystemMessage(text));
            return;
        }

        var lines = _liveLogBox.Lines.ToList();
        lines.Add($"[{DateTime.Now:HH:mm:ss}] {text}");
        if (lines.Count > 60)
        {
            lines.RemoveRange(0, lines.Count - 60);
        }
        _liveLogBox.Lines = lines.ToArray();
        _liveLogBox.SelectionStart = _liveLogBox.TextLength;
        _liveLogBox.ScrollToCaret();
    }
}
