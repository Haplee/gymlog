import { useTranslation } from 'react-i18next';
import { BookmarkAdd } from '@shared/components/icons';

/** Cabecera de un día del timeline: fecha y, si hay entrenos, guardar plantilla. */
export function HistoryHeader({
  date,
  onSaveTemplate,
}: {
  date: string;
  onSaveTemplate?: () => void;
}) {
  const { t } = useTranslation();

  return (
    <div className="px-1 mb-2 flex items-center justify-between">
      <span className="text-xs font-bold uppercase tracking-[0.1em] text-fg-subtle">{date}</span>
      {onSaveTemplate && (
        <button
          type="button"
          onClick={onSaveTemplate}
          className="flex items-center gap-1 text-2xs font-semibold text-fg-muted"
          title={t('history.save_as_template')}
        >
          <BookmarkAdd className="w-3.5 h-3.5 text-accent" />
          {t('history.save_as_template')}
        </button>
      )}
    </div>
  );
}
