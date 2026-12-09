import { useTranslation } from 'react-i18next';
import { Button, Modal } from '@shared/components/ui';
import { Trash2 } from '@shared/components/icons';

/**
 * Confirmación de borrado de una serie.
 *
 * Se reproduce el `Modal` + `Button` que tenía la página (no `ConfirmDialog`):
 * el DOM y el estilo del botón rojo forman parte del comportamiento actual.
 */
export function DeleteConfirmModal({
  open,
  onClose,
  onConfirm,
}: {
  open: boolean;
  onClose: () => void;
  onConfirm: () => void;
}) {
  const { t } = useTranslation();

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={t('history.delete_confirm')}
      icon={<Trash2 className="w-5 h-5 text-error" />}
      variant="danger"
    >
      <p className="text-fg-muted mb-6">{t('history.delete_irreversible')}</p>
      <div className="flex gap-3">
        <Button variant="secondary" onClick={onClose} className="flex-1">
          {t('common.cancel')}
        </Button>
        <Button
          variant="primary"
          onClick={onConfirm}
          className="flex-1"
          style={{ backgroundColor: 'var(--error)' }}
        >
          {t('common.delete')}
        </Button>
      </div>
    </Modal>
  );
}
