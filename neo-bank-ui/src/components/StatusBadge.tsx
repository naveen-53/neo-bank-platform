interface StatusBadgeProps {
  value: string;
}

const STYLE_MAP: Record<string, string> = {
  ACTIVE: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  COMPLETED: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  CREDIT: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  UP: 'bg-emerald-50 text-emerald-700 ring-emerald-600/20',
  FROZEN: 'bg-amber-50 text-amber-700 ring-amber-600/20',
  REVERSED: 'bg-amber-50 text-amber-700 ring-amber-600/20',
  INACTIVE: 'bg-slate-100 text-slate-600 ring-slate-500/20',
  CLOSED: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  FAILED: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  DEBIT: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  DOWN: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  SAVINGS: 'bg-indigo-50 text-indigo-700 ring-indigo-600/20',
  CHECKING: 'bg-sky-50 text-sky-700 ring-sky-600/20',
};

export function StatusBadge({ value }: StatusBadgeProps) {
  const style = STYLE_MAP[value] ?? 'bg-slate-100 text-slate-700 ring-slate-500/20';
  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset ${style}`}
    >
      {value}
    </span>
  );
}
