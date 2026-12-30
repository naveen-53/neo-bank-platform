import { useEffect, useState, type FormEvent } from 'react';
import { Modal } from './Modal';
import { accountsApi } from '../api/accountsApi';
import { usersApi } from '../api/usersApi';
import { useToast } from './ToastProvider';
import { getErrorMessage } from '../utils/format';
import type { AccountResponse, AccountType, UserResponse } from '../types/api';

interface AccountFormModalProps {
  open: boolean;
  onClose: () => void;
  onCreated: (account: AccountResponse) => void;
  defaultUserId?: number;
}

export function AccountFormModal({ open, onClose, onCreated, defaultUserId }: AccountFormModalProps) {
  const { showToast } = useToast();
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [userId, setUserId] = useState('');
  const [accountType, setAccountType] = useState<AccountType>('SAVINGS');
  const [initialBalance, setInitialBalance] = useState('1000');
  const [currency, setCurrency] = useState('INR');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setError(null);
    usersApi
      .list({ page: 0, size: 100 })
      .then((res) => {
        setUsers(res.content);
        if (defaultUserId) {
          setUserId(String(defaultUserId));
        } else if (res.content.length > 0 && !userId) {
          setUserId(String(res.content[0].id));
        }
      })
      .catch((err) => setError(getErrorMessage(err)));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, defaultUserId]);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    if (!userId) {
      setError('Please select a user.');
      return;
    }
    setSubmitting(true);
    try {
      const created = await accountsApi.create({
        userId: Number(userId),
        accountType,
        initialBalance: Number(initialBalance || 0),
        currency: currency.trim().toUpperCase() || 'INR',
      });
      showToast('success', `Account ${created.accountNumber} created.`);
      onCreated(created);
      onClose();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Create Account"
      description="Open a new banking account linked to a user profile."
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
        {error && (
          <div className="rounded-xl bg-rose-50 border border-rose-200 px-3.5 py-2.5 text-sm text-rose-700">
            {error}
          </div>
        )}

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Owner (User)</label>
          <select
            required
            value={userId}
            onChange={(e) => setUserId(e.target.value)}
            className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          >
            <option value="">Select user</option>
            {users.map((u) => (
              <option key={u.id} value={u.id}>
                #{u.id} · {u.fullName} ({u.email})
              </option>
            ))}
          </select>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Type</label>
            <select
              value={accountType}
              onChange={(e) => setAccountType(e.target.value as AccountType)}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            >
              <option value="SAVINGS">SAVINGS</option>
              <option value="CHECKING">CHECKING</option>
            </select>
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Initial Balance</label>
            <input
              type="number"
              step="0.01"
              min="0"
              value={initialBalance}
              onChange={(e) => setInitialBalance(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm tabular-nums focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Currency</label>
            <input
              type="text"
              maxLength={3}
              minLength={3}
              value={currency}
              onChange={(e) => setCurrency(e.target.value.toUpperCase())}
              className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm uppercase focus:border-indigo-500 focus:outline-none"
            />
          </div>
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            onClick={onClose}
            className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={submitting}
            className="rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:opacity-60"
          >
            {submitting ? 'Creating...' : 'Create Account'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
