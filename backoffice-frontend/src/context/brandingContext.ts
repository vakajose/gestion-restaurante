import { createContext, useContext } from 'react';

export const DEFAULT_BRAND_NAME = 'Tecton';

export interface BrandingContextValue {
  brandName: string;
  setBrandName: (name: string) => void;
  refreshBranding: () => Promise<void>;
}

export const BrandingContext = createContext<BrandingContextValue>({
  brandName: DEFAULT_BRAND_NAME,
  setBrandName: () => {},
  refreshBranding: async () => {},
});

export function useBranding(): BrandingContextValue {
  return useContext(BrandingContext);
}
