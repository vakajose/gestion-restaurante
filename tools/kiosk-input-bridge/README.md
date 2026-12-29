# Tecton Kiosk Bridge (`tecton-kiosk-bridge.exe`)

Agente liviano de bandeja del sistema (`NotifyIcon`) para Windows 10/11 que permite usar un **segundo lector/teclado USB dedicado exclusivamente a `/gym/kiosk`** sin robar el foco al cajero que opera el POS en otra ventana o pantalla.

## Características y Menú `NotifyIcon`

- **Estado de conexión:** `Conectado a Kiosco` cuando `/gym/kiosk` mantiene la sesión WebSocket activa en `ws://127.0.0.1:18765/ws`, o `En espera` cuando no hay cliente conectado.
- **Toggle rápido (`Habilitar / Deshabilitar captura`):** pausa o reanuda el aislamiento del dispositivo USB al vuelo sin cerrar la aplicación.
- **Selector de Modo:**
  - `Modo 1: Sin driver (Raw Input + Hook)` *(seleccionado por defecto)*: usa `RegisterRawInputDevices` (`RIDEV_INPUTSINK`) + hook `WH_KEYBOARD_LL` para identificar el HID emparejado y suprimir sus pulsaciones fuera del puente.
  - `Modo 2: Driver Kernel (Interception)`: aislamiento a nivel de kernel (útil cuando el navegador corre elevado o con aplicaciones protegidas). Se deshabilita automáticamente con aviso si `interception.dll` / driver no está instalado en el equipo.
- **Re-emparejar teclado USB:** entra en modo aprendizaje; basta con presionar una tecla o escanear con el dispositivo del Kiosco para fijar su identificador HID.
- **Iniciar con Windows:** registra/elimina el arranque automático del usuario actual (`HKCU\Software\Microsoft\Windows\CurrentVersion\Run`).
- **Persistencia local:** guarda configuración y dispositivo emparejado en `%APPDATA%\TectonKioskBridge\config.json`.

## Compilar ejecutable Windows autocontenido

En Windows (o entorno con .NET 8 SDK instalado):

```bash
dotnet publish tools/kiosk-input-bridge/TectonKioskBridge.csproj -c Release -r win-x64 --self-contained true -p:PublishSingleFile=true
```

El binario generado queda listo en `bin/Release/net8.0-windows/win-x64/publish/tecton-kiosk-bridge.exe`.

## Compilación automática en GitHub Actions (solo cuando cambia este módulo)

El workflow [`.github/workflows/build-kiosk-bridge.yml`](../../.github/workflows/build-kiosk-bridge.yml) utiliza filtro `paths` (`tools/kiosk-input-bridge/**` y el propio workflow) para ejecutarse en `windows-latest` **únicamente cuando se modifica este agente** (o manualmente vía `workflow_dispatch` / tags `kiosk-bridge-v*`), generando:
- Artifact descargable `tecton-kiosk-bridge-win-x64` (`tecton-kiosk-bridge.exe` + `SHA256SUMS.txt`).
- Publicación opcional a un bucket OCI Object Storage si defines la variable de repositorio `KIOSK_BRIDGE_PAR_URL` (Pre-Authenticated Request URL con permiso de escritura de objetos).

## Configuración en Tecton ERP

1. Ir a **Configuración → Parámetros del Sistema → Gimnasio** en la sucursal correspondiente.
2. Ajustar `gym.kiosk_input_strategy` a **`LOCAL_BRIDGE_WS`** (`Agente Local Windows`).
3. Confirmar `gym.kiosk_bridge_ws_url` = `ws://127.0.0.1:18765/ws` (únicamente se permiten direcciones loopback por seguridad).

## Simulador rápido en Linux/WSL para desarrollo

Si deseas probar `/gym/kiosk` desde navegador en WSL/Linux sin Windows hardware físico:

```bash
node -e '
const http = require("http");
const crypto = require("crypto");
const srv = http.createServer((req, res) => res.end("ok"));
srv.on("upgrade", (req, socket) => {
  const key = req.headers["sec-websocket-key"];
  const accept = crypto.createHash("sha1").update(key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest("base64");
  socket.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n");
  const send = (obj) => {
    const data = Buffer.from(JSON.stringify(obj));
    const frame = Buffer.concat([Buffer.from([0x81, data.length]), data]);
    socket.write(frame);
  };
  send({ type: "status", captureEnabled: true, mode: "RawInputHook" });
  setTimeout(() => send({ type: "scan", value: "GYM-QR-TEST-001", deviceId: "SIM-USB" }), 2000);
});
srv.listen(18765, "127.0.0.1", () => console.log("Simulador WS en ws://127.0.0.1:18765/ws"));
'
```
