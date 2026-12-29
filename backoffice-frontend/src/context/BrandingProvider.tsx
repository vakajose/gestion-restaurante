import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { brandingApi } from '../services/backofficeApi';
import { BrandingContext, DEFAULT_BRAND_NAME, type BrandingContextValue } from './brandingContext';

function normalizeBrandName(raw?: string | null): string {
  const trimmed = raw?.trim();
  return trimmed && trimmed.length > 0 ? trimmed : DEFAULT_BRAND_NAME;
}

export function BrandingProvider({ children }: { children: ReactNode }) {
  const [brandName, setBrandNameState] = useState<string>(DEFAULT_BRAND_NAME);

  const setBrandName = useCallback((name: string) => {
    setBrandNameState(normalizeBrandName(name));
  }, []);

  const refreshBranding = useCallback(async () => {
    try {
      const data = await brandingApi.getBranding();
      setBrandNameState(normalizeBrandName(data?.brandName));
    } catch {
      // Silencioso: conserva el branding actual o fallback 'Tecton'
    }
  }, []);

  useEffect(() => {
    void refreshBranding();
  }, [refreshBranding]);

  useEffect(() => {
    document.title = `${brandName} — Control Plane Backoffice`;
  }, [brandName]);

  const value = useMemo<BrandingContextValue>(
    () => ({
      brandName,
      setBrandName,
      refreshBranding,
    }),
    [brandName, setBrandName, refreshBranding],
  );

  return <BrandingContext.Provider value={value}>{children}</BrandingContext.Provider>;
}
