import { useEffect } from 'react';
import { Capacitor, type PluginListenerHandle } from '@capacitor/core';
import { App as CapApp } from '@capacitor/app';
import { supabase } from '@shared/lib/supabase';
import { devLog, devError } from '@shared/lib/devtools';

type Navigate = (to: string, opts?: { replace?: boolean }) => void;

/**
 * Deep links de la app (shortcuts propios y callback de OAuth).
 *
 * El cleanup retira **solo** el listener que registró este efecto, guardando
 * el `PluginListenerHandle` que devuelve `addListener` (es una promesa). Antes
 * se llamaba a `CapApp.removeAllListeners()`, que además de este listener se
 * llevaba por delante los de otros módulos -el flush de la caché al pasar a
 * segundo plano o el re-bloqueo biométrico-, y esos quedaban muertos en
 * silencio.
 *
 * La carrera de desmontar antes de que resuelva `addListener` se resuelve con
 * la bandera `disposed`: si al resolver ya no estamos montados, se retira en
 * el acto.
 */
export function useDeepLinkListener(navigate: Navigate): void {
  useEffect(() => {
    if (!Capacitor.isNativePlatform()) return;

    let disposed = false;
    let handle: PluginListenerHandle | undefined;

    const onUrl = (data: { url: string }) => {
      if (import.meta.env.DEV) devLog('[DeepLink] Received:', data.url);

      let url: URL;
      try {
        url = new URL(data.url);
      } catch {
        devError('[DeepLink] URL inválida:', data.url);
        return;
      }

      if (import.meta.env.DEV) {
        devLog(
          '[DeepLink] protocol:',
          url.protocol,
          'host:',
          url.hostname,
          'path:',
          url.pathname,
          'hash:',
          url.hash.substring(0, 50),
        );
      }

      // 1. Shortcuts propios (com.franvi.gymlog://...)
      if (url.protocol === 'com.franvi.gymlog:') {
        if (import.meta.env.DEV) devLog('[DeepLink] Custom protocol, host:', url.hostname);
        if (url.hostname === 'workout' && url.pathname === '/new') {
          navigate('/', { replace: true });
          return;
        }
        if (url.hostname === 'history') {
          navigate('/history', { replace: true });
          return;
        }
      }

      // 2. Auth callback: hostname 'auth' o path '/auth/callback'
      const isAuthCallback = url.hostname === 'auth' || url.pathname.includes('/auth/callback');
      if (isAuthCallback && url.hash) {
        if (import.meta.env.DEV) devLog('[DeepLink] Auth callback detected, processing hash...');
        const params = url.hash.replace('#', '?');
        const urlParams = new URLSearchParams(params);
        const accessToken = urlParams.get('access_token');
        const refreshToken = urlParams.get('refresh_token');
        if (import.meta.env.DEV)
          devLog('[DeepLink] accessToken:', accessToken ? 'present' : 'MISSING');

        if (accessToken && refreshToken) {
          supabase.auth
            .setSession({
              access_token: accessToken,
              refresh_token: refreshToken,
            })
            .then(({ error }) => {
              if (!error && import.meta.env.DEV) devLog('[Auth] Sesión establecida vía Deep Link');
              else if (error && import.meta.env.DEV) devError('[Auth] Error setSession:', error);
            });
        }
      }
    };

    void CapApp.addListener('appUrlOpen', onUrl).then((h) => {
      if (disposed) h.remove();
      else handle = h;
    });

    return () => {
      disposed = true;
      handle?.remove();
    };
  }, [navigate]);
}
