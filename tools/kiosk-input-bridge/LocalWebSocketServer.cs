using System.Collections.Concurrent;
using System.Net;
using System.Net.WebSockets;
using System.Text;
using System.Text.Json;

namespace TectonKioskBridge;

/// <summary>
/// Servidor WebSocket exclusivamente loopback (http://127.0.0.1:&lt;port&gt;/) para entregar lecturas
/// y teclas en vivo del hardware emparejado al Kiosco sin exponer puertos a la red local.
/// </summary>
public sealed class LocalWebSocketServer : IDisposable
{
    private readonly int _port;
    private readonly HttpListener _listener = new();
    private readonly ConcurrentDictionary<Guid, WebSocket> _clients = new();
    private readonly CancellationTokenSource _cts = new();
    private Task? _acceptTask;

    public int ConnectedClientsCount => _clients.Count;

    public event Action<int>? ClientCountChanged;

    public LocalWebSocketServer(int port = 18765)
    {
        _port = port > 0 ? port : 18765;
        _listener.Prefixes.Add($"http://127.0.0.1:{_port}/");
    }

    public void Start()
    {
        _listener.Start();
        _acceptTask = Task.Run(() => AcceptLoop(_cts.Token), _cts.Token);
    }

    public async Task BroadcastKeyAsync(string key, string deviceId)
    {
        var payload = JsonSerializer.Serialize(new
        {
            type = "key",
            key,
            deviceId
        });
        await BroadcastRawAsync(payload);
    }

    public async Task BroadcastScanAsync(string value, string deviceId)
    {
        var payload = JsonSerializer.Serialize(new
        {
            type = "scan",
            value,
            deviceId
        });
        await BroadcastRawAsync(payload);
    }

    public async Task BroadcastStatusAsync(bool captureEnabled, CaptureMode mode, string? pairedDevice)
    {
        var payload = JsonSerializer.Serialize(new
        {
            type = "status",
            captureEnabled,
            mode = mode.ToString(),
            pairedDevice
        });
        await BroadcastRawAsync(payload);
    }

    private async Task BroadcastRawAsync(string json)
    {
        var bytes = Encoding.UTF8.GetBytes(json);
        var segment = new ArraySegment<byte>(bytes);

        foreach (var kvp in _clients)
        {
            if (kvp.Value.State != WebSocketState.Open)
            {
                continue;
            }
            try
            {
                await kvp.Value.SendAsync(segment, WebSocketMessageType.Text, true, _cts.Token);
            }
            catch
            {
                _clients.TryRemove(kvp.Key, out _);
                ClientCountChanged?.Invoke(_clients.Count);
            }
        }
    }

    private async Task AcceptLoop(CancellationToken token)
    {
        while (!token.IsCancellationRequested && _listener.IsListening)
        {
            HttpListenerContext? context = null;
            try
            {
                context = await _listener.GetContextAsync();
            }
            catch
            {
                break;
            }

            if (!context.Request.IsWebSocketRequest)
            {
                context.Response.StatusCode = 400;
                context.Response.Close();
                continue;
            }

            var path = context.Request.Url?.AbsolutePath ?? "/";
            if (!string.Equals(path, "/ws", StringComparison.OrdinalIgnoreCase) &&
                !string.Equals(path, "/ws/", StringComparison.OrdinalIgnoreCase) &&
                !string.Equals(path, "/", StringComparison.OrdinalIgnoreCase))
            {
                context.Response.StatusCode = 404;
                context.Response.Close();
                continue;
            }

            _ = Task.Run(() => HandleClientAsync(context, token), token);
        }
    }

    private async Task HandleClientAsync(HttpListenerContext context, CancellationToken token)
    {
        WebSocketContext wsContext;
        try
        {
            wsContext = await context.AcceptWebSocketAsync(null);
        }
        catch
        {
            context.Response.StatusCode = 500;
            context.Response.Close();
            return;
        }

        var id = Guid.NewGuid();
        var socket = wsContext.WebSocket;
        _clients[id] = socket;
        ClientCountChanged?.Invoke(_clients.Count);

        var recvBuffer = new byte[1024];
        try
        {
            while (!token.IsCancellationRequested && socket.State == WebSocketState.Open)
            {
                var result = await socket.ReceiveAsync(new ArraySegment<byte>(recvBuffer), token);
                if (result.MessageType == WebSocketMessageType.Close)
                {
                    await socket.CloseAsync(WebSocketCloseStatus.NormalClosure, "Cerrado", CancellationToken.None);
                    break;
                }
            }
        }
        catch
        {
            // Cliente desconectado
        }
        finally
        {
            _clients.TryRemove(id, out _);
            ClientCountChanged?.Invoke(_clients.Count);
            socket.Dispose();
        }
    }

    public void Dispose()
    {
        _cts.Cancel();
        try
        {
            _listener.Stop();
            _listener.Close();
        }
        catch
        {
            // Ignorar cierre
        }
        foreach (var client in _clients.Values)
        {
            client.Dispose();
        }
        _clients.Clear();
        _cts.Dispose();
    }
}
