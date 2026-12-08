import { KioskInputConfig, KioskInputStrategy } from './kiosk-input-strategy';
import { StandardFocusStrategy } from './standard-focus.strategy';
import { WebSerialStrategy } from './web-serial.strategy';
import { LocalBridgeWsStrategy } from './local-bridge-ws.strategy';

export function createKioskInputStrategy(config: KioskInputConfig): KioskInputStrategy {
  switch (config.strategy) {
    case 'WEB_SERIAL':
      return new WebSerialStrategy();
    case 'LOCAL_BRIDGE_WS':
      return new LocalBridgeWsStrategy(config.bridgeWsUrl);
    case 'STANDARD_FOCUS':
    default:
      return new StandardFocusStrategy();
  }
}
