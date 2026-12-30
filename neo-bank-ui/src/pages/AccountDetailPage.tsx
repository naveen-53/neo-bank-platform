import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowDownLeft, ArrowLeft, ArrowUpRight, Edit3, RotateCcw, XCircle } from 'lucide-react';
import { accountsApi } from '../api/accountsApi';
import { transactionsApi } from '../api/transactionsApi';
import { StatusBadge } from '../components/StatusBadge';
import { Pagination } from '../components/Pagination';
import { Modal } from '../components/Modal';
import { TransactionFormModal } from '../components/TransactionFormModal';
import { useToast } from '../components/ToastProvider';
import { formatCurrency, formatDateTime, getErrorMessage } from '../utils/format';
import type {
  AccountResponse,
  AccountStatus,
  AccountType,
  PageResult,
  TransactionResponse,
  TransactionType,
} from '../types/api';

const EMPTY_TX: PageResult<TransactionResponse> = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

export function AccountDetailPage() {
  const { id } = useParams();
  const accountId = Number(id);
  const { showToast } = useToast();

  const [account, setAccount] = useState<AccountResponse | null>(null);
  const [history, setHistory] = useState<PageResult<TransactionResponse>>(EMPTY_TX);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [txModal, setTxModal] = useState<TransactionType | null>(null);
  const [editOpen, setEditOpen] = useState(false);
  const [accountType, setAccountType] = useState<AccountType>('SAVINGS');
  const [status, setStatus] = useState<AccountStatus>('ACTIVE');
  const [currency, setCurrency] = useState('INR');
  const [submitting, setSubmitting] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [acc, hist] = await Promise.all([
        accountsApi.getById(accountId),
        transactionsApi.historyByAccount(accountId, page, 10),
      ]);
      setAccount(acc);
      setHistory(hist);
      setAccountType(acc.accountType);
      setStatus(acc.status);
      setCurrency(acc.currency);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [accountId, page]);

  useEffect(() => {
    void load();
  }, [load]);

  const handleUpdate = async (e: FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await accountsApi.update(accountId, { accountType, status, currency });
      showToast('success', 'Account updated.');
      setEditOpen(false);
      await load();
    } catch (err) {
      showToast('error', getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleClose = async () => {
    if (!window.confirm('Close this account? Closed accounts cannot accept debits or credits.')) return;
    try {
      await accountsApi.close(accountId);
      showToast('success', 'Account closed.');
      await load();
    } catch (err) {
      showToast('error', getErrorMessage(err));
    }
  };

  const handleReverse = async (tx: TransactionResponse) => {
    if (!window.confirm(`Reverse ${tx.transactionType} #${tx.id} (${formatCurrency(tx.amount, tx.currency)})?`)) return;
    try {
      await transactionsApi.reverse(tx.id);
      showToast('success', `Transaction #${tx.id} reversed.`);
      await load();
    } catch (err) {
      showToast('error', getErrorMessage(err));
    }
  };

  if (loading && !account) return <p className="py-16 text-center text-sm text-slate-400">Loading account...</p>;
  if (error || !account) {
    return (
      <div className="space-y-4">
        <Link to="/accounts" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900"><ArrowLeft className="h-4 w-4" />Back to Accounts</Link>
        <div className="rounded-2xl border border-rose-200 bg-rose-50 p-6 text-sm text-rose-700">{error ?? 'Account not found.'}</div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <Link to="/accounts" className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900"><ArrowLeft className="h-4 w-4" />Back to Accounts</Link>

      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-xs">
        <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-6">
          <div className="space-y-2">
            <div className="flex flex-wrap items-center gap-2.5">
              <h1 className="text-2xl font-bold text-slate-900">{account.ownerName}</h1>
              <StatusBadge value={account.status} />
              <StatusBadge value={account.accountType} />
            </div>
            <p className="text-sm text-slate-500">
              <span className="font-mono font-semibold text-slate-700">{account.accountNumber}</span>
              <span className="mx-2 text-slate-300">|</span>
              {account.ownerEmail}
              <span className="mx-2 text-slate-300">|</span>
              User #{account.userId}
            </p>
          </div>
          <div className="text-left lg:text-right">
            <p className="text-xs font-semibold uppercase tracking-wide text-slate-400">Balance</p>
            <p className="mt-1 text-3xl font-bold text-slate-900 tabular-nums">{formatCurrency(account.balance, account.currency)}</p>
          </div>
        </div>

        <div className="mt-6 pt-5 border-t border-slate-100 flex flex-wrap gap-2.5">
          <button type="button" onClick={() => setTxModal('CREDIT')} className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-700"><ArrowDownLeft className="h-4 w-4" />Credit Money</button>
          <button type="button" onClick={() => setTxModal('DEBIT')} className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"><ArrowUpRight className="h-4 w-4" />Debit Money</button>
          <button type="button" onClick={() => setEditOpen(true)} className="inline-flex items-center gap-2 rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"><Edit3 className="h-4 w-4" />Update Account</button>
          {account.status !== 'CLOSED' && (
            <button type="button" onClick={() => void handleClose()} className="inline-flex items-center gap-2 rounded-xl border border-rose-200 px-4 py-2 text-sm font-medium text-rose-700 hover:bg-rose-50"><XCircle className="h-4 w-4" />Close Account</button>
          )}
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white shadow-xs overflow-hidden">
        <div className="px-5 py-4 border-b border-slate-200">
          <h2 className="font-semibold text-slate-900">Account Transaction History</h2>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-5 py-3">Ref</th>
                <th className="px-5 py-3">Type</th>
                <th className="px-5 py-3 text-right">Amount</th>
                <th className="px-5 py-3 text-right">Balance After</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3">Description</th>
                <th className="px-5 py-3">Date</th>
                <th className="px-5 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {history.content.length === 0 ? (
                <tr><td colSpan={8} className="px-5 py-10 text-center text-slate-400">No transactions yet for this account.</td></tr>
              ) : (
                history.content.map((tx) => (
                  <tr key={tx.id} className="hover:bg-slate-50/70">
                    <td className="px-5 py-3.5 font-mono text-xs text-slate-700">{tx.referenceNumber}</td>
                    <td className="px-5 py-3.5"><StatusBadge value={tx.transactionType} /></td>
                    <td className={`px-5 py-3.5 text-right font-semibold tabular-nums ${tx.transactionType === 'CREDIT' ? 'text-emerald-700' : 'text-rose-700'}`}>
                      {tx.transactionType === 'CREDIT' ? '+' : '-'}{formatCurrency(tx.amount, tx.currency)}
                    </td>
                    <td className="px-5 py-3.5 text-right tabular-nums text-slate-700">{formatCurrency(tx.balanceAfter, tx.currency)}</td>
                    <td className="px-5 py-3.5"><StatusBadge value={tx.status} /></td>
                    <td className="px-5 py-3.5 text-slate-600">
                      <p>{tx.description}</p>
                      {tx.failureReason && <p className="text-xs text-rose-600">{tx.failureReason}</p>}
                    </td>
                    <td className="px-5 py-3.5 text-slate-500 whitespace-nowrap">{formatDateTime(tx.createdAt)}</td>
                    <td className="px-5 py-3.5 text-right">
                      {tx.status === 'COMPLETED' && (
                        <button type="button" onClick={() => void handleReverse(tx)} className="inline-flex items-center gap-1 rounded-lg border border-amber-200 px-2.5 py-1 text-xs font-medium text-amber-800 hover:bg-amber-50">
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
        <Pagination page={history.page} totalPages={history.totalPages} totalElements={history.totalElements} size={history.size} onPageChange={setPage} />
      </div>

      <Modal open={editOpen} onClose={() => setEditOpen(false)} title="Update Account">
        <form onSubmit={(e) => void handleUpdate(e)} className="space-y-4">
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Account Type</label>
            <select value={accountType} onChange={(e) => setAccountType(e.target.value as AccountType)} className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm">
              <option value="SAVINGS">SAVINGS</option>
              <option value="CHECKING">CHECKING</option>
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Status</label>
            <select value={status} onChange={(e) => setStatus(e.target.value as AccountStatus)} className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm">
              <option value="ACTIVE">ACTIVE</option>
              <option value="FROZEN">FROZEN</option>
              <option value="CLOSED">CLOSED</option>
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Currency</label>
            <input maxLength={3} minLength={3} value={currency} onChange={(e) => setCurrency(e.target.value.toUpperCase())} className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm uppercase" />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <button type="button" onClick={() => setEditOpen(false)} className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700">Cancel</button>
            <button type="submit" disabled={submitting} className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-60">
              {submitting ? 'Saving...' : 'Save'}
            </button>
          </div>
        </form>
      </Modal>

      <TransactionFormModal open={txModal !== null} type={txModal ?? 'CREDIT'} defaultAccountId={account.id} onClose={() => setTxModal(null)} onCompleted={() => { setPage(0); void load(); }} />
    </div>
  );
}
