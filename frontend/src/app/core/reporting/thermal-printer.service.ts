import { Injectable, PLATFORM_ID, inject, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { EscPosEncoderService } from './esc-pos-encoder.service';
import { ReportTemplate, SalesReceiptPrintData } from './reporting.models';
import { renderSalesReceiptHtml } from './receipt-renderer';

export type PrinterTransportMode =
  | 'BROWSER_IFRAME'
  | 'WEB_BLUETOOTH'
  | 'WEB_USB_SERIAL'
  | 'NETWORK_TCP';

export interface PrinterStationConfig {
  mode: PrinterTransportMode;
  tcpHost: string;
  tcpPort: number;
  openCashDrawer: boolean;
  fallbackToBrowser: boolean;
  bluetoothDeviceName?: string | null;
  serialBaudRate: number;
}

export interface TcpPrintResponse {
  dispatched: boolean;
  host: string;
  port: number;
  bytesSent: number;
  message: string;
}

export const PRINTER_STATION_STORAGE_KEY = 'tecton_printer_station_config';

const DEFAULT_PRINTER_CONFIG: PrinterStationConfig = {
  mode: 'BROWSER_IFRAME',
  tcpHost: '192.168.1.100',
  tcpPort: 9100,
  openCashDrawer: false,
  fallbackToBrowser: true,
  bluetoothDeviceName: null,
  serialBaudRate: 9600,
};

interface BluetoothCharacteristicLike {
  properties?: { write?: boolean; writeWithoutResponse?: boolean };
  writeValue?(value: BufferSource): Promise<void>;
  writeValueWithoutResponse?(value: BufferSource): Promise<void>;
}

interface BluetoothDeviceLike {
  name?: string;
  gatt?: {
    connected?: boolean;
    connect(): Promise<{
      getPrimaryServices(): Promise<
        {
          getCharacteristics(): Promise<BluetoothCharacteristicLike[]>;
        }[]
      >;
    }>;
  };
  addEventListener?(type: string, listener: () => void): void;
}

interface SerialPortLike {
  open(options: { baudRate: number }): Promise<void>;
  writable?: WritableStream<Uint8Array>;
  close(): Promise<void>;
}

@Injectable({
  providedIn: 'root',
})
export class ThermalPrinterService {
  private readonly http = inject(HttpClient, { optional: true });
  private readonly platformId = inject(PLATFORM_ID);
  private readonly escPosEncoder = inject(EscPosEncoderService);

  readonly config = signal<PrinterStationConfig>(this.restoreConfig());
  readonly lastDispatchStatus = signal<string | null>(null);

  private bluetoothDevice: BluetoothDeviceLike | null = null;
  private bluetoothCharacteristic: BluetoothCharacteristicLike | null = null;
  private serialPort: SerialPortLike | null = null;

  supportsWebBluetooth(): boolean {
    if (!this.isBrowser()) {
      return false;
    }
    const nav = navigator as Navigator & { bluetooth?: unknown };
    return !!nav.bluetooth;
  }

  supportsWebSerial(): boolean {
    if (!this.isBrowser()) {
      return false;
    }
    const nav = navigator as Navigator & { serial?: unknown };
    return !!nav.serial;
  }

  updateConfig(patch: Partial<PrinterStationConfig>): void {
    this.config.update((prev) => {
      const next: PrinterStationConfig = {
        ...prev,
        ...patch,
        tcpPort: Number(patch.tcpPort ?? prev.tcpPort) || 9100,
        serialBaudRate: Number(patch.serialBaudRate ?? prev.serialBaudRate) || 9600,
      };
      this.persistConfig(next);
      return next;
    });
  }

  async pairBluetoothPrinter(): Promise<string> {
    if (!this.supportsWebBluetooth()) {
      throw new Error('Tu navegador no soporta Web Bluetooth API.');
    }
    const nav = navigator as Navigator & {
      bluetooth: {
        requestDevice(options: {
          acceptAllDevices?: boolean;
          optionalServices?: string[];
        }): Promise<BluetoothDeviceLike>;
      };
    };

    const device = await nav.bluetooth.requestDevice({
      acceptAllDevices: true,
      optionalServices: [
        '000018f0-0000-1000-8000-00805f9b34fb',
        '49535343-fe7d-4ae5-8fa9-9fafd205e455',
        'e7810a71-73ae-499d-8c15-faa9aef0c3f2',
        '0000ff00-0000-1000-8000-00805f9b34fb',
        '0000fee7-0000-1000-8000-00805f9b34fb',
        '0000af30-0000-1000-8000-00805f9b34fb',
      ],
    });
    this.bluetoothDevice = device;
    device.addEventListener?.('gattserverdisconnected', () => {
      this.bluetoothCharacteristic = null;
    });

    await this.connectDeviceGatt(device);
    const devName = device.name || 'Impresora Bluetooth ESC/POS';
    this.updateConfig({ bluetoothDeviceName: devName, mode: 'WEB_BLUETOOTH' });
    return devName;
  }

  private async connectDeviceGatt(device: BluetoothDeviceLike): Promise<BluetoothCharacteristicLike> {
    const server = await device.gatt?.connect();
    if (!server) {
      throw new Error('No se pudo conectar al servidor GATT de la impresora.');
    }
    const services = await server.getPrimaryServices();
    for (const svc of services) {
      const chars = await svc.getCharacteristics();
      const writable = chars.find((c) => c.properties?.write || c.properties?.writeWithoutResponse);
      if (writable) {
        this.bluetoothCharacteristic = writable;
        return writable;
      }
    }
    throw new Error('La impresora Bluetooth no expone una característica GATT de escritura.');
  }

  async pairSerialPrinter(): Promise<void> {
    if (!this.supportsWebSerial()) {
      throw new Error('Tu navegador no soporta Web Serial / USB directo.');
    }
    const nav = navigator as Navigator & {
      serial: { requestPort(): Promise<SerialPortLike> };
    };
    const port = await nav.serial.requestPort();
    await port.open({ baudRate: this.config().serialBaudRate || 9600 });
    this.serialPort = port;
    this.updateConfig({ mode: 'WEB_USB_SERIAL' });
  }

  /**
   * Despacha impresion ESC/POS directa cuando esta configurado un canal hardware y formato termico.
   * Retorna true si se despacho por hardware, false si corresponde usar el fallback iframe del navegador.
   */
  async tryPrintHardware(
    template: ReportTemplate,
    data: SalesReceiptPrintData,
    branchId?: string
  ): Promise<boolean> {
    const cfg = this.config();
    if (cfg.mode === 'BROWSER_IFRAME' || template.paperFormat === 'LETTER') {
      return false;
    }

    const renderedHtml = template.htmlTemplate?.trim()
      ? renderSalesReceiptHtml(template, data)
      : undefined;

    const escPosBytes = renderedHtml
      ? this.escPosEncoder.encodeHtmlReceipt(renderedHtml, {
          paperFormat: template.paperFormat,
          stylePreset: template.stylePreset,
          openCashDrawer: cfg.openCashDrawer,
        })
      : this.escPosEncoder.encodeSalesReceipt(data, {
          paperFormat: template.paperFormat,
          stylePreset: template.stylePreset,
          openCashDrawer: cfg.openCashDrawer,
        });

    try {
      if (cfg.mode === 'NETWORK_TCP') {
        await this.dispatchNetworkTcp(cfg.tcpHost, cfg.tcpPort, escPosBytes, branchId);
        this.lastDispatchStatus.set(`Enviado por TCP a ${cfg.tcpHost}:${cfg.tcpPort}`);
        return true;
      }

      if (cfg.mode === 'WEB_BLUETOOTH') {
        await this.dispatchBluetooth(escPosBytes);
        this.lastDispatchStatus.set('Enviado vía Bluetooth ESC/POS');
        return true;
      }

      if (cfg.mode === 'WEB_USB_SERIAL') {
        await this.dispatchSerial(escPosBytes);
        this.lastDispatchStatus.set('Enviado vía USB/Serial ESC/POS');
        return true;
      }
      return false;
    } catch (err) {
      if (cfg.fallbackToBrowser) {
        this.lastDispatchStatus.set('Fallback automático a impresión de navegador.');
        return false;
      }
      throw err;
    }
  }

  private async dispatchNetworkTcp(
    host: string,
    port: number,
    bytes: Uint8Array,
    branchId?: string
  ): Promise<TcpPrintResponse> {
    if (!this.http) {
      throw new Error('HttpClient no disponible para impresión TCP.');
    }
    const payloadBase64 = this.escPosEncoder.toBase64(bytes);
    return firstValueFrom(
      this.http.post<TcpPrintResponse>('/api/v1/reporting/print/tcp', {
        host: host.trim(),
        port,
        payloadBase64,
        branchId: branchId || null,
      })
    );
  }

  private async dispatchBluetooth(bytes: Uint8Array): Promise<void> {
    if (!this.bluetoothCharacteristic || (this.bluetoothDevice?.gatt && this.bluetoothDevice.gatt.connected === false)) {
      if (this.bluetoothDevice?.gatt) {
        await this.connectDeviceGatt(this.bluetoothDevice);
      } else {
        await this.pairBluetoothPrinter();
      }
    }
    let char = this.bluetoothCharacteristic;
    if (!char) {
      throw new Error('No hay característica Bluetooth ESC/POS emparejada.');
    }

    try {
      await this.writeBluetoothChunks(char, bytes);
    } catch (err) {
      // Si la conexión GATT expiró entre ventas en Android, reconectar y reintentar una vez
      if (this.bluetoothDevice?.gatt) {
        this.bluetoothCharacteristic = null;
        char = await this.connectDeviceGatt(this.bluetoothDevice);
        await this.writeBluetoothChunks(char, bytes);
        return;
      }
      throw err;
    }
  }

  private async writeBluetoothChunks(char: BluetoothCharacteristicLike, bytes: Uint8Array): Promise<void> {
    const chunkSize = 20;
    for (let offset = 0; offset < bytes.length; offset += chunkSize) {
      const slice = bytes.slice(offset, offset + chunkSize);
      if (char.writeValueWithoutResponse) {
        await char.writeValueWithoutResponse(slice);
      } else if (char.writeValue) {
        await char.writeValue(slice);
      } else {
        throw new Error('La característica Bluetooth no permite escritura.');
      }
    }
  }

  private async dispatchSerial(bytes: Uint8Array): Promise<void> {
    if (!this.serialPort) {
      await this.pairSerialPrinter();
    }
    const writable = this.serialPort?.writable;
    if (!writable) {
      throw new Error('El puerto Serial/USB no está abierto para escritura.');
    }
    const writer = writable.getWriter();
    try {
      await writer.write(bytes);
    } finally {
      writer.releaseLock();
    }
  }

  private restoreConfig(): PrinterStationConfig {
    if (!this.isBrowser()) {
      return DEFAULT_PRINTER_CONFIG;
    }
    const raw = localStorage.getItem(PRINTER_STATION_STORAGE_KEY);
    if (!raw) {
      return DEFAULT_PRINTER_CONFIG;
    }
    try {
      const parsed = JSON.parse(raw) as Partial<PrinterStationConfig>;
      return {
        ...DEFAULT_PRINTER_CONFIG,
        ...parsed,
      };
    } catch {
      return DEFAULT_PRINTER_CONFIG;
    }
  }

  private persistConfig(cfg: PrinterStationConfig): void {
    if (this.isBrowser()) {
      localStorage.setItem(PRINTER_STATION_STORAGE_KEY, JSON.stringify(cfg));
    }
  }

  private isBrowser(): boolean {
    return isPlatformBrowser(this.platformId);
  }
}
