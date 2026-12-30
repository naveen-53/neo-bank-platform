import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ArrowDownLeft, ArrowUpRight, Edit3, RotateCcw } from 'lucide-react';
import { transactionsApi } from '../api/transactionsApi';
import { StatusBadge } from '../components/StatusBadge';
import { Pagination } from '../components/Pagination';
import { Modal } from '../components/Modal';
import { TransactionFormModal } from '../components/TransactionFormModal';
import { useToast } from '../components/ToastProvider';
import { formatCurrency, formatDateTime, getErrorMessage } from '../utils/format';
import type { PageResult, TransactionResponse, TransactionStatus, TransactionType } from '../types/api';

const EMPTY: PageResult<TransactionResponse> = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

interface TypedTransactionsPageProps {
  type: TransactionType;
}

export function TypedTransactionsPage({ type }: TypedTransactionsPageProps) {
  const { showToast } = useToast();
  const [data, setData] = useState<PageResult<TransactionResponse>>(EMPTY);
  const [page, setPage] = useState(0);
  const [accountFilter, setAccountFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState<TransactionStatus | ''>('');
  const [loading, setLoading] = useState(true);

  const [createOpen, setCreateOpen] = useState(false);
  const [editing, setEditing] = useState<TransactionResponse | null>(null);
  const [editDesc, setEditDesc] = useState('');
  const [editRef, setEditRef] = useState('');
  const [saving, setSaving] = useState(false);

  const isCredit = type === 'CREDIT';
  const title = isCredit ? 'Credit Management' : 'Debit Management';

  const load = useCallback(async () => {
    setLoading(true);
    const parsedAcc = accountFilter.trim() ? Number(accountFilter) : '';
    try {
      setData(
        await transactionsApi.listByType(type, {
          accountId: Number.isFinite(parsedAcc) ? parsedAcc : '',
          status: statusFilter,
          page,
          size: 10,
        })
      );
    } catch (err) {
      showToast('error', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [type, accountFilter, statusFilter, page, showToast]);

  useEffect(() => {
    setPage(0);
  }, [type]);

  useEffect(() => {
    void load();
  }, [load]);

  const handleSaveDetails = async (e: FormEvent) => {
    e.preventDefault();
    if (!editing) return;
    setSaving(true);
    try {
      await transactionsApi.updateByType(type, editing.id, {
        description: editDesc.trim(),
        referenceNumber: editRef.trim() || undefined,
      });
      showToast('success', `${type} #${editing.id} details updated.`);
      setEditing(null);
      await load();
    } catch (err) {
      showToast('error', getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const handleReverse = async (tx: TransactionResponse) => {
    if (!window.confirm(`Reverse ${type} #${tx.id} (${formatCurrency(tx.amount, tx.currency)})?`)) return;
    try {
      await transactionsApi.reverseByType(type, tx.id);
      showToast('success', `${type} #${tx.id} reversed.`);
      await load();
    } catch (err) {
      showToast('error', getErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">{title}</h1>
          <p className="text-sm text-slate-500 mt-0.5">
            {isCredit
              ? 'Credit money, view details, update metadata, and reverse credits.'
              : 'Debit money, view details, update metadata, and reverse debits.'}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-medium text-white ${
            isCredit ? 'bg-emerald-600 hover:bg-emerald-700' : 'bg-slate-900 hover:bg-slate-800'
          }`}
        >
          {isCredit ? <ArrowDownLeft className="h-4 w-4" /> : <ArrowUpRight className="h-4 w-4" />}
          {isCredit ? 'Credit Money' : 'Debit Money'}
        </button>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs flex flex-wrap gap-2.5">
        <input
          type="number"
          min="1"
          placeholder="Filter Account ID"
          value={accountFilter}
          onChange={(e) => { setAccountFilter(e.target.value); setPage(0); }}
          className="w-44 rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm focus:border-indigo-500 focus:bg-white focus:outline-none"
        />
        <select
          value={statusFilter}
          onChange={(e) => { setStatusFilter(e.target.value as TransactionStatus | ''); setPage(0); }}
          className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm"
        >
          <option value="">All Statuses</option>
          <option value="COMPLETED">COMPLETED</option>
          <option value="REVERSED">REVERSED</option>
          <option value="FAILED">FAILED</option>
        </select>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white shadow-xs overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-5 py-3">ID / Ref</th>
                <th className="px-5 py-3">Account</th>
                <th className="px-5 py-3 text-right">Amount</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3">Description / Reason</th>
                <th className="px-5 py-3">Date</th>
                <th className="px-5 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr><td colSpan={7} className="px-5 py-10 text-center text-slate-400">Loading...</td></tr>
              ) : data.content.length === 0 ? (
                <tr><td colSpan={7} className="px-5 py-10 text-center text-slate-400">No {type.toLowerCase()} transactions found.</td></tr>
              ) : (
                data.content.map((tx) => (
                  <tr key={tx.id} className="hover:bg-slate-50/70">
                    <td className="px-5 py-3.5">
                      <p className="font-medium text-slate-900">#{tx.id}</p>
                      <p className="font-mono text-xs text-slate-500">{tx.referenceNumber}</p>
                    </td>
                    <td className="px-5 py-3.5">
                      <Link to={`/accounts/${tx.accountId}`} className="text-indigo-600 hover:underline">Account #{tx.accountId}</Link>
                    </td>
                    <td className={`px-5 py-3.5 text-right font-semibold tabular-nums ${isCredit ? 'text-emerald-700' : 'text-rose-700'}`}>
                      {isCredit ? '+' : '-'}{formatCurrency(tx.amount, tx.currency)}
                    </td>
                    <td className="px-5 py-3.5"><StatusBadge value={tx.status} /></td>
                    <td className="px-5 py-3.5">
                      <p className="text-slate-700">{tx.description}</p>
                      {tx.failureReason && <p className="text-xs text-rose-600">{tx.failureReason}</p>}
                    </td>
                    <td className="px-5 py-3.5 text-slate-500 whitespace-nowrap">{formatDateTime(tx.createdAt)}</td>
                    <td className="px-5 py-3.5 text-right whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => { setEditing(tx); setEditDesc(tx.description); setEditRef(tx.referenceNumber); }}
                        className="inline-flex items-center gap-1 rounded-lg border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 mr-1.5"
                      >
                        <Edit3 className="h-3.5 w-3.5" />Edit
                      </button>
                      {tx.status === 'COMPLETED' && (
                        <button
                          type="button"
                          onClick={() => void handleReverse(tx)}
                          className="inline-flex items-center gap-1 rounded-lg border border-amber-200 px-2.5 py-1 text-xs font-medium text-amber-800 hover:bg-amber-50"
                        >
                          <RotateCcw className="h-3.5 w-3.5" />Reverse
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
        <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} size={data.size} onPageChange={setPage} />
      </div>

      <TransactionFormModal open={createOpen} type={type} onClose={() => setCreateOpen(false)} onCompleted={() => void load()} />

      <Modal open={editing !== null} onClose={() => setEditing(null)} title={`Update ${type} #${editing?.id ?? ''} Details`}>
        <form onSubmit={(e) => void handleSaveDetails(e)} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Description</label>
            <input required maxLength={255} value={editDesc} onChange={(e) => setEditDesc(e.target.value)} className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm" />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Reference Number</label>
            <input maxLength={64} value={editRef} onChange={(e) => setEditRef(e.target.value)} className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm font-mono" />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setEditing(null)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-60">
              {saving ? 'Saving...' : 'Save Details'}
            </button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
