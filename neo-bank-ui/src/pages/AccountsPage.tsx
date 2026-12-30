import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Plus, Search } from 'lucide-react';
import { accountsApi } from '../api/accountsApi';
import { StatusBadge } from '../components/StatusBadge';
import { Pagination } from '../components/Pagination';
import { AccountFormModal } from '../components/AccountFormModal';
import { useToast } from '../components/ToastProvider';
import { formatCurrency, formatDateTime, getErrorMessage } from '../utils/format';
import type { AccountResponse, AccountStatus, AccountType, PageResult } from '../types/api';

const EMPTY: PageResult<AccountResponse> = { content: [], page: 0, size: 10, totalElements: 0, totalPages: 0 };

export function AccountsPage() {
  const navigate = useNavigate();
  const { showToast } = useToast();
  const [data, setData] = useState<PageResult<AccountResponse>>(EMPTY);
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<AccountStatus | ''>('');
  const [typeFilter, setTypeFilter] = useState<AccountType | ''>('');
  const [searchNumber, setSearchNumber] = useState('');
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setData(await accountsApi.list({ status: statusFilter, type: typeFilter, page, size: 10 }));
    } catch (err) {
      showToast('error', getErrorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [statusFilter, typeFilter, page, showToast]);

  useEffect(() => {
    void load();
  }, [load]);

  const handleLookup = async (e: FormEvent) => {
    e.preventDefault();
    if (!searchNumber.trim()) return;
    try {
      const found = await accountsApi.getByNumber(searchNumber.trim());
      navigate(`/accounts/${found.id}`);
    } catch (err) {
      showToast('error', getErrorMessage(err));
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900">Accounts</h1>
          <p className="text-sm text-slate-500 mt-0.5">Create, view, update, and close user bank accounts.</p>
        </div>
        <button
          type="button"
          onClick={() => setShowCreate(true)}
          className="inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
        >
          <Plus className="h-4 w-4" />
          Create Account
        </button>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-xs flex flex-col sm:flex-row sm:items-center justify-between gap-3">
        <div className="flex flex-wrap gap-2.5">
          <select value={statusFilter} onChange={(e) => { setStatusFilter(e.target.value as AccountStatus | ''); setPage(0); }} className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm">
            <option value="">All Statuses</option>
            <option value="ACTIVE">ACTIVE</option>
            <option value="FROZEN">FROZEN</option>
            <option value="CLOSED">CLOSED</option>
          </select>
          <select value={typeFilter} onChange={(e) => { setTypeFilter(e.target.value as AccountType | ''); setPage(0); }} className="rounded-xl border border-slate-200 bg-slate-50 px-3 py-2 text-sm">
            <option value="">All Types</option>
            <option value="SAVINGS">SAVINGS</option>
            <option value="CHECKING">CHECKING</option>
          </select>
        </div>
        <form onSubmit={(e) => void handleLookup(e)} className="flex items-center gap-2">
          <div className="relative">
            <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
            <input value={searchNumber} onChange={(e) => setSearchNumber(e.target.value)} placeholder="Lookup NEO-100001..." className="w-56 rounded-xl border border-slate-200 bg-slate-50 pl-9 pr-3 py-2 text-sm focus:border-indigo-500 focus:bg-white focus:outline-none" />
          </div>
          <button type="submit" className="rounded-xl border border-slate-200 px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50">Find</button>
        </form>
      </div>

      <div className="rounded-2xl border border-slate-200 bg-white shadow-xs overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="bg-slate-50 text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr>
                <th className="px-5 py-3">ID</th>
                <th className="px-5 py-3">Account #</th>
                <th className="px-5 py-3">Owner</th>
                <th className="px-5 py-3">Type</th>
                <th className="px-5 py-3">Status</th>
                <th className="px-5 py-3 text-right">Balance</th>
                <th className="px-5 py-3">Created</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {loading ? (
                <tr><td colSpan={7} className="px-5 py-10 text-center text-slate-400">Loading accounts...</td></tr>
              ) : data.content.length === 0 ? (
                <tr><td colSpan={7} className="px-5 py-10 text-center text-slate-400">No accounts found.</td></tr>
              ) : (
                data.content.map((a) => (
                  <tr key={a.id} onClick={() => navigate(`/accounts/${a.id}`)} className="cursor-pointer hover:bg-indigo-50/40">
                    <td className="px-5 py-3.5 text-slate-500">#{a.id}</td>
                    <td className="px-5 py-3.5">
                      <Link to={`/accounts/${a.id}`} onClick={(e) => e.stopPropagation()} className="font-mono text-xs font-semibold text-indigo-600 hover:underline">{a.accountNumber}</Link>
                    </td>
                    <td className="px-5 py-3.5">
                      <p className="font-medium text-slate-900">{a.ownerName}</p>
                      <p className="text-xs text-slate-500">{a.ownerEmail}</p>
                    </td>
                    <td className="px-5 py-3.5"><StatusBadge value={a.accountType} /></td>
                    <td className="px-5 py-3.5"><StatusBadge value={a.status} /></td>
                    <td className="px-5 py-3.5 text-right font-semibold text-slate-900 tabular-nums">{formatCurrency(a.balance, a.currency)}</td>
                    <td className="px-5 py-3.5 text-slate-500 whitespace-nowrap">{formatDateTime(a.createdAt)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
        <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} size={data.size} onPageChange={setPage} />
      </div>

      <AccountFormModal open={showCreate} onClose={() => setShowCreate(false)} onCreated={() => void load()} />
    </div>
  );
}
