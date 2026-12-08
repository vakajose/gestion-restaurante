using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Text;
using System.Runtime.InteropServices;

namespace TectonKioskBridge;

/// <summary>
/// Genera el ícono propio de Tecton ("T") para la bandeja del sistema y la ventana de control.
/// </summary>
public static class BridgeIconFactory
{
    [DllImport("user32.dll", SetLastError = true)]
    private static extern bool DestroyIcon(IntPtr hIcon);

    public static Icon CreateTectonTrayIcon(bool captureEnabled, bool clientConnected)
    {
        using var bmp = new Bitmap(32, 32);
        using (var g = Graphics.FromImage(bmp))
        {
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;
            g.Clear(Color.Transparent);

            var bgColor = captureEnabled
                ? Color.FromArgb(30, 59, 47)   // Verde Bosque Tecton
                : Color.FromArgb(100, 116, 139); // Gris Pausa
            using (var bgBrush = new SolidBrush(bgColor))
            using (var borderPen = new Pen(Color.FromArgb(244, 234, 213), 1.5f))
            {
                g.FillRoundedRectangleCompat(bgBrush, 1, 1, 29, 29, 7);
                g.DrawRoundedRectangleCompat(borderPen, 1, 1, 29, 29, 7);
            }

            using var font = new Font("Segoe UI", 17f, FontStyle.Bold, GraphicsUnit.Pixel);
            using var textBrush = new SolidBrush(Color.FromArgb(255, 248, 234));
            var sf = new StringFormat
            {
                Alignment = StringAlignment.Center,
                LineAlignment = StringAlignment.Center
            };
            g.DrawString("T", font, textBrush, new RectangleF(0, 1, 31, 30), sf);

            var dotColor = !captureEnabled
                ? Color.FromArgb(245, 158, 11)   // Ámbar pausado
                : clientConnected
                    ? Color.FromArgb(34, 197, 94) // Verde conectado a Kiosco
                    : Color.FromArgb(93, 135, 255); // Azul en espera
            using var dotBrush = new SolidBrush(dotColor);
            using var dotPen = new Pen(bgColor, 1.5f);
            g.FillEllipse(dotBrush, 21, 21, 9, 9);
            g.DrawEllipse(dotPen, 21, 21, 9, 9);
        }

        var hIcon = bmp.GetHicon();
        try
        {
            using var temp = Icon.FromHandle(hIcon);
            return (Icon)temp.Clone();
        }
        finally
        {
            DestroyIcon(hIcon);
        }
    }

    private static GraphicsPath BuildRoundedRect(float x, float y, float width, float height, float radius)
    {
        var path = new GraphicsPath();
        var d = radius * 2;
        path.AddArc(x, y, d, d, 180, 90);
        path.AddArc(x + width - d, y, d, d, 270, 90);
        path.AddArc(x + width - d, y + height - d, d, d, 0, 90);
        path.AddArc(x, y + height - d, d, d, 90, 90);
        path.CloseFigure();
        return path;
    }

    private static void FillRoundedRectangleCompat(this Graphics g, Brush brush, float x, float y, float w, float h, float r)
    {
        using var path = BuildRoundedRect(x, y, w, h, r);
        g.FillPath(brush, path);
    }

    private static void DrawRoundedRectangleCompat(this Graphics g, Pen pen, float x, float y, float w, float h, float r)
    {
        using var path = BuildRoundedRect(x, y, w, h, r);
        g.DrawPath(pen, path);
    }
}
