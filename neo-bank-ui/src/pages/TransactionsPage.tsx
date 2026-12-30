import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { RotateCcw, Search, X } from 'lucide-react';
import { transactionsApi } from '../api/transactionsApi';
import { StatusBadge } from '../components/StatusBadge';
import { Pagination } from '../components/Pagination';
import { useToast } from '../components/ToastProvider';
import { formatCurrency, formatDateTime, getErrorMessage } from '../utils/format';
import type { PageResult, TransactionResponse, TransactionStatus, TransactionType } from '../types/api';

const EMPTY: PageResult<TransactionResponse> = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

export function TransactionsPage() {
  const { showToast } = useToast();
  const [data, setData] = useState<PageResult<TransactionResponse>>(EMPTY);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);

  const [accountId, setAccountId] = useState('');
  const [type, setType] = useState<TransactionType | ''>('');
  const [status, setStatus] = useState<TransactionStatus | ''>('');
  const [keyword, setKeyword] = useState('');
  const [minAmount, setMinAmount] = useState('');
  const [maxAmount, setMaxAmount] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    const parsedAcc = accountId.trim() ? Number(accountId) : '';
    try {
      setData(
        await transactionsApi.search({
          accountId: Number.isFinite(parsedAcc) ? parsedAcc : '',
          type,
          status,
          keyword: keyword.trim(),
          minAmount: minAmount.trim(),
          maxAmount: maxAmount.trim(),
          page,
          size: 10,
        })
      );
    } catch (err) {
      showToast('error', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [accountId, type, status, keyword, minAmount, maxAmount, page, showToast]);

  useEffect(() => {
    void load();
  }, [load]);

  const clear = () => {
    setAccountId('');
    setType('');
    setStatus('');
    setKeyword('');
    setMinAmount('');
    setMaxAmount('');
    setPage(0);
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

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">Transactions</h1>
        <p className="text-sm text-slate-500 mt-0.5">
          View all transactions, filter by account history, search, and reverse completed entries.
        </p>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-2.5">
        <div className="relative lg:col-span-2">
          <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input value={keyword} onChange={(e) => { setKeyword(e.target.value); setPage(0); }} placeholder="Search description or ref..." className="w-full rounded-xl border border-slate-200 bg-slate-50 pl-9 pr-3 py-2 text-sm focus:border-indigo-500 focus:bg-white focus:outline-none" />
        </div>
        <input type="number" min="1" value={accountId} onChange={(e) => { setAccountId(e.target.value); setPage(0); }} placeholder="Account ID" className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm" />
        <select value={type} onChange={(e) => { setType(e.target.value as TransactionType | ''); setPage(0); }} className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm">
          <option value="">All Types</option>
          <option value="CREDIT">CREDIT</option>
          <option value="DEBIT">DEBIT</option>
        </select>
        <select value={status} onChange={(e) => { setStatus(e.target.value as TransactionStatus | ''); setPage(0); }} className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm">
          <option value="">All Statuses</option>
          <option value="COMPLETED">COMPLETED</option>
          <option value="REVERSED">REVERSED</option>
          <option value="FAILED">FAILED</option>
        </select>
        <div className="flex gap-1.5">
          <input type="number" min="0" value={minAmount} onChange={(e) => { setMinAmount(e.target.value); setPage(0); }} placeholder="Min" className="w-full rounded-xl border border-slate-200 bg-slate-50 px-2.5 py-2 text-sm" />
          <input type="number" min="0" value={maxAmount} onChange={(e) => { setMaxAmount(e.target.value); setPage(0); }} placeholder="Max" className="w-full rounded-xl border border-slate-200 bg-slate-50 px-2.5 py-2 text-sm" />
          <button type="button" onClick={clear} title="Clear filters" className="rounded-xl border border-slate-200 px-2.5 text-slate-500 hover:bg-slate-100">
            <X className="h-4 w-4" />
          </button>
        </div>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white shadow-xs overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-5 py-3">ID / Ref</th>
                <th className="px-5 py-3">Account</th>
                <th className="px-5 py-3">Type</th>
                <th className="px-5 py-3 text-right">Amount</th>
                <th className="px-5 py-3 text-right">Balance After</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3">Description</th>
                <th className="px-5 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr><td colSpan={8} className="px-5 py-10 text-center text-slate-400">Searching transactions...</td></tr>
              ) : data.content.length === 0 ? (
                <tr><td colSpan={8} className="px-5 py-10 text-center text-slate-400">No transactions match your search.</td></tr>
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
                    <td className="px-5 py-3.5"><StatusBadge value={tx.transactionType} /></td>
                    <td className={`px-5 py-3.5 text-right font-semibold tabular-nums ${tx.transactionType === 'CREDIT' ? 'text-emerald-700' : 'text-rose-700'}`}>
                      {tx.transactionType === 'CREDIT' ? '+' : '-'}{formatCurrency(tx.amount, tx.currency)}
                    </td>
                    <td className="px-5 py-3.5 text-right tabular-nums text-slate-700">{formatCurrency(tx.balanceAfter, tx.currency)}</td>
                    <td className="px-5 py-3.5"><StatusBadge value={tx.status} /></td>
                    <td className="px-5 py-3.5">
                      <p className="text-slate-700">{tx.description}</p>
                      <p className="text-xs text-slate-400">{formatDateTime(tx.createdAt)}</p>
                      {tx.failureReason && <p className="text-xs text-rose-600">{tx.failureReason}</p>}
                    </td>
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
        <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} size={data.size} onPageChange={setPage} />
      </div>
    </div>
  );
}
