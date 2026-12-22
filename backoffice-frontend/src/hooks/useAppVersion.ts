import { useEffect, useState } from 'react';

interface VersionPayload {
  version?: string;
  commit?: string;
}

export function useAppVersion(): string {
  const [label, setLabel] = useState('');

  useEffect(() => {
    let active = true;
    fetch('/api/v1/public/version', { credentials: 'same-origin' })
      .then((res) => (res.ok ? (res.json() as Promise<VersionPayload>) : null))
      .then((data) => {
        if (!active || !data?.version) {
          return;
        }
        const commitSuffix = data.commit && data.commit !== 'local' ? ` · ${data.commit}` : '';
        setLabel(`${data.version}${commitSuffix}`);
      })
      .catch(() => {
        // Silencioso si el endpoint no responde
      });

    return () => {
      active = false;
    };
  }, []);

  return label;
}
