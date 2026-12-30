import { useEffect, useState, type FormEvent } from 'react';
import { Modal } from './Modal';
import { accountsApi } from '../api/accountsApi';
import { transactionsApi } from '../api/transactionsApi';
import { useToast } from './ToastProvider';
import { formatCurrency, getErrorMessage } from '../utils/format';
import type { AccountResponse, TransactionResponse, TransactionType } from '../types/api';

interface TransactionFormModalProps {
  open: boolean;
  type: TransactionType;
  defaultAccountId?: number;
  onClose: () => void;
  onCompleted: (tx: TransactionResponse) => void;
}

export function TransactionFormModal({
  open,
  type,
  defaultAccountId,
  onClose,
  onCompleted,
}: TransactionFormModalProps) {
  const { showToast } = useToast();
  const [accounts, setAccounts] = useState<AccountResponse[]>([]);
  const [accountId, setAccountId] = useState('');
  const [amount, setAmount] = useState('');
  const [referenceNumber, setReferenceNumber] = useState('');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    setError(null);
    accountsApi
      .list({ page: 0, size: 100 })
      .then((res) => {
        setAccounts(res.content);
        if (defaultAccountId) {
          setAccountId(String(defaultAccountId));
        } else if (res.content.length > 0 && !accountId) {
          setAccountId(String(res.content[0].id));
        }
      })
      .catch((err) => setError(getErrorMessage(err)));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, defaultAccountId]);

  const selected = accounts.find((a) => String(a.id) === accountId);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    const amt = Number(amount);
    if (!accountId || !Number.isFinite(amt) || amt <= 0) {
      setError('Select an account and enter an amount greater than zero.');
      return;
    }

    setSubmitting(true);
    try {
      const tx = await transactionsApi.createByType(type, {
        accountId: Number(accountId),
        amount: amt,
        currency: selected?.currency ?? 'INR',
        referenceNumber: referenceNumber.trim() || undefined,
        description: description.trim() || undefined,
      });
      showToast('success', `${type} #${tx.id} completed (${formatCurrency(amt, tx.currency)}).`);
      setAmount('');
      setReferenceNumber('');
      setDescription('');
      onCompleted(tx);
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
      title={type === 'DEBIT' ? 'Debit Money' : 'Credit Money'}
      description={`Posts via Transaction Service (:8082) → Account Service (:8081).`}
    >
      <form onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
        {error && (
          <div className="rounded-xl bg-rose-50 border border-rose-200 px-3.5 py-2.5 text-sm text-rose-700">
            {error}
          </div>
        )}

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Account</label>
          <select
            required
            value={accountId}
            onChange={(e) => setAccountId(e.target.value)}
            className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          >
            <option value="">Select account</option>
            {accounts.map((a) => (
              <option key={a.id} value={a.id}>
                #{a.id} · {a.accountNumber} — {a.ownerName} ({a.status},{' '}
                {formatCurrency(a.balance, a.currency)})
              </option>
            ))}
          </select>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">Amount</label>
            <input
              type="number"
              required
              min="0.01"
              step="0.01"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              placeholder="0.00"
              className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm tabular-nums focus:border-indigo-500 focus:outline-none"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-slate-700 mb-1">
              Reference # <span className="text-slate-400 font-normal">(optional)</span>
            </label>
            <input
              type="text"
              maxLength={64}
              value={referenceNumber}
              onChange={(e) => setReferenceNumber(e.target.value)}
              placeholder="Auto-generated"
              className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
            />
          </div>
        </div>

        <div>
          <label className="block text-sm font-medium text-slate-700 mb-1">Description</label>
          <input
            type="text"
            maxLength={255}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            placeholder={type === 'DEBIT' ? 'e.g. Bill payment' : 'e.g. Salary deposit'}
            className="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm focus:border-indigo-500 focus:outline-none"
          />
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
            className={`rounded-xl px-4 py-2 text-sm font-medium text-white disabled:opacity-60 ${
              type === 'CREDIT'
                ? 'bg-emerald-600 hover:bg-emerald-700'
                : 'bg-slate-900 hover:bg-slate-800'
            }`}
          >
            {submitting ? 'Processing...' : type === 'CREDIT' ? 'Post Credit' : 'Post Debit'}
          </button>
        </div>
      </form>
    </Modal>
  );
}
