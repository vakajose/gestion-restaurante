import { TestBed } from '@angular/core/testing';
import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest';
import { CameraCaptureModalComponent } from './camera-capture-modal.component';

describe('CameraCaptureModalComponent (TASK-1068)', () => {
  const originalMediaDevices = Object.getOwnPropertyDescriptor(navigator, 'mediaDevices');

  const setMockMediaDevices = (getUserMedia: unknown) => {
    Object.defineProperty(navigator, 'mediaDevices', {
      configurable: true,
      value: getUserMedia ? { getUserMedia } : undefined,
    });
  };

  afterEach(() => {
    if (originalMediaDevices) {
      Object.defineProperty(navigator, 'mediaDevices', originalMediaDevices);
    } else {
      Object.defineProperty(navigator, 'mediaDevices', { configurable: true, value: undefined });
    }
    vi.restoreAllMocks();
  });

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CameraCaptureModalComponent],
    }).compileComponents();
  });

  it('muestra mensaje de error claro cuando no hay cámara o se deniega el permiso', async () => {
    setMockMediaDevices(vi.fn().mockRejectedValue(new Error('Permission denied')));

    const fixture = TestBed.createComponent(CameraCaptureModalComponent);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const errorEl = fixture.nativeElement.querySelector('[data-testid="camera-error"]');
    expect(errorEl).toBeTruthy();
    expect(errorEl.textContent).toContain('No se pudo acceder a la cámara');
  });

  it('detiene los tracks del stream y emite cancelled al cerrar el modal', async () => {
    const stopSpy = vi.fn();
    const fakeStream = { getTracks: () => [{ stop: stopSpy }] } as unknown as MediaStream;
    setMockMediaDevices(vi.fn().mockResolvedValue(fakeStream));

    const fixture = TestBed.createComponent(CameraCaptureModalComponent);
    const component = fixture.componentInstance;
    const cancelSpy = vi.fn();
    component.cancelled.subscribe(cancelSpy);

    fixture.detectChanges();
    await fixture.whenStable();

    component.onCancel();
    expect(stopSpy).toHaveBeenCalledTimes(1);
    expect(cancelSpy).toHaveBeenCalledTimes(1);
  });

  it('captura un fotograma y emite un File de imagen al pulsar capturar', async () => {
    const stopSpy = vi.fn();
    const fakeStream = { getTracks: () => [{ stop: stopSpy }] } as unknown as MediaStream;
    setMockMediaDevices(vi.fn().mockResolvedValue(fakeStream));

    const fixture = TestBed.createComponent(CameraCaptureModalComponent);
    const component = fixture.componentInstance;
    const capturedSpy = vi.fn();
    component.captured.subscribe(capturedSpy);

    fixture.detectChanges();
    await fixture.whenStable();

    component.capturePhoto();
    expect(capturedSpy).toHaveBeenCalledTimes(1);
    const emitted = capturedSpy.mock.calls[0][0] as File;
    expect(emitted).toBeInstanceOf(File);
    expect(emitted.type).toMatch(/^image\//);
    expect(stopSpy).toHaveBeenCalled();
  });
});
