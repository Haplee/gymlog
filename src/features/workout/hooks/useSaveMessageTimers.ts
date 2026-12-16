import { useCallback, useEffect, useRef } from 'react';

interface SaveMessageTimers {
  /** Limpia el mensaje y el estado de éxito tras el guardado. */
  schedule: () => void;
  /** Cancela los temporizadores pendientes (también corre al desmontar). */
  clear: () => void;
}

/**
 * Temporizadores de los mensajes de guardado de la sesión.
 *
 * Antes cada `handleSave` programaba `setTimeout` sueltos: un guardado
 * posterior no cancelaba los del anterior, así que el segundo mensaje podía
 * desaparecer a los pocos milisegundos, y si la pantalla se desmontaba los
 * callbacks seguían corriendo y hacían `setState` sobre un componente muerto.
 *
 * Aquí los handles viven en refs y `schedule` cancela la tanda anterior antes
 * de programar la nueva. El cleanup del efecto cancela todo al desmontar.
 */
export function useSaveMessageTimers(
  clearMessage: () => void,
  clearSuccess: () => void,
  messageMs = 2500,
  successMs = 300,
): SaveMessageTimers {
  const messageTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const successTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const clear = useCallback(() => {
    if (messageTimer.current !== null) {
      clearTimeout(messageTimer.current);
      messageTimer.current = null;
    }
    if (successTimer.current !== null) {
      clearTimeout(successTimer.current);
      successTimer.current = null;
    }
  }, []);

  useEffect(() => clear, [clear]);

  const schedule = useCallback(() => {
    clear();
    messageTimer.current = setTimeout(() => {
      messageTimer.current = null;
      clearMessage();
    }, messageMs);
    successTimer.current = setTimeout(() => {
      successTimer.current = null;
      clearSuccess();
    }, successMs);
  }, [clear, clearMessage, clearSuccess, messageMs, successMs]);

  return { schedule, clear };
}
