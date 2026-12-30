import { useEffect, useState } from 'react';
import { NavLink, Outlet } from 'react-router-dom';
import {
  ArrowDownLeft,
  ArrowLeftRight,
  ArrowUpRight,
  Landmark,
  LayoutDashboard,
  Menu,
  RefreshCw,
  Users,
  Wallet,
  X,
} from 'lucide-react';
import { accountsApi } from '../api/accountsApi';
import { transactionsApi } from '../api/transactionsApi';
import type { HealthResponse } from '../types/api';

const NAV_ITEMS = [
  { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
  { to: '/users', label: 'Users', icon: Users, end: false },
  { to: '/accounts', label: 'Accounts', icon: Wallet, end: false },
  { to: '/debits', label: 'Debits', icon: ArrowUpRight, end: false },
  { to: '/credits', label: 'Credits', icon: ArrowDownLeft, end: false },
  { to: '/transactions', label: 'Transactions', icon: ArrowLeftRight, end: false },
];

export function Layout() {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [accountHealth, setAccountHealth] = useState<HealthResponse>({ status: 'UNKNOWN' });
  const [txHealth, setTxHealth] = useState<HealthResponse>({ status: 'UNKNOWN' });
  const [checking, setChecking] = useState(false);

  const checkServices = async () => {
    setChecking(true);
    const [acc, tx] = await Promise.all([
      accountsApi.checkHealth(),
      transactionsApi.checkHealth(),
    ]);
    setAccountHealth(acc);
    setTxHealth(tx);
    setChecking(false);
  };

  useEffect(() => {
    void checkServices();
    const timer = window.setInterval(() => void checkServices(), 30000);
    return () => window.clearInterval(timer);
  }, []);

  const healthDot = (status: HealthResponse['status']) => {
    if (status === 'UP') return 'bg-emerald-400';
    if (status === 'DOWN') return 'bg-rose-400';
    return 'bg-slate-400';
  };

  return (
    <div className="min-h-screen flex bg-slate-50">
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-20 bg-slate-900/50 lg:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={`fixed inset-y-0 left-0 z-30 w-64 bg-slate-900 text-slate-100 flex flex-col transition-transform lg:static lg:translate-x-0 ${
          sidebarOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex items-center justify-between px-6 py-5 border-b border-slate-800">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-indigo-500 text-white shadow-md">
              <Landmark className="h-5 w-5" />
            </div>
            <div>
              <p className="font-semibold tracking-tight leading-tight">Neo Bank</p>
              <p className="text-xs text-slate-400">Platform Console</p>
            </div>
          </div>
          <button
            type="button"
            className="lg:hidden text-slate-400 hover:text-white"
            onClick={() => setSidebarOpen(false)}
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        <nav className="flex-1 px-3 py-4 space-y-1">
          {NAV_ITEMS.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              onClick={() => setSidebarOpen(false)}
              className={({ isActive }) =>
                `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition-colors ${
                  isActive
                    ? 'bg-indigo-600 text-white shadow-sm'
                    : 'text-slate-300 hover:bg-slate-800 hover:text-white'
                }`
              }
            >
              <Icon className="h-4.5 w-4.5" />
              {label}
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-slate-800 p-4 space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-[11px] font-semibold uppercase tracking-wider text-slate-400">
              Backend Services
            </span>
            <button
              type="button"
              onClick={() => void checkServices()}
              className="text-slate-400 hover:text-white"
              title="Refresh health status"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${checking ? 'animate-spin' : ''}`} />
            </button>
          </div>
          <div className="flex items-center justify-between text-xs text-slate-300">
            <span className="flex items-center gap-2">
              <span className={`h-2 w-2 rounded-full ${healthDot(accountHealth.status)}`} />
              Account Service
            </span>
            <span className="text-slate-400">:8081</span>
          </div>
          <div className="flex items-center justify-between text-xs text-slate-300">
            <span className="flex items-center gap-2">
              <span className={`h-2 w-2 rounded-full ${healthDot(txHealth.status)}`} />
              Transaction Service
            </span>
            <span className="text-slate-400">:8082</span>
          </div>
        </div>
      </aside>

      <div className="flex-1 flex flex-col min-w-0">
        <header className="sticky top-0 z-10 flex items-center justify-between border-b border-slate-200 bg-white/90 backdrop-blur px-4 sm:px-6 lg:px-8 h-14">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              className="lg:hidden rounded-lg p-1.5 text-slate-600 hover:bg-slate-100"
              aria-label="Open navigation"
            >
              <Menu className="h-5 w-5" />
            </button>
            <span className="text-sm font-medium text-slate-500">
              Users &amp; Accounts (:8081) &middot; Debits, Credits &amp; Transactions (:8082)
            </span>
          </div>
          <span
            className={`hidden sm:inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-medium border ${
              accountHealth.status === 'UP' && txHealth.status === 'UP'
                ? 'bg-emerald-50 border-emerald-200 text-emerald-700'
                : 'bg-amber-50 border-amber-200 text-amber-700'
            }`}
          >
            <span
              className={`h-1.5 w-1.5 rounded-full ${
                accountHealth.status === 'UP' && txHealth.status === 'UP'
                  ? 'bg-emerald-500'
                  : 'bg-amber-500'
              }`}
            />
            {accountHealth.status === 'UP' && txHealth.status === 'UP'
              ? 'All services online'
              : 'Checking / offline'}
          </span>
        </header>

        <main className="flex-1 p-4 sm:p-6 lg:p-8 max-w-7xl w-full mx-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
