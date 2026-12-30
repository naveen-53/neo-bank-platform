import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowDownLeft,
  ArrowUpRight,
  Users,
  Wallet,
} from 'lucide-react';
import { accountsApi } from '../api/accountsApi';
import { usersApi } from '../api/usersApi';
import { transactionsApi } from '../api/transactionsApi';
import { StatusBadge } from '../components/StatusBadge';
import { TransactionFormModal } from '../components/TransactionFormModal';
import { formatCurrency, formatDateTime, getErrorMessage } from '../utils/format';
import type { TransactionResponse, TransactionSummaryItem, TransactionType } from '../types/api';

export function DashboardPage() {
  const [totalUsers, setTotalUsers] = useState(0);
  const [totalAccounts, setTotalAccounts] = useState(0);
  const [activeBalance, setActiveBalance] = useState(0);
  const [recentTx, setRecentTx] = useState<TransactionResponse[]>([]);
  const [summary, setSummary] = useState<TransactionSummaryItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [modalType, setModalType] = useState<TransactionType | null>(null);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [usersRes, accRes, txRes, sumRes] = await Promise.all([
        usersApi.list({ page: 0, size: 1 }),
        accountsApi.list({ page: 0, size: 100 }),
        transactionsApi.listAll(0, 6),
        transactionsApi.getSummary(),
      ]);
      setTotalUsers(usersRes.totalElements);
      setTotalAccounts(accRes.totalElements);
      setActiveBalance(
        accRes.content
          .filter((a) => a.status === 'ACTIVE')
          .reduce((acc, a) => acc + Number(a.balance), 0)
      );
      setRecentTx(txRes.content);
      setSummary(sumRes);
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const sumFor = (type: string, status: string) =>
    summary.find((s) => s.transactionType === type && s.status === status);

  const creditCompleted = sumFor('CREDIT', 'COMPLETED');
  const debitCompleted = sumFor('DEBIT', 'COMPLETED');

  const kpis = [
    { label: 'Total Users', value: String(totalUsers), sub: 'Customer profiles', icon: Users, accent: 'bg-indigo-50 text-indigo-600' },
    { label: 'Active Balance', value: formatCurrency(activeBalance, 'INR'), sub: `${totalAccounts} total accounts`, icon: Wallet, accent: 'bg-sky-50 text-sky-600' },
    { label: 'Completed Credits', value: formatCurrency(creditCompleted?.totalAmount ?? 0, 'INR'), sub: `${creditCompleted?.transactionCount ?? 0} credits`, icon: ArrowDownLeft, accent: 'bg-emerald-50 text-emerald-600' },
    { label: 'Completed Debits', value: formatCurrency(debitCompleted?.totalAmount ?? 0, 'INR'), sub: `${debitCompleted?.transactionCount ?? 0} debits`, icon: ArrowUpRight, accent: 'bg-rose-50 text-rose-600' },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Dashboard</h1>
          <p className="text-sm text-slate-500 mt-0.5">
            Overview of users, accounts, credits, debits, and transaction activity.
          </p>
        </div>
        <div className="flex items-center gap-2.5">
          <button
            type="button"
            onClick={() => setModalType('CREDIT')}
            className="inline-flex items-center gap-2 rounded-xl bg-emerald-600 px-4 py-2 text-sm font-medium text-white hover:bg-emerald-700"
          >
            <ArrowDownLeft className="h-4 w-4" />
            Credit Money
          </button>
          <button
            type="button"
            onClick={() => setModalType('DEBIT')}
            className="inline-flex items-center gap-2 rounded-xl bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-800"
          >
            <ArrowUpRight className="h-4 w-4" />
            Debit Money
          </button>
        </div>
      </div>

      {error && (
        <div className="flex items-center justify-between gap-4 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-800">
          <div className="flex items-center gap-3">
            <AlertTriangle className="h-5 w-5 text-rose-600 shrink-0" />
            <p>{error}</p>
          </div>
          <button
            type="button"
            onClick={() => void loadData()}
            className="rounded-lg border border-rose-200 bg-white px-3 py-1.5 text-xs font-medium text-rose-700 hover:bg-rose-100"
          >
            Retry
          </button>
        </div>
      )}

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {kpis.map(({ label, value, sub, icon: Icon, accent }) => (
          <div key={label} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-xs">
            <div className="flex items-center justify-between">
              <span className="text-sm font-medium text-slate-500">{label}</span>
              <div className={`flex h-9 w-9 items-center justify-center rounded-xl ${accent}`}>
                <Icon className="h-4.5 w-4.5" />
              </div>
            </div>
            <p className="mt-3 text-2xl font-bold text-slate-900 tabular-nums">{loading ? '—' : value}</p>
            <p className="mt-1 text-xs text-slate-500">{sub}</p>
          </div>
        ))}
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white shadow-xs overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-slate-200">
          <h2 className="font-semibold text-slate-900">Recent Transactions</h2>
          <Link to="/transactions" className="text-sm font-medium text-indigo-600 hover:underline">
            View all &rarr;
          </Link>
        </div>
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-5 py-3">Ref</th>
                <th className="px-5 py-3">Account</th>
                <th className="px-5 py-3">Type</th>
                <th className="px-5 py-3 text-right">Amount</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3">Date</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr><td colSpan={6} className="px-5 py-8 text-center text-slate-400">Loading...</td></tr>
              ) : recentTx.length === 0 ? (
                <tr><td colSpan={6} className="px-5 py-8 text-center text-slate-400">No transactions yet.</td></tr>
              ) : (
                recentTx.map((tx) => (
                  <tr key={tx.id} className="hover:bg-slate-50/70">
                    <td className="px-5 py-3 font-mono text-xs text-slate-700">{tx.referenceNumber}</td>
                    <td className="px-5 py-3">
                      <Link to={`/accounts/${tx.accountId}`} className="text-indigo-600 hover:underline">
                        Account #{tx.accountId}
                      </Link>
                    </td>
                    <td className="px-5 py-3"><StatusBadge value={tx.transactionType} /></td>
                    <td className="px-5 py-3 text-right font-semibold tabular-nums">
                      {formatCurrency(tx.amount, tx.currency)}
                    </td>
                    <td className="px-5 py-3"><StatusBadge value={tx.status} /></td>
                    <td className="px-5 py-3 text-slate-500 whitespace-nowrap">{formatDateTime(tx.createdAt)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </div>

      <TransactionFormModal
        open={modalType !== null}
        type={modalType ?? 'CREDIT'}
        onClose={() => setModalType(null)}
        onCompleted={() => void loadData()}
      />
    </div>
  );
}
